package com.example.kpzi.ui.saves


import com.example.kpzi.ui.screens.kpziPressClickable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.kpzi.ui.i18n.isEnglishLanguage
import com.example.kpzi.ui.i18n.tr

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SaveActionBottomSheet(
    save: SaveCardModel,
    palette: SavesPalette,
    mascotController: SaveMascotAnimationController,
    onDismiss: () -> Unit,
    onViewDetails: () -> Unit,
    onBackupZip: () -> Unit,
    onExportZip: () -> Unit,
    onShareZip: () -> Unit,
    onDeleteSave: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.creamSurface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(palette.border),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp)
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = 6.dp),
            ) {
                SaveCardThumbnailWithFarmer(
                    save = save,
                    palette = palette,
                    mascotController = mascotController,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = save.folderName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${save.farmName} • ${save.farmerName}",
                        fontSize = 12.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            HorizontalDivider(color = palette.border, modifier = Modifier.padding(bottom = 4.dp))
            SaveModernMenuRow(
                icon = Icons.Rounded.Info,
                label = tr("ดูรายละเอียดฟาร์ม", "View Farm Details"),
                tint = palette.skyIcon,
                textColor = palette.textPrimary,
                iconBg = palette.skySoftBg,
                testTag = "save_action_details",
                onClick = { onDismiss(); onViewDetails() },
            )
            SaveModernMenuRow(
                icon = Icons.Rounded.Archive,
                label = tr("สำรองเซฟเป็น ZIP", "Backup Save as ZIP"),
                tint = palette.emeraldIcon,
                textColor = palette.textPrimary,
                iconBg = palette.emeraldSoftBg,
                testTag = "save_action_backup",
                onClick = { onDismiss(); onBackupZip() },
            )
            SaveModernMenuRow(
                icon = Icons.Rounded.UploadFile,
                label = tr("ส่งออกเซฟ (ดาวน์โหลด ZIP)", "Export Save ZIP"),
                tint = palette.amberIcon,
                textColor = palette.textPrimary,
                iconBg = palette.amberSoftBg,
                testTag = "save_action_export",
                onClick = { onDismiss(); onExportZip() },
            )
            SaveModernMenuRow(
                icon = Icons.Rounded.Share,
                label = tr("แชร์ไฟล์เซฟ", "Share Save ZIP"),
                tint = palette.roseIcon,
                textColor = palette.textPrimary,
                iconBg = palette.roseSoftBg,
                testTag = "save_action_share",
                onClick = { onDismiss(); onShareZip() },
            )
            HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 4.dp))
            SaveModernMenuRow(
                icon = Icons.Rounded.DeleteOutline,
                label = tr("ลบเซฟ", "Delete Save"),
                tint = if (palette.isDark) Color(0xFFFF9B9B) else palette.dangerRed,
                textColor = if (palette.isDark) Color(0xFFFFA8A8) else palette.dangerRed,
                iconBg = palette.dangerSoftBg,
                testTag = "save_action_delete",
                onClick = { onDismiss(); onDeleteSave() },
            )
        }
    }
}

@Composable
internal fun SaveModernMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    iconBg: Color,
    testTag: String,
    textColor: Color = tint,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .kpziPressClickable(onClick = onClick)
            .clip(RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SaveImportSourceSheet(
    palette: SavesPalette,
    onDismiss: () -> Unit,
    onPickZip: () -> Unit,
    onPickFolder: () -> Unit,
    onRestoreArchive: (() -> Unit)?,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.creamSurface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(palette.border),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp)
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0EA5E9), Color(0xFF10B981)),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Column {
                    Text(
                        text = tr("นำเข้าเซฟเกม", "Import Save File"),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = tr("เลือกแหล่งไฟล์เซฟที่ต้องการนำเข้า", "Choose save source from your device"),
                        fontSize = 11.sp,
                        color = palette.textSecondary,
                    )
                }
            }

            SaveImportOptionCard(
                icon = Icons.Rounded.FolderZip,
                title = tr("เลือกไฟล์เซฟ ZIP", "Pick Save ZIP Archive"),
                subtitle = tr("รองรับไฟล์สำรอง .zip ของ Stardew Valley", "Supports Stardew Valley .zip archives"),
                iconTint = palette.amberIcon,
                iconBg = palette.amberSoftBg,
                palette = palette,
                testTag = "import_pick_zip",
                onClick = { onDismiss(); onPickZip() },
            )
            SaveImportOptionCard(
                icon = Icons.Rounded.FolderOpen,
                title = tr("เลือกโฟลเดอร์เซฟเกม", "Pick Save Folder"),
                subtitle = tr("เลือกโฟลเดอร์ฟาร์มที่มี SaveGameInfo", "Pick a farm folder containing SaveGameInfo"),
                iconTint = palette.skyIcon,
                iconBg = palette.skySoftBg,
                palette = palette,
                testTag = "import_pick_folder",
                onClick = { onDismiss(); onPickFolder() },
            )
            if (onRestoreArchive != null) SaveImportOptionCard(
                icon = Icons.Rounded.Archive,
                title = tr("กู้คืนเซฟ", "Restore a save"),
                subtitle = tr("เลือกเซฟที่เคยสำรองใน Kpzi", "Choose a save previously backed up in Kpzi"),
                iconTint = palette.emeraldIcon,
                iconBg = palette.emeraldSoftBg,
                palette = palette,
                testTag = "import_pick_archive",
                onClick = onRestoreArchive,
            )
        }
    }
}

@Composable
private fun SaveImportOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color,
    iconBg: Color,
    palette: SavesPalette,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .kpziPressClickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = palette.creamElevated,
        border = BorderStroke(1.dp, palette.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                )
                Text(
                    text = subtitle,
                    fontSize = 10.5.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
internal fun SaveDeleteConfirmDialog(
    save: SaveCardModel,
    palette: SavesPalette,
    mascotController: SaveMascotAnimationController,
    isDeleting: Boolean,
    onConfirmDelete: () -> Unit,
    onCancel: () -> Unit,
) {
    val isEnglish = isEnglishLanguage()
    Dialog(onDismissRequest = onCancel) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.creamSurface,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth().testTag("save_delete_confirmation"),
        ) {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(palette.lavenderDeep, palette.lavenderPrimary),
                            ),
                        )
                        .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = tr("ยืนยันลบเซฟ", "Confirm Save Deletion"),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                    IconButton(onClick = onCancel, enabled = !isDeleting) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = tr("ปิด", "Close"),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SaveCardThumbnailWithFarmer(
                            save = save,
                            palette = palette,
                            mascotController = mascotController,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(save.folderName, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.textPrimary)
                            Text("${save.farmName} • ${save.farmerName}", fontSize = 12.sp, color = palette.textSecondary)
                            Text(
                                "${tr("วันที่", "Day")} ${save.dayOfMonth} • ${save.season.label(isEnglish)} ${tr("ปี", "Yr")} ${save.year}",
                                fontSize = 11.sp,
                                color = palette.textPrimary,
                            )
                            Text(formatPlaytimeHms(save.millisecondsPlayed), fontSize = 11.sp, color = palette.textSecondary)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(palette.dangerSoftBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = palette.dangerRed,
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    Text(
                        text = tr("ยืนยันการลบเซฟนี้?", "Delete This Save?"),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.dangerRed,
                        textAlign = TextAlign.Center,
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.dangerSoftBg,
                    ) {
                        Text(
                            text = tr(
                                "เพื่อความปลอดภัย ระบบจะสำรองเซฟนี้เป็นไฟล์ ZIP ให้อัตโนมัติก่อนทำการลบโฟลเดอร์",
                                "For safety, Kpzi automatically creates a ZIP backup of this save before deleting its folder.",
                            ),
                            fontSize = 11.sp,
                            color = palette.dangerRed,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(10.dp),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onCancel,
                            enabled = !isDeleting,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.lavenderSoftBg,
                                contentColor = palette.textPrimary,
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                        ) {
                            Text(tr("ยกเลิก", "Cancel"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = onConfirmDelete,
                            enabled = !isDeleting,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.dangerRed,
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                        ) {
                            Text(
                                text = if (isDeleting) tr("กำลังลบ...", "Deleting...") else tr("ลบเซฟ", "Delete Save"),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}
