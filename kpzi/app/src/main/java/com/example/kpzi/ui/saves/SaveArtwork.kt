package com.example.kpzi.ui.saves

import android.animation.ValueAnimator
import android.app.ActivityManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.example.kpzi.coop.CoopFarmTypes
import com.example.kpzi.saves.FarmMode
import com.example.kpzi.saves.GameSave
import com.example.kpzi.ui.i18n.isEnglishLanguage
import com.example.kpzi.ui.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class SaveCardModel(val game: GameSave, val isFavorite: Boolean = false) {
    val id get() = game.slot
    val folderName get() = game.slot
    val farmName get() = game.farm ?: game.slot
    val farmerName get() = game.farmer ?: "—"
    val dayOfMonth get() = game.day?.toString() ?: "—"
    val year get() = game.year?.toString() ?: "—"
    val season get() = game.season?.let { SaveFarmSeason.entries.getOrNull(it) } ?: SaveFarmSeason.UNKNOWN
    val money get() = game.gold
    val millisecondsPlayed get() = game.playMillis
    val lastModifiedMs get() = game.lastPlayed
    val sizeBytes get() = game.bytes
    val gameVersion get() = game.version
    val playMode get() = game.mode
}

internal enum class SaveFarmSeason(private val thai: String, private val english: String) {
    SPRING("ฤดูใบไม้ผลิ", "Spring"),
    SUMMER("ฤดูร้อน", "Summer"),
    FALL("ฤดูใบไม้ร่วง", "Fall"),
    WINTER("ฤดูหนาว", "Winter"),
    UNKNOWN("ไม่ระบุฤดู", "Unknown season");

    fun label(isEnglish: Boolean) = if (isEnglish) english else thai
}

@Composable
internal fun displayGameDate(save: SaveCardModel): String {
    val start = save.game.day
    val year = save.game.year
    if (start == null || year == null || save.season == SaveFarmSeason.UNKNOWN) {
        return save.game.legacyDate ?: tr("ไม่ทราบวันที่ในเกม", "In-game date unknown")
    }
    val season = save.season.label(isEnglishLanguage())
    return tr("วันที่ $start $season ปี $year", "$season $start, Year $year")
}

@Composable
internal fun displayFarmType(save: SaveCardModel): String {
    val map = save.game.map ?: return tr("ไม่ระบุ", "Unknown")
    val index = map.toIntOrNull() ?: return map
    val types = listOf("Standard Farm", "Riverland Farm", "Forest Farm", "Hill-top Farm", "Wilderness Farm",
        "Four Corners Farm", "Beach Farm", "Meadowlands Farm")
    val type = CoopFarmTypes.keys.elementAtOrNull(index) ?: return tr("ไม่ระบุ", "Unknown")
    return tr(CoopFarmTypes.labels.getValue(type), types[index])
}

@Composable
internal fun displayPlayMode(save: SaveCardModel): String = when (save.playMode) {
    FarmMode.SOLO -> tr("เล่นคนเดียว", "Solo")
    FarmMode.COOP -> tr("เล่นด้วยกัน", "Co-op")
    FarmMode.UNKNOWN -> tr("ไม่ระบุ", "Unknown")
}

internal val LocalSaveMotion = staticCompositionLocalOf { true }

@Composable
internal fun saveMotionAllowed(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val lowRam = context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true
        val powerSaver = context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
        val enabled = if (Build.VERSION.SDK_INT >= 26) ValueAnimator.areAnimatorsEnabled() else
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        enabled && !lowRam && !powerSaver
    }
}

@Composable
internal fun rememberSaveAnimation(
    initialValue: Float,
    targetValue: Float,
    animationSpec: InfiniteRepeatableSpec<Float>,
    label: String,
): State<Float> {
    if (!LocalSaveMotion.current) return remember(initialValue, targetValue) {
        mutableFloatStateOf((initialValue + targetValue) / 2f)
    }
    return rememberInfiniteTransition(label).animateFloat(initialValue, targetValue, animationSpec, label)
}

@Composable
internal fun rememberCutoutSprite(@DrawableRes resource: Int): ImageBitmap? {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(null, context, resource) {
        value = withContext(Dispatchers.Default) {
            MascotSpriteCache.getCutoutSprite(context, resource)
        }
    }.value
}
