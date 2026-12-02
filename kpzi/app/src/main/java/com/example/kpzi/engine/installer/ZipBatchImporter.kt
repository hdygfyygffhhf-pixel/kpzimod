package com.example.kpzi.engine.installer

import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class BatchStatus { WAITING, WORKING, NEEDS_PASSWORD, OK, FAILED, SKIPPED }

data class BatchItem(val id: Int, val name: String, val status: BatchStatus, val detail: String? = null)

data class PasswordPrompt(val itemId: Int, val name: String, val wrong: Boolean)

data class ZipBatchState(
    val items: List<BatchItem>,
    val prompt: PasswordPrompt? = null,
    val finished: Boolean = false,
) {
    val processed: Int get() = items.count { it.status == BatchStatus.OK || it.status == BatchStatus.FAILED || it.status == BatchStatus.SKIPPED }
    val okCount: Int get() = items.count { it.status == BatchStatus.OK }
    val failedCount: Int get() = items.count { it.status == BatchStatus.FAILED }
    val skippedCount: Int get() = items.count { it.status == BatchStatus.SKIPPED }
}

/**
 * Installs any number of picked ZIP files one after another. Encrypted archives pause the batch and ask for a password
 * (retry on a wrong one, or skip); the password lives only in memory for the single extraction attempt and is never logged.
 */
class ZipBatchImporter(
    private val engine: ModInstallationEngine,
    private val compareVersions: (String, String) -> Int,
    private val log: (String) -> Unit,
) {
    private val _state = MutableStateFlow<ZipBatchState?>(null)
    val state: StateFlow<ZipBatchState?> = _state.asStateFlow()

    @Volatile private var waiting: CompletableDeferred<CharArray?>? = null

    fun submitPassword(password: CharArray) { waiting?.complete(password) }
    fun skipPassword() { waiting?.complete(null) }
    fun clear() { waiting?.complete(null); _state.value = null }

    private fun setItem(id: Int, status: BatchStatus, detail: String? = null, name: String? = null) = _state.update { st ->
        st?.copy(items = st.items.map { if (it.id == id) it.copy(status = status, detail = detail, name = name ?: it.name) else it })
    }

    suspend fun run(uris: List<Uri>, smapiVersion: () -> String?) = withContext(Dispatchers.IO) {
        val unique = uris.distinct()
        // ContentResolver queries can be slow with hundreds of files: keep them off the main thread
        val names = unique.map { engine.displayNameOf(it) }
        _state.value = ZipBatchState(names.mapIndexed { i, name -> BatchItem(i, name, BatchStatus.WAITING) })
        val seen = mutableSetOf<String>()
        try {
            unique.forEachIndexed { i, uri -> processOne(i, uri, seen, smapiVersion) }
        } finally {
            _state.update { it?.copy(prompt = null, finished = true) }
        }
    }

    /** Stage the whole selection first, so separate ZIPs can satisfy each other's dependencies. */
    internal suspend fun runValidated(
        uris: List<Uri>,
        smapiVersion: String,
        validate: suspend (List<PendingModInstall>) -> List<PendingModInstall>,
    ) = withContext(Dispatchers.IO) {
        val unique = uris.distinct()
        val names = unique.map(engine::displayNameOf)
        val staged = mutableListOf<Pair<Int, PendingModInstall>>()
        _state.value = ZipBatchState(names.mapIndexed { id, name -> BatchItem(id, name, BatchStatus.WAITING) })
        try {
            unique.forEachIndexed { id, uri ->
                setItem(id, BatchStatus.WORKING, "กำลังตรวจไฟล์…")
                val picked = engine.copyPickedZip(uri)
                try {
                    val mods = stagePicked(id, picked, strict = true)
                    if (mods == null) setItem(id, BatchStatus.SKIPPED, "ข้าม (ไม่ได้ใส่รหัสผ่าน)")
                    else staged += mods.map { id to it }
                } finally {
                    picked.file.delete()
                }
            }
            val plan = validate(staged.map { it.second })
            val results = mutableMapOf<PendingModInstall, String?>()
            for (mod in plan) {
                val result = engine.commitPendingInstall(mod, smapiVersion)
                results[mod] = (result as? ModInstallResult.Failure)?.reason
                // Remaining packages may depend on the failed installation.
                if (result is ModInstallResult.Failure) break
            }
            for ((id, group) in staged.groupBy({ it.first }, { it.second })) {
                val failure = group.firstNotNullOfOrNull { results[it] }
                val applied = group.count { it in results && results[it] == null }
                when {
                    failure != null -> setItem(id, BatchStatus.FAILED, failure)
                    group.any { it in plan && it !in results } -> setItem(id, BatchStatus.FAILED, "Installation stopped after an earlier file failed")
                    applied > 0 -> setItem(id, BatchStatus.OK, "$applied")
                    else -> setItem(id, BatchStatus.SKIPPED, null)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { state -> state?.copy(items = state.items.map {
                if (it.status == BatchStatus.SKIPPED) it else it.copy(status = BatchStatus.FAILED, detail = e.localizedMessage)
            }) }
        } finally {
            staged.forEach { engine.discardPendingInstall(it.second) }
            _state.update { it?.copy(prompt = null, finished = true) }
        }
    }

    private suspend fun stagePicked(id: Int, picked: PickedZip, strict: Boolean = false): List<PendingModInstall>? =
        if (engine.isZipEncrypted(picked.file)) {
            stageWithPassword(id, picked.displayName, picked, strict)
        } else {
            setItem(id, BatchStatus.WORKING, "กำลังแตกไฟล์…", picked.displayName)
            engine.stageZipFile(picked.file, picked.displayName, null, strict)
        }

    private suspend fun processOne(id: Int, uri: Uri, seen: MutableSet<String>, smapiVersion: () -> String?) {
        setItem(id, BatchStatus.WORKING, "กำลังอ่านไฟล์…")
        var picked: PickedZip? = null
        val staged = mutableListOf<PendingModInstall>()
        try {
            picked = engine.copyPickedZip(uri)
            val name = picked.displayName
            if (!seen.add("${name.lowercase()}|${picked.sizeBytes}")) {
                setItem(id, BatchStatus.SKIPPED, "ซ้ำกับไฟล์ก่อนหน้าในรายการ", name); return
            }
            setItem(id, BatchStatus.WORKING, "กำลังตรวจไฟล์…", name)
            val pendings = stagePicked(id, picked)
            if (pendings == null) { setItem(id, BatchStatus.SKIPPED, "ข้าม (ไม่ได้ใส่รหัสผ่าน)", name); return }
            staged += pendings
            picked.file.delete()

            val ok = mutableListOf<String>()
            val skipped = mutableListOf<String>()
            val failed = mutableListOf<String>()
            setItem(id, BatchStatus.WORKING, "กำลังติดตั้ง…", name)
            for (p in pendings) {
                val label = "${p.manifest.name} v${p.manifest.version}"
                val existing = p.existingVersion
                if (p.isUpdate && existing != null) {
                    val cmp = compareVersions(p.manifest.version, existing)
                    if (cmp == 0) { skipped += "$label ติดตั้งอยู่แล้ว (เวอร์ชันเดียวกัน)"; engine.discardPendingInstall(p); continue }
                    if (cmp < 0) { skipped += "$label มีเวอร์ชันใหม่กว่าอยู่แล้ว (v$existing)"; engine.discardPendingInstall(p); continue }
                }
                when (val r = engine.commitPendingInstall(p, smapiVersion())) {
                    is ModInstallResult.Success -> ok += if (r.wasUpdate) "$label (อัปเดตจาก v$existing)" else label
                    is ModInstallResult.Failure -> failed += "${p.manifest.name}: ${r.reason}"
                }
            }
            val detail = (ok.map { "ติดตั้ง $it" } + skipped + failed.map { "ล้มเหลว $it" }).joinToString("\n")
            when {
                ok.isNotEmpty() -> setItem(id, BatchStatus.OK, detail, name)
                failed.isNotEmpty() -> setItem(id, BatchStatus.FAILED, detail, name)
                else -> setItem(id, BatchStatus.SKIPPED, detail, name)
            }
            log("ZIP batch: $name -> ok=${ok.size} skipped=${skipped.size} failed=${failed.size}")
        } catch (c: CancellationException) {
            staged.forEach { engine.discardPendingInstall(it) }
            throw c
        } catch (t: Throwable) {
            staged.forEach { runCatching { engine.discardPendingInstall(it) } }
            setItem(id, BatchStatus.FAILED, t.localizedMessage ?: "ติดตั้งไม่สำเร็จ")
            log("ZIP batch: ไฟล์ที่ ${id + 1} ล้มเหลว")
        } finally {
            picked?.file?.delete()
        }
    }

    /** Null when the user skips. */
    private suspend fun stageWithPassword(id: Int, name: String, picked: PickedZip, strict: Boolean): List<PendingModInstall>? {
        var wrong = false
        while (true) {
            val deferred = CompletableDeferred<CharArray?>()
            waiting = deferred
            setItem(id, BatchStatus.NEEDS_PASSWORD, "ไฟล์นี้ใส่รหัสผ่านไว้", name)
            _state.update { it?.copy(prompt = PasswordPrompt(id, name, wrong)) }
            val password = try { deferred.await() } finally { waiting = null; _state.update { it?.copy(prompt = null) } }
                ?: return null
            setItem(id, BatchStatus.WORKING, "กำลังแตกไฟล์…", name)
            try {
                return engine.stageZipFile(picked.file, name, password, strict)
            } catch (e: WrongZipPasswordException) {
                wrong = true
            }
        }
    }
}
