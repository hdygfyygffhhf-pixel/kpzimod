package com.example.kpzi.coop

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.SystemClock
import android.view.View
import com.example.R

internal val VoiceCream = 0xFFFFF3E1.toInt()
internal val VoiceCard = 0xFFFFFAEF.toInt()
internal val VoiceLine = 0xFFE9CBAA.toInt()
internal val VoiceSage = 0xFFE8F2D5.toInt()
internal val VoiceSageLine = 0xFFBCCF99.toInt()
internal val VoiceRose = 0xFFFBE0DB.toInt()
internal val VoiceRoseLine = 0xFFE6B3AB.toInt()
internal val VoiceHoney = 0xFFF9E8D0.toInt()
internal val VoiceLilac = 0xFFF1E6FA.toInt()
internal val VoiceLilacLine = 0xFFDCC5EA.toInt()
internal val VoiceBerry = 0xFF755489.toInt()
internal val VoiceWood = 0xFF785033.toInt()
internal val VoiceGold = 0xFF9A681E.toInt()
internal val VoiceSpeakingBorder = 0xFF87AA54.toInt()
internal val VoiceSpeakingGold = 0xFFD0A955.toInt()
internal val VoiceSpeakingFill = 0xFFFFEFC2.toInt()

internal fun voiceMotionEnabled() = Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled()

internal fun Context.voiceSurface(fill: Int, radius: Int, border: Int) = rounded(fill, radius).apply {
    setStroke(dp(1), border)
}

internal fun Context.voiceButton(fill: Int, radius: Int, border: Int = VoiceLine) = RippleDrawable(
    ColorStateList.valueOf(0x26785033), voiceSurface(fill, radius, border), rounded(Color.WHITE, radius),
)

internal fun Context.voiceWoodFrame(ornaments: Boolean = false): Drawable = object : Drawable() {
    private val paint = Paint()
    private val contours = Array(4) { Path() }
    private val pixel = dp(1).toFloat()
    private val colors = intArrayOf(
        0xFF6C452C.toInt(), 0xFFC89160.toInt(), 0xFFFFDBAA.toInt(), VoiceCream,
    )

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        for ((index, path) in contours.withIndex()) {
            val inset = pixel * index * 2
            val l = bounds.left + inset
            val t = bounds.top + inset
            val r = bounds.right - inset
            val b = bounds.bottom - inset
            val step = pixel * 2
            path.rewind()
            if (r - l < step * 4 || b - t < step * 4) continue
            path.moveTo(l + step * 2, t)
            path.lineTo(r - step * 2, t)
            path.lineTo(r - step * 2, t + step)
            path.lineTo(r - step, t + step)
            path.lineTo(r - step, t + step * 2)
            path.lineTo(r, t + step * 2)
            path.lineTo(r, b - step * 2)
            path.lineTo(r - step, b - step * 2)
            path.lineTo(r - step, b - step)
            path.lineTo(r - step * 2, b - step)
            path.lineTo(r - step * 2, b)
            path.lineTo(l + step * 2, b)
            path.lineTo(l + step * 2, b - step)
            path.lineTo(l + step, b - step)
            path.lineTo(l + step, b - step * 2)
            path.lineTo(l, b - step * 2)
            path.lineTo(l, t + step * 2)
            path.lineTo(l + step, t + step * 2)
            path.lineTo(l + step, t + step)
            path.lineTo(l + step * 2, t + step)
            path.close()
        }
    }

    override fun draw(canvas: Canvas) {
        for (i in contours.indices) {
            paint.color = colors[i]
            canvas.drawPath(contours[i], paint)
        }
        if (!ornaments || bounds.width() < dp(100) || bounds.height() < dp(70)) return
        canvas.save()
        canvas.translate(bounds.left + dp(2).toFloat(), bounds.top + dp(3).toFloat())
        drawSprig(canvas, 0xFFF4A3AA.toInt())
        canvas.restore()
        canvas.save()
        canvas.translate(bounds.right - dp(2).toFloat(), bounds.bottom - dp(3).toFloat())
        canvas.rotate(180f)
        drawSprig(canvas, 0xFFFFE3AD.toInt())
        canvas.restore()
        canvas.save()
        canvas.translate(bounds.left + dp(2).toFloat(), bounds.bottom - dp(3).toFloat())
        canvas.scale(1f, -1f)
        drawSprig(canvas, 0xFFFFE3AD.toInt())
        canvas.restore()
        canvas.save()
        canvas.translate(bounds.right - dp(2).toFloat(), bounds.top + dp(3).toFloat())
        canvas.scale(-1f, 1f)
        drawSprig(canvas, 0xFFF4A3AA.toInt())
        canvas.restore()
    }

    private fun drawSprig(canvas: Canvas, petal: Int) {
        patch(canvas, 2, 3, 4, 16, 0xFF58763C.toInt())
        patch(canvas, 3, 3, 15, 5, 0xFF58763C.toInt())
        patch(canvas, 5, 1, 15, 4, 0xFF98AB60.toInt())
        patch(canvas, 7, 1, 13, 2, 0xFFBDD380.toInt())
        patch(canvas, 0, 5, 3, 10, 0xFF789347.toInt())
        patch(canvas, 4, 8, 9, 11, 0xFF98AB60.toInt())
        patch(canvas, 5, 7, 10, 10, petal)
        patch(canvas, 6, 6, 9, 11, petal)
        patch(canvas, 7, 8, 8, 9, 0xFFFFF7C6.toInt())
        patch(canvas, 11, 0, 16, 3, petal)
        patch(canvas, 12, 0, 15, 4, petal)
        patch(canvas, 13, 1, 14, 2, 0xFFFFF7C6.toInt())
    }

    private fun patch(canvas: Canvas, l: Int, t: Int, r: Int, b: Int, color: Int) {
        paint.color = color
        canvas.drawRect(l * pixel, t * pixel, r * pixel, b * pixel, paint)
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Suppress("DEPRECATION")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

internal class VoiceMeadow(private val context: Context) : Drawable() {
    private val paint = Paint()
    private val hills = intArrayOf(7, 5, 5, 3, 3, 1, 1, 2, 4, 4, 6, 6, 8, 7, 7, 5, 4, 4, 2, 2, 5, 5, 7, 7)

    override fun draw(canvas: Canvas) {
        val unit = bounds.width().toFloat() / hills.size
        paint.color = 0xFFE4E7BD.toInt()
        for ((index, hill) in hills.withIndex()) {
            canvas.drawRect(bounds.left + index * unit, (bounds.bottom - context.dp(hill)).toFloat(),
                bounds.left + (index + 1) * unit, bounds.bottom.toFloat(), paint)
        }
        paint.color = 0xFFD6BD92.toInt()
        canvas.drawRect(bounds.left.toFloat(), (bounds.bottom - context.dp(1)).toFloat(),
            bounds.right.toFloat(), bounds.bottom.toFloat(), paint)
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Suppress("DEPRECATION")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Visual indicator for the existing speaking flag. It runs only while visible. */
internal class VoiceWave(context: Context, tint: Int = CommsAccent) : View(context) {
    private val paint = Paint().apply { color = tint }
    private val pattern = intArrayOf(3, 7, 4, 9, 6, 4, 8, 5)

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        visibility = GONE
    }

    fun showSpeaking(speaking: Boolean) {
        val next = if (speaking) VISIBLE else GONE
        if (visibility != next) visibility = next
    }

    override fun onDraw(canvas: Canvas) {
        val animate = voiceMotionEnabled()
        val phase = if (animate) ((SystemClock.uptimeMillis() / 130L) % pattern.size).toInt() else 0
        val w = context.dp(2)
        val spacing = context.dp(3)
        val center = height / 2f
        for (bar in 0..3) {
            val x = width / 2f + (bar - 1.5f) * spacing
            val half = context.dp(pattern[(phase + bar * 2) % pattern.size]) / 2f
            canvas.drawRect(x - w / 2f, center - half, x + w / 2f, center + half, paint)
        }
        if (animate && isShown) postInvalidateDelayed(130L)
    }
}

internal class VoiceSignalBars(context: Context) : View(context) {
    private val paint = Paint()
    private var level = 0

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES }

    fun update(latency: Int?) {
        val next = when {
            latency == null -> 0
            latency < 120 -> 4
            latency < 180 -> 3
            latency < 250 -> 2
            else -> 1
        }
        contentDescription = latency?.let { context.getString(R.string.voice_latency_description, it) }
            ?: context.getString(R.string.voice_no_latency)
        if (next != level) {
            level = next
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val center = width / 2f
        val middle = height / 2f
        if (level == 0) {
            paint.color = CommsSecondary
            canvas.drawRect(center - context.dp(3), middle, center + context.dp(3), middle + context.dp(1), paint)
            return
        }
        val tint = when (level) {
            4, 3 -> CommsAccent
            2 -> VoiceGold
            else -> CommsRed
        }
        val bottom = middle + context.dp(5)
        for (bar in 0..3) {
            val x = center + (bar - 1.5f) * context.dp(4)
            paint.color = if (bar < level) tint else VoiceLine
            canvas.drawRect(x - context.dp(1), bottom - context.dp(3 + bar * 2), x + context.dp(1), bottom, paint)
        }
    }
}
