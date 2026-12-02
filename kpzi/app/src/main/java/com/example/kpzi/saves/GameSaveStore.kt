package com.example.kpzi.saves

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import com.example.kpzi.coop.CoopSaves
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.channels.OverlappingFileLockException
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.CheckedInputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

enum class SaveIssue {
    MISSING_FILES, INVALID_SAVE, INVALID_ARCHIVE, MULTIPLE_FARMS, UNSAFE_PATH, TOO_LARGE,
    WRONG_TYPE, NOT_FOUND, NEWER_VERSION, CHANGED, BACKUP_FAILED, GAME_RUNNING, COOP_ROOM_ACTIVE, IO,
}

internal class SaveFailure(val issue: SaveIssue) : IOException(issue.name)

internal data class SaveInventory(
    val saves: List<GameSave>,
    val totalBytes: Long,
    val capacity: Long,
    val unavailable: Int,
)

internal data class StagedSave(val directory: File, val save: GameSave, val existingFingerprint: String?)

internal class GameSaveStore(
    private val saves: File,
    private val backups: File,
    private val lockFile: File,
) {
    private val workspace = File(saves.parentFile, ".kpzi-save-work")
    private val recovery = File(workspace, "replace")
    private val slotPattern = Regex("""[^/\\:\p{Cc}]{1,185}_[0-9]{1,20}""")

    constructor(context: Context) : this(
        File(CoopSaves.savesDir(context).parentFile?.canonicalFile, "Saves"),
        File((context.getExternalFilesDir(null) ?: context.filesDir).canonicalFile, "SaveBackups/Farms"),
        File(context.filesDir, "kpzi-game-save.lock"),
    )

    fun prepareForGame() {
        if (recovery.exists()) locked { recoverReplacement() }
    }

    fun inventory(): SaveInventory {
        // A running game owns the lease. The read-only list can still be refreshed, but never recover then.
        try {
            locked { recoverReplacement() }
        } catch (failure: SaveFailure) {
            if (failure.issue != SaveIssue.GAME_RUNNING) throw failure
        }
        val slots = if (!saves.exists()) emptyList() else {
            safeDirectory(saves).listFiles()?.filter { validSlot(it.name) }
                ?: throw SaveFailure(SaveIssue.IO)
        }
        var bytes = 0L
        var unavailable = 0
        val entries = slots.mapNotNull { folder ->
            try {
                val files = slotFiles(safeDirectory(folder))
                bytes += files.sumOf { it.length() }
                parse(folder.name, files)
            } catch (_: IOException) {
                unavailable++
                null
            } catch (_: IllegalArgumentException) {
                unavailable++
                null
            }
        }
        return SaveInventory(entries, bytes, saves.parentFile?.totalSpace ?: 0, unavailable)
    }

    fun stageZip(open: () -> InputStream): StagedSave = stage { stage ->
        val archive = File(stage, "source.zip")
        open().use { copyFile(it, archive, Budget(MAX_SAVE_BYTES)) }
        val payload = File(stage, "data").also(::ensureDirectory)
        runCatching {
            ZipFile(archive).use { zip ->
                val sources = zip.entries()
                val files = mutableListOf<Pair<List<String>, ZipEntry>>()
                val paths = mutableSetOf<String>()
                var entryCount = 0
                while (sources.hasMoreElements()) {
                    val entry = sources.nextElement()
                    if (++entryCount > 256) throw SaveFailure(SaveIssue.TOO_LARGE)
                    val parts = pathParts(entry.name, entry.isDirectory)
                    if (!paths.add(parts.joinToString("/"))) throw SaveFailure(SaveIssue.INVALID_ARCHIVE)
                    if (entry.isDirectory || isArchiveMetadata(parts)) continue
                    files += parts to entry
                }
                val summaries = files.filter { it.first.last() == "SaveGameInfo" }
                if (summaries.size > 1) throw SaveFailure(SaveIssue.MULTIPLE_FARMS)
                val parent = summaries.singleOrNull()?.first?.dropLast(1) ?: throw SaveFailure(SaveIssue.MISSING_FILES)
                if (files.any { it.first.dropLast(1) != parent }) throw SaveFailure(SaveIssue.WRONG_TYPE)
                val slot = parent.lastOrNull() ?: files.map { it.first.last() }.singleOrNull(::validSlot)
                    ?: throw SaveFailure(SaveIssue.MISSING_FILES)
                checkSlot(slot)
                val budget = Budget(MAX_SAVE_BYTES)
                for ((parts, entry) in files) {
                    val name = parts.last()
                    if (!allowedFile(slot, name)) throw SaveFailure(SaveIssue.WRONG_TYPE)
                    if (entry.size < 0 || entry.size > budget.remaining) throw SaveFailure(SaveIssue.TOO_LARGE)
                    val target = File(payload, name)
                    CheckedInputStream(zip.getInputStream(entry), CRC32()).use { input ->
                        if (copyFile(input, target, budget) != entry.size || input.checksum.value != entry.crc) {
                            throw SaveFailure(SaveIssue.INVALID_ARCHIVE)
                        }
                    }
                    if (entry.time > 0) target.setLastModified(entry.time)
                }
                slot
            }
        }.getOrElse { error ->
            if (error is java.util.zip.ZipException) throw SaveFailure(SaveIssue.INVALID_ARCHIVE)
            throw error
        }.also { archive.delete() }
    }

    fun stageFolder(context: Context, tree: Uri): StagedSave = stage { stage ->
        val resolver = context.contentResolver
        val treeId = DocumentsContract.getTreeDocumentId(tree)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val payload = File(stage, "data").also(::ensureDirectory)
        val budget = Budget(MAX_SAVE_BYTES)
        val seen = mutableSetOf<String>()
        resolver.query(children, columns, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                if (seen.size >= 256) throw SaveFailure(SaveIssue.TOO_LARGE)
                val name = cursor.getString(1) ?: throw SaveFailure(SaveIssue.WRONG_TYPE)
                if (pathParts(name, false).size != 1 || !seen.add(name)) throw SaveFailure(SaveIssue.UNSAFE_PATH)
                if (cursor.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR || !possiblySaveFile(name)) {
                    throw SaveFailure(SaveIssue.WRONG_TYPE)
                }
                val uri = DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0))
                val target = File(payload, name)
                resolver.openInputStream(uri)?.use { copyFile(it, target, budget) }
                    ?: throw SaveFailure(SaveIssue.IO)
                val modified = cursor.getLong(3)
                if (modified > 0) target.setLastModified(modified)
            }
        } ?: throw SaveFailure(SaveIssue.IO)
        val slot = seen.singleOrNull(::validSlot) ?: throw SaveFailure(
            if (seen.count(::validSlot) > 1) SaveIssue.MULTIPLE_FARMS else SaveIssue.MISSING_FILES,
        )
        if (seen.any { !allowedFile(slot, it) }) throw SaveFailure(SaveIssue.WRONG_TYPE)
        slot
    }

    fun discard(staged: StagedSave) {
        val directory = staged.directory
        if (directory.parentFile == workspace && directory.name.startsWith("import-")) removeTree(directory)
    }

    fun commit(staged: StagedSave, replace: Boolean, installedVersion: String?): File? = locked {
        recoverReplacement()
        val slot = staged.save.slot
        if (compareGameVersions(staged.save.version, installedVersion)?.let { it > 0 } == true) {
            throw SaveFailure(SaveIssue.NEWER_VERSION)
        }
        val existing = existingSlot(slot)
        if ((existing != null && !replace) || fingerprint(existing, slot) != staged.existingFingerprint) {
            throw SaveFailure(SaveIssue.CHANGED)
        }
        val target = slotPath(slot)
        val payload = safeDirectory(File(staged.directory, "data"))
        ensureDirectory(saves)
        val copy = if (existing != null) {
            val archived = mandatoryBackup(existing)
            ensureDirectory(recovery)
            val marker = File(recovery, "slot")
            FileOutputStream(marker).use { output ->
                output.write(slot.toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            move(existing, File(recovery, "previous"))
            archived
        } else null
        try {
            move(payload, target)
        } catch (error: IOException) {
            recoverReplacement()
            throw error
        }
        // Once the new slot is visible, interrupted cleanup can be resumed on the next visit.
        runCatching { removeTree(recovery) }
        runCatching { discard(staged) }
        copy
    }

    fun delete(slot: String, expected: GameSave? = null): File = locked {
        recoverReplacement()
        val original = existingSlot(slot) ?: throw SaveFailure(SaveIssue.NOT_FOUND)
        if (expected != null && parse(slot, slotFiles(original)) != expected) throw SaveFailure(SaveIssue.CHANGED)
        val archived = mandatoryBackup(original)
        ensureDirectory(workspace)
        val removed = File(workspace, "deleted-${UUID.randomUUID()}")
        move(original, removed)
        runCatching { removeTree(removed) }
        archived
    }

    fun backup(slot: String): File = locked {
        recoverReplacement()
        mandatoryBackup(existingSlot(slot) ?: throw SaveFailure(SaveIssue.NOT_FOUND))
    }

    fun listBackups(): List<File> = if (!backups.exists()) emptyList() else
        safeDirectory(backups).listFiles().orEmpty()
            .filter { it.extension == "zip" && it.isFile && it.canonicalFile == it.absoluteFile }
            .sortedByDescending(File::lastModified)

    fun export(context: Context, archive: File, destination: Uri) {
        val source = safeFile(archive)
        if (source.parentFile != backups || !source.name.endsWith(".zip")) throw SaveFailure(SaveIssue.UNSAFE_PATH)
        context.contentResolver.openOutputStream(destination, "wt")?.use { output ->
            source.inputStream().buffered().use { it.copyTo(output) }
        } ?: throw SaveFailure(SaveIssue.IO)
    }

    fun shareUri(context: Context, archive: File): Uri {
        val source = safeFile(archive)
        if (source.parentFile != backups || !source.name.endsWith(".zip")) throw SaveFailure(SaveIssue.UNSAFE_PATH)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", source)
    }

    private fun stage(extract: (File) -> String): StagedSave {
        ensureDirectory(workspace)
        val destination = File(workspace, "import-${UUID.randomUUID()}").also(::ensureDirectory)
        try {
            val slot = extract(destination)
            val save = parse(slot, slotFiles(File(destination, "data")), validateWorld = true)
            val fingerprint = fingerprint(existingSlot(slot), slot)
            return StagedSave(destination, save, fingerprint)
        } catch (error: Exception) {
            runCatching { removeTree(destination) }
            throw error
        }
    }

    private fun parse(slot: String, files: List<File>, validateWorld: Boolean = false): GameSave = try {
        readGameSave(slot, files, validateWorld)
    } catch (problem: org.xmlpull.v1.XmlPullParserException) {
        throw SaveFailure(SaveIssue.INVALID_SAVE)
    }

    private fun recoverReplacement() {
        if (!recovery.exists()) return
        safeDirectory(recovery)
        val previous = File(recovery, "previous")
        if (previous.exists()) {
            val marker = safeFile(File(recovery, "slot"))
            if (marker.length() > 1024) throw SaveFailure(SaveIssue.UNSAFE_PATH)
            val slot = marker.readText()
            val target = slotPath(slot)
            safeDirectory(previous)
            if (!target.exists()) move(previous, target)
        }
        removeTree(recovery)
    }

    private fun mandatoryBackup(folder: File): File = try {
        ensureDirectory(backups)
        val files = slotFiles(folder)
        val slot = folder.name
        val archive = File(backups, "$slot-${UUID.randomUUID()}.zip")
        val temporary = File(backups, ".${archive.name}.part")
        val expected = mutableMapOf<String, Pair<Long, Long>>()
        try {
            val budget = Budget(MAX_SAVE_BYTES)
            val bytes = ByteArray(32 * 1024)
            FileOutputStream(temporary).use { stream ->
                ZipOutputStream(stream.buffered()).use { zip ->
                    for (file in files) {
                        val relative = file.relativeTo(folder).invariantSeparatorsPath
                        val name = "$slot/$relative"
                        zip.putNextEntry(ZipEntry(name).apply { time = file.lastModified() })
                        val crc = CRC32()
                        val length = file.inputStream().buffered().use { input ->
                            copyBounded(input, budget, bytes) { buffer, count ->
                                zip.write(buffer, 0, count)
                                crc.update(buffer, 0, count)
                            }
                        }
                        expected[name] = length to crc.value
                        zip.closeEntry()
                    }
                    zip.finish()
                    zip.flush()
                    stream.fd.sync()
                }
            }
            ZipFile(temporary).use { zip ->
                if (zip.size() != expected.size) throw SaveFailure(SaveIssue.BACKUP_FAILED)
                for ((name, value) in expected) {
                    val entry = zip.getEntry(name) ?: throw SaveFailure(SaveIssue.BACKUP_FAILED)
                    CheckedInputStream(zip.getInputStream(entry), CRC32()).use { input ->
                        val size = copyBounded(input, Budget(value.first), bytes) { _, _ -> }
                        if (size != value.first || input.checksum.value != value.second) {
                            throw SaveFailure(SaveIssue.BACKUP_FAILED)
                        }
                    }
                }
            }
            move(temporary, archive)
            archive
        } finally {
            temporary.delete()
        }
    } catch (_: IOException) {
        throw SaveFailure(SaveIssue.BACKUP_FAILED)
    }

    private fun slotFiles(directory: File): List<File> {
        val files = mutableListOf<File>()
        var entries = 0
        fun collect(root: File, depth: Int) {
            if (depth > 12 || ++entries > 1024) throw SaveFailure(SaveIssue.TOO_LARGE)
            for (child in safeDirectory(root).listFiles() ?: throw SaveFailure(SaveIssue.IO)) {
                if (child.isDirectory) collect(child, depth + 1)
                else {
                    if (++entries > 1024) throw SaveFailure(SaveIssue.TOO_LARGE)
                    files += safeFile(child)
                }
            }
        }
        collect(directory, 0)
        return files
    }

    private fun fingerprint(directory: File?, slot: String): String? {
        if (directory == null) return null
        val bytes = ByteArray(32 * 1024)
        val digest = MessageDigest.getInstance("SHA-256")
        val budget = Budget(MAX_SAVE_BYTES)
        for (file in slotFiles(directory).sortedBy(File::getPath)) {
            val relative = file.relativeTo(directory).invariantSeparatorsPath
            digest.update("$slot/$relative:${file.length()}:${file.lastModified()}\n".toByteArray())
            file.inputStream().buffered().use { input ->
                copyBounded(input, budget, bytes) { buffer, count -> digest.update(buffer, 0, count) }
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun existingSlot(slot: String): File? {
        val path = slotPath(slot)
        return if (path.exists()) safeDirectory(path) else null
    }

    private fun slotPath(slot: String): File {
        checkSlot(slot)
        val folder = File(saves, slot).absoluteFile
        if (folder.canonicalFile != folder) throw SaveFailure(SaveIssue.UNSAFE_PATH)
        return folder
    }

    private fun checkSlot(slot: String) {
        if (!validSlot(slot)) throw SaveFailure(SaveIssue.UNSAFE_PATH)
    }

    private fun validSlot(slot: String) = slotPattern.matches(slot) && slot.toByteArray().size <= 205

    private fun possiblySaveFile(name: String): Boolean =
        validSlot(name) || ("SaveGameInfo" == name) || listOf("_old", "_SVBAK", "_SVEMERG").any { suffix ->
            name.endsWith(suffix) && (name.removeSuffix(suffix) == "SaveGameInfo" || validSlot(name.removeSuffix(suffix)))
        }

    private fun allowedFile(slot: String, name: String): Boolean =
        name == slot || name == "SaveGameInfo" || listOf("_old", "_SVBAK", "_SVEMERG").any { suffix ->
            name == slot + suffix || name == "SaveGameInfo" + suffix
        }

    private fun pathParts(path: String, directory: Boolean): List<String> {
        val text = if (directory) path.removeSuffix("/") else path
        val parts = text.split('/')
        if (parts.size > 8 || parts.any { it.isEmpty() || it == "." || it == ".." || it.length > 240 ||
                it.any { char -> char == '\\' || char == ':' || char.isISOControl() } }) {
            throw SaveFailure(SaveIssue.UNSAFE_PATH)
        }
        return parts
    }

    private fun isArchiveMetadata(parts: List<String>) =
        parts.last() in setOf(".DS_Store", "Thumbs.db") || parts.first() == "__MACOSX"

    private fun <T> locked(operation: () -> T): T = synchronized(ManagerLease) {
        RandomAccessFile(lockFile, "rw").use { storage ->
            val lease = try {
                storage.channel.tryLock()
            } catch (_: OverlappingFileLockException) {
                null
            } ?: throw SaveFailure(SaveIssue.GAME_RUNNING)
            lease.use { operation() }
        }
    }

    private fun ensureDirectory(folder: File) {
        if (!folder.isDirectory && !folder.mkdirs()) throw SaveFailure(SaveIssue.IO)
        safeDirectory(folder)
    }

    private fun safeDirectory(folder: File): File {
        if (folder.canonicalFile != folder.absoluteFile) throw SaveFailure(SaveIssue.UNSAFE_PATH)
        if (!folder.isDirectory) throw SaveFailure(SaveIssue.NOT_FOUND)
        return folder
    }

    private fun safeFile(file: File): File {
        if (file.canonicalFile != file.absoluteFile) throw SaveFailure(SaveIssue.UNSAFE_PATH)
        if (!file.isFile) throw SaveFailure(SaveIssue.MISSING_FILES)
        return file
    }

    private fun move(from: File, to: File) {
        if (to.canonicalFile != to.absoluteFile || to.exists() || !from.renameTo(to)) throw SaveFailure(SaveIssue.IO)
    }

    private fun removeTree(file: File) {
        if (file.canonicalFile == file.absoluteFile && file.isDirectory) {
            file.listFiles()?.forEach(::removeTree)
        }
        if (file.exists() && !file.delete()) throw SaveFailure(SaveIssue.IO)
    }

    private object ManagerLease

    private class Budget(var remaining: Long)

    private fun copyFile(input: InputStream, file: File, budget: Budget): Long =
        file.outputStream().buffered().use { output ->
            copyBounded(input, budget, ByteArray(32 * 1024)) { buf, count -> output.write(buf, 0, count) }
        }

    private fun copyBounded(
        input: InputStream,
        budget: Budget,
        buffer: ByteArray,
        write: (ByteArray, Int) -> Unit,
    ): Long {
        var total = 0L
        while (true) {
            val count = input.read(buffer)
            if (count < 0) return total
            budget.remaining -= count
            if (budget.remaining < 0) throw SaveFailure(SaveIssue.TOO_LARGE)
            write(buffer, count)
            total += count
        }
    }
}
