package com.example.kpzi.saves

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal enum class SaveNotice { IMPORTED, REPLACED, DELETED, BACKUP_CREATED, EXPORTED }
internal enum class ArchiveAction { KEEP, EXPORT, SHARE }

internal data class ImportPreview(val farm: GameSave, val replacesExisting: Boolean)
internal data class SaveManagerUiState(
    val inventory: SaveInventory? = null,
    val preview: ImportPreview? = null,
    val archives: List<File> = emptyList(),
    val busy: Boolean = false,
    val issue: SaveIssue? = null,
    val notice: SaveNotice? = null,
    val exportFile: File? = null,
    val shareFile: File? = null,
)

internal class SaveManagerController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val store: GameSaveStore = GameSaveStore(context),
    private val isHostingSave: (String) -> Boolean = { false },
) {
    private val mutableState = MutableStateFlow(SaveManagerUiState())
    val state = mutableState.asStateFlow()
    private var staged: StagedSave? = null
    private var exporting: File? = null
    private var refreshPending = false

    fun refresh() {
        if (state.value.busy) {
            refreshPending = true
            return
        }
        work {
            val (inventory, backups) = withContext(Dispatchers.IO) { store.inventory() to store.listBackups() }
            mutableState.update { it.copy(inventory = inventory, archives = backups) }
        }
    }

    suspend fun prepareForGame() = withContext(Dispatchers.IO) { store.prepareForGame() }

    fun chooseZip(uri: Uri) = prepare {
        store.stageZip { context.contentResolver.openInputStream(uri) ?: throw SaveFailure(SaveIssue.IO) }
    }

    fun chooseFolder(uri: Uri) = prepare { store.stageFolder(context, uri) }

    fun chooseBackup(archive: File) = prepare { store.stageZip { archive.inputStream().buffered() } }

    private fun prepare(stage: () -> StagedSave) = scope.launch {
        state.first { !it.busy }
        work {
            val old = staged
            val next = withContext(Dispatchers.IO) {
                stage().also { if (old != null) runCatching { store.discard(old) } }
            }
            staged = next
            mutableState.update { it.copy(preview = ImportPreview(next.save, next.existingFingerprint != null), issue = null) }
        }
    }

    fun discardPreview() {
        if (state.value.busy) return
        val previous = staged ?: return
        staged = null
        mutableState.update { it.copy(preview = null) }
        work { withContext(Dispatchers.IO) { store.discard(previous) } }
    }

    fun importSave(replace: Boolean, installedVersion: String?) = work {
        val pending = staged ?: return@work
        if (isHostingSave(pending.save.slot)) throw SaveFailure(SaveIssue.COOP_ROOM_ACTIVE)
        val backup = withContext(Dispatchers.IO) { store.commit(pending, replace, installedVersion) }
        staged = null
        refreshPending = true
        mutableState.update { it.copy(preview = null, notice = if (backup != null) SaveNotice.REPLACED else SaveNotice.IMPORTED) }
    }

    fun deleteSave(expected: GameSave) = work {
        if (isHostingSave(expected.slot)) throw SaveFailure(SaveIssue.COOP_ROOM_ACTIVE)
        withContext(Dispatchers.IO) { store.delete(expected.slot, expected) }
        refreshPending = true
        mutableState.update { it.copy(notice = SaveNotice.DELETED) }
    }

    fun archiveSave(slot: String, action: ArchiveAction) = work {
        val archive = withContext(Dispatchers.IO) { store.backup(slot) }
        refreshPending = true
        when (action) {
            ArchiveAction.KEEP -> mutableState.update { it.copy(notice = SaveNotice.BACKUP_CREATED) }
            ArchiveAction.EXPORT -> requestExport(archive)
            ArchiveAction.SHARE -> requestShare(archive)
        }
    }

    fun requestExport(file: File) {
        mutableState.update { it.copy(exportFile = file) }
        exporting = file
    }

    fun requestShare(file: File) {
        mutableState.update { it.copy(shareFile = file) }
    }

    fun exportPickerOpened() {
        mutableState.update { it.copy(exportFile = null) }
    }

    fun exportTo(uri: Uri?) {
        val file = exporting
        exporting = null
        if (uri == null || file == null) return
        // Returning from the file picker also refreshes on resume. Wait for that read before exporting.
        scope.launch {
            state.first { !it.busy }
            work {
                withContext(Dispatchers.IO) { store.export(context, file, uri) }
                mutableState.update { it.copy(notice = SaveNotice.EXPORTED) }
            }
        }
    }

    fun consumeShare(file: File): Uri? {
        mutableState.update { it.copy(shareFile = null) }
        return try {
            store.shareUri(context, file)
        } catch (_: Exception) {
            mutableState.update { it.copy(issue = SaveIssue.IO) }
            null
        }
    }

    fun consumeFeedback() {
        mutableState.update { it.copy(issue = null, notice = null) }
    }

    private fun work(operation: suspend () -> Unit) {
        if (state.value.busy) return
        mutableState.update { it.copy(busy = true) }
        scope.launch {
            try {
                operation()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: SaveFailure) {
                mutableState.update { it.copy(issue = error.issue) }
            } catch (error: Exception) {
                android.util.Log.w("KpziSaves", error.javaClass.simpleName)
                mutableState.update { it.copy(issue = SaveIssue.IO) }
            } finally {
                mutableState.update { it.copy(busy = false) }
                if (refreshPending) {
                    refreshPending = false
                    refresh()
                }
            }
        }
    }
}
