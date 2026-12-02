package com.example.kpzi.ui.saves

import com.example.kpzi.saves.FarmMode as SavePlayMode

import android.graphics.Canvas
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class SavesPalette(
    val lavenderPrimary: Color,
    val lavenderDeep: Color,
    val lavenderSoftBg: Color,
    val lavenderSoftText: Color,
    val sakuraPink: Color,
    val sakuraSoftBg: Color,
    val skyIcon: Color,
    val skySoftBg: Color,
    val emeraldIcon: Color,
    val emeraldSoftBg: Color,
    val amberIcon: Color,
    val amberSoftBg: Color,
    val roseIcon: Color,
    val roseSoftBg: Color,
    val creamSurface: Color,
    val creamElevated: Color,
    val background: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val goldAccent: Color,
    val coopBadgeBg: Color,
    val coopBadgeText: Color,
    val warningBg: Color,
    val warningBorder: Color,
    val warningText: Color,
    val dangerRed: Color,
    val dangerSoftBg: Color,
    val progressTrack: Color,
    val skyTop: Color,
    val skyMid: Color,
    val skyLow: Color,
    val hillBack: Color,
    val hillFront: Color,
    val isDark: Boolean,
)

internal fun savesPalette(isDark: Boolean): SavesPalette = if (isDark) {
    SavesPalette(
        lavenderPrimary = Color(0xFFA78BFA),
        lavenderDeep = Color(0xFF7C3AED),
        lavenderSoftBg = Color(0xFF281F44),
        lavenderSoftText = Color.White,
        sakuraPink = Color(0xFFF472B6),
        sakuraSoftBg = Color(0xFF3E1E34),
        skyIcon = Color(0xFF38BDF8),
        skySoftBg = Color(0xFF0F2D42),
        emeraldIcon = Color(0xFF34D399),
        emeraldSoftBg = Color(0xFF0D3326),
        amberIcon = Color(0xFFFBBF24),
        amberSoftBg = Color(0xFF3D2C10),
        roseIcon = Color(0xFFFB7185),
        roseSoftBg = Color(0xFF3E1D2C),
        creamSurface = Color(0xFF1E192C),
        creamElevated = Color(0xFF262038),
        background = Color(0xFF13111B),
        border = Color(0xFF372E52),
        textPrimary = Color.White,
        textSecondary = Color.White.copy(alpha = 0.88f),
        goldAccent = Color(0xFFFBBF24),
        coopBadgeBg = Color(0xFF3B2158),
        coopBadgeText = Color.White,
        warningBg = Color(0xFF3A2718),
        warningBorder = Color(0xFF7C4D25),
        warningText = Color(0xFFFDE68A),
        dangerRed = Color(0xFFF87171),
        dangerSoftBg = Color(0xFF3F1D24),
        progressTrack = Color(0xFF352B52),
        skyTop = Color(0xFF1E1638),
        skyMid = Color(0xFF3B245B),
        skyLow = Color(0xFF5C335E),
        hillBack = Color(0xFF261D42),
        hillFront = Color(0xFF1D242C),
        isDark = true,
    )
} else {
    SavesPalette(
        lavenderPrimary = Color(0xFF7C3AED),
        lavenderDeep = Color(0xFF6D28D9),
        lavenderSoftBg = Color(0xFFF3EEFE),
        lavenderSoftText = Color(0xFF6D28D9),
        sakuraPink = Color(0xFFF472B6),
        sakuraSoftBg = Color(0xFFFCE7F3),
        skyIcon = Color(0xFF0284C7),
        skySoftBg = Color(0xFFE0F2FE),
        emeraldIcon = Color(0xFF059669),
        emeraldSoftBg = Color(0xFFD1FAE5),
        amberIcon = Color(0xFFD97706),
        amberSoftBg = Color(0xFFFEF3C7),
        roseIcon = Color(0xFFDB2777),
        roseSoftBg = Color(0xFFFCE7F3),
        creamSurface = Color(0xFFFFFDF9),
        creamElevated = Color(0xFFF8F4FE),
        background = Color(0xFFF6F2FC),
        border = Color(0xFFE8DFF6),
        textPrimary = Color(0xFF231942),
        textSecondary = Color(0xFF6E6589),
        goldAccent = Color(0xFFD97706),
        coopBadgeBg = Color(0xFF8B5CF6),
        coopBadgeText = Color.White,
        warningBg = Color(0xFFFFF4EA),
        warningBorder = Color(0xFFF3C69F),
        warningText = Color(0xFFB45309),
        dangerRed = Color(0xFFDC2626),
        dangerSoftBg = Color(0xFFFEE2E2),
        progressTrack = Color(0xFFE9E0FA),
        skyTop = Color(0xFF3B2464),
        skyMid = Color(0xFF7E4998),
        skyLow = Color(0xFFF5A9B8),
        hillBack = Color(0xFF6E4799),
        hillFront = Color(0xFF4F6F52),
        isDark = false,
    )
}

internal enum class SaveFilterOption(val labelTh: String, val labelEn: String) {
    ALL("ทั้งหมด", "All"),
    SOLO("เล่นคนเดียว", "Solo"),
    COOP("เล่นด้วยกัน", "Co-op");

    fun label(isEnglish: Boolean): String = if (isEnglish) labelEn else labelTh
}

internal enum class SaveSortOption(val labelTh: String, val labelEn: String) {
    LAST_PLAYED("เล่นล่าสุด", "Last Played"),
    NAME("ชื่อฟาร์ม", "Farm Name"),
    PLAYTIME("เวลาเล่น", "Playtime");

    fun label(isEnglish: Boolean): String = if (isEnglish) labelEn else labelTh
}

internal fun filterAndSortSaves(
    saves: List<SaveCardModel>,
    filter: SaveFilterOption,
    sort: SaveSortOption,
): List<SaveCardModel> {
    val filtered = when (filter) {
        SaveFilterOption.ALL -> saves
        SaveFilterOption.SOLO -> saves.filter { it.playMode == SavePlayMode.SOLO }
        SaveFilterOption.COOP -> saves.filter { it.playMode == SavePlayMode.COOP }
    }
    return when (sort) {
        SaveSortOption.LAST_PLAYED -> filtered.sortedWith(
            compareByDescending<SaveCardModel> { it.isFavorite }.thenByDescending { it.lastModifiedMs },
        )
        SaveSortOption.NAME -> filtered.sortedWith(
            compareByDescending<SaveCardModel> { it.isFavorite }
                .thenBy { it.farmName.lowercase(Locale.ROOT) },
        )
        SaveSortOption.PLAYTIME -> filtered.sortedWith(
            compareByDescending<SaveCardModel> { it.isFavorite }.thenByDescending { it.millisecondsPlayed },
        )
    }
}

internal fun formatPlaytimeHms(millis: Long?): String {
    val totalSeconds = (millis ?: return "—") / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
}

internal fun formatSaveGold(money: Long?): String {
    val formatted = NumberFormat.getNumberInstance(Locale.US).format(money ?: return "— G")
    return "$formatted G"
}

internal fun formatLastPlayedDate(epochMs: Long?, isEnglish: Boolean): String {
    if (epochMs == null || epochMs <= 0L) return if (isEnglish) "Unknown" else "ไม่ระบุ"
    val locale = if (isEnglish) Locale.US else Locale("th", "TH")
    return SimpleDateFormat("dd MMM yy • HH:mm", locale).format(Date(epochMs))
}

internal object SavePixelArtCache {
    fun farmSceneDrawableRes(season: SaveFarmSeason): Int = when (season) {
        SaveFarmSeason.SPRING -> R.drawable.img_save_farm_spring
        SaveFarmSeason.UNKNOWN -> R.drawable.coop_farm_standard
        SaveFarmSeason.SUMMER -> R.drawable.img_save_farm_summer
        SaveFarmSeason.FALL -> R.drawable.img_save_farm_fall
        SaveFarmSeason.WINTER -> R.drawable.img_save_farm_winter
    }

    fun farmerSpriteRes(save: SaveCardModel): Int = when (save.season) {
        SaveFarmSeason.WINTER -> R.drawable.img_farmer_winter
        SaveFarmSeason.FALL -> R.drawable.img_farmer_autumn
        else -> R.drawable.img_farmer_strawhat
    }

}

@Composable
internal fun SaveCardThumbnailWithFarmer(
    save: SaveCardModel,
    palette: SavesPalette,
    mascotController: SaveMascotAnimationController,
    modifier: Modifier = Modifier,
) {
    val sceneRes = if (save.season == SaveFarmSeason.UNKNOWN) {
        save.game.map?.toIntOrNull()?.let { com.example.kpzi.coop.CoopFarmTypes.keys.elementAtOrNull(it) }
            ?.let { com.example.kpzi.ui.coop.farmThumb(it) } ?: R.drawable.coop_farm_standard
    } else SavePixelArtCache.farmSceneDrawableRes(save.season)
    val farmerSprite = rememberCutoutSprite(SavePixelArtCache.farmerSpriteRes(save))
    val phaseOffset = remember(save.id) {
        ((save.id.hashCode() and 0x7FFFFFFF) % 100) / 100f
    }
    val sceneCycle by rememberSaveAnimation(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7500, easing = LinearEasing), RepeatMode.Restart),
        label = "scene_cycle",
    )

    val staggeredCycle = (sceneCycle + phaseOffset) % 1f
    val panX = sin((staggeredCycle * 2.0 * PI)).toFloat() * 3.5f
    val panY = cos((staggeredCycle * 2.0 * PI)).toFloat() * 2.0f

    Box(
        modifier = modifier
            .size(width = 96.dp, height = 66.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 78.dp, height = 60.dp)
                .align(Alignment.CenterStart)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, palette.border, RoundedCornerShape(12.dp)),
        ) {
            Image(
                painter = painterResource(id = sceneRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.09f
                        scaleY = 1.09f
                        translationX = panX
                        translationY = panY
                    },
            )
            if (save.playMode == SavePlayMode.COOP) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF7C3AED).copy(alpha = 0.16f)),
                )
            }
            // Cute 60fps seasonal atmosphere overlay (petals / fireflies / leaves / snow)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                when (save.season) {
                    SaveFarmSeason.UNKNOWN -> Unit
                    SaveFarmSeason.SPRING -> {
                        for (i in 0 until 5) {
                            val p = (staggeredCycle + i * 0.21f) % 1f
                            val px = ((i * 0.23f + p * 0.45f + sin(p * 6.28f) * 0.06f) % 1f) * w
                            val py = p * h
                            drawOval(
                                color = Color(0xFFFBCFE8).copy(alpha = 0.85f * (1f - p * 0.35f)),
                                topLeft = Offset(px, py),
                                size = Size(4.dp.toPx(), 2.5.dp.toPx()),
                            )
                        }
                    }
                    SaveFarmSeason.SUMMER -> {
                        for (i in 0 until 4) {
                            val p = (staggeredCycle + i * 0.27f) % 1f
                            val angle = p * 2f * PI.toFloat() + i
                            val fx = (0.18f + i * 0.2f + sin(angle.toDouble()).toFloat() * 0.08f) * w
                            val fy = (0.25f + ((i * 0.19f) % 0.5f) + cos((angle * 1.4f).toDouble()).toFloat() * 0.10f) * h
                            val glow = (0.45f + 0.55f * sin((p * 4f * PI).toDouble()).toFloat().coerceAtLeast(0f))
                            drawCircle(
                                color = Color(0xFFFDE047).copy(alpha = 0.32f * glow),
                                radius = 4.5.dp.toPx(),
                                center = Offset(fx, fy),
                            )
                            drawCircle(
                                color = Color(0xFFFEF08A).copy(alpha = 0.92f * glow),
                                radius = 1.6.dp.toPx(),
                                center = Offset(fx, fy),
                            )
                        }
                    }
                    SaveFarmSeason.FALL -> {
                        val leafColors = listOf(Color(0xFFFB923C), Color(0xFFF59E0B), Color(0xFFF87171))
                        for (i in 0 until 5) {
                            val p = (staggeredCycle + i * 0.20f) % 1f
                            val px = ((i * 0.22f + p * 0.52f + sin(p * 5f) * 0.05f) % 1f) * w
                            val py = p * h
                            drawOval(
                                color = leafColors[i % leafColors.size].copy(alpha = 0.88f * (1f - p * 0.3f)),
                                topLeft = Offset(px, py),
                                size = Size(4.2.dp.toPx(), 2.8.dp.toPx()),
                            )
                        }
                    }
                    SaveFarmSeason.WINTER -> {
                        for (i in 0 until 6) {
                            val p = (staggeredCycle + i * 0.17f) % 1f
                            val px = ((i * 0.18f + sin((p * 6.28f + i).toDouble()).toFloat() * 0.06f + 1f) % 1f) * w
                            val py = p * h
                            drawCircle(
                                color = Color.White.copy(alpha = 0.82f * (1f - p * 0.25f)),
                                radius = (if (i % 2 == 0) 1.7 else 1.2).dp.toPx(),
                                center = Offset(px, py),
                            )
                        }
                    }
                }
            }
        }

        // High-quality generated chibi pixel-art farmer sprite with transparent cutout standing over edge
        Box(
            modifier = Modifier
                .size(width = 42.dp, height = 58.dp)
                .align(Alignment.BottomEnd),
        ) {
            Canvas(
                modifier = Modifier
                    .size(width = 28.dp, height = 7.dp)
                    .align(Alignment.BottomCenter),
            ) {
                drawOval(
                    color = Color(0xFF1E1B4B).copy(alpha = 0.24f),
                    topLeft = Offset.Zero,
                    size = size,
                )
            }
            if (farmerSprite != null) {
                Image(
                    bitmap = farmerSprite,
                    contentDescription = com.example.kpzi.ui.i18n.tr("ภาพประกอบตัวละคร", "Farmer illustration"),
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 2.dp)
                        .testTag("save_portrait_${save.id}")
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0.5f, 1.0f)
                            translationY = mascotController.mascotBreathOffsetY * 0.85f
                            scaleX = mascotController.mascotBreathScaleX
                            scaleY = mascotController.mascotBreathScaleY
                        },
                )
            }
            if (save.isFavorite) {
                val heartPulse = 0.92f + 0.14f * mascotController.mascotBreathWave
                Canvas(
                    modifier = Modifier
                        .size(11.dp)
                        .align(Alignment.TopEnd)
                        .graphicsLayer {
                            scaleX = heartPulse
                            scaleY = heartPulse
                        },
                ) {
                    drawMiniHeart(
                        center = Offset(size.width * 0.5f, size.height * 0.55f),
                        radius = size.minDimension * 0.38f,
                        color = Color(0xFFF43F5E),
                    )
                }
            }
        }
    }
}

/**
 * Full-bleed Cozy Evening Farm backdrop showing the glowing cottage, windmill, sakura canopy,
 * and the chibi straw-hat boy + sleeping cat seamlessly integrated on the right, fading smoothly
 * into the pastel lavender background with twinkling stars, fireflies, drifting sakura petals,
 * and cat ear-twitch / Zzz overlays driven by SaveMascotAnimationController.
 */
@Composable
internal fun CozySavesHeaderBackdrop(
    palette: SavesPalette,
    mascotController: SaveMascotAnimationController,
    modifier: Modifier = Modifier,
) {
    val petalProgress by rememberSaveAnimation(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "sakura_petals",
    )
    val cameraCycle by rememberSaveAnimation(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing), RepeatMode.Restart),
        label = "banner_camera",
    )
    val sparkleCycle by rememberSaveAnimation(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "banner_sparkle",
    )

    val panX = sin(cameraCycle.toDouble()).toFloat() * 4f
    val panY = cos((cameraCycle * 0.7f).toDouble()).toFloat() * 2f
    val breatheScale = 1.04f + mascotController.mascotBreathWave * 0.008f

    Box(modifier = modifier.clipToBounds()) {
        Image(
            painter = painterResource(id = R.drawable.img_saves_header_banner),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(0f, 0.32f),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = breatheScale
                    scaleY = breatheScale
                    translationX = panX
                    translationY = panY
                },
        )
        // Left readability gradient for white header title
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to palette.skyTop.copy(alpha = 0.78f),
                        0.48f to palette.skyTop.copy(alpha = 0.36f),
                        0.76f to Color.Transparent,
                    ),
                ),
        )
        // Smooth seamless fade at bottom into the pastel lavender screen background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.66f to Color.Transparent,
                        0.88f to palette.background.copy(alpha = 0.78f),
                        1f to palette.background,
                    ),
                ),
        )
        // 60fps twinkling twilight stars, fireflies, cat ear-twitch ticks, floating heart & sakura petals
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val starPositions = listOf(0.24f to 0.14f, 0.40f to 0.20f, 0.54f to 0.12f, 0.67f to 0.18f)
            starPositions.forEachIndexed { idx, (sx, sy) ->
                val twinkle = 0.35f + 0.65f * ((sin((sparkleCycle + idx * 1.4f).toDouble()) + 1.0) * 0.5).toFloat()
                drawFourPointSparkle(
                    center = Offset(w * sx, h * sy),
                    radius = (3.2f + twinkle * 2.2f).dp.toPx(),
                    color = Color(0xFFFEF08A).copy(alpha = 0.85f * twinkle),
                )
            }

            // Warm fireflies drifting gently across the meadow
            for (i in 0 until 5) {
                val t = petalProgress * 2f * PI.toFloat() + i * 1.25f
                val fx = w * (0.34f + i * 0.10f + sin(t.toDouble()).toFloat() * 0.025f)
                val fy = h * (0.46f + cos((t * 1.3f).toDouble()).toFloat() * 0.12f)
                val glow = 0.45f + 0.55f * ((sin((sparkleCycle * 1.5f + i).toDouble()) + 1.0) * 0.5).toFloat()
                drawCircle(
                    color = Color(0xFFFDE047).copy(alpha = 0.24f * glow),
                    radius = 5.dp.toPx(),
                    center = Offset(fx, fy),
                )
                drawCircle(
                    color = Color(0xFFFEF9C3).copy(alpha = 0.90f * glow),
                    radius = 1.6.dp.toPx(),
                    center = Offset(fx, fy),
                )
            }

            // Cute rising pastel heart near the straw-hat boy & cat on the right
            val heartPhase = (petalProgress * 2.4f) % 1f
            val heartX = w * (0.76f + sin((heartPhase * PI * 2).toDouble()).toFloat() * 0.01f)
            val heartY = h * (0.42f - heartPhase * 0.16f)
            drawMiniHeart(
                center = Offset(heartX, heartY),
                radius = 3.8.dp.toPx(),
                color = Color(0xFFF9A8D4).copy(alpha = (1f - heartPhase) * 0.88f),
            )

            // Ear-twitch sparkle ticks above the sleeping cat whenever catLeftEarTwitchDeg fires
            val catTwitchAlpha = (kotlin.math.abs(mascotController.catLeftEarTwitchDeg) / 18f).coerceIn(0f, 1f)
            if (catTwitchAlpha > 0.08f) {
                val catEarX = w * 0.68f
                val catEarY = h * 0.58f
                drawLine(
                    color = Color(0xFFFEF08A).copy(alpha = catTwitchAlpha),
                    start = Offset(catEarX - 4.dp.toPx(), catEarY),
                    end = Offset(catEarX - 8.dp.toPx(), catEarY - 6.dp.toPx()),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
                drawLine(
                    color = Color(0xFFFBCFE8).copy(alpha = catTwitchAlpha),
                    start = Offset(catEarX + 4.dp.toPx(), catEarY - 2.dp.toPx()),
                    end = Offset(catEarX + 8.dp.toPx(), catEarY - 7.dp.toPx()),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
            }

            // Drifting sakura petals
            val sakuraColor = Color(0xFFFBCFE8)
            for (i in 0 until 8) {
                val phase = (petalProgress + i * 0.125f) % 1f
                val px = ((i * 0.16f + phase * 0.52f + sin((phase * 6.28f + i).toDouble()).toFloat() * 0.03f) % 1f) * w
                val py = phase * h
                drawOval(
                    color = sakuraColor.copy(alpha = 0.85f * (1f - phase * 0.35f)),
                    topLeft = Offset(px, py),
                    size = Size(5.5.dp.toPx(), 3.2.dp.toPx()),
                )
            }
        }

        // Animated "Zzz" pill floating softly above the sleeping cat on the right
        val zFloat = (petalProgress * 2.2f) % 1f
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 34.dp, end = 88.dp)
                .graphicsLayer {
                    translationY = -zFloat * 9f
                    alpha = (1f - zFloat * 0.7f).coerceIn(0.25f, 1f)
                    val s = 0.85f + zFloat * 0.15f
                    scaleX = s
                    scaleY = s
                }
                .clip(RoundedCornerShape(50))
                .background(palette.creamSurface.copy(alpha = 0.90f))
                .border(1.dp, palette.border, RoundedCornerShape(50))
                .padding(horizontal = 6.dp, vertical = 1.dp),
        ) {
            Text(
                text = "Zzz",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = if (palette.isDark) Color.White else palette.lavenderPrimary,
            )
        }
    }
}

/**
 * Generated Cozy Sleeping Chick on Hay Nest artwork driven by SaveMascotAnimationController
 * for synchronized chicken head-bobbing, subtle breathing, rising Zzz bubbles, and tap reaction.
 */
@Composable
internal fun AnimatedSleepingChickIllustration(
    palette: SavesPalette,
    mascotController: SaveMascotAnimationController,
    modifier: Modifier = Modifier,
) {
    val zFloat by rememberSaveAnimation(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "chick_zzz",
    )

    Box(
        modifier = modifier
            .size(width = 160.dp, height = 122.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { mascotController.triggerCuteReaction() },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_saves_empty_chick),
            contentDescription = "Sleeping Chick",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = 142.dp, height = 106.dp)
                .graphicsLayer {
                    translationY = mascotController.chickenHeadBobY * density
                    rotationZ = mascotController.chickenHeadTiltDeg * 0.35f
                    scaleX = mascotController.mascotBreathScaleX
                    scaleY = mascotController.chickenBreathScaleY
                }
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, palette.border, RoundedCornerShape(18.dp)),
        )

        // Twinkling cozy sparkles & floating pastel heart around the sleeping chick
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val twinkleA = 0.4f + 0.6f * ((mascotController.mascotBreathWave + 1f) * 0.5f)
            val twinkleB = 0.4f + 0.6f * ((1f - mascotController.mascotBreathWave) * 0.5f)
            drawFourPointSparkle(
                center = Offset(w * 0.14f, h * 0.24f),
                radius = 5.dp.toPx() * twinkleA,
                color = Color(0xFFFDE047).copy(alpha = 0.90f * twinkleA),
            )
            drawFourPointSparkle(
                center = Offset(w * 0.87f, h * 0.72f),
                radius = 4.5.dp.toPx() * twinkleB,
                color = palette.sakuraPink.copy(alpha = 0.85f * twinkleB),
            )
            val heartY = h * (0.28f - zFloat * 0.12f)
            drawMiniHeart(
                center = Offset(w * 0.20f, heartY),
                radius = 4.dp.toPx(),
                color = Color(0xFFF472B6).copy(alpha = (1f - zFloat) * 0.85f),
            )
        }

        // Double rising Zzz bubbles for extra cuteness
        listOf(0f to "Zzz", 0.5f to "z").forEachIndexed { idx, (phaseShift, label) ->
            val p = (zFloat + phaseShift) % 1f
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = (6 + idx * 8).dp, end = (6 + idx * 14).dp)
                    .graphicsLayer {
                        translationY = -p * 14f
                        translationX = sin((p * PI * 2).toDouble()).toFloat() * 3f
                        alpha = (1f - p * 0.85f).coerceIn(0.15f, 1f)
                        val s = 0.85f + p * 0.25f
                        this.scaleX = s
                        this.scaleY = s
                    }
                    .clip(RoundedCornerShape(50))
                    .background(palette.lavenderSoftBg.copy(alpha = 0.94f))
                    .border(1.dp, palette.border, RoundedCornerShape(50))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = label,
                    fontSize = if (idx == 0) 11.sp else 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.lavenderPrimary,
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFourPointSparkle(
    center: Offset,
    radius: Float,
    color: Color,
) {
    val inner = radius * 0.28f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMiniHeart(
    center: Offset,
    radius: Float,
    color: Color,
) {
    val r = radius
    val path = Path().apply {
        moveTo(center.x, center.y + r * 0.85f)
        cubicTo(
            center.x - r * 1.25f, center.y + r * 0.05f,
            center.x - r * 1.10f, center.y - r * 0.95f,
            center.x, center.y - r * 0.30f,
        )
        cubicTo(
            center.x + r * 1.10f, center.y - r * 0.95f,
            center.x + r * 1.25f, center.y + r * 0.05f,
            center.x, center.y + r * 0.85f,
        )
        close()
    }
    drawPath(path = path, color = color)
}
