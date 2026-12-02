@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.kpzi.ui.saves

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kpzi.saves.ArchiveAction
import com.example.kpzi.saves.ImportPreview
import com.example.kpzi.saves.SaveIssue
import com.example.kpzi.saves.SaveManagerController
import com.example.kpzi.saves.SaveNotice
import com.example.kpzi.saves.compareGameVersions
import com.example.kpzi.ui.i18n.isEnglishLanguage
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.LocalThemeState
import java.io.File

private enum class SaveSheet { SOURCE, FARM, ARCHIVES }

@Composable
internal fun SaveManagerScreen(
    controller: SaveManagerController,
    installedVersion: String?,
    inCoop: Boolean,
    onNewFarm: () -> Unit,
    allowMotion: Boolean = true,
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var sheet by rememberSaveable { mutableStateOf<SaveSheet?>(null) }
    var selectedSlot by rememberSaveable { mutableStateOf<String?>(null) }
    var detailSlot by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteCandidate by remember { mutableStateOf<SaveCardModel?>(null) }
    var warnCoop by rememberSaveable { mutableStateOf(false) }

    // Stars only affect presentation. The save subsystem keeps managing its existing files and folders.
    val favorites = remember(context) { context.getSharedPreferences("kpzi_save_display", Context.MODE_PRIVATE) }
    var starred by remember(favorites) { mutableStateOf(favorites.getStringSet("favorites", null).orEmpty().toSet()) }
    fun toggleFavorite(slot: String) {
        starred = if (slot in starred) starred - slot else starred + slot
        favorites.edit().putStringSet("favorites", starred).apply()
    }

    val farms = remember(state.inventory, starred) {
        state.inventory?.saves.orEmpty().map { SaveCardModel(it, it.slot in starred) }
    }
    val detail = farms.firstOrNull { it.id == detailSlot }
    val selected = farms.firstOrNull { it.id == selectedSlot }
    val pickZip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        it?.let(controller::chooseZip)
    }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
        it?.let(controller::chooseFolder)
    }
    val export = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"), controller::exportTo,
    )
    LifecycleResumeEffect(controller) {
        controller.refresh()
        onPauseOrDispose { }
    }

    LaunchedEffect(state.exportFile) {
        state.exportFile?.let {
            export.launch(it.name)
            controller.exportPickerOpened()
        }
    }
    val shareLabel = tr("แชร์ไฟล์เซฟ", "Share save")
    LaunchedEffect(state.shareFile) {
        val file = state.shareFile ?: return@LaunchedEffect
        val uri = controller.consumeShare(file) ?: return@LaunchedEffect
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(intent, shareLabel))
        } catch (_: android.content.ActivityNotFoundException) {
            snackbar.showSnackbar(shareLabel)
        }
    }
    val feedback = state.notice?.let { saveNotice(it) }
        ?: state.issue?.takeIf { state.preview == null }?.let { saveIssue(it) }
    LaunchedEffect(feedback) {
        if (feedback != null) {
            snackbar.showSnackbar(feedback)
            controller.consumeFeedback()
        }
    }

    fun newFarm() {
        if (inCoop) warnCoop = true else onNewFarm()
    }

    val preview = state.preview
    fun leavePreview() {
        if (!state.busy) {
            controller.consumeFeedback()
            controller.discardPreview()
        }
    }
    BackHandler(enabled = preview != null, onBack = ::leavePreview)

    val isDark = LocalThemeState.current.isDark
    val palette = remember(isDark) { savesPalette(isDark) }
    CompositionLocalProvider(LocalSaveMotion provides (allowMotion && saveMotionAllowed())) {
        val mascot = rememberSaveMascotAnimationController()
        Box(Modifier.fillMaxSize().testTag("save_manager")) {
            when {
                preview != null -> ImportSaveScreen(
                    preview, installedVersion, state.busy, state.issue, palette, mascot,
                    onBack = ::leavePreview,
                    onConfirm = { controller.importSave(preview.replacesExisting, installedVersion) },
                )
                detail != null -> SaveFarmDetailScreen(
                    save = detail,
                    palette = palette,
                    mascotController = mascot,
                    onBack = { detailSlot = null },
                    onToggleFavorite = { toggleFavorite(detail.id) },
                    onBackupZip = { controller.archiveSave(detail.id, ArchiveAction.KEEP) },
                    onExportZip = { controller.archiveSave(detail.id, ArchiveAction.EXPORT) },
                    onShareZip = { controller.archiveSave(detail.id, ArchiveAction.SHARE) },
                    onDeleteSave = { deleteCandidate = detail },
                )
                else -> SavesListContent(
                    farms = farms, inventory = state.inventory, busy = state.busy, mascotController = mascot,
                    onRefresh = controller::refresh, onNew = ::newFarm, onImport = { sheet = SaveSheet.SOURCE },
                    onImportFolder = { pickFolder.launch(null) }, onFavorite = ::toggleFavorite,
                    onOpenDetails = { detailSlot = it.id },
                    onOpenActions = { selectedSlot = it.id; sheet = SaveSheet.FARM },
                )
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }

        if (preview == null) when (sheet) {
            SaveSheet.SOURCE -> SaveImportSourceSheet(
                palette = palette,
                onDismiss = { sheet = null },
                onPickZip = { pickZip.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
                onPickFolder = { pickFolder.launch(null) },
                onRestoreArchive = if (state.archives.isEmpty()) null else {
                    { sheet = SaveSheet.ARCHIVES }
                },
            )
            SaveSheet.FARM -> if (selected != null) SaveActionBottomSheet(
                save = selected,
                palette = palette,
                mascotController = mascot,
                onDismiss = { sheet = null },
                onViewDetails = { detailSlot = selected.id },
                onBackupZip = { controller.archiveSave(selected.id, ArchiveAction.KEEP) },
                onExportZip = { controller.archiveSave(selected.id, ArchiveAction.EXPORT) },
                onShareZip = { controller.archiveSave(selected.id, ArchiveAction.SHARE) },
                onDeleteSave = { deleteCandidate = selected },
            )
            SaveSheet.ARCHIVES -> SaveArchiveSheet(
                archives = state.archives,
                palette = palette,
                onDismiss = { sheet = null },
                onRestore = { controller.chooseBackup(it) },
                onExport = controller::requestExport,
                onShare = controller::requestShare,
            )
            null -> Unit
        }

        deleteCandidate?.let { candidate ->
            SaveDeleteConfirmDialog(
                save = candidate, palette = palette, mascotController = mascot, isDeleting = state.busy,
                onConfirmDelete = {
                    deleteCandidate = null
                    if (detailSlot == candidate.id) detailSlot = null
                    controller.deleteSave(candidate.game)
                },
                onCancel = { deleteCandidate = null },
            )
        }

        if (warnCoop) AlertDialog(
            onDismissRequest = { warnCoop = false },
            title = { Text(tr("กำลังอยู่ในห้องเล่นด้วยกัน", "Co-op room active")) },
            text = { Text(tr("ออกจากห้องก่อนสร้างฟาร์มเล่นคนเดียว", "Leave the co-op room before creating a single-player farm.")) },
            confirmButton = { TextButton(onClick = { warnCoop = false }) { Text(tr("เข้าใจแล้ว", "OK")) } },
        )
    }
}

@Composable
private fun SaveArchiveSheet(
    archives: List<File>,
    palette: SavesPalette,
    onDismiss: () -> Unit,
    onRestore: (File) -> Unit,
    onExport: (File) -> Unit,
    onShare: (File) -> Unit,
) {
    val context = LocalContext.current
    val english = isEnglishLanguage()
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = palette.creamSurface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()).padding(bottom = 14.dp)) {
            Text(tr("กู้คืนเซฟ", "Restore save"), style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            if (archives.isEmpty()) Text(
                tr("ยังไม่มีไฟล์สำรอง", "No save backups yet"),
                modifier = Modifier.padding(vertical = 12.dp),
                color = palette.textSecondary,
            )
            for (archive in archives) {
                val display = archive.name.removeSuffix(".zip").dropLast(37)
                Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                    Text(display, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                    Text(
                        "${formatLastPlayedDate(archive.lastModified(), english)} · ${Formatter.formatShortFileSize(context, archive.length())}",
                        style = MaterialTheme.typography.bodySmall, color = palette.textSecondary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        TextButton(onClick = { onDismiss(); onRestore(archive) }) { Text(tr("กู้คืน", "Restore")) }
                        TextButton(onClick = { onDismiss(); onExport(archive) }) { Text(tr("ส่งออก", "Export")) }
                        TextButton(onClick = { onDismiss(); onShare(archive) }) { Text(tr("แชร์", "Share")) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportSaveScreen(
    preview: ImportPreview,
    installedVersion: String?,
    busy: Boolean,
    issue: SaveIssue?,
    palette: SavesPalette,
    mascot: SaveMascotAnimationController,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
) {
    val order = compareGameVersions(preview.farm.version, installedVersion)
    val save = remember(preview.farm) { SaveCardModel(preview.farm) }
    Column(Modifier.fillMaxSize().testTag("save_import_preview").background(palette.background)
        .verticalScroll(rememberScrollState())) {
        Row(
            Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(palette.lavenderDeep, palette.lavenderPrimary)))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, enabled = !busy) {
                Icon(Icons.Rounded.ArrowBack, tr("ย้อนกลับ", "Back"), tint = Color.White)
            }
            Text(tr("ตรวจสอบเซฟก่อนนำเข้า", "Review save import"), color = Color.White,
                style = MaterialTheme.typography.titleLarge)
        }
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Surface(shape = RoundedCornerShape(19.dp), color = palette.creamSurface, border = BorderStroke(1.dp, palette.border)) {
                Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    SaveCardThumbnailWithFarmer(save, palette, mascot)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(save.farmName, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, fontWeight = FontWeight.Bold)
                        Text(save.farmerName, color = palette.textSecondary, style = MaterialTheme.typography.bodySmall)
                        Text(displayGameDate(save), color = palette.textSecondary, style = MaterialTheme.typography.bodySmall)
                        Text("${formatSaveGold(save.money)} · ${formatPlaytimeHms(save.millisecondsPlayed)}",
                            color = palette.textPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Text(tr("เวอร์ชันที่บันทึก", "Saved with game version") + " · " +
                (save.gameVersion ?: tr("ไม่ทราบ", "Unknown")), style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            if (preview.replacesExisting) {
                Surface(shape = RoundedCornerShape(15.dp), color = palette.amberSoftBg) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tr("พบช่องเซฟซ้ำ", "Save slot already exists"), style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary, fontWeight = FontWeight.Bold)
                        Text(tr("Kpzi จะสำรองเซฟเดิมเป็น ZIP ก่อนแทนที่", "Kpzi will back up the original save before replacing it."),
                            style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                    }
                }
            }
            if (order == null) Text(
                tr("ยังยืนยันความเข้ากันได้กับเวอร์ชันเกมในเครื่องไม่ได้", "Compatibility with the installed game version could not be confirmed."),
                style = MaterialTheme.typography.bodySmall, color = palette.textSecondary,
            )
            if (order == 1 || issue != null) Text(
                saveIssue(if (order == 1) SaveIssue.NEWER_VERSION else requireNotNull(issue)),
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
            )
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onBack, enabled = !busy, modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, palette.border), colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary)) {
                    Text(tr("ยกเลิก", "Cancel"))
                }
                Button(onClick = onConfirm, enabled = !busy && order != 1, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.lavenderDeep, contentColor = Color.White)) {
                    Text(if (preview.replacesExisting) tr("สำรองแล้วแทนที่", "Back up & replace") else tr("นำเข้าเซฟ", "Import save"),
                        textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun saveNotice(notice: SaveNotice) = when (notice) {
    SaveNotice.IMPORTED -> tr("นำเข้าเซฟแล้ว", "Save imported")
    SaveNotice.REPLACED -> tr("สำรองเซฟเดิมและนำเข้าแล้ว", "Original backed up and save imported")
    SaveNotice.DELETED -> tr("ลบเซฟแล้ว กู้คืนได้จากไฟล์สำรอง", "Save removed. You can restore it from Backups.")
    SaveNotice.BACKUP_CREATED -> tr("สร้างไฟล์สำรอง ZIP แล้ว", "ZIP backup created")
    SaveNotice.EXPORTED -> tr("ส่งออกไฟล์เซฟแล้ว", "Save exported")
}

@Composable
private fun saveIssue(issue: SaveIssue) = when (issue) {
    SaveIssue.MISSING_FILES -> tr("ต้องมีไฟล์เซฟหลักและ SaveGameInfo ครบทั้งคู่", "Both the main save and SaveGameInfo are required.")
    SaveIssue.INVALID_SAVE -> tr("อ่านข้อมูลเซฟไม่ได้ ไฟล์อาจเสียหรือมีรูปแบบไม่ถูกต้อง", "This save is damaged or has an invalid format.")
    SaveIssue.INVALID_ARCHIVE -> tr("ไฟล์ ZIP ไม่สมบูรณ์", "The ZIP file is damaged or incomplete.")
    SaveIssue.MULTIPLE_FARMS -> tr("พบหลายฟาร์มใน ZIP กรุณาเลือกไฟล์ของฟาร์มเดียว", "This ZIP contains several farms. Choose a ZIP for one farm.")
    SaveIssue.UNSAFE_PATH -> tr("พบชื่อไฟล์หรือตำแหน่งไฟล์ที่ไม่ปลอดภัย", "The save contains an unsafe filename or path.")
    SaveIssue.TOO_LARGE -> tr("ไฟล์เซฟหรือ ZIP ใหญ่เกินขีดจำกัด 256 MB", "The save or ZIP exceeds the 256 MB limit.")
    SaveIssue.WRONG_TYPE -> tr("พบไฟล์ที่ไม่ใช่ไฟล์เซฟที่รองรับ", "The selection contains unsupported files.")
    SaveIssue.NOT_FOUND -> tr("ไม่พบเซฟนี้แล้ว ลองรีเฟรชรายการ", "This save is no longer available. Refresh the list.")
    SaveIssue.NEWER_VERSION -> tr("เซฟมาจากเกมเวอร์ชันใหม่กว่า กรุณาอัปเดต Stardew Valley ก่อน", "This save needs a newer version of Stardew Valley. Update the game first.")
    SaveIssue.CHANGED -> tr("เซฟเดิมมีการเปลี่ยนแปลง กรุณาเปิดรายการหรือเลือกไฟล์อีกครั้ง", "The original save changed. Refresh the list or select your file again.")
    SaveIssue.BACKUP_FAILED -> tr("สำรองเซฟไม่สำเร็จ เซฟเดิมยังอยู่", "Backup failed. Your original save is still there.")
    SaveIssue.GAME_RUNNING -> tr("ปิดเกม Stardew Valley ก่อนจัดการไฟล์เซฟ", "Close Stardew Valley before changing save files.")
    SaveIssue.COOP_ROOM_ACTIVE -> tr("ปิดห้องเล่นด้วยกันของฟาร์มนี้ก่อนลบหรือแทนที่เซฟ", "Close this farm’s co-op room before deleting or replacing its save.")
    SaveIssue.IO -> tr("จัดการไฟล์เซฟไม่สำเร็จ ตรวจพื้นที่และสิทธิ์เข้าถึงไฟล์", "Could not access the save. Check storage space and file access.")
}
