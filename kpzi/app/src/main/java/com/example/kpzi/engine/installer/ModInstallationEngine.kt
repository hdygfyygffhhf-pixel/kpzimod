package com.example.kpzi.engine.installer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.DocumentsContract
import com.example.kpzi.data.local.InstalledModRepository
import com.example.kpzi.domain.model.InstalledMod
import com.example.kpzi.domain.model.ModDependency
import com.example.kpzi.domain.model.ModManifest
import com.example.kpzi.engine.loader.AssetManager
import com.example.kpzi.engine.loader.CompatibilityEngine
import com.example.kpzi.engine.loader.LogManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import net.lingala.zip4j.exception.ZipException as Zip4jException
import net.lingala.zip4j.ZipFile as Zip4jFile

data class PendingModInstall(
    val sourceLabel: String,
    val stagedDir: File,
    val manifest: ModManifest,
    val hasEntryDll: Boolean,
    val isUpdate: Boolean,
    val existingFolderName: String?,
    val existingVersion: String?,
    val missingDependencies: List<String>,
)

/** Thrown when an encrypted ZIP could not be opened with the given password. The password is never part of the message. */
class WrongZipPasswordException : Exception("รหัสผ่านไม่ถูกต้อง")

data class PickedZip(val file: File, val displayName: String, val sizeBytes: Long)

sealed interface ModInstallResult {
    data class Success(val mod: InstalledMod, val wasUpdate: Boolean) : ModInstallResult
    data class Failure(val reason: String, val rolledBack: Boolean = false) : ModInstallResult
}

/**
 * Clean-room Mod Installation Engine with ZIP Path Traversal protection,
 * ZIP Bomb limits, manifest.json validation, backup & rollback, and DLL warning inspection.
 */
class ModInstallationEngine(
    private val context: Context,
    private val assetManager: AssetManager,
    private val compatibilityEngine: CompatibilityEngine,
    private val logManager: LogManager,
    private val installedModRepository: InstalledModRepository,
) {
    private val _installedMods = MutableStateFlow<List<InstalledMod>>(emptyList())
    val installedMods: StateFlow<List<InstalledMod>> = _installedMods.asStateFlow()

    private val mutations = Mutex()

    // Same-volume renames keep a complete mod (including configuration) together.
    private fun moveLegacyMods(): Boolean {
        val root = assetManager.modsRootDir
        val legacy = root.listFiles() ?: return false
        return legacy.filter { it.isDirectory && it.name.startsWith(".") && findManifestFile(it) != null }
            .all { dir ->
                val destination = File(assetManager.disabledModsDir, dir.name.removePrefix("."))
                dir.canonicalFile.parentFile == root.canonicalFile &&
                    destination.canonicalFile.parentFile == assetManager.disabledModsDir.canonicalFile &&
                    !destination.exists() && dir.renameTo(destination)
            }
    }

    suspend fun prepareForPlay(): Boolean = withContext(Dispatchers.IO) {
        mutations.withLock { moveLegacyMods() }
    }

    suspend fun rescanInstalledMods(smapiVersion: String?): List<InstalledMod> = withContext(Dispatchers.IO) {
        mutations.withLock { scanLocked(smapiVersion) }
    }

    private suspend fun scanLocked(smapiVersion: String?): List<InstalledMod> {
        if (!moveLegacyMods()) logManager.warn("ModInstaller", "ย้ายมอดที่ปิดไว้ไม่ได้ โปรดตรวจสอบโฟลเดอร์มอด")
        val root = assetManager.modsRootDir
        val folders = (root.listFiles().orEmpty().toList() + assetManager.disabledModsDir.listFiles().orEmpty().toList())
            .filter { it.isDirectory && it.absoluteFile == it.canonicalFile }
        val parsedList = mutableListOf<Pair<File, ModManifest>>()

        for (dir in folders) {
            val manifestFile = findManifestFile(dir) ?: continue
            val manifest = runCatching { readManifest(manifestFile) }.getOrNull()
                ?: continue
            parsedList.add(dir to manifest)
        }

        val allUniqueIds = parsedList.map { it.second.uniqueId }.toSet()

        // Our own co-op mod lives in Mods/ but is an internal part of the app: never listed, counted, toggled or deleted.
        val result = parsedList.filterNot { isSystemMod(it.second.uniqueId) }.map { (dir, manifest) ->
            val isEnabled = dir.parentFile == root && !dir.name.startsWith(".")
            val (compat, issue) = compatibilityEngine.evaluateInstalledMod(
                manifest = manifest,
                installedUniqueIds = allUniqueIds,
                smapiVersion = smapiVersion,
            )
            val nexusId = manifest.updateKeys
                .firstOrNull { it.startsWith("Nexus:", ignoreCase = true) }
                ?.substringAfter(":")
                ?.trim()
                ?.toLongOrNull()

            InstalledMod(
                uniqueId = manifest.uniqueId,
                folderName = dir.name.removePrefix("."),
                folderPath = dir.absolutePath,
                manifest = manifest,
                isEnabled = isEnabled,
                compatibility = compat,
                issueMessage = issue,
                nexusModId = nexusId,
                sizeBytes = dirSize(dir),
                installedAtMs = dir.lastModified(),
            )
        }.sortedWith(compareByDescending<InstalledMod> { it.isEnabled }.thenBy { it.manifest.name.lowercase() })

        _installedMods.value = result
        installedModRepository.syncFromDisk(result)
        return result
    }

    fun displayNameOf(uri: Uri): String {
        var name: String? = null
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) name = c.getString(0)
            }
        }
        return (name ?: uri.lastPathSegment ?: "mod_archive.zip").substringAfterLast('/').substringAfterLast(':')
    }

    /** Copies a picked document into the cache (bounded) so it can be inspected and extracted. */
    suspend fun copyPickedZip(uri: Uri): PickedZip = withContext(Dispatchers.IO) {
        val display = displayNameOf(uri)
        val temp = File.createTempFile("pick_", ".zip", context.cacheDir)
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val copyContext = currentCoroutineContext()
                val budget = ZipWriteBudget(context.cacheDir, MAX_ARCHIVE_BYTES, copyContext::ensureActive)
                budget.writeFile(input, temp, MAX_ARCHIVE_BYTES, ZIP_ARCHIVE_LIMIT_MESSAGE)
            } ?: error("เปิดไฟล์ที่เลือกไม่ได้")
            PickedZip(temp, display, temp.length())
        } catch (t: Throwable) {
            temp.delete()
            throw t
        }
    }

    /** True when any entry is encrypted. Throws for unreadable/corrupt archives. */
    suspend fun isZipEncrypted(file: File): Boolean = withContext(Dispatchers.IO) {
        try {
            Zip4jFile(file).use { zip -> zip.fileHeaders.any { it.isEncrypted } }
        } catch (t: Zip4jException) {
            error("ไฟล์ ZIP เสียหายหรืออ่านไม่ได้")
        }
    }

    /**
     * Extracts a (possibly password-protected) ZIP and returns every mod found in it, each in its own staging folder.
     * Throws [WrongZipPasswordException] on a wrong password.
     */
    suspend fun stageZipFile(file: File, label: String, password: CharArray?, strictStructure: Boolean = false): List<PendingModInstall> = withContext(Dispatchers.IO) {
        require(file.exists() && file.length() > 0L) { "ไม่พบไฟล์ ZIP หรือไฟล์ว่างเปล่า" }
        require(file.length() <= MAX_ARCHIVE_BYTES) { ZIP_ARCHIVE_LIMIT_MESSAGE }
        val stageRoot = File(context.cacheDir, "stage_zip_${System.nanoTime()}").apply { mkdirs() }
        try {
            if (password == null) extractZipSafely(file, stageRoot) else extractEncryptedZip(file, stageRoot, password)
            splitIntoPendings(stageRoot, label, strictStructure)
        } catch (t: Throwable) {
            stageRoot.deleteRecursively()
            throw t
        }
    }

    private suspend fun extractEncryptedZip(zipFile: File, destRoot: File, password: CharArray) {
        val canonicalRoot = destRoot.canonicalFile
        val extractionContext = currentCoroutineContext()
        val budget = ZipWriteBudget(destRoot, MAX_TOTAL_UNCOMPRESSED_BYTES, extractionContext::ensureActive)
        try {
            Zip4jFile(zipFile, password.copyOf()).use { zip ->
                val headers = zip.fileHeaders
                if (headers.isEmpty()) error("ไฟล์ ZIP เสียหายหรือไม่มีข้อมูลภายใน")
                if (headers.size > MAX_ZIP_ENTRIES) error("ตรวจพบจำนวนไฟล์ใน ZIP มากผิดปกติ (ป้องกัน ZIP Bomb)")
                for (h in headers) {
                    extractionContext.ensureActive()
                    val outFile = File(canonicalRoot, h.fileName).canonicalFile
                    if (!outFile.path.startsWith(canonicalRoot.path + File.separator) && outFile != canonicalRoot) {
                        error("ตรวจพบ Path Traversal ที่ไม่ปลอดภัยในไฟล์ ZIP")
                    }
                    if (h.isDirectory) {
                        outFile.mkdirs()
                        continue
                    }
                    if (h.uncompressedSize > MAX_SINGLE_ENTRY_BYTES) error(ZIP_EXTRACT_LIMIT_MESSAGE)
                    outFile.parentFile?.mkdirs()
                    zip.getInputStream(h).use { input ->
                        budget.writeFile(input, outFile, MAX_SINGLE_ENTRY_BYTES, ZIP_EXTRACT_LIMIT_MESSAGE)
                    }
                }
            }
        } catch (e: Zip4jException) {
            val msg = e.message.orEmpty()
            if (e.type == Zip4jException.Type.WRONG_PASSWORD || msg.contains("password", true) || msg.contains("CRC", true)) {
                throw WrongZipPasswordException()
            }
            error("แตกไฟล์ ZIP ไม่สำเร็จ (ไฟล์อาจเสียหาย)")
        } finally {
            password.fill('\u0000')
        }
    }

    private fun splitIntoPendings(stageRoot: File, label: String, strict: Boolean): List<PendingModInstall> {
        val manifests = stageRoot.walkTopDown().maxDepth(4)
            .filter { it.isFile && it.name.equals("manifest.json", ignoreCase = true) }
            .toList()
        if (strict) require(manifests.distinctBy { it.parentFile }.size == manifests.size) { "Duplicate manifest.json in ZIP" }
        if (manifests.isEmpty()) error("ไม่พบไฟล์ manifest.json ในมอดนี้ (ไม่ใช่โครงสร้างมอด SMAPI มาตรฐาน)")
        val uniqueManifests = manifests.distinctBy { it.parentFile }
        val dirs = uniqueManifests.map { it.parentFile }.toSet()
        val top = uniqueManifests.filter { manifest ->
            generateSequence(manifest.parentFile?.parentFile) { it.parentFile }.none { it in dirs }
        }
        if (strict) require(top.size == uniqueManifests.size) { "Nested mod manifests are not supported in a room ZIP" }
        if (top.size == 1) return listOf(buildPendingFromManifest(top[0], label, strict))

        val seen = mutableSetOf<String>()
        val pendingMods = mutableListOf<PendingModInstall>()
        try {
            top.forEachIndexed { index, manifest ->
                val dir = manifest.parentFile ?: return@forEachIndexed
                val source = "$label › ${dir.name}"
                val pending = if (strict) buildPendingFromManifest(manifest, source, true)
                else runCatching { buildPendingFromManifest(manifest, source) }.getOrNull() ?: return@forEachIndexed
                if (!seen.add(pending.manifest.uniqueId.lowercase())) {
                    require(!strict) { "Duplicate UniqueID: ${pending.manifest.uniqueId}" }
                    return@forEachIndexed
                }
                val own = File(context.cacheDir, "stage_mod_${System.nanoTime()}_$index/${dir.name}")
                own.parentFile?.mkdirs()
                if (!dir.renameTo(own)) {
                    cleanupStaging(own)
                    error("จัดเตรียมไฟล์มอดไม่สำเร็จ")
                }
                pendingMods.add(pending.copy(stagedDir = own))
            }
            if (pendingMods.isEmpty()) error("ไม่พบมอดที่อ่านได้ใน ZIP นี้")
            return pendingMods
        } catch (t: Throwable) {
            pendingMods.forEach { cleanupStaging(it.stagedDir) }
            throw t
        } finally {
            stageRoot.deleteRecursively()
        }
    }

    suspend fun stageZipUri(uri: Uri): Result<PendingModInstall> = withContext(Dispatchers.IO) {
        runCatching {
            val picked = copyPickedZip(uri)
            try {
                stageZipFileInternal(picked.file, picked.displayName)
            } finally {
                picked.file.delete()
            }
        }
    }

    suspend fun stageLocalZipFile(file: File): Result<PendingModInstall> = withContext(Dispatchers.IO) {
        runCatching {
            require(file.exists() && file.length() > 0L) { "ไม่พบไฟล์ ZIP หรือไฟล์ว่างเปล่า" }
            require(file.length() <= MAX_ARCHIVE_BYTES) { ZIP_ARCHIVE_LIMIT_MESSAGE }
            stageZipFileInternal(file, file.name)
        }
    }

    suspend fun stageFolderTreeUri(treeUri: Uri): Result<PendingModInstall> = withContext(Dispatchers.IO) {
        runCatching {
            val stageRoot = File(context.cacheDir, "stage_folder_${System.currentTimeMillis()}").apply {
                mkdirs()
            }
            try {
                val docId = DocumentsContract.getTreeDocumentId(treeUri)
                copyDocumentTreeRecursive(treeUri, docId, stageRoot, depth = 0, totalCounter = LongArray(1))
                buildPendingFromStaging(stageRoot, docId.substringAfterLast("/").ifBlank { "FolderMod" })
            } catch (t: Throwable) {
                stageRoot.deleteRecursively()
                throw t
            }
        }
    }

    private suspend fun stageZipFileInternal(zipFile: File, label: String): PendingModInstall {
        val stageRoot = File(context.cacheDir, "stage_zip_${System.currentTimeMillis()}").apply {
            mkdirs()
        }
        try {
            extractZipSafely(zipFile, stageRoot)
            return buildPendingFromStaging(stageRoot, label)
        } catch (t: Throwable) {
            stageRoot.deleteRecursively()
            throw t
        }
    }

    private fun buildPendingFromStaging(stageRoot: File, sourceLabel: String): PendingModInstall {
        val manifestFile = findManifestFile(stageRoot)
            ?: error("ไม่พบไฟล์ manifest.json ในมอดนี้ (ไม่ใช่โครงสร้างมอด SMAPI มาตรฐาน)")
        return buildPendingFromManifest(manifestFile, sourceLabel)
    }

    private fun buildPendingFromManifest(manifestFile: File, sourceLabel: String, strict: Boolean = false): PendingModInstall {
        val stageRoot = manifestFile.parentFile ?: manifestFile
        val modContentDir = manifestFile.parentFile ?: stageRoot
        val manifest = readManifest(manifestFile, strict)
        if (strict) {
            val dll = manifest.entryDll
            if (dll != null) {
                require(dll.endsWith(".dll", ignoreCase = true) && dll.none { it == '/' || it == '\\' || it == ':' } &&
                    File(modContentDir, dll).isFile) { "Missing EntryDll: ${manifest.name}" }
            } else {
                require(!manifest.contentPackForUniqueId.isNullOrBlank()) { "Missing EntryDll or ContentPackFor: ${manifest.name}" }
            }
        }
        if (isSystemMod(manifest.uniqueId)) error("นี่เป็นมอดของระบบในแอป (${manifest.uniqueId}) ติดตั้งหรือเปลี่ยนเองไม่ได้")

        val existing = _installedMods.value.firstOrNull {
            it.uniqueId.equals(manifest.uniqueId, ignoreCase = true)
        }
        val installedIds = _installedMods.value.map { it.uniqueId }.toSet()
        val missingDeps = manifest.dependencies
            .filter { it.isRequired && it.uniqueId.isNotBlank() }
            .map { it.uniqueId }
            .filter { dep -> installedIds.none { it.equals(dep, ignoreCase = true) } }

        val hasDll = !manifest.entryDll.isNullOrBlank() ||
            modContentDir.walkTopDown().any { it.isFile && it.extension.equals("dll", ignoreCase = true) }

        return PendingModInstall(
            sourceLabel = sourceLabel,
            stagedDir = modContentDir,
            manifest = manifest,
            hasEntryDll = hasDll,
            isUpdate = existing != null,
            existingFolderName = existing?.folderName,
            existingVersion = existing?.manifest?.version,
            missingDependencies = missingDeps,
        )
    }

    suspend fun commitPendingInstall(
        pending: PendingModInstall,
        smapiVersion: String?,
    ): ModInstallResult = withContext(Dispatchers.IO) {
        mutations.withLock { commitLocked(pending, smapiVersion) }
    }

    private suspend fun commitLocked(pending: PendingModInstall, smapiVersion: String?): ModInstallResult {
        val existing = _installedMods.value.firstOrNull { it.uniqueId.equals(pending.manifest.uniqueId, true) }
        val safeFolderName = existing?.folderName ?: sanitizeFolderName(pending.manifest.name.ifBlank { pending.manifest.uniqueId })
        val modsRoot = assetManager.modsRootDir.canonicalFile
        val chosenRoot = if (existing?.isEnabled == false) assetManager.disabledModsDir.canonicalFile else modsRoot
        val targetDir = File(chosenRoot, safeFolderName).canonicalFile
        if (targetDir.parentFile != chosenRoot || (targetDir.exists() && existing == null)) {
            cleanupStaging(pending.stagedDir)
            return ModInstallResult.Failure("โฟลเดอร์ปลายทางไม่พร้อมสำหรับติดตั้งมอดนี้")
        }

        val existingSourceDir = targetDir.takeIf { it.isDirectory }
        val backupZip = existingSourceDir?.let {
            File(assetManager.modBackupsDir, "${safeFolderName}_backup_${System.currentTimeMillis()}.zip")
        }
        var backupComplete = false
        var installStarted = false
        return try {
            if (existingSourceDir != null && backupZip != null) {
                zipDirectory(existingSourceDir, backupZip)
                backupComplete = true
                logManager.info("ModInstaller", "สำรองมอดเดิมก่อนอัปเดต: ${backupZip.name}")
                check(existingSourceDir.deleteRecursively()) { "ลบไฟล์มอดรุ่นเดิมไม่สำเร็จ" }
            }

            installStarted = true
            if (!pending.stagedDir.renameTo(targetDir)) {
                checkFreeSpace(chosenRoot, dirSize(pending.stagedDir))
                check(pending.stagedDir.copyRecursively(targetDir, overwrite = true)) { "คัดลอกไฟล์มอดไม่สำเร็จ" }
            }

            logManager.info(
                "ModInstaller",
                "ติดตั้งมอด ${pending.manifest.name} v${pending.manifest.version} (${pending.manifest.uniqueId}) สำเร็จ",
            )
            cleanupStaging(pending.stagedDir)
            val refreshed = scanLocked(smapiVersion)
            val installed = refreshed.firstOrNull { it.uniqueId.equals(pending.manifest.uniqueId, ignoreCase = true) }
                ?: error("ไม่สามารถอ่านข้อมูลมอดหลังติดตั้ง")
            ModInstallResult.Success(installed, wasUpdate = pending.isUpdate)
        } catch (t: Throwable) {
            logManager.error("ModInstaller", "ติดตั้งมอดล้มเหลว: ${t.localizedMessage}")
            var rolledBack = false
            if (installStarted || backupComplete) targetDir.deleteRecursively()
            if (backupComplete && backupZip != null) {
                withContext(NonCancellable) {
                    runCatching {
                        targetDir.mkdirs()
                        extractZipSafely(backupZip, targetDir)
                        rolledBack = true
                        logManager.warn("ModInstaller", "ทำ Rollback คืนค่ามอดเวอร์ชันเดิมสำเร็จ")
                    }.onFailure { targetDir.deleteRecursively() }
                }
            } else {
                backupZip?.delete()
            }
            cleanupStaging(pending.stagedDir)
            if (t is CancellationException) throw t
            ModInstallResult.Failure(t.localizedMessage ?: "ติดตั้งมอดล้มเหลว", rolledBack = rolledBack)
        }
    }

    fun discardPendingInstall(pending: PendingModInstall) {
        cleanupStaging(pending.stagedDir)
    }

    suspend fun toggleModEnabled(uniqueId: String, smapiVersion: String?): Boolean = withContext(Dispatchers.IO) {
        mutations.withLock { toggleLocked(uniqueId, smapiVersion) }
    }

    private suspend fun toggleLocked(uniqueId: String, smapiVersion: String?): Boolean {
        if (isSystemMod(uniqueId)) return false
        val mod = _installedMods.value.firstOrNull { it.uniqueId.equals(uniqueId, ignoreCase = true) }
            ?: return false
        val currentDir = File(mod.folderPath).canonicalFile
        val modsRoot = (if (mod.isEnabled) assetManager.modsRootDir else assetManager.disabledModsDir).canonicalFile
        if (!currentDir.exists() || currentDir.parentFile?.canonicalFile != modsRoot) return false

        val targetRoot = if (mod.isEnabled) assetManager.disabledModsDir else assetManager.modsRootDir
        val destDir = File(targetRoot, mod.folderName)
        if (destDir.canonicalFile.parentFile != targetRoot.canonicalFile) return false
        if (destDir.exists()) return false
        val renamed = currentDir.renameTo(destDir)
        if (renamed) {
            installedModRepository.updateModStatusAndPath(
                uniqueId = mod.uniqueId,
                isEnabled = !mod.isEnabled,
                localPath = destDir.absolutePath,
            )
            logManager.info(
                "ModInstaller",
                if (mod.isEnabled) "ปิดใช้งานมอด ${mod.manifest.name}" else "เปิดใช้งานมอด ${mod.manifest.name}",
            )
            scanLocked(smapiVersion)
        }
        return renamed
    }

    suspend fun uninstallMod(uniqueId: String, smapiVersion: String?): Boolean {
        val mod = installedMods.value.firstOrNull { it.uniqueId.equals(uniqueId, ignoreCase = true) } ?: return false
        return uninstallMods(listOf(mod), smapiVersion).isNotEmpty()
    }

    /** Delete the exact selected installations and refresh the catalogue once for the batch. */
    suspend fun uninstallMods(targets: List<InstalledMod>, smapiVersion: String?): List<InstalledMod> =
        withContext(Dispatchers.IO) {
            mutations.withLock {
                val byPath = installedMods.value.associateBy { it.folderPath }
                var attempted = false
                try {
                    buildList {
                        for (target in targets.distinctBy { it.folderPath }) {
                            currentCoroutineContext().ensureActive()
                            val current = byPath[target.folderPath] ?: continue
                            if (!current.uniqueId.equals(target.uniqueId, ignoreCase = true) ||
                                current.manifest.version != target.manifest.version || isSystemMod(current.uniqueId)
                            ) continue
                            attempted = true
                            val removed = try {
                                removeModFolder(current)
                            } catch (e: java.io.IOException) {
                                logManager.error("ModInstaller", "อ่านหรือลบไฟล์มอด ${current.uniqueId} ไม่สำเร็จ")
                                false
                            } catch (e: SecurityException) {
                                logManager.error("ModInstaller", "ไม่มีสิทธิ์ลบมอด ${current.uniqueId}")
                                false
                            }
                            if (removed) {
                                add(current)
                                logManager.info("ModInstaller", "ถอนการติดตั้งมอด ${current.manifest.name} (${current.uniqueId}) แล้ว")
                            }
                        }
                    }
                } finally {
                    // A failure may leave individual files removed. Reconcile the visible catalogue
                    // from disk, including when the batch was interrupted between mods.
                    if (attempted) withContext(NonCancellable) { scanLocked(smapiVersion) }
                }
            }
        }

    private fun removeModFolder(mod: InstalledMod): Boolean {
        val dir = File(mod.folderPath).absoluteFile
        val root = (if (mod.isEnabled) assetManager.modsRootDir else assetManager.disabledModsDir).canonicalFile
        if (dir.canonicalFile != dir || dir.parentFile != root || !dir.isDirectory) {
            logManager.warn("ModInstaller", "ปฏิเสธการลบโฟลเดอร์มอดที่ย้ายหรืออยู่นอกพื้นที่: ${mod.uniqueId}")
            return false
        }
        val manifest = findManifestFile(dir)?.takeIf { it.canonicalFile == it.absoluteFile }?.let {
            runCatching { readManifest(it) }.getOrNull()
        }
        if (manifest == null || !manifest.uniqueId.equals(mod.uniqueId, ignoreCase = true) ||
            manifest.version != mod.manifest.version
        ) return false

        var deleted = true
        dir.walkBottomUp()
            .onEnter { path ->
                if (path.canonicalFile == path.absoluteFile) true
                else {
                    // Remove the link itself without traversing the destination.
                    if (!path.delete()) deleted = false
                    false
                }
            }
            .onFail { _, _ -> deleted = false }
            .forEach { path -> if (!path.delete() && path.exists()) deleted = false }
        return deleted && !dir.exists()
    }

    suspend fun exportEnabledModsForSmapi(destination: Uri): Result<Int> = withContext(Dispatchers.IO) {
        var temporaryFile: File? = null
        try {
            val root = assetManager.modsRootDir.canonicalFile
            val folders = root.listFiles().orEmpty().filter { folder ->
                folder.isDirectory && !folder.name.startsWith(".") && findManifestFile(folder) != null &&
                    !isSystemModFolder(folder)
            }
            require(folders.isNotEmpty()) { "ยังไม่มีมอดที่เปิดใช้งานสำหรับส่งออก" }

            val stagedZip = File.createTempFile("smapi-mods-", ".zip", context.cacheDir)
            temporaryFile = stagedZip
            ZipOutputStream(stagedZip.outputStream().buffered()).use { zip ->
                for (folder in folders) {
                    val manifest = findManifestFile(folder) ?: error("โฟลเดอร์มอดถูกเปลี่ยนระหว่างส่งออก")
                    val files = folder.walkTopDown().onFail { _, error -> throw error }.filter(File::isFile)
                    for (file in files) {
                        ensureActive()
                        require(file.canonicalFile == file.absoluteFile) { "พบเส้นทางไฟล์มอดที่ไม่รองรับ" }
                        val entryFile = if (file == manifest) File(file.parentFile, "manifest.json") else file
                        val relativePath = entryFile.relativeTo(root).invariantSeparatorsPath
                        zip.putNextEntry(ZipEntry(relativePath))
                        file.inputStream().buffered().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }

            val output = context.contentResolver.openOutputStream(destination, "wt")
                ?: error("เปิดไฟล์ปลายทางสำหรับบันทึกไม่ได้")
            output.use { stream -> stagedZip.inputStream().use { it.copyTo(stream) } }
            Result.success(folders.size)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        } finally {
            temporaryFile?.delete()
        }
    }

    private suspend fun extractZipSafely(zipFile: File, destRoot: File) {
        val canonicalRoot = destRoot.canonicalFile
        var entryCount = 0
        val extractionContext = currentCoroutineContext()
        val budget = ZipWriteBudget(destRoot, MAX_TOTAL_UNCOMPRESSED_BYTES, extractionContext::ensureActive)

        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                extractionContext.ensureActive()
                entryCount++
                if (entryCount > MAX_ZIP_ENTRIES) {
                    error("ตรวจพบจำนวนไฟล์ใน ZIP มากผิดปกติ (ป้องกัน ZIP Bomb)")
                }

                val outFile = File(canonicalRoot, entry.name).canonicalFile
                if (!outFile.path.startsWith(canonicalRoot.path + File.separator) && outFile != canonicalRoot) {
                    error("ตรวจพบ Path Traversal ที่ไม่ปลอดภัยในไฟล์ ZIP: ${entry.name}")
                }

                if (entry.isDirectory) {
                    check(zis.read() == -1) { "พบข้อมูลผิดปกติในโฟลเดอร์ของ ZIP" }
                    outFile.mkdirs()
                } else {
                    if (entry.size > MAX_SINGLE_ENTRY_BYTES) error(ZIP_EXTRACT_LIMIT_MESSAGE)
                    outFile.parentFile?.mkdirs()
                    budget.writeFile(zis, outFile, MAX_SINGLE_ENTRY_BYTES, ZIP_EXTRACT_LIMIT_MESSAGE)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        if (entryCount == 0) {
            error("ไฟล์ ZIP เสียหายหรือไม่มีข้อมูลภายใน")
        }
    }

    private fun copyDocumentTreeRecursive(
        treeUri: Uri,
        parentDocId: String,
        destDir: File,
        depth: Int,
        totalCounter: LongArray,
    ) {
        if (depth > 10) error("โครงสร้างโฟลเดอร์ลึกเกินกำหนด")
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                val childId = cursor.getString(idIdx)
                val name = cursor.getString(nameIdx) ?: continue
                if (name.contains("..") || name.contains("/") || name.contains("\\")) continue
                val mime = cursor.getString(mimeIdx)
                val childTarget = File(destDir, name).canonicalFile
                if (!childTarget.path.startsWith(destDir.canonicalPath + File.separator)) continue

                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    childTarget.mkdirs()
                    copyDocumentTreeRecursive(treeUri, childId, childTarget, depth + 1, totalCounter)
                } else {
                    val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                    context.contentResolver.openInputStream(fileUri)?.use { input ->
                        FileOutputStream(childTarget).use { output ->
                            val copied = copyBounded(input, output, 250 * MIB)
                            totalCounter[0] += copied
                            if (totalCounter[0] > 800 * MIB) {
                                error("ขนาดโฟลเดอร์มอดเกินขีดจำกัดความปลอดภัย")
                            }
                        }
                    }
                }
            }
        }
    }

    private fun findManifestFile(root: File): File? {
        val direct = File(root, "manifest.json")
        if (direct.isFile) return direct
        return root.walkTopDown()
            .maxDepth(3)
            .firstOrNull { it.isFile && it.name.equals("manifest.json", ignoreCase = true) }
    }

    private fun readManifest(file: File, strict: Boolean = false): ModManifest {
        require(file.length() <= MAX_MANIFEST_BYTES) { "ไฟล์ manifest.json มีขนาดใหญ่เกิน 2 MiB" }
        return parseManifest(file.readText(Charsets.UTF_8), strict)
    }

    private fun parseManifest(rawText: String, strict: Boolean = false): ModManifest {
        val sanitized = stripJsonCommentsAndTrailingCommas(rawText)
        val json = JSONObject(sanitized)
        val uniqueId = json.optString("UniqueID").trim()
        require(uniqueId.isNotBlank()) { "ไฟล์ manifest.json ไม่มีฟิลด์ UniqueID" }

        val name = json.optString("Name").ifBlank { uniqueId }
        val author = json.optString("Author").ifBlank { "ไม่ระบุผู้พัฒนา" }
        val declaredVersion = json.opt("Version")
        if (strict) require(declaredVersion is String && declaredVersion.isNotBlank()) { "Missing Version: $uniqueId" }
        val version = json.optString("Version").ifBlank { "1.0.0" }
        val description = json.optString("Description", "")
        val minApi = json.optString("MinimumApiVersion").takeIf { it.isNotBlank() && it != "null" }
        val entryDll = json.optString("EntryDll").takeIf { it.isNotBlank() && it != "null" }
        val contentPackFor = json.optJSONObject("ContentPackFor")?.optString("UniqueID")
            ?.takeIf { it.isNotBlank() && it != "null" }

        val depsArr = json.optJSONArray("Dependencies") ?: JSONArray()
        val dependencies = buildList {
            for (i in 0 until depsArr.length()) {
                val depObj = depsArr.optJSONObject(i) ?: continue
                val depId = depObj.optString("UniqueID").trim()
                if (depId.isNotBlank()) {
                    add(
                        ModDependency(
                            uniqueId = depId,
                            minimumVersion = depObj.optString("MinimumVersion").takeIf { it.isNotBlank() && it != "null" },
                            isRequired = depObj.optBoolean("IsRequired", true),
                        ),
                    )
                }
            }
        }

        val updateArr = json.optJSONArray("UpdateKeys") ?: JSONArray()
        val updateKeys = buildList {
            for (i in 0 until updateArr.length()) {
                val key = updateArr.optString(i).trim()
                if (key.isNotBlank()) add(key)
            }
        }

        return ModManifest(
            uniqueId = uniqueId,
            name = name,
            author = author,
            version = version,
            description = description,
            minimumApiVersion = minApi,
            entryDll = entryDll,
            contentPackForUniqueId = contentPackFor,
            dependencies = dependencies,
            updateKeys = updateKeys,
            contentPackMinimumVersion = json.optJSONObject("ContentPackFor")?.optString("MinimumVersion")
                ?.takeIf { it.isNotBlank() && it != "null" },
        )
    }

    private fun stripJsonCommentsAndTrailingCommas(input: String): String {
        val sb = StringBuilder()
        var i = 0
        var inString = false
        var escape = false
        val cleanBom = input.removePrefix("\uFEFF")
        while (i < cleanBom.length) {
            val c = cleanBom[i]
            if (inString) {
                sb.append(c)
                if (escape) {
                    escape = false
                } else if (c == '\\') {
                    escape = true
                } else if (c == '"') {
                    inString = false
                }
                i++
            } else {
                if (c == '"') {
                    inString = true
                    sb.append(c)
                    i++
                } else if (c == '/' && i + 1 < cleanBom.length && cleanBom[i + 1] == '/') {
                    while (i < cleanBom.length && cleanBom[i] != '\n') i++
                } else if (c == '/' && i + 1 < cleanBom.length && cleanBom[i + 1] == '*') {
                    i += 2
                    while (i + 1 < cleanBom.length && !(cleanBom[i] == '*' && cleanBom[i + 1] == '/')) i++
                    i += 2
                } else {
                    sb.append(c)
                    i++
                }
            }
        }
        return sb.toString().replace(Regex(",\\s*([}\\]])"), "$1")
    }

    private fun zipDirectory(sourceDir: File, outZip: File) {
        ZipOutputStream(FileOutputStream(outZip)).use { zos ->
            sourceDir.walkTopDown().filter { it.isFile }.forEach { file ->
                val relPath = file.relativeTo(sourceDir).path.replace(File.separatorChar, '/')
                zos.putNextEntry(ZipEntry(relPath))
                FileInputStream(file).use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
    }

    private fun copyBounded(input: InputStream, output: FileOutputStream, maxBytes: Long): Long {
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val r = input.read(buf)
            if (r <= 0) break
            total += r
            if (total > maxBytes) error("ขนาดไฟล์เกินขีดจำกัดความปลอดภัย")
            output.write(buf, 0, r)
        }
        return total
    }

    private fun cleanupStaging(stagedDir: File) {
        var cur: File? = stagedDir
        while (cur != null && cur.parentFile != null && cur.parentFile != context.cacheDir) {
            cur = cur.parentFile
        }
        if (cur != null && cur.name.startsWith("stage_")) {
            cur.deleteRecursively()
        } else {
            stagedDir.deleteRecursively()
        }
    }

    private fun sanitizeFolderName(raw: String): String {
        val cleaned = raw.replace(Regex("[\\\\/:*?\"<>|.]"), "_").trim('_', ' ')
        return cleaned.ifBlank { "StardewMod" }.take(64)
    }

    private fun dirSize(dir: File): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private fun isSystemModFolder(folder: File): Boolean {
        if (folder.name.equals(SYSTEM_MOD_FOLDER, ignoreCase = true)) return true
        val id = findManifestFile(folder)?.let { runCatching { readManifest(it).uniqueId }.getOrNull() }
        return id != null && isSystemMod(id)
    }

    private class ZipWriteBudget(
        private val volume: File,
        private val maxTotalBytes: Long,
        private val checkCancellation: () -> Unit,
    ) {
        private val buffer = ByteArray(64 * 1024)
        private var total = 0L
        private var nextSpaceCheck = 0L

        fun writeFile(input: InputStream, file: File, maxFileBytes: Long, limitMessage: String) {
            var written = 0L
            FileOutputStream(file).use { output ->
                while (true) {
                    checkCancellation()
                    val count = input.read(buffer)
                    if (count < 0) break
                    written += count
                    total += count
                    if (written > maxFileBytes || total > maxTotalBytes) error(limitMessage)
                    if (total >= nextSpaceCheck) {
                        checkFreeSpace(volume, count.toLong())
                        nextSpaceCheck = total + SPACE_CHECK_INTERVAL
                    }
                    output.write(buffer, 0, count)
                }
            }
        }
    }

    companion object {
        /** Internal mods shipped inside the app; hidden from every mod list and protected from toggle/uninstall. */
        val SYSTEM_MOD_IDS = setOf("Kpzi.Coop")
        const val SYSTEM_MOD_FOLDER = "KpziCoop"
        fun isSystemMod(uniqueId: String) = SYSTEM_MOD_IDS.any { it.equals(uniqueId, ignoreCase = true) }

        private const val MIB = 1024L * 1024L
        private const val GIB = 1024L * MIB
        private const val MAX_ZIP_ENTRIES = 50_000
        private const val MAX_SINGLE_ENTRY_BYTES = 8 * GIB
        private const val MAX_TOTAL_UNCOMPRESSED_BYTES = 16 * GIB
        private const val MAX_ARCHIVE_BYTES = 8 * GIB
        private const val MAX_MANIFEST_BYTES = 2 * MIB
        private const val SPACE_CHECK_INTERVAL = 8 * MIB
        private const val KEEP_FREE_BYTES = 64 * MIB
        private const val ZIP_ARCHIVE_LIMIT_MESSAGE = "ไฟล์ ZIP มีขนาดเกิน 8 GiB"
        private const val ZIP_EXTRACT_LIMIT_MESSAGE = "ไฟล์ใน ZIP มีขนาดเกิน 8 GiB ต่อไฟล์ หรือขนาดรวมหลังแตกเกิน 16 GiB"

        private fun checkFreeSpace(volume: File, bytesNeeded: Long) {
            val available = volume.usableSpace
            if (available < bytesNeeded + KEEP_FREE_BYTES) {
                error("พื้นที่ว่างไม่พอสำหรับนำเข้ามอด กรุณาเพิ่มพื้นที่ว่างแล้วลองอีกครั้ง")
            }
        }
    }
}
