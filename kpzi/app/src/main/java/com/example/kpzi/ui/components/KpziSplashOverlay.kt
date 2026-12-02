package com.example.kpzi.ui.components

import android.animation.ValueAnimator
import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.kpzi.SplashStartupState
import com.example.kpzi.ui.i18n.localize
import com.example.ui.theme.NotoSansThaiFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val Twilight = Color(0xFF34426E)
private val Cream = Color(0xFFFFF6E4)
private val GlassBorder = Color(0xDDFFD3AF)
private val LoaderShape = RoundedCornerShape(27.dp)
private const val FarmAspectRatio = 900f / 1599f
private const val LogoAspectRatio = 700f / 412f
private const val CastAspectRatio = 880f / 607f

internal data class SplashArt(
    val farm: ImageBitmap,
    val logo: ImageBitmap,
    val cast: Bitmap,
    val blink: Bitmap?,
)

@Composable
internal fun KpziSplashOverlay(
    startup: SplashStartupState,
    allowMotion: Boolean = true,
    onArtworkShown: () -> Unit = {},
) {
    val context = LocalContext.current
    val systemMotion = remember(context) {
        if (Build.VERSION.SDK_INT >= 26) ValueAnimator.areAnimatorsEnabled()
        else Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val lowRam = remember(context) { context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true }
    val animate = allowMotion && systemMotion
    AnimatedVisibility(
        visible = startup.visible,
        enter = fadeIn(animationSpec = tween(0)),
        exit = fadeOut(animationSpec = tween(if (animate) 235 else 0)),
    ) {
        val assets by produceState<SplashArt?>(null, context.resources, lowRam, animate) {
            value = withContext(Dispatchers.IO) {
                fun decode(id: Int, sampleSize: Int = 1) = requireNotNull(BitmapFactory.decodeResource(
                    context.resources, id, BitmapFactory.Options().apply {
                        inScaled = false
                        inSampleSize = sampleSize
                    },
                ))
                val scenery = decode(R.drawable.splash_twilight_farm, if (lowRam) 2 else 1)
                val logo = decode(R.drawable.splash_kpzi_logo)
                val cast = decode(R.drawable.splash_farm_cast, if (lowRam) 2 else 1)
                val blink = if (animate) decode(R.drawable.splash_farm_cast_blink, if (lowRam) 2 else 1) else null
                SplashArt(scenery.asImageBitmap(), logo.asImageBitmap(), cast, blink)
            }
        }
        val artworkReady = assets != null
        LaunchedEffect(artworkReady) {
            if (artworkReady) {
                withFrameNanos { }
                onArtworkShown()
            }
        }
        val clock = remember { mutableLongStateOf(0L) }
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(animate, lowRam, startup.visible, lifecycle) {
            if (!animate || !startup.visible) return@LaunchedEffect
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var first = -1L
                var previous = -1L
                while (true) {
                    withFrameNanos { now ->
                        if (first < 0) first = now
                        val minimumInterval = if (lowRam) 31_000_000L else 15_500_000L
                        if (previous < 0 || now - previous >= minimumInterval) {
                            previous = now
                            clock.longValue = now - first
                        }
                    }
                }
            }
        }
        SplashScene(startup, assets, { clock.longValue }, animate, lowRam)
    }
}

@Composable
private fun SplashScene(
    startup: SplashStartupState,
    assets: SplashArt?,
    time: () -> Long,
    animate: Boolean,
    lowRam: Boolean,
) {
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Twilight)
            .testTag("splash_scene")
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
    ) {
        val logoWidth = minOf(maxWidth * .55f, maxHeight * .322f, 358.dp)
        val logoHeight = logoWidth / LogoAspectRatio
        val logoTop = maxOf(maxHeight * .076f, safe.calculateTopPadding() + 7.dp)
        val subtitleTop = logoTop + logoHeight + maxOf(3.dp, maxHeight * .006f)
        val castTop = maxOf(maxHeight * .301f, subtitleTop + 31.dp)
        val castWidth = minOf(maxWidth * .86f, maxHeight * .503f, 620.dp)
        val castHeight = castWidth / CastAspectRatio
        val loaderWidth = minOf(maxWidth * .81f, maxWidth - 12.dp, 400.dp).coerceAtLeast(0.dp)
        val loaderTop = minOf(maxHeight * .90f - 30.dp, maxHeight - safe.calculateBottomPadding() - 64.dp)
            .coerceAtLeast(0.dp)

        if (assets != null) {
            Image(
                bitmap = assets.farm,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = BiasAlignment(0f, .36f),
                modifier = Modifier.fillMaxSize().testTag("splash_farm"),
            )
            if (animate) SplashFarmEffects(
                time = time,
                lowRam = lowRam,
                backdropAspect = FarmAspectRatio,
                modifier = Modifier.fillMaxSize(),
            )
            SplashCast(
                cast = assets.cast,
                blink = assets.blink,
                time = time,
                animate = animate,
                lowRam = lowRam,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = castTop)
                    .size(castWidth, castHeight)
                    .testTag("splash_cast"),
            )
            Image(
                bitmap = assets.logo,
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = logoTop)
                    .size(logoWidth, logoHeight)
                    .testTag("splash_wordmark"),
            )
        }

        Text(
            text = "v${BuildConfig.VERSION_NAME}",
            color = Cream,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = NotoSansThaiFontFamily,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = safe.calculateTopPadding() + 8.dp, end = safe.calculateRightPadding(direction) + 13.dp)
                .background(Color(0xB33A2D51), CircleShape)
                .border(1.dp, Color(0xB7E5A6C4), CircleShape)
                .padding(horizontal = 13.dp, vertical = 3.dp)
                .testTag("splash_version"),
        )
        startup.language?.let { language ->
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = subtitleTop)
                    .background(Color(0xBC5A382F), CircleShape)
                    .border(1.dp, GlassBorder, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Eco, null, Modifier.size(12.dp), tint = Color(0xFFFFDA66))
                Text(
                    text = localize(language, "สำหรับ Stardew Valley", "For Stardew Valley"),
                    color = Cream,
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = NotoSansThaiFontFamily,
                )
                Icon(Icons.Rounded.Eco, null, Modifier.size(12.dp), tint = Color(0xFFFFDA66))
            }
        }
        val label = startup.language?.let { localize(it, "กำลังเริ่มต้น...", "Starting...") }
        SplashLoader(
            progress = startup.progress,
            label = label,
            animate = animate,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = loaderTop)
                .width(loaderWidth)
                .testTag("splash_loader"),
        )
    }
}

@Composable
private fun SplashLoader(progress: Float, label: String?, animate: Boolean, modifier: Modifier) {
    val fill by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(if (animate) 205 else 0, easing = LinearOutSlowInEasing),
        label = "splash_progress",
    )
    Row(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(Color(0xA45D465D), Color(0xBB392C52))), LoaderShape)
            .border(1.4.dp, GlassBorder, LoaderShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.comms_portrait_chick),
            contentDescription = null,
            modifier = Modifier.size(34.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = label.orEmpty(),
                color = Cream,
                fontFamily = NotoSansThaiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                lineHeight = 17.sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(Color(0xB935254B))
                        .border(1.dp, Color(0xCAD995E4), CircleShape)
                        .progressSemantics(progress)
                        .testTag("splash_progress_bar"),
                ) {
                    Box(
                        modifier = Modifier
                            .padding(2.dp)
                            .fillMaxSize()
                            .clip(CircleShape),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fill.coerceIn(0f, 1f))
                                .clip(CircleShape)
                                .background(Brush.horizontalGradient(listOf(Color(0xFFAE62F8), Color(0xFFFFACDE)))),
                        )
                    }
                }
                Text(
                    text = "${(progress * 100).roundToInt()}%",
                    color = Cream,
                    fontFamily = NotoSansThaiFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .background(Color(0xAC3B2A52), CircleShape)
                        .padding(horizontal = 7.dp, vertical = 1.dp)
                        .testTag("splash_percent"),
                )
            }
        }
    }
}
