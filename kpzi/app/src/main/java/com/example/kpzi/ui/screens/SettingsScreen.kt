package com.example.kpzi.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.systemBarsPadding
import com.example.kpzi.data.local.UserSettings
import com.example.BuildConfig
import com.example.kpzi.domain.model.NexusUserProfile
import com.example.kpzi.domain.model.SmapiStatus
import com.example.kpzi.ui.components.IosSquircleIcon
import com.example.kpzi.ui.components.KpziCard
import com.example.kpzi.ui.components.StatusPill
import com.example.kpzi.ui.i18n.AppLanguage
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.LocalKpziColors
import com.example.ui.theme.LocalThemeState
import com.example.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    settings: UserSettings,
    smapiStatus: SmapiStatus,
    userProfile: NexusUserProfile?,
    conflictCount: Int,
    notificationsEnabled: Boolean,
    onConfigureNotifications: () -> Unit,
    onPickGameModsFolder: () -> Unit,
    onOpenSmapiManager: () -> Unit,
    onOpenConflictDetection: () -> Unit,
    onOpenNexusAccount: () -> Unit,
    onOpenSaveBackup: () -> Unit,
    onOpenLogs: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
    onLanguageChange: (AppLanguage) -> Unit,
    onShowPlayerNameTagsChange: (Boolean) -> Unit,
    googleDisplayName: String? = null,
    onOpenGoogleAccount: (() -> Unit)? = null,
    onOpenFriends: (() -> Unit)? = null,
) {
    val ext = LocalKpziColors.current
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(tr("ตั้งค่า", "Settings"), style = MaterialTheme.typography.headlineMedium)
        }

        // iOS Grouped Settings: Game Settings
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("ตั้งค่าเกม", "Game settings"),
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.mutedText,
                    modifier = Modifier.padding(start = 6.dp),
                )
                KpziCard(modifier = Modifier.fillMaxWidth()) {
                    val nameTagsTitle = tr("ป้ายชื่อผู้เล่นในเกม", "In-game player name tags")
                    IosSettingsRow(
                        icon = Icons.Rounded.Groups,
                        badgeBg = ext.accentContainer,
                        badgeTint = ext.accent,
                        title = nameTagsTitle,
                        subtitle = tr("แสดงชื่อและสถานะไมค์เหนือหัวเพื่อนในห้อง KPZI", "Show names and microphone status above other players in KPZI rooms"),
                        trailingBadge = {
                            Switch(
                                checked = settings.showPlayerNameTags,
                                onCheckedChange = onShowPlayerNameTagsChange,
                                modifier = Modifier.testTag("settings_player_name_tags")
                                    .semantics { contentDescription = nameTagsTitle },
                            )
                        },
                        onClick = null,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 44.dp, top = 8.dp, bottom = 8.dp),
                        thickness = 0.6.dp,
                        color = ext.border,
                    )
                    IosSettingsRow(
                        icon = Icons.Rounded.FolderOpen,
                        badgeBg = ext.infoContainer,
                        badgeTint = ext.info,
                        title = tr("ตำแหน่งโฟลเดอร์มอด (SAF)", "Mods folder (SAF)"),
                        subtitle = settings.safModsUri ?: tr("เลือกโฟลเดอร์สำหรับตรวจสิทธิ์การเข้าถึงผ่าน Android", "Choose a folder to check Android access"),
                        onClick = onPickGameModsFolder,
                        modifier = Modifier.testTag("settings_saf_folder"),
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 44.dp, top = 8.dp, bottom = 8.dp),
                        thickness = 0.6.dp,
                        color = ext.border,
                    )
                    IosSettingsRow(
                        icon = Icons.Rounded.Build,
                        badgeBg = MaterialTheme.colorScheme.primaryContainer,
                        badgeTint = MaterialTheme.colorScheme.primary,
                        title = tr("จัดการ SMAPI & Game Loader", "SMAPI and game loader"),
                        subtitle = tr("ส่งออกม็อดและตรวจความเข้ากันได้กับ ${smapiStatus.targetSmapiVersion}", "Export mods and check compatibility with ${smapiStatus.targetSmapiVersion}"),
                        trailingBadge = {
                            StatusPill(
                                text = if (smapiStatus.isInstalled) tr("ติดตั้งแล้ว", "Installed") else tr("ตรวจสอบ", "Check"),
                                containerColor = if (smapiStatus.isInstalled) ext.successContainer else ext.accentContainer,
                                contentColor = if (smapiStatus.isInstalled) ext.success else ext.onAccentContainer,
                            )
                        },
                        onClick = onOpenSmapiManager,
                        modifier = Modifier.testTag("settings_smapi_manager"),
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 44.dp, top = 8.dp, bottom = 8.dp),
                        thickness = 0.6.dp,
                        color = ext.border,
                    )
                    IosSettingsRow(
                        icon = Icons.Rounded.Shield,
                        badgeBg = if (conflictCount > 0) ext.errorContainer else ext.successContainer,
                        badgeTint = if (conflictCount > 0) ext.error else ext.success,
                        title = tr("ตรวจจับความขัดแย้งมอด", "Mod conflicts"),
                        subtitle = tr("สแกน manifest.json หา Dependency Loop และเวอร์ชันไม่ตรง", "Scan mod manifests for dependency cycles and version mismatches"),
                        trailingBadge = {
                            if (conflictCount > 0) {
                                StatusPill(
                                    text = tr("$conflictCount ปัญหา", "$conflictCount issues"),
                                    containerColor = ext.errorContainer,
                                    contentColor = ext.error,
                                )
                            }
                        },
                        onClick = onOpenConflictDetection,
                        modifier = Modifier.testTag("settings_conflict_detection"),
                    )
                }
            }
        }

        // iOS Grouped Settings: Nexus Account
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("บัญชีและโควตา API", "Account and API quota"),
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.mutedText,
                    modifier = Modifier.padding(start = 6.dp),
                )
                KpziCard(modifier = Modifier.fillMaxWidth()) {
                    if (onOpenGoogleAccount != null) {
                        IosSettingsRow(
                            icon = Icons.Rounded.AccountCircle,
                            badgeBg = ext.accentContainer,
                            badgeTint = ext.onAccentContainer,
                            title = tr("บัญชี Google", "Google account"),
                            subtitle = googleDisplayName ?: tr("เข้าสู่ระบบเพื่อใช้เมนูเพื่อน", "Sign in to use Friends"),
                            onClick = onOpenGoogleAccount,
                            modifier = Modifier.testTag("settings_google_account"),
                        )
                    }
                    if (onOpenFriends != null) {
                        IosSettingsRow(
                            icon = Icons.Rounded.Group,
                            badgeBg = ext.accentContainer,
                            badgeTint = ext.onAccentContainer,
                            title = tr("เพื่อน", "Friends"),
                            subtitle = tr("รหัสเพื่อน คำขอ และห้อง Co-op", "Friend codes, requests, and Co-op rooms"),
                            onClick = onOpenFriends,
                            modifier = Modifier.testTag("settings_friends"),
                        )
                    }
                    IosSettingsRow(
                        icon = Icons.Rounded.AccountCircle,
                        badgeBg = ext.accentContainer,
                        badgeTint = ext.onAccentContainer,
                        title = tr("บัญชี Nexus Mods", "Nexus Mods account"),
                        subtitle = if (userProfile != null) {
                            "${userProfile.username} (${if (userProfile.isPremium) "Premium" else "Free"})"
                        } else {
                            tr("ยังไม่ได้เชื่อมต่อ — แตะเพื่อใส่ API Key", "Tap to enter your API key")
                        },
                        trailingBadge = {
                            StatusPill(
                                text = if (userProfile != null) tr("เชื่อมต่อแล้ว", "Connected") else tr("ยังไม่เชื่อม", "Disconnected"),
                                containerColor = if (userProfile != null) ext.successContainer else ext.warningContainer,
                                contentColor = if (userProfile != null) ext.success else ext.warning,
                            )
                        },
                        onClick = onOpenNexusAccount,
                        modifier = Modifier.testTag("settings_nexus_account"),
                    )
                }
            }
        }

        // iOS Grouped Settings: General
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("ทั่วไป", "General"),
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.mutedText,
                    modifier = Modifier.padding(start = 6.dp),
                )
                KpziCard(modifier = Modifier.fillMaxWidth()) {
                    val themeState = LocalThemeState.current
                    IosSettingsRow(
                        icon = if (themeState.isDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                        badgeBg = MaterialTheme.colorScheme.surfaceVariant,
                        badgeTint = if (themeState.isDark) ext.accent else MaterialTheme.colorScheme.primary,
                        title = tr("ธีม", "Theme"),
                        subtitle = when (themeState.themeMode) {
                            ThemeMode.SYSTEM -> if (themeState.isDark) tr("ตามระบบ (กำลังใช้โหมดมืด)", "System (dark)") else tr("ตามระบบ (กำลังใช้โหมดสว่าง)", "System (light)")
                            ThemeMode.LIGHT -> tr("สว่าง", "Light")
                            ThemeMode.DARK -> tr("มืด", "Dark")
                        },
                        trailingBadge = {
                            StatusPill(
                                text = if (themeState.isDark) tr("มืด", "Dark") else tr("สว่าง", "Light"),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        },
                        onClick = { showThemeDialog = true },
                        modifier = Modifier.testTag("settings_theme"),
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 44.dp, top = 8.dp, bottom = 8.dp),
                        thickness = 0.6.dp,
                        color = ext.border,
                    )
                    IosSettingsRow(
                        icon = Icons.Rounded.Language,
                        badgeBg = ext.accentContainer,
                        badgeTint = ext.accent,
                        title = tr("ภาษา", "Language"),
                        subtitle = settings.appLanguage.nativeLabel,
                        trailingBadge = {
                            StatusPill(
                                text = settings.appLanguage.shortCode,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        },
                        onClick = { showLanguageDialog = true },
                        modifier = Modifier.testTag("settings_language"),
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 44.dp, top = 8.dp, bottom = 8.dp),
                        thickness = 0.6.dp,
                        color = ext.border,
                    )
                    IosSettingsRow(
                        icon = Icons.Rounded.Backup,
                        badgeBg = ext.successContainer,
                        badgeTint = ext.success,
                        title = tr("สำรองข้อมูลเป็นไฟล์ ZIP", "ZIP backup"),
                        subtitle = tr("สำรองมอดและเซฟเป็น ZIP เพื่อดาวน์โหลดหรือกู้คืน", "Export or restore mods and saves as a ZIP"),
                        onClick = onOpenSaveBackup,
                        modifier = Modifier.testTag("settings_save_backup"),
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 44.dp, top = 8.dp, bottom = 8.dp),
                        thickness = 0.6.dp,
                        color = ext.border,
                    )
                    IosSettingsRow(
                        icon = Icons.Rounded.ReceiptLong,
                        badgeBg = ext.warningContainer,
                        badgeTint = ext.warning,
                        title = tr("ตรวจสอบ Log", "Logs"),
                        subtitle = tr("ดูบันทึกการทำงานและนำเข้า SMAPI-latest.txt", "Review logs and import SMAPI-latest.txt"),
                        onClick = onOpenLogs,
                        modifier = Modifier.testTag("settings_logs"),
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 44.dp, top = 8.dp, bottom = 8.dp),
                        thickness = 0.6.dp,
                        color = ext.border,
                    )
                    IosSettingsRow(
                        icon = Icons.Rounded.NotificationsActive,
                        badgeBg = if (notificationsEnabled) ext.infoContainer else ext.warningContainer,
                        badgeTint = if (notificationsEnabled) ext.info else ext.warning,
                        title = tr("แจ้งเตือนเวลาเล่นและดาวน์โหลด", "Playtime and download notifications"),
                        subtitle = tr("แถบจับเวลาเล่นเกมและแจ้งเตือนเด้งเมื่อโหลดมอดเสร็จ", "Show the play timer and notify when mods finish downloading"),
                        trailingBadge = {
                            StatusPill(
                                text = if (notificationsEnabled) tr("เปิดอยู่", "Enabled") else tr("อนุญาต", "Allow"),
                                containerColor = if (notificationsEnabled) ext.successContainer else ext.warningContainer,
                                contentColor = if (notificationsEnabled) ext.success else ext.warning,
                            )
                        },
                        onClick = onConfigureNotifications,
                        modifier = Modifier.testTag("settings_notifications"),
                    )
                }
            }
        }

        // iOS Grouped Settings: About
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = tr("เกี่ยวกับ", "About"),
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.mutedText,
                    modifier = Modifier.padding(start = 6.dp),
                )
                KpziCard(modifier = Modifier.fillMaxWidth()) {
                    IosSettingsRow(
                        icon = Icons.Rounded.Info,
                        badgeBg = ext.infoContainer,
                        badgeTint = ext.info,
                        title = tr("เกี่ยวกับแอป", "About the app"),
                        subtitle = tr("เวอร์ชัน ${BuildConfig.VERSION_NAME} · ใบอนุญาต · เครดิต", "Version ${BuildConfig.VERSION_NAME} · Licenses · Credits"),
                        onClick = { showAboutDialog = true },
                        modifier = Modifier.testTag("settings_about"),
                    )
                }
            }
        }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(tr("เลือกธีมหน้าจอ", "Choose a theme"), style = MaterialTheme.typography.titleLarge) },
            text = {
                Column {
                    listOf(
                        ThemeMode.SYSTEM to tr("ตามการตั้งค่าระบบ", "System"),
                        ThemeMode.LIGHT to tr("โหมดสว่าง", "Light"),
                        ThemeMode.DARK to tr("โหมดมืด", "Dark"),
                    ).forEach { (mode, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onThemeModeChange(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = settings.themeMode == mode,
                                onClick = {
                                    onThemeModeChange(mode)
                                    showThemeDialog = false
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text(tr("ปิด", "Close")) }
            },
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text(tr("เลือกภาษา", "Choose a language")) },
            text = {
                Column {
                    AppLanguage.entries.forEach { language ->
                        val selectLanguage = {
                            onLanguageChange(language)
                            showLanguageDialog = false
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_language_${language.code}")
                                .clickable(onClick = selectLanguage)
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = settings.appLanguage == language,
                                onClick = selectLanguage,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(language.nativeLabel, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text(tr("ปิด", "Close")) }
            },
        )
    }

    if (showAboutDialog) {
        Dialog(
            onDismissRequest = { showAboutDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            AboutAppScreen(onBack = { showAboutDialog = false }, modifier = Modifier.systemBarsPadding())
        }
    }
}

@Composable
private fun IosSettingsRow(
    icon: ImageVector,
    badgeBg: Color,
    badgeTint: Color,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    trailingBadge: (@Composable () -> Unit)? = null,
) {
    val ext = LocalKpziColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IosSquircleIcon(
            icon = icon,
            containerColor = badgeBg,
            iconTint = badgeTint,
            size = 32.dp,
            iconSize = 18.dp,
            cornerRadius = 9.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailingBadge != null) {
            trailingBadge()
        }
        if (onClick != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = ext.mutedText,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
