@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.kpzi.ui.saves

import com.example.kpzi.ui.screens.formatDeviceCapacity

import com.example.kpzi.ui.screens.formatMyModsSize

import com.example.kpzi.ui.screens.kpziPressClickable

import com.example.kpzi.saves.FarmMode as SavePlayMode

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kpzi.saves.SaveInventory
import com.example.R
import com.example.kpzi.ui.i18n.isEnglishLanguage
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.LocalThemeState

@Composable
internal fun SavesListContent(
    farms: List<SaveCardModel>,
    inventory: SaveInventory?,
    busy: Boolean,
    mascotController: SaveMascotAnimationController,
    onRefresh: () -> Unit,
    onNew: () -> Unit,
    onImport: () -> Unit,
    onImportFolder: () -> Unit,
    onFavorite: (String) -> Unit,
    onOpenDetails: (SaveCardModel) -> Unit,
    onOpenActions: (SaveCardModel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalThemeState.current.isDark
    val palette = remember(isDark) { savesPalette(isDark) }
    val isEnglish = isEnglishLanguage()

    var selectedFilter by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(SaveFilterOption.ALL) }
    var sortOption by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(SaveSortOption.LAST_PLAYED) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var isGridView by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

    val filteredSaves = remember(farms, selectedFilter, sortOption) {
        filterAndSortSaves(farms, selectedFilter, sortOption)
    }
    val soloCount = remember(farms) { farms.count { it.playMode == SavePlayMode.SOLO } }
    val coopCount = remember(farms) { farms.count { it.playMode == SavePlayMode.COOP } }

    val screenBgBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                listOf(Color(0xFF151026), Color(0xFF1D1631), Color(0xFF27182E)),
            )
        } else {
            Brush.verticalGradient(
                listOf(Color(0xFFEDE4FE), Color(0xFFF6EEFE), Color(0xFFFDECF7)),
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screenBgBrush),
    ) {
        // Subtle dreamy sakura & fence bottom atmosphere fading smoothly upward behind cards
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .align(Alignment.BottomCenter),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_saves_header_banner),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = BiasAlignment(0f, 0.92f),
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (isDark) 0.14f else 0.22f),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to if (isDark) Color(0xFF24172D) else Color(0xFFFCECF7),
                            0.55f to Color.Transparent,
                        ),
                    ),
            )
        }

        PullToRefreshBox(
            isRefreshing = busy,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("saves_list"),
                contentPadding = PaddingValues(bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // 1. Seamless Cozy Evening Farm Header + Balanced Floating Capsule Action Buttons
                item(key = "saves_header_and_actions") {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        SavesCozyHeaderBanner(
                            palette = palette,
                            mascotController = mascotController,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 112.dp, start = 14.dp, end = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SavesPrimaryNewFarmButton(
                                palette = palette,
                                onClick = { if (!busy) onNew() },
                                modifier = Modifier.weight(1f),
                            )
                            SavesSecondaryImportButton(
                                palette = palette,
                                onClick = { if (!busy) onImport() },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // 2. Compact Storage & Saves Count Summary
                item(key = "saves_storage") {
                    SavesStorageSummaryCard(
                        saveCount = inventory?.let { farms.size + it.unavailable },
                        usedBytes = inventory?.totalBytes,
                        totalBytes = inventory?.capacity?.takeIf { it > 0 },
                        isSyncing = busy,
                        palette = palette,
                        onImportFolder = onImportFolder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                    )
                }

                if ((inventory?.unavailable ?: 0) > 0 || (inventory == null && !busy)) {
                    item(key = "saves_status") {
                        inventory?.unavailable?.takeIf { it > 0 }?.let { unreadable ->
                            Text(
                                tr("อ่านเซฟไม่ได้ $unreadable รายการ", "$unreadable save(s) could not be read"),
                                color = palette.dangerRed,
                                modifier = Modifier.padding(horizontal = 18.dp),
                            )
                        }
                        if (inventory == null) TextButton(onClick = onRefresh) { Text(tr("ลองใหม่", "Retry")) }
                    }
                }

                // 3. Single-Row Compact Filter Chips, Sort Pill & List/Grid Segmented Toggle
                if (farms.isNotEmpty()) item(key = "saves_filters") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SaveFilterChipPill(
                                icon = Icons.Rounded.Layers,
                                label = "${SaveFilterOption.ALL.label(isEnglish)} (${farms.size})",
                                selected = selectedFilter == SaveFilterOption.ALL,
                                iconTint = palette.lavenderPrimary,
                                palette = palette,
                                testTag = "saves_filter_all",
                                onClick = { selectedFilter = SaveFilterOption.ALL },
                            )
                            SaveFilterChipPill(
                                icon = Icons.Rounded.Person,
                                label = "${tr("ปกติ", "Solo")} ($soloCount)",
                                selected = selectedFilter == SaveFilterOption.SOLO,
                                iconTint = palette.skyIcon,
                                palette = palette,
                                testTag = "saves_filter_solo",
                                onClick = { selectedFilter = SaveFilterOption.SOLO },
                            )
                            SaveFilterChipPill(
                                icon = Icons.Rounded.Group,
                                label = "${SaveFilterOption.COOP.label(isEnglish)} ($coopCount)",
                                selected = selectedFilter == SaveFilterOption.COOP,
                                iconTint = palette.roseIcon,
                                palette = palette,
                                testTag = "saves_filter_coop",
                                onClick = { selectedFilter = SaveFilterOption.COOP },
                            )
                        }

                        Box {
                            Surface(
                                modifier = Modifier
                                    .size(30.dp)
                                    .kpziPressClickable { sortMenuExpanded = true }
                                    .testTag("saves_sort_button"),
                                shape = CircleShape,
                                color = palette.creamSurface.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, palette.border),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                                        contentDescription = "${tr("เรียงตาม:", "Sort:")} ${sortOption.label(isEnglish)}",
                                        tint = palette.skyIcon,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false },
                                shape = RoundedCornerShape(18.dp),
                                containerColor = palette.creamSurface,
                                border = BorderStroke(1.dp, palette.border),
                                shadowElevation = 6.dp,
                            ) {
                                SaveSortOption.entries.forEach { opt ->
                                    val isCurrent = opt == sortOption
                                    val optIcon = when (opt) {
                                        SaveSortOption.LAST_PLAYED -> Icons.Rounded.Schedule
                                        SaveSortOption.NAME -> Icons.Rounded.SortByAlpha
                                        SaveSortOption.PLAYTIME -> Icons.Rounded.Timer
                                    }
                                    val optColor = when (opt) {
                                        SaveSortOption.LAST_PLAYED -> palette.skyIcon
                                        SaveSortOption.NAME -> palette.emeraldIcon
                                        SaveSortOption.PLAYTIME -> palette.amberIcon
                                    }
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Icon(
                                                imageVector = optIcon,
                                                contentDescription = null,
                                                tint = if (isCurrent) optColor else optColor.copy(alpha = 0.80f),
                                                modifier = Modifier.size(17.dp),
                                            )
                                        },
                                        trailingIcon = {
                                            if (isCurrent) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = palette.emeraldIcon,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        },
                                        text = {
                                            Text(
                                                text = opt.label(isEnglish),
                                                fontSize = 12.5.sp,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isCurrent && !palette.isDark) palette.lavenderPrimary else palette.textPrimary,
                                            )
                                        },
                                        onClick = {
                                            sortOption = opt
                                            sortMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = palette.creamSurface.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, palette.border),
                        ) {
                            Row(
                                modifier = Modifier.padding(2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                ViewModeToggleIcon(
                                    icon = Icons.AutoMirrored.Rounded.ViewList,
                                    selected = !isGridView,
                                    contentDescription = tr("มุมมองรายการ", "List view"),
                                    palette = palette,
                                    testTag = "saves_view_list",
                                    onClick = { isGridView = false },
                                )
                                ViewModeToggleIcon(
                                    icon = Icons.Rounded.GridView,
                                    selected = isGridView,
                                    contentDescription = tr("มุมมองตาราง", "Grid view"),
                                    palette = palette,
                                    testTag = "saves_view_grid",
                                    onClick = { isGridView = true },
                                )
                            }
                        }
                    }
                }

                // 5. Real Saves List / Grid OR Clean Empty State
                if (inventory != null && farms.isEmpty() && inventory.unavailable == 0 && !busy) {
                    item(key = "saves_empty") {
                        SavesEmptyStateCard(
                            palette = palette,
                            mascotController = mascotController,
                            onCreateNewFarm = onNew,
                            onImportSave = onImport,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                } else if (farms.isNotEmpty() && filteredSaves.isEmpty() && !busy) {
                    item(key = "saves_filter_empty") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = palette.creamSurface,
                            border = BorderStroke(1.dp, palette.border),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = tr("ไม่พบเซฟในหมวดนี้", "No saves match this filter"),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                )
                                TextButton(onClick = { selectedFilter = SaveFilterOption.ALL }) {
                                    Text(
                                        text = tr("แสดงทั้งหมด", "Show All"),
                                        color = if (palette.isDark) Color.White else palette.lavenderPrimary,
                                    )
                                }
                            }
                        }
                    }
                } else if (isGridView) {
                    val rows = filteredSaves.chunked(2)
                    items(rows, key = { pair -> "grid:" + pair.first().id }) { rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SaveGameGridCard(
                                save = rowItems[0],
                                palette = palette,
                                mascotController = mascotController,
                                onToggleFavorite = { onFavorite(rowItems[0].id) },
                                onOpenDetails = { onOpenDetails(rowItems[0]) },
                                onOpenActions = { if (!busy) onOpenActions(rowItems[0]) },
                                modifier = Modifier.weight(1f),
                            )
                            if (rowItems.size > 1) {
                                SaveGameGridCard(
                                    save = rowItems[1],
                                    palette = palette,
                                    mascotController = mascotController,
                                    onToggleFavorite = { onFavorite(rowItems[1].id) },
                                    onOpenDetails = { onOpenDetails(rowItems[1]) },
                                    onOpenActions = { if (!busy) onOpenActions(rowItems[1]) },
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(filteredSaves, key = { "farm:" + it.id }) { save ->
                        SaveGameListCard(
                            save = save,
                            palette = palette,
                            mascotController = mascotController,
                            onToggleFavorite = { onFavorite(save.id) },
                            onOpenDetails = { onOpenDetails(save) },
                            onOpenActions = { if (!busy) onOpenActions(save) },
                            modifier = Modifier.padding(horizontal = 14.dp),
                        )
                    }
                }
            }

        }
    }
}

@Composable
private fun SavesCozyHeaderBanner(
    palette: SavesPalette,
    mascotController: SaveMascotAnimationController,
    modifier: Modifier = Modifier,
) {
    val leafAngle by rememberSaveAnimation(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(tween(2200), RepeatMode.Reverse),
        label = "leaf_angle",
    )

    Box(
        modifier = modifier.height(134.dp),
    ) {
        CozySavesHeaderBackdrop(
            palette = palette,
            mascotController = mascotController,
            modifier = Modifier.fillMaxSize().testTag("save_header_art"),
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 10.dp, top = 18.dp, bottom = 24.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = tr("เซฟเกม", "Save Games"),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        style = TextStyle(
                            shadow = Shadow(
                                color = Color(0xB3160A2B),
                                offset = Offset(0f, 2f),
                                blurRadius = 6f,
                            ),
                        ),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Eco,
                        contentDescription = null,
                        tint = Color(0xFF86EFAC),
                        modifier = Modifier
                            .size(16.dp)
                            .rotate(leafAngle),
                    )
                }
                Text(
                    text = tr("จัดการเซฟฟาร์ม Stardew Valley", "Manage Stardew Valley farm saves"),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    style = TextStyle(
                        shadow = Shadow(
                            color = Color(0x99160A2B),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 4f,
                        ),
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // Invisible tap zone over the header illustration's chibi boy & sleeping cat
            Box(
                modifier = Modifier
                    .width(125.dp)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { mascotController.triggerCuteReaction() },
            )
        }
    }
}

@Composable
private fun SavesPrimaryNewFarmButton(
    palette: SavesPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(44.dp)
            .kpziPressClickable(onClick = onClick)
            .testTag("saves_new_farm_btn"),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
        shadowElevation = 3.dp,
        color = Color.Transparent,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFFA855F7), palette.lavenderPrimary, palette.lavenderDeep),
                    ),
                )
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(14.dp)) {
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val r = size.minDimension * 0.46f
                        val ir = r * 0.30f
                        val star = Path().apply {
                            moveTo(cx, cy - r)
                            lineTo(cx + ir, cy - ir)
                            lineTo(cx + r, cy)
                            lineTo(cx + ir, cy + ir)
                            lineTo(cx, cy + r)
                            lineTo(cx - ir, cy + ir)
                            lineTo(cx - r, cy)
                            lineTo(cx - ir, cy - ir)
                            close()
                        }
                        drawPath(path = star, color = Color.White)
                    }
                }
                Column {
                    Text(
                        text = tr("สร้างฟาร์มใหม่", "New Farm"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                    )
                    Text(
                        text = tr("เปิดเกมเพื่อเริ่มฟาร์มใหม่", "Start a farm"),
                        fontSize = 9.sp,
                        color = Color.White.copy(alpha = 0.96f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SavesSecondaryImportButton(
    palette: SavesPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(44.dp)
            .kpziPressClickable(onClick = onClick)
            .testTag("saves_import_btn"),
        shape = RoundedCornerShape(22.dp),
        color = palette.creamSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (palette.isDark) 0.16f else 0.90f)),
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(palette.skySoftBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = palette.skyIcon,
                    modifier = Modifier.size(15.dp),
                )
            }
            Column {
                Text(
                    text = tr("นำเข้าเซฟ", "Import Save"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                )
                Text(
                    text = tr("จากไฟล์ ZIP หรือโฟลเดอร์", "From ZIP or folder"),
                    fontSize = 9.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SavesStorageSummaryCard(
    saveCount: Int?,
    usedBytes: Long?,
    totalBytes: Long?,
    isSyncing: Boolean,
    palette: SavesPalette,
    onImportFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val syncAlpha by rememberSaveAnimation(
        initialValue = 1f,
        targetValue = 0.50f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "sync_pulse_alpha",
    )
    val progress = if (usedBytes != null && totalBytes != null) {
        (usedBytes.toDouble() / totalBytes).toFloat().coerceIn(0f, 1f)
    } else 0f
    val bytesLabel = listOfNotNull(usedBytes?.let(::formatMyModsSize), totalBytes?.let(::formatDeviceCapacity))
        .joinToString(" / ").ifEmpty { "—" }

    Surface(
        modifier = modifier.testTag("saves_storage_card"),
        shape = RoundedCornerShape(16.dp),
        color = palette.creamSurface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.85f)),
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.emeraldSoftBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Storage,
                    contentDescription = null,
                    tint = palette.emeraldIcon,
                    modifier = Modifier.size(16.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tr("พื้นที่เซฟเกม", "Save Storage") + (saveCount?.let { " ($it)" } ?: ""),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = "${tr("ใช้ไป", "Used")} $bytesLabel",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.lavenderSoftText,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(palette.progressTrack),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .alpha(if (isSyncing) syncAlpha else 1f)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(palette.lavenderPrimary, Color(0xFFA855F7), palette.sakuraPink),
                                ),
                            ),
                    )
                }
            }

            IconButton(
                onClick = onImportFolder,
                enabled = !isSyncing,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("saves_pick_folder"),
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(palette.amberSoftBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = tr("เลือกโฟลเดอร์เซฟเกม", "Pick save folder"),
                        tint = palette.amberIcon,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SaveFilterChipPill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    iconTint: Color,
    palette: SavesPalette,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .height(30.dp)
            .kpziPressClickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(50),
        color = if (selected) Color.Transparent else palette.creamSurface.copy(alpha = 0.88f),
        border = BorderStroke(
            1.dp,
            if (selected) Color.White.copy(alpha = 0.35f) else palette.border,
        ),
        shadowElevation = if (selected) 2.dp else 0.dp,
    ) {
        Row(
            modifier = Modifier
                .then(
                    if (selected) {
                        Modifier.background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFA855F7), palette.lavenderPrimary),
                            ),
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else iconTint,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) Color.White else palette.textPrimary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ViewModeToggleIcon(
    icon: ImageVector,
    selected: Boolean,
    contentDescription: String,
    palette: SavesPalette,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(25.dp)
            .clip(CircleShape)
            .background(
                if (selected) palette.lavenderPrimary else Color.Transparent,
            )
            .kpziPressClickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) Color.White else palette.textSecondary,
            modifier = Modifier.size(14.dp),
        )
    }
}
