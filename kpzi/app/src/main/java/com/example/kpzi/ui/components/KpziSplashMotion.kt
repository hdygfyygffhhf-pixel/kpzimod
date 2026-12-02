package com.example.kpzi.ui.components

import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

private const val MeshColumns = 22
private const val MeshRows = 16
private const val TwoPi = 6.2831855f

/** The cast shares one texture. Local vertex weights let the figures move independently. */
private class CastMesh {
    val vertices = FloatArray((MeshColumns + 1) * (MeshRows + 1) * 2)
    private val weights = Array((MeshColumns + 1) * (MeshRows + 1)) { index ->
        val x = index % (MeshColumns + 1) / MeshColumns.toFloat()
        val y = index / (MeshColumns + 1) / MeshRows.toFloat()
        floatArrayOf(
            x, y,
            influence(x, y, .53f, .27f, .28f, .38f), // boy's head and shoulders
            influence(x, y, .88f, .71f, .14f, .19f), // sleeping kitten's belly
            influence(x, y, .84f, .49f, .11f, .13f), // kitten's ears
            influence(x, y, .25f, .72f, .10f, .13f), // hen's head and comb
            influence(x, y, .54f, .76f, .075f, .08f), // seedling
        )
    }

    private fun influence(x: Float, y: Float, cx: Float, cy: Float, rx: Float, ry: Float): Float {
        val dx = (x - cx) / rx
        val dy = (y - cy) / ry
        val falloff = (1f - dx * dx - dy * dy).coerceAtLeast(0f)
        return falloff * falloff
    }

    fun update(width: Float, height: Float, seconds: Float) {
        val boy = sin(seconds * 1.55f) * height * .008f
        val cat = sin(seconds * 2.32f) * height * .008f
        val ear = sin(seconds * 14f) * envelope(seconds, 5.1f, .4f) * width * .009f
        val hen = sin(seconds * 10f) * envelope(seconds + .8f, 3.7f, .64f) * height * .015f
        val leaves = sin(seconds * 1.8f) * width * .009f
        weights.forEachIndexed { index, point ->
            vertices[index * 2] = point[0] * width + ear * point[4] + leaves * point[6]
            vertices[index * 2 + 1] = point[1] * height + boy * point[2] + cat * point[3] + hen * point[5]
        }
    }
}

private fun envelope(seconds: Float, period: Float, length: Float): Float {
    val phase = seconds % period
    return if (phase < length) sin(PI.toFloat() * phase / length) else 0f
}

@Composable
internal fun SplashCast(
    cast: android.graphics.Bitmap,
    blink: android.graphics.Bitmap?,
    time: () -> Long,
    animate: Boolean,
    lowRam: Boolean,
    modifier: Modifier,
) {
    val mesh = remember(lowRam) { if (lowRam) null else CastMesh() }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val frame = remember { RectF() }
    Canvas(modifier.drawWithCache {
        val lantern = Offset(size.width * .109f, size.height * .652f)
        val radius = size.width * .094f
        val amber = Brush.radialGradient(
            colors = listOf(Color(0x99FFFCCC), Color(0x43FFBF60), Color.Transparent),
            center = lantern,
            radius = radius.coerceAtLeast(1f),
        )
        onDrawWithContent {
            drawContent()
            if (animate) {
                val seconds = time() / 1_000_000_000f
                val flicker = .25f + .09f * sin(seconds * 3.7f) + .04f * sin(seconds * 11.8f)
                drawCircle(amber, radius, lantern, alpha = flicker)
            }
        }
    }) {
        val seconds = time() / 1_000_000_000f
        val blinking = animate && seconds % 4.35f in 1.12f..1.29f
        val sprite = if (blinking) blink ?: cast else cast
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            if (mesh != null && animate) {
                mesh.update(size.width, size.height, seconds)
                native.drawBitmapMesh(sprite, MeshColumns, MeshRows, mesh.vertices, 0, null, 0, paint)
            } else {
                val shift = if (animate) sin(seconds * 1.55f) * size.height * .004f else 0f
                frame.set(0f, shift, size.width, size.height + shift)
                native.drawBitmap(sprite, null, frame, paint)
            }
        }
    }
}

private val PetalRose = Color(0xFFFFA8C4)
private val PetalLight = Color(0xFFFFD7D4)
private val LightAmber = Color(0xFFFFD991)
private val WaterPink = Color(0xFFFFBBBC)
private val WaterBlue = Color(0xFFDED7FF)

@Composable
internal fun SplashFarmEffects(time: () -> Long, lowRam: Boolean, backdropAspect: Float, modifier: Modifier) {
    val petal = remember {
        Path().apply {
            moveTo(-.82f, -.1f)
            cubicTo(-.72f, -.70f, -.13f, -.95f, .67f, -.57f)
            cubicTo(.84f, -.44f, .57f, -.24f, .81f, -.04f)
            cubicTo(.55f, .63f, -.12f, .86f, -.82f, -.1f)
            close()
        }
    }
    Canvas(modifier) {
        val seconds = time() / 1_000_000_000f
        val backdropHeight = maxOf(size.height, size.width / backdropAspect)
        val backdropTop = (size.height - backdropHeight) * .68f
        val pond = (backdropTop + backdropHeight * .787f).coerceIn(size.height * .68f, size.height * .96f)
        val rippleCount = if (lowRam) 4 else 9
        for (i in 0 until rippleCount) {
            val phase = (seconds * (.08f + i % 3 * .018f) + i * .397f) % 1f
            val y = pond + (size.height - pond) * (.09f + i * .74f / rippleCount)
            val x = size.width * (.21f + (i * .157f) % .59f) + sin(seconds * .65f + i) * size.width * .022f
            val reach = size.width * (.025f + .042f * phase)
            drawLine(
                color = if (i % 3 == 0) WaterPink else WaterBlue,
                start = Offset(x - reach, y), end = Offset(x + reach, y),
                strokeWidth = if (i % 3 == 0) 1.55.dp.toPx() else .85.dp.toPx(),
                alpha = .13f * sin(PI.toFloat() * phase).coerceAtLeast(0f),
            )
        }
        val petalCount = if (lowRam) 5 else 14
        for (i in 0 until petalCount) {
            val phase = (seconds * (.035f + i % 4 * .007f) + i * .193f) % 1f
            val x = size.width * ((.04f + i * .219f) % 1f + .11f * phase) + sin(seconds * .9f + i) * size.width * .036f
            val y = size.height * (phase * 1.10f - .07f)
            val petalSize = (3.7f + i % 4 * 1.0f).dp.toPx()
            val opacity = (.4f + (i % 4) * .12f) * sin(PI.toFloat() * phase).coerceAtLeast(0f)
            translate(left = x, top = y) {
                rotate(seconds * (14f + i % 3 * 9f) + i * 39f, pivot = Offset.Zero) {
                    scale(petalSize, petalSize, pivot = Offset.Zero) {
                        drawPath(petal, if (i % 3 == 0) PetalLight else PetalRose, alpha = opacity)
                    }
                }
            }
        }
        if (!lowRam) repeat(12) { i ->
            val phase = (seconds * .20f + i * .173f) % 1f
            val opacity = (.135f + .38f * sin(phase * TwoPi).coerceAtLeast(0f))
            val x = size.width * (.10f + i * .293f % .83f) + sin(seconds * .8f + i) * size.width * .014f
            val y = size.height * (.35f + i * .191f % .46f - phase * .027f)
            val radius = (1.0f + (i % 3) * .48f).dp.toPx()
            drawCircle(LightAmber, radius * 2.0f, Offset(x, y), alpha = opacity * .16f)
            drawCircle(LightAmber, radius, Offset(x, y), alpha = opacity)
        }
    }
}
