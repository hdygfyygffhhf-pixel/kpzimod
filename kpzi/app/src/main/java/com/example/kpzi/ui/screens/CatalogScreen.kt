package com.example.kpzi.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.kpzi.CatalogUiState
import com.example.kpzi.domain.model.ApiQuotaState
import com.example.kpzi.domain.model.ModCategory
import com.example.kpzi.domain.model.NexusModSummary
import com.example.kpzi.domain.model.RateLimitStatus
import com.example.kpzi.ui.components.StatusPill
import com.example.kpzi.ui.i18n.isEnglishLanguage
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.LocalKpziColors
import com.example.ui.theme.NotoSansThaiFontFamily

@Composable
fun CatalogScreen(
    state: CatalogUiState,
    quotaState: ApiQuotaState,
    onQueryChange: (String) -> Unit,
    onCategorySelect: (ModCategory) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onOpenAccount: () -> Unit,
    onModClick: (Long) -> Unit,
    onModDownloadClick: (NexusModSummary) -> Unit,
    modifier: Modifier = Modifier,
    favoriteModIds: Set<Long> = emptySet(),
    cachedMods: List<NexusModSummary> = emptyList(),
    onToggleFavoriteMod: ((NexusModSummary) -> Unit)? = null,
    initialTranslateAll: Boolean = false,
    onTranslateAllChanged: ((Boolean) -> Unit)? = null,
    onModOpenWithTranslation: ((Long, Boolean) -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    val ext = LocalKpziColors.current
    val palette = remember(ext.isDark) { catalogPalette(ext.isDark) }
    val bgColor by animateColorAsState(palette.background, tween(240), label = "catalog_bg_anim")
    val isEnglish = isEnglishLanguage()

    var searchText by rememberSaveable { mutableStateOf(state.query) }
    var scopeMode by rememberSaveable { mutableStateOf(CatalogScopeMode.ALL) }
    var sortOption by rememberSaveable { mutableStateOf(CatalogSortOption.DEFAULT) }
    var showSortMenu by remember { mutableStateOf(false) }
    var translateAllToThai by rememberSaveable { mutableStateOf(initialTranslateAll) }
    val perModTranslateOverrides = remember { mutableStateMapOf<Long, Boolean>() }

    LaunchedEffect(initialTranslateAll) {
        translateAllToThai = initialTranslateAll
    }

    LaunchedEffect(state.query) {
        if (state.query != searchText && state.query.isBlank() && searchText.isNotBlank()) {
            searchText = ""
        }
    }

    val displayedItems = remember(
        scopeMode,
        state.items,
        cachedMods,
        favoriteModIds,
        searchText,
        state.selectedCategory,
        sortOption,
    ) {
        if (scopeMode == CatalogScopeMode.FAVORITES) {
            filterFavoriteCatalogMods(
                liveItems = state.items,
                cachedItems = cachedMods,
                favoriteModIds = favoriteModIds,
                query = searchText,
                category = state.selectedCategory,
                sortOption = sortOption,
            )
        } else {
            sortCatalogMods(state.items, sortOption)
        }
    }

    val spotlightItems = remember(scopeMode, displayedItems, searchText) {
        if (scopeMode == CatalogScopeMode.ALL && searchText.isBlank() && displayedItems.size >= 3) {
            displayedItems.take(5)
        } else {
            emptyList()
        }
    }

    val listState = rememberLazyListState()
    val shouldLoadMore by remember(
        scopeMode,
        displayedItems.size,
        state.hasMore,
        state.isLoadingMore,
        state.isLoading,
    ) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            scopeMode == CatalogScopeMode.ALL &&
                state.hasMore && !state.isLoadingMore && !state.isLoading &&
                displayedItems.isNotEmpty() && lastVisible >= displayedItems.size - 4
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    fun isModTranslated(modId: Long): Boolean =
        perModTranslateOverrides[modId] ?: translateAllToThai

    fun openModDetail(modId: Long) {
        val translated = isModTranslated(modId)
        if (onModOpenWithTranslation != null) {
            onModOpenWithTranslation(modId, translated)
        } else {
            onModClick(modId)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        // Subtle top atmospheric glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(palette.headerGlowTop, palette.background),
                    ),
                ),
        )

        CatalogHorizonSilhouette(
            palette = palette,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(145.dp),
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Clean Editorial Header + Global Thai Translate & Account/Quota
            DiscoverHeader(
                palette = palette,
                quotaState = quotaState,
                translateAllToThai = translateAllToThai,
                isLoading = state.isLoading,
                isEnglish = isEnglish,
                onToggleTranslateAll = {
                    val next = !translateAllToThai
                    translateAllToThai = next
                    perModTranslateOverrides.clear()
                    onTranslateAllChanged?.invoke(next)
                },
                onRefresh = onRefresh,
                onOpenAccount = onOpenAccount,
                onBack = onBack,
            )

            // 2. Rounded Search Input
            OutlinedTextField(
                value = searchText,
                onValueChange = {
                    searchText = it
                    onQueryChange(it)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .testTag("catalog_search_input"),
                textStyle = TextStyle(
                    fontFamily = NotoSansThaiFontFamily,
                    fontSize = 14.sp,
                    color = palette.textPrimary,
                ),
                placeholder = {
                    Text(
                        text = if (scopeMode == CatalogScopeMode.FAVORITES) {
                            tr(
                                "ค้นหาในรายการโปรด (ชื่อมอด, ผู้สร้าง, ID)...",
                                "Search favorites (name, author, ID)...",
                            )
                        } else {
                            tr(
                                "ค้นหาชื่อมอด, Mod ID หรือวางลิงก์ Nexus...",
                                "Search mod name, Mod ID, or Nexus URL...",
                            )
                        },
                        fontFamily = NotoSansThaiFontFamily,
                        fontSize = 13.5.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = {
                    if (searchText.isNotEmpty()) {
                        IconButton(onClick = {
                            searchText = ""
                            onQueryChange("")
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Cancel,
                                contentDescription = tr("ล้างคำค้นหา", "Clear search"),
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface,
                    focusedBorderColor = palette.primary,
                    unfocusedBorderColor = palette.border,
                    cursorColor = palette.primary,
                ),
            )

            Spacer(Modifier.height(10.dp))

            // 3. Scope Switcher: All Mods vs Favorites (Hearted)
            DiscoverScopeBar(
                scopeMode = scopeMode,
                favoriteCount = favoriteModIds.size,
                palette = palette,
                onSelectScope = { scopeMode = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
            )

            // 4. Category Filter Chips with distinct colors & icons
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(ModCategory.entries) { category ->
                    val selected = state.selectedCategory == category
                    val meta = remember(category, palette) { catalogCategoryMeta(category, palette) }
                    FilterChip(
                        selected = selected,
                        onClick = { onCategorySelect(category) },
                        leadingIcon = {
                            Icon(
                                imageVector = meta.icon,
                                contentDescription = null,
                                tint = if (selected) Color.White else meta.accentColor,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = {
                            Text(
                                text = category.label(isEnglish),
                                fontFamily = NotoSansThaiFontFamily,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 12.5.sp,
                            )
                        },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = meta.accentColor,
                            selectedLabelColor = Color.White,
                            containerColor = palette.surface,
                            labelColor = palette.textPrimary,
                        ),
                        border = BorderStroke(
                            width = 0.9.dp,
                            color = if (selected) meta.accentColor else palette.border,
                        ),
                    )
                }
            }

            // 5. Offline Cache Banner (All mode only)
            if (scopeMode == CatalogScopeMode.ALL && state.isOfflineCache && displayedItems.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = palette.amberSoft,
                    border = BorderStroke(0.8.dp, palette.amber.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = palette.amber,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = tr(
                                    "แสดงข้อมูลแคชออฟไลน์ (${displayedItems.size} รายการ)",
                                    "Showing offline cache (${displayedItems.size} items)",
                                ),
                                fontFamily = NotoSansThaiFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.amber,
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = tr("ลองโหลดใหม่", "Retry"),
                                tint = palette.amber,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }

            // 6. Main Content Area
            if (scopeMode == CatalogScopeMode.ALL && state.isLoading && displayedItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = palette.primary)
                        Text(
                            text = tr("กำลังโหลดรายการมอดจาก Nexus Mods...", "Loading mods from Nexus Mods..."),
                            fontFamily = NotoSansThaiFontFamily,
                            fontSize = 13.5.sp,
                            color = palette.textSecondary,
                        )
                    }
                }
            } else if (displayedItems.isEmpty()) {
                DiscoverEmptyState(
                    scopeMode = scopeMode,
                    hasActiveFilters = searchText.isNotBlank() || state.selectedCategory != ModCategory.ALL,
                    errorMessage = if (scopeMode == CatalogScopeMode.ALL) state.errorMessage else null,
                    palette = palette,
                    onResetFilters = {
                        searchText = ""
                        onQueryChange("")
                        onCategorySelect(ModCategory.ALL)
                    },
                    onBrowseAll = {
                        scopeMode = CatalogScopeMode.ALL
                        searchText = ""
                        onQueryChange("")
                        onCategorySelect(ModCategory.ALL)
                    },
                    onRefresh = onRefresh,
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("catalog_mod_list"),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Featured Spotlight Carousel (All mode)
                    if (spotlightItems.isNotEmpty()) {
                        item(key = "catalog_spotlight") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = palette.amber,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = tr("มอดเด่นแนะนำ", "Featured Spotlight"),
                                            fontFamily = NotoSansThaiFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.5.sp,
                                            color = palette.textPrimary,
                                        )
                                    }
                                    StatusPill(
                                        text = state.selectedCategory.label(isEnglish),
                                        containerColor = palette.primarySoft,
                                        contentColor = palette.primarySoftText,
                                    )
                                }
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                                ) {
                                    items(spotlightItems, key = { "spot_${it.modId}" }) { mod ->
                                        DiscoverSpotlightCard(
                                            mod = mod,
                                            palette = palette,
                                            isFavorite = mod.modId in favoriteModIds,
                                            isThaiTranslated = isModTranslated(mod.modId),
                                            isEnglish = isEnglish,
                                            onToggleFavorite = { onToggleFavoriteMod?.invoke(mod) },
                                            onModClick = { openModDetail(mod.modId) },
                                            onDownloadClick = { onModDownloadClick(mod) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Sort & Count Toolbar
                    item(key = "catalog_toolbar") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (scopeMode == CatalogScopeMode.FAVORITES) {
                                        tr(
                                            "มอดที่กดหัวใจไว้ (${displayedItems.size})",
                                            "Favorite Mods (${displayedItems.size})",
                                        )
                                    } else {
                                        tr(
                                            "รายการมอดทั้งหมด (${displayedItems.size})",
                                            "All Mods (${displayedItems.size})",
                                        )
                                    },
                                    fontFamily = NotoSansThaiFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = palette.textPrimary,
                                )
                                if (translateAllToThai) {
                                    Text(
                                        text = tr(
                                            "โหมดแปลไทยเปิดอยู่ • แตะปุ่มในแต่ละการ์ดเพื่อสลับต้นฉบับได้",
                                            "Thai translation active • Tap any card to compare original",
                                        ),
                                        fontFamily = NotoSansThaiFontFamily,
                                        fontSize = 11.sp,
                                        color = palette.teal,
                                    )
                                }
                            }

                            Box {
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .defaultMinSize(minHeight = 40.dp)
                                        .testTag("catalog_sort_button")
                                        .clickable { showSortMenu = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.surface,
                                    border = BorderStroke(0.9.dp, palette.border),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                                            contentDescription = tr("จัดเรียงมอด", "Sort mods"),
                                            tint = palette.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = sortOption.label(isEnglish),
                                            fontFamily = NotoSansThaiFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false },
                                    containerColor = palette.surface,
                                ) {
                                    CatalogSortOption.entries.forEach { option ->
                                        val isSelected = option == sortOption
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = option.label(isEnglish),
                                                    fontFamily = NotoSansThaiFontFamily,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isSelected) palette.primary else palette.textPrimary,
                                                )
                                            },
                                            trailingIcon = {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = palette.primary,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            },
                                            onClick = {
                                                sortOption = option
                                                showSortMenu = false
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Complete Detailed Mod Cards with Heart Toggle
                    items(displayedItems, key = { it.modId }) { mod ->
                        val cardTranslated = isModTranslated(mod.modId)
                        DiscoverModCard(
                            mod = mod,
                            palette = palette,
                            isFavorite = mod.modId in favoriteModIds,
                            isThaiTranslated = cardTranslated,
                            isEnglish = isEnglish,
                            onToggleFavorite = { onToggleFavoriteMod?.invoke(mod) },
                            onToggleCardTranslate = {
                                perModTranslateOverrides[mod.modId] = !cardTranslated
                            },
                            onModClick = { openModDetail(mod.modId) },
                            onDownloadClick = { onModDownloadClick(mod) },
                        )
                    }

                    if (scopeMode == CatalogScopeMode.ALL && state.isLoadingMore) {
                        item(key = "catalog_loading_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = palette.primary,
                                    modifier = Modifier.size(26.dp),
                                    strokeWidth = 2.4.dp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverScopeBar(
    scopeMode: CatalogScopeMode,
    favoriteCount: Int,
    palette: CatalogPalette,
    onSelectScope: (CatalogScopeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(15.dp),
        color = palette.surfaceSubtle,
        border = BorderStroke(0.9.dp, palette.border),
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val allSelected = scopeMode == CatalogScopeMode.ALL
            val favSelected = scopeMode == CatalogScopeMode.FAVORITES

            val allBg by animateColorAsState(
                targetValue = if (allSelected) palette.surface else Color.Transparent,
                animationSpec = tween(180),
                label = "scope_all_bg",
            )
            val favBg by animateColorAsState(
                targetValue = if (favSelected) palette.surface else Color.Transparent,
                animationSpec = tween(180),
                label = "scope_fav_bg",
            )

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minHeight = 40.dp)
                    .testTag("catalog_scope_all")
                    .clickable { onSelectScope(CatalogScopeMode.ALL) },
                shape = RoundedCornerShape(11.dp),
                color = allBg,
                shadowElevation = if (allSelected) 1.5.dp else 0.dp,
                border = if (allSelected) BorderStroke(0.8.dp, palette.primary.copy(alpha = 0.45f)) else null,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = null,
                        tint = if (allSelected) palette.primary else palette.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = tr("มอดทั้งหมด", "All Mods"),
                        fontFamily = NotoSansThaiFontFamily,
                        fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp,
                        color = if (allSelected) palette.textPrimary else palette.textSecondary,
                        maxLines = 1,
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minHeight = 40.dp)
                    .testTag("catalog_scope_favorites")
                    .clickable { onSelectScope(CatalogScopeMode.FAVORITES) },
                shape = RoundedCornerShape(11.dp),
                color = favBg,
                shadowElevation = if (favSelected) 1.5.dp else 0.dp,
                border = if (favSelected) BorderStroke(0.8.dp, palette.rose.copy(alpha = 0.55f)) else null,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (favSelected || favoriteCount > 0) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (favSelected || favoriteCount > 0) palette.rose else palette.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (favoriteCount > 0) {
                            tr("รายการโปรด ($favoriteCount)", "Favorites ($favoriteCount)")
                        } else {
                            tr("รายการโปรด", "Favorites")
                        },
                        fontFamily = NotoSansThaiFontFamily,
                        fontWeight = if (favSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp,
                        color = if (favSelected) palette.rose else palette.textSecondary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverEmptyState(
    scopeMode: CatalogScopeMode,
    hasActiveFilters: Boolean,
    errorMessage: String?,
    palette: CatalogPalette,
    onResetFilters: () -> Unit,
    onBrowseAll: () -> Unit,
    onRefresh: () -> Unit,
) {
    val isFavMode = scopeMode == CatalogScopeMode.FAVORITES
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isFavMode && !hasActiveFilters) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(palette.roseSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = palette.rose,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Text(
                        text = tr("ยังไม่มีมอดในรายการโปรด", "No Favorite Mods Yet"),
                        fontFamily = NotoSansThaiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = tr(
                            "กดปุ่มหัวใจบนการ์ดมอดที่ถูกใจ เพื่อบันทึกไว้ค้นหาง่ายๆ ได้ทุกเวลา",
                            "Tap the heart button on any mod card to save it here for quick access anytime.",
                        ),
                        fontFamily = NotoSansThaiFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = onBrowseAll,
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = Color.White,
                        ),
                    ) {
                        Text(tr("เลือกชมมอดทั้งหมด", "Browse All Mods"))
                    }
                } else {
                    Image(
                        painter = painterResource(R.drawable.img_mascot_chick),
                        contentDescription = null,
                        modifier = Modifier
                            .size(82.dp)
                            .clip(RoundedCornerShape(22.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Text(
                        text = tr("ไม่พบมอดที่ตรงกับเงื่อนไข", "No matching mods found"),
                        fontFamily = NotoSansThaiFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center,
                    )
                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage,
                            fontFamily = NotoSansThaiFontFamily,
                            fontSize = 12.5.sp,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (hasActiveFilters) {
                            OutlinedButton(
                                onClick = onResetFilters,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, palette.border),
                            ) {
                                Text(tr("ล้างตัวกรอง", "Reset Filters"), color = palette.textPrimary)
                            }
                        }
                        if (!isFavMode) {
                            Button(
                                onClick = onRefresh,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = Color.White,
                                ),
                            ) {
                                Text(tr("ลองค้นหาอีกครั้ง", "Search Again"))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverHeader(
    palette: CatalogPalette,
    quotaState: ApiQuotaState,
    translateAllToThai: Boolean,
    isLoading: Boolean,
    isEnglish: Boolean,
    onToggleTranslateAll: () -> Unit,
    onRefresh: () -> Unit,
    onOpenAccount: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val translateBg by animateColorAsState(
        targetValue = if (translateAllToThai) palette.teal else palette.surface,
        animationSpec = tween(200),
        label = "hdr_tr_bg",
    )
    val translateFg by animateColorAsState(
        targetValue = if (translateAllToThai) Color.White else palette.primary,
        animationSpec = tween(200),
        label = "hdr_tr_fg",
    )
    val quotaDotColor = when (quotaState.status) {
        RateLimitStatus.HEALTHY -> palette.emerald
        RateLimitStatus.LOW -> palette.amber
        RateLimitStatus.EXHAUSTED, RateLimitStatus.RATE_LIMITED -> palette.rose
        RateLimitStatus.UNAVAILABLE -> palette.textSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .testTag("catalog_back_button")
                    .clickable(onClick = onBack),
                shape = RoundedCornerShape(12.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = tr("ย้อนกลับ", "Back"),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tr("ค้นพบมอด", "Discover Mods"),
                fontFamily = NotoSansThaiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Nexus Mods • Stardew Valley",
                fontFamily = NotoSansThaiFontFamily,
                fontSize = 11.5.sp,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minHeight = 40.dp)
                    .testTag("catalog_translate_all_button")
                    .clickable(onClick = onToggleTranslateAll),
                shape = RoundedCornerShape(12.dp),
                color = translateBg,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (translateAllToThai) palette.teal else palette.border,
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Translate,
                        contentDescription = tr("แปลทั้งหมดเป็นภาษาไทย", "Translate all to Thai"),
                        tint = translateFg,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (translateAllToThai) tr("ไทย ON", "TH ON") else tr("แปลไทย", "Translate"),
                        fontFamily = NotoSansThaiFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = translateFg,
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .testTag("catalog_refresh_button")
                    .clickable(enabled = !isLoading, onClick = onRefresh),
                shape = RoundedCornerShape(12.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = palette.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = tr("รีเฟรชรายการมอด", "Refresh mod catalog"),
                            tint = palette.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minHeight = 40.dp)
                    .testTag("catalog_account_button")
                    .clickable(onClick = onOpenAccount),
                shape = RoundedCornerShape(12.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(quotaDotColor),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = tr("บัญชี Nexus Mods และโควตา API", "Nexus Mods Account & API Quota"),
                        tint = palette.amber,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
