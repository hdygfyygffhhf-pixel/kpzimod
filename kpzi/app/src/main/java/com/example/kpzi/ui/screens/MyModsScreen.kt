package com.example.kpzi.ui.screens

import androidx.compose.ui.graphics.Color

import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.material3.TextButton

import androidx.compose.ui.draw.clip

import androidx.compose.foundation.layout.width

import androidx.compose.material3.MaterialTheme

import androidx.compose.material.icons.rounded.Restore

import androidx.compose.material.icons.rounded.PhotoCamera

import androidx.compose.foundation.interaction.MutableInteractionSource

import androidx.compose.foundation.clickable

import android.os.Environment
import android.os.StatFs
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kpzi.data.local.ModCategorySettings
import com.example.kpzi.data.local.modCategoryKey
import com.example.kpzi.domain.model.InstalledMod
import com.example.kpzi.engine.installer.ModImage
import com.example.kpzi.ui.i18n.isEnglishLanguage
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.LocalKpziColors
import com.example.ui.theme.NotoSansThaiFontFamily
import java.util.Locale

@Composable
fun MyModsScreen(
    mods: List<InstalledMod>,
    onToggleMod: (String) -> Unit,
    onUninstallMod: (String) -> Unit,
    onImportZip: () -> Unit,
    onImportFolder: () -> Unit,
    modifier: Modifier = Modifier,
    totalDeviceStorageBytes: Long? = null,
    modImages: Map<String, ModImage> = emptyMap(),
    onPickModImage: (String) -> Unit = {},
    onResetModImage: (String) -> Unit = {},
    onSaveModImage: (String, String) -> Unit = { _, _ -> },
    onUninstallMods: ((List<InstalledMod>) -> Unit)? = null,
    onSetModsEnabled: (List<InstalledMod>, Boolean) -> Unit = { _, _ -> },
    removingMods: Boolean = false,
    changingModStates: Boolean = false,
    categorySettings: ModCategorySettings = ModCategorySettings(),
    onSetModCategory: (String, String?) -> Unit = { _, _ -> },
    onCreateModCategory: (String, String) -> Unit = { _, _ -> },
) {
    val ext = LocalKpziColors.current
    val palette = remember(ext.isDark) { myModsPalette(ext.isDark) }
    val isEnglish = isEnglishLanguage()

    var filterOption by rememberSaveable { mutableStateOf(MyModsFilterOption.ALL) }
    var sortOption by rememberSaveable { mutableStateOf(MyModsSortOption.LATEST) }
    var isGridView by rememberSaveable { mutableStateOf(false) }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selectedModIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var bulkStateConfirmation by remember { mutableStateOf<Boolean?>(null) }

    var inspectingMod by remember { mutableStateOf<InstalledMod?>(null) }
    var previewingMod by remember { mutableStateOf<InstalledMod?>(null) }
    var modPendingDelete by remember { mutableStateOf<InstalledMod?>(null) }
    var imageSheetFor by remember { mutableStateOf<InstalledMod?>(null) }
    var deleteSelectionOpen by rememberSaveable { mutableStateOf(false) }
    var initialRemoval by remember { mutableStateOf<InstalledMod?>(null) }
    var initialRemovalSelection by remember { mutableStateOf<List<InstalledMod>>(emptyList()) }
    var categoryFilterId by rememberSaveable { mutableStateOf<String?>(null) }
    var categoryFilterOpen by rememberSaveable { mutableStateOf(false) }
    var editingCategoryModId by rememberSaveable { mutableStateOf<String?>(null) }

    val effectiveCapacityBytes = remember(totalDeviceStorageBytes) {
        if (totalDeviceStorageBytes != null && totalDeviceStorageBytes > 0L) {
            totalDeviceStorageBytes
        } else {
            runCatching { StatFs(Environment.getDataDirectory().path).totalBytes }.getOrDefault(0L)
        }
    }
    val enabledCount by remember(mods) { derivedStateOf { mods.count { it.isEnabled } } }
    val disabledCount by remember(mods) { derivedStateOf { mods.count { !it.isEnabled } } }
    val enabledBytes by remember(mods) {
        derivedStateOf { mods.asSequence().filter { it.isEnabled }.sumOf { it.sizeBytes.coerceAtLeast(0L) } }
    }
    val disabledBytes by remember(mods) {
        derivedStateOf { mods.asSequence().filter { !it.isEnabled }.sumOf { it.sizeBytes.coerceAtLeast(0L) } }
    }
    val totalModBytes by remember(enabledBytes, disabledBytes) {
        derivedStateOf { enabledBytes + disabledBytes }
    }

    val coverAssignmentMap = remember(mods) { computeCoverAssignmentMap(mods) }

    val categories = remember(categorySettings.custom) { modCategoryOptions(categorySettings) }
    val categoriesById = remember(categories) { categories.associateBy { it.id } }
    val activeCategoryFilter = categoriesById[categoryFilterId]
    val assignedCategories = remember(mods, categoriesById, categorySettings.assignments) {
        mods.associate { mod ->
            val overrideId = categorySettings.assignments[modCategoryKey(mod.uniqueId)]
            mod.uniqueId to (categoriesById[overrideId] ?: detectModCategory(mod).option())
        }
    }
    val displayedMods = remember(mods, filterOption, sortOption, searchQuery, activeCategoryFilter, assignedCategories) {
        val queryTrimmed = searchQuery.trim()
        val filtered = mods.filter { mod ->
            val matchesFilter = when (filterOption) {
                MyModsFilterOption.ALL -> true
                MyModsFilterOption.ENABLED -> mod.isEnabled
                MyModsFilterOption.DISABLED -> !mod.isEnabled
            }
            val category = assignedCategories.getValue(mod.uniqueId)
            if (!matchesFilter || activeCategoryFilter != null && category.id != activeCategoryFilter.id) return@filter false
            if (queryTrimmed.isEmpty()) return@filter true
            mod.manifest.name.contains(queryTrimmed, ignoreCase = true) ||
                mod.uniqueId.contains(queryTrimmed, ignoreCase = true) ||
                mod.manifest.author.contains(queryTrimmed, ignoreCase = true) ||
                category.matches(queryTrimmed)
        }

        when (sortOption) {
            MyModsSortOption.LATEST -> filtered.sortedByDescending { it.installedAtMs }
            MyModsSortOption.NAME_AZ -> filtered.sortedBy { it.manifest.name.lowercase(Locale.ROOT) }
            MyModsSortOption.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
            MyModsSortOption.STATUS -> filtered.sortedWith(
                compareByDescending<InstalledMod> { it.isEnabled }
                    .thenBy { it.manifest.name.lowercase(Locale.ROOT) },
            )
        }
    }
    val selectedMods = remember(mods, selectedModIds) {
        mods.filter { it.uniqueId.lowercase(Locale.ROOT) in selectedModIds }
    }

    fun toggleSelectedMod(uniqueId: String) {
        val key = uniqueId.lowercase(Locale.ROOT)
        selectedModIds = if (key in selectedModIds) selectedModIds - key else selectedModIds + key
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        PixelArtFarmSilhouette(
            palette = palette,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(145.dp),
        )

        Column(modifier = Modifier.fillMaxSize()) {
            MyModsCompactHeader(
                palette = palette,
                isSearchOpen = isSearchOpen,
                onToggleSearch = {
                    isSearchOpen = !isSearchOpen
                    if (!isSearchOpen) searchQuery = ""
                },
                onImportZip = onImportZip,
                onImportFolder = onImportFolder,
            )

            AnimatedVisibility(
                visible = isSearchOpen || searchQuery.isNotEmpty(),
                enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(160)),
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = tr("ค้นหาชื่อมอด ผู้พัฒนา หรือหมวด...", "Search mod name, author, or category..."),
                            fontFamily = NotoSansThaiFontFamily,
                            fontSize = 12.sp,
                            color = palette.textSecondary,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = tr("ล้างคำค้นหา", "Clear search"),
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    },
                    textStyle = TextStyle(
                        fontFamily = NotoSansThaiFontFamily,
                        fontSize = 12.sp,
                        color = palette.textPrimary,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.surface,
                        unfocusedContainerColor = palette.surface,
                        focusedBorderColor = palette.primary,
                        unfocusedBorderColor = palette.border,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .testTag("mymods_search_input"),
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val gridColumns = remember(isGridView, maxWidth) {
                    when {
                        !isGridView -> 1
                        maxWidth >= 600.dp -> 3
                        else -> 2
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridColumns),
                    modifier = Modifier.fillMaxSize().testTag("mymods_content"),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 2.dp,
                        bottom = if (selectionMode) 112.dp else 20.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item(key = "top_section", span = { GridItemSpan(maxLineSpan) }) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            StardewGameBanner(
                                totalModsCount = mods.size,
                                palette = palette,
                            )
                            Spacer(Modifier.height(6.dp))
                            ModUsageStatsRow(
                                enabledCount = enabledCount,
                                enabledBytes = enabledBytes,
                                disabledCount = disabledCount,
                                disabledBytes = disabledBytes,
                                totalModBytes = totalModBytes,
                                deviceCapacityBytes = effectiveCapacityBytes,
                                palette = palette,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy((-8).dp)) {
                                ModFilterPillsRow(
                                    selected = filterOption,
                                    totalCount = mods.size,
                                    enabledCount = enabledCount,
                                    disabledCount = disabledCount,
                                    isEnglish = isEnglish,
                                    palette = palette,
                                    onSelect = { filterOption = it },
                                )
                                ModManagementToolbar(
                                    sortOption = sortOption,
                                    isGridView = isGridView,
                                    showSortMenu = showSortMenu,
                                    isEnglish = isEnglish,
                                    palette = palette,
                                    onOpenSortMenu = { showSortMenu = true },
                                    onDismissSortMenu = { showSortMenu = false },
                                    onSelectSort = {
                                        sortOption = it
                                        showSortMenu = false
                                    },
                                    onSetGridView = { isGridView = it },
                                )
                                if (mods.isNotEmpty() || activeCategoryFilter != null) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically) {
                                        ModCategoryFilterButton(activeCategoryFilter, palette, { categoryFilterOpen = true },
                                            modifier = Modifier.weight(1f, fill = false))
                                        if (onUninstallMods != null && mods.isNotEmpty() && !selectionMode) {
                                            TextButton(
                                                enabled = !removingMods && !changingModStates,
                                                onClick = { initialRemoval = null; deleteSelectionOpen = true },
                                                modifier = Modifier.testTag("mymods_remove_multiple"),
                                            ) {
                                                Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(16.dp), tint = palette.deleteRed)
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    if (removingMods) tr("กำลังลบมอด…", "Removing mods…") else tr("ลบหลายมอด", "Remove multiple"),
                                                    color = if (removingMods) palette.textSecondary else palette.deleteRed,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (displayedMods.isEmpty()) {
                        item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                            MyModsEmptyStateCard(
                                hasAnyMods = mods.isNotEmpty(),
                                searchQuery = searchQuery,
                                filterOption = filterOption,
                                categoryLabel = activeCategoryFilter?.label(isEnglish),
                                palette = palette,
                                onImportZip = onImportZip,
                                onResetFilters = {
                                    filterOption = MyModsFilterOption.ALL
                                    categoryFilterId = null
                                    searchQuery = ""
                                },
                            )
                        }
                    } else {
                        items(
                            items = displayedMods,
                            key = { "${it.uniqueId}_${it.folderName}" },
                        ) { mod ->
                            val assignedCoverId = coverAssignmentMap[mod.uniqueId.lowercase(Locale.ROOT)] ?: 0
                            if (isGridView) {
                                MyModGridItemCard(
                                    mod = mod,
                                    assignedCoverId = assignedCoverId,
                                    image = modImages[mod.uniqueId],
                                    palette = palette,
                                    onToggle = { onToggleMod(mod.uniqueId) },
                                    onRequestDelete = { if (!removingMods && !changingModStates) modPendingDelete = mod },
                                    onPickCover = { imageSheetFor = mod },
                                    onPreviewCover = { previewingMod = mod },
                                    selectionMode = selectionMode,
                                    selected = mod.uniqueId.lowercase(Locale.ROOT) in selectedModIds,
                                    selectionBusy = removingMods || changingModStates,
                                    onToggleSelection = { toggleSelectedMod(mod.uniqueId) },
                                    onLongPress = {
                                        selectionMode = true
                                        selectedModIds = selectedModIds + mod.uniqueId.lowercase(Locale.ROOT)
                                    },
                                    onInspect = { inspectingMod = mod },
                                    category = assignedCategories.getValue(mod.uniqueId),
                                    onEditCategory = { editingCategoryModId = mod.uniqueId },
                                    modifier = Modifier.animateItem(),
                                )
                            } else {
                                MyModListItemCard(
                                    mod = mod,
                                    allMods = mods,
                                    assignedCoverId = assignedCoverId,
                                    image = modImages[mod.uniqueId],
                                    palette = palette,
                                    onToggle = { onToggleMod(mod.uniqueId) },
                                    onRequestDelete = { if (!removingMods && !changingModStates) modPendingDelete = mod },
                                    onPickCover = { imageSheetFor = mod },
                                    onPreviewCover = { previewingMod = mod },
                                    selectionMode = selectionMode,
                                    selected = mod.uniqueId.lowercase(Locale.ROOT) in selectedModIds,
                                    selectionBusy = removingMods || changingModStates,
                                    onToggleSelection = { toggleSelectedMod(mod.uniqueId) },
                                    onLongPress = {
                                        selectionMode = true
                                        selectedModIds = selectedModIds + mod.uniqueId.lowercase(Locale.ROOT)
                                    },
                                    onInspect = { inspectingMod = mod },
                                    category = assignedCategories.getValue(mod.uniqueId),
                                    onEditCategory = { editingCategoryModId = mod.uniqueId },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectionMode) {
            val allVisibleSelected = displayedMods.isNotEmpty() &&
                displayedMods.all { it.uniqueId.lowercase(Locale.ROOT) in selectedModIds }
            MyModsSelectionBar(
                selectedCount = selectedMods.size,
                allVisibleSelected = allVisibleSelected,
                busy = removingMods || changingModStates,
                palette = palette,
                onSelectVisible = {
                    val visibleIds = displayedMods.map { it.uniqueId.lowercase(Locale.ROOT) }.toSet()
                    selectedModIds = if (allVisibleSelected) selectedModIds - visibleIds else selectedModIds + visibleIds
                },
                onEnable = { bulkStateConfirmation = true },
                onDisable = { bulkStateConfirmation = false },
                onDelete = {
                    initialRemoval = null
                    initialRemovalSelection = selectedMods
                    deleteSelectionOpen = true
                },
                onClose = {
                    selectionMode = false
                    selectedModIds = emptySet()
                },
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 10.dp, vertical = 10.dp),
            )
        }
    }

    if (categoryFilterOpen) {
        ModCategoryChooser(categories, selected = activeCategoryFilter?.id, palette = palette,
            onClose = { categoryFilterOpen = false },
            onSelect = { categoryFilterId = it; categoryFilterOpen = false },
        )
    }

    mods.firstOrNull { it.uniqueId == editingCategoryModId }?.let { mod ->
        ModCategoryChooser(
            options = categories,
            selected = categorySettings.assignments[modCategoryKey(mod.uniqueId)],
            palette = palette,
            onClose = { editingCategoryModId = null },
            onSelect = { category -> onSetModCategory(mod.uniqueId, category); editingCategoryModId = null },
            modName = mod.manifest.name,
            onCreate = { label -> onCreateModCategory(mod.uniqueId, label); editingCategoryModId = null },
        )
    }

    if (deleteSelectionOpen && onUninstallMods != null) {
        ModRemovalSelection(mods, initialRemoval, palette, initialSelection = initialRemovalSelection,
            onDismiss = { deleteSelectionOpen = false; initialRemoval = null; initialRemovalSelection = emptyList() },
            onRemove = { selected ->
                deleteSelectionOpen = false
                initialRemoval = null
                initialRemovalSelection = emptyList()
                selectionMode = false
                selectedModIds = emptySet()
                onUninstallMods(selected)
            },
        )
    }

    bulkStateConfirmation?.let { enable ->
        BulkModStateConfirmationDialog(
            selected = selectedMods,
            enable = enable,
            palette = palette,
            onDismiss = { bulkStateConfirmation = null },
            onConfirm = {
                bulkStateConfirmation = null
                selectionMode = false
                selectedModIds = emptySet()
                onSetModsEnabled(selectedMods, enable)
            },
        )
    }

    modPendingDelete?.let { target ->
        val dependents = remember(target.uniqueId, mods) { findDependentMods(target, mods) }
        DeleteModConfirmationDialog(
            mod = target,
            dependentMods = dependents,
            palette = palette,
            onDismiss = { modPendingDelete = null },
            onSelectMultiple = if (onUninstallMods != null && mods.size > 1 && !removingMods && !changingModStates) {
                {
                    modPendingDelete = null
                    initialRemoval = target
                    initialRemovalSelection = emptyList()
                    deleteSelectionOpen = true
                }
            } else null,
            onConfirmDelete = {
                if (onUninstallMods != null) onUninstallMods(listOf(target)) else onUninstallMod(target.uniqueId)
                modPendingDelete = null
                if (inspectingMod?.uniqueId == target.uniqueId) {
                    inspectingMod = null
                }
            },
        )
    }

    inspectingMod?.let { mod ->
        val assignedCoverId = coverAssignmentMap[mod.uniqueId.lowercase(Locale.ROOT)] ?: 0
        InspectModDetailDialog(
            mod = mod,
            assignedCoverId = assignedCoverId,
            image = modImages[mod.uniqueId],
            palette = palette,
            onPickCover = { imageSheetFor = mod },
            onPreviewCover = { previewingMod = mod },
            onResetCustomCover = { onResetModImage(mod.uniqueId) },
            onRequestDelete = {
                inspectingMod = null
                if (!removingMods) modPendingDelete = mod
            },
            onDismiss = { inspectingMod = null },
        )
    }
    previewingMod?.let { mod ->
        ModCoverPreviewDialog(
            mod = mod,
            assignedCoverId = coverAssignmentMap[mod.uniqueId.lowercase(Locale.ROOT)] ?: 0,
            image = modImages[mod.uniqueId],
            palette = palette,
            onSave = {
                val image = modImages[mod.uniqueId]
                if (image != null) {
                    val extension = image.file.extension.takeIf { it.isNotBlank() } ?: "webp"
                    val safeName = mod.manifest.name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                        .trim().take(60).ifBlank { "mod-image" }
                    previewingMod = null
                    onSaveModImage(mod.uniqueId, "$safeName.$extension")
                }
            },
            onChange = { previewingMod = null; imageSheetFor = mod },
            onDismiss = { previewingMod = null },
        )
    }
    imageSheetFor?.let { mod ->
        ModImageSheet(
            modName = mod.manifest.name,
            hasCustom = modImages[mod.uniqueId]?.custom == true,
            onPick = { imageSheetFor = null; onPickModImage(mod.uniqueId) },
            onReset = { imageSheetFor = null; onResetModImage(mod.uniqueId) },
            onDismiss = { imageSheetFor = null },
        )
    }

}

/** Bottom sheet for changing a mod's picture. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ModImageSheet(modName: String, hasCustom: Boolean, onPick: () -> Unit, onReset: () -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        ModImageSheetContent(modName, hasCustom, onPick, onReset, onDismiss)
    }
}

@Composable
fun ModImageSheetContent(modName: String, hasCustom: Boolean, onPick: () -> Unit, onReset: () -> Unit, onCancel: () -> Unit) {
    val ext = LocalKpziColors.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(tr("รูปของมอด", "Mod Cover"), style = MaterialTheme.typography.titleMedium)
        Text(modName, style = MaterialTheme.typography.bodySmall, color = ext.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        SheetRow(Icons.Rounded.PhotoCamera, tr("เลือกรูปจากเครื่อง", "Choose an image"), MaterialTheme.colorScheme.primary, "mod_image_pick", onPick)
        if (hasCustom) SheetRow(Icons.Rounded.Restore, tr("ใช้รูปเริ่มต้น", "Reset cover"), MaterialTheme.colorScheme.onSurface, "mod_image_reset", onReset)
        SheetRow(Icons.Rounded.Close, tr("ยกเลิก", "Cancel"), ext.mutedText, "mod_image_cancel", onCancel)
    }
}

@Composable
private fun SheetRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: Color, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
    }
}
