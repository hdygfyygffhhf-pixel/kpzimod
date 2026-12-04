package com.example.kpzi.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kpzi.domain.model.ModCategory
import com.example.kpzi.domain.model.NexusModSummary
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.NotoSansThaiFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class CatalogPalette(
    val isDark: Boolean,
    val primary: Color,
    val primarySoft: Color,
    val primarySoftText: Color,
    val background: Color,
    val headerGlowTop: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val surfaceElevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val sky: Color,
    val skySoft: Color,
    val emerald: Color,
    val emeraldSoft: Color,
    val amber: Color,
    val amberSoft: Color,
    val rose: Color,
    val roseSoft: Color,
    val violet: Color,
    val violetSoft: Color,
    val teal: Color,
    val tealSoft: Color,
    val hillBack: Color,
    val hillFront: Color,
)

internal fun catalogPalette(isDark: Boolean): CatalogPalette = if (isDark) {
    CatalogPalette(
        isDark = true,
        primary = Color(0xFF9F67FF),
        primarySoft = Color(0xFF281E42),
        primarySoftText = Color(0xFFD7C6FF),
        background = Color(0xFF13111B),
        headerGlowTop = Color(0xFF231B38),
        surface = Color(0xFF1D1929),
        surfaceSubtle = Color(0xFF252035),
        surfaceElevated = Color(0xFF2C2540),
        border = Color(0xFF372E52),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFD2CCE3),
        sky = Color(0xFF38BDF8),
        skySoft = Color(0xFF142E46),
        emerald = Color(0xFF34D399),
        emeraldSoft = Color(0xFF123228),
        amber = Color(0xFFFBBF24),
        amberSoft = Color(0xFF382913),
        rose = Color(0xFFFB7185),
        roseSoft = Color(0xFF3E1826),
        violet = Color(0xFFA78BFA),
        violetSoft = Color(0xFF2A2048),
        teal = Color(0xFF2DD4BF),
        tealSoft = Color(0xFF113134),
        hillBack = Color(0xFF221C35).copy(alpha = 0.68f),
        hillFront = Color(0xFF31274D).copy(alpha = 0.82f),
    )
} else {
    CatalogPalette(
        isDark = false,
        primary = Color(0xFF7C3AED),
        primarySoft = Color(0xFFF1EBFE),
        primarySoftText = Color(0xFF6D28D9),
        background = Color(0xFFF8F7FC),
        headerGlowTop = Color(0xFFEDE4FE),
        surface = Color(0xFFFFFFFF),
        surfaceSubtle = Color(0xFFF3F0FA),
        surfaceElevated = Color(0xFFFAF8FE),
        border = Color(0xFFE7E2F3),
        textPrimary = Color(0xFF18181B),
        textSecondary = Color(0xFF71717A),
        sky = Color(0xFF0284C7),
        skySoft = Color(0xFFE0F2FE),
        emerald = Color(0xFF059669),
        emeraldSoft = Color(0xFFD1FAE5),
        amber = Color(0xFFD97706),
        amberSoft = Color(0xFFFEF3C7),
        rose = Color(0xFFE11D48),
        roseSoft = Color(0xFFFFE4E8),
        violet = Color(0xFF7C3AED),
        violetSoft = Color(0xFFEDE9FE),
        teal = Color(0xFF0D9488),
        tealSoft = Color(0xFFCCFBF1),
        hillBack = Color(0xFFEDE8FA).copy(alpha = 0.85f),
        hillFront = Color(0xFFD8CEFA).copy(alpha = 0.88f),
    )
}

enum class CatalogScopeMode {
    ALL,
    FAVORITES,
}

enum class CatalogSortOption(val labelTh: String, val labelEn: String) {
    DEFAULT("แนะนำ", "Featured"),
    DOWNLOADS_DESC("ยอดดาวน์โหลดสูงสุด", "Most Downloaded"),
    ENDORSEMENTS_DESC("ถูกใจสูงสุด", "Most Endorsed"),
    UPDATED_DESC("อัปเดตล่าสุด", "Recently Updated"),
    NAME_AZ("ชื่อ A–Z", "Name A–Z"),
    ;

    fun label(isEnglish: Boolean): String = if (isEnglish) labelEn else labelTh
}

fun sortCatalogMods(
    mods: List<NexusModSummary>,
    sortOption: CatalogSortOption,
): List<NexusModSummary> = when (sortOption) {
    CatalogSortOption.DEFAULT -> mods
    CatalogSortOption.DOWNLOADS_DESC -> mods.sortedByDescending { it.downloads }
    CatalogSortOption.ENDORSEMENTS_DESC -> mods.sortedByDescending { it.endorsements }
    CatalogSortOption.UPDATED_DESC -> mods.sortedByDescending { it.updatedEpochSec }
    CatalogSortOption.NAME_AZ -> mods.sortedBy { it.name.lowercase(Locale.ROOT) }
}

fun filterFavoriteCatalogMods(
    liveItems: List<NexusModSummary>,
    cachedItems: List<NexusModSummary>,
    favoriteModIds: Set<Long>,
    query: String,
    category: ModCategory,
    sortOption: CatalogSortOption,
): List<NexusModSummary> {
    if (favoriteModIds.isEmpty()) return emptyList()
    val mergedById = LinkedHashMap<Long, NexusModSummary>()
    liveItems.forEach { if (it.modId in favoriteModIds) mergedById[it.modId] = it }
    cachedItems.forEach { if (it.modId in favoriteModIds && !mergedById.containsKey(it.modId)) mergedById[it.modId] = it }

    val trimmedQuery = query.trim().lowercase(Locale.ROOT)
    val keyword = category.queryKeyword?.lowercase(Locale.ROOT)
    val filtered = mergedById.values.filter { mod ->
        val matchesQuery = trimmedQuery.isEmpty() ||
            mod.name.lowercase(Locale.ROOT).contains(trimmedQuery) ||
            mod.author.lowercase(Locale.ROOT).contains(trimmedQuery) ||
            mod.summary.lowercase(Locale.ROOT).contains(trimmedQuery) ||
            mod.categoryName.lowercase(Locale.ROOT).contains(trimmedQuery) ||
            mod.modId.toString() == trimmedQuery
        val matchesCategory = keyword == null ||
            mod.name.lowercase(Locale.ROOT).contains(keyword) ||
            mod.summary.lowercase(Locale.ROOT).contains(keyword) ||
            mod.categoryName.lowercase(Locale.ROOT).contains(keyword)
        matchesQuery && matchesCategory
    }
    return sortCatalogMods(filtered, sortOption)
}

internal data class CategoryStyleMeta(
    val icon: ImageVector,
    val accentColor: Color,
    val softContainer: Color,
)

internal fun catalogCategoryMeta(
    category: ModCategory,
    palette: CatalogPalette,
): CategoryStyleMeta = when (category) {
    ModCategory.ALL -> CategoryStyleMeta(Icons.Rounded.Explore, palette.primary, palette.primarySoft)
    ModCategory.POPULAR -> CategoryStyleMeta(Icons.Rounded.LocalFireDepartment, palette.rose, palette.roseSoft)
    ModCategory.NEW -> CategoryStyleMeta(Icons.Rounded.AutoAwesome, palette.amber, palette.amberSoft)
    ModCategory.RECENTLY_UPDATED -> CategoryStyleMeta(Icons.Rounded.Update, palette.teal, palette.tealSoft)
    ModCategory.GRAPHICS -> CategoryStyleMeta(Icons.Rounded.Palette, palette.violet, palette.violetSoft)
    ModCategory.GAMEPLAY -> CategoryStyleMeta(Icons.Rounded.SportsEsports, palette.emerald, palette.emeraldSoft)
    ModCategory.CHARACTERS -> CategoryStyleMeta(Icons.Rounded.Face, palette.rose, palette.roseSoft)
    ModCategory.FARM -> CategoryStyleMeta(Icons.Rounded.Agriculture, palette.emerald, palette.emeraldSoft)
    ModCategory.BUILDINGS -> CategoryStyleMeta(Icons.Rounded.HomeWork, palette.amber, palette.amberSoft)
    ModCategory.THAI_LANG -> CategoryStyleMeta(Icons.Rounded.Translate, palette.sky, palette.skySoft)
    ModCategory.TOOLS -> CategoryStyleMeta(Icons.Rounded.Build, palette.teal, palette.tealSoft)
    ModCategory.CHEATS -> CategoryStyleMeta(Icons.Rounded.Bolt, palette.violet, palette.violetSoft)
}

internal fun formatCatalogDate(epochSec: Long, isEnglish: Boolean): String {
    if (epochSec <= 0L) return if (isEnglish) "Recent" else "ล่าสุด"
    val date = Date(epochSec * 1000L)
    val locale = if (isEnglish) Locale.US else Locale.forLanguageTag("th-TH")
    return runCatching { SimpleDateFormat("d MMM yy", locale).format(date) }.getOrDefault("—")
}

@Composable
internal fun CatalogHorizonSilhouette(
    palette: CatalogPalette,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val backHill = Path().apply {
            moveTo(0f, h * 0.58f)
            cubicTo(w * 0.25f, h * 0.22f, w * 0.55f, h * 0.64f, w, h * 0.34f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(backHill, color = palette.hillBack)

        val frontHill = Path().apply {
            moveTo(0f, h * 0.72f)
            cubicTo(w * 0.32f, h * 0.45f, w * 0.68f, h * 0.85f, w, h * 0.55f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(frontHill, color = palette.hillFront)
    }
}

@Composable
internal fun DiscoverHeartOverlayButton(
    modId: Long,
    isFavorite: Boolean,
    palette: CatalogPalette,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (isFavorite) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "spot_heart_scale",
    )
    val bg by animateColorAsState(
        targetValue = if (isFavorite) palette.rose else Color(0xB80F172A),
        animationSpec = tween(180),
        label = "spot_heart_bg",
    )

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(36.dp)
            .scale(scale)
            .testTag("spotlight_favorite_btn_$modId")
            .clickable(onClick = onToggle),
        shape = CircleShape,
        color = bg,
        border = BorderStroke(
            width = 1.dp,
            color = if (isFavorite) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.28f),
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isFavorite) {
                    tr("นำออกจากรายการโปรด", "Remove from favorites")
                } else {
                    tr("กดหัวใจเพิ่มเป็นรายการโปรด", "Add to favorites")
                },
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
internal fun DiscoverHeartPillButton(
    modId: Long,
    isFavorite: Boolean,
    palette: CatalogPalette,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale by animateFloatAsState(
        targetValue = if (isFavorite) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "card_heart_scale",
    )
    val bg by animateColorAsState(
        targetValue = if (isFavorite) palette.roseSoft else palette.surfaceElevated,
        animationSpec = tween(180),
        label = "card_heart_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (isFavorite) palette.rose else palette.textSecondary,
        animationSpec = tween(180),
        label = "card_heart_fg",
    )

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = 36.dp)
            .scale(scale)
            .testTag("catalog_favorite_btn_$modId")
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(
            width = 1.dp,
            color = if (isFavorite) palette.rose.copy(alpha = 0.55f) else palette.border,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isFavorite) {
                    tr("นำออกจากรายการโปรด", "Remove from favorites")
                } else {
                    tr("กดหัวใจเพิ่มเป็นรายการโปรด", "Add to favorites")
                },
                tint = fg,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = if (isFavorite) tr("โปรด", "Saved") else tr("ถูกใจ", "Like"),
                fontFamily = NotoSansThaiFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
                color = fg,
            )
        }
    }
}
