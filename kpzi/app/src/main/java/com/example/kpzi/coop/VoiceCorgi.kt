package com.example.kpzi.coop

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.os.SystemClock
import android.view.View
import androidx.core.content.ContextCompat
import com.example.R
import kotlin.math.PI
import kotlin.math.sin

/** A decorative sprite with a resting pose and pixel-art expressions. */
internal class VoiceCorgi(context: Context) : View(context) {
    private val sprite = requireNotNull(ContextCompat.getDrawable(context, R.drawable.comms_corgi_sleeping))
    private val paint = Paint()
    private val pixel = context.dp(1).toFloat()
    private var visibleSince = 0L
    private var reactionStarted = 0L
    private var awakeUntil = 0L
    private var speaking = false

    init {
        tag = "voice-corgi"
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        (sprite as? BitmapDrawable)?.setFilterBitmap(false)
    }

    fun showSpeaking(active: Boolean) {
        if (speaking == active) return
        speaking = active
        val now = SystemClock.uptimeMillis()
        if (active) reactionStarted = now else awakeUntil = now + 750L
        invalidate()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) {
            visibleSince = SystemClock.uptimeMillis()
            invalidate()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val spriteWidth = minOf((w - context.dp(11)).coerceAtLeast(0), h * sprite.intrinsicWidth / sprite.intrinsicHeight)
        val spriteHeight = spriteWidth * sprite.intrinsicHeight / sprite.intrinsicWidth
        sprite.setBounds(0, h - spriteHeight, spriteWidth, h)
    }

    override fun onDraw(canvas: Canvas) {
        val animate = voiceMotionEnabled()
        val now = SystemClock.uptimeMillis()
        val elapsed = if (animate) (now - visibleSince).coerceAtLeast(0L) else 0L
        val cycle = elapsed % 7_200L
        val awake = speaking || (animate && (now < awakeUntil || cycle in 5_700L..6_670L))
        val blink = animate && awake && elapsed % 2_450L in 2_100L..2_220L
        val breath = if (animate) .018f * sin(elapsed % 2_800L / 2_800.0 * 2.0 * PI).toFloat() else 0f
        val hop = if (animate && speaking) {
            val entry = ((now - reactionStarted) / 450f).coerceIn(0f, 1f)
            sin(entry * PI).toFloat() * context.dp(3)
        } else 0f

        canvas.save()
        canvas.translate(0f, -hop)
        canvas.scale(1f, 1f + breath, sprite.bounds.centerX().toFloat(), height.toFloat())
        sprite.draw(canvas)
        if (awake && !blink) drawAwakeFace(canvas)
        canvas.restore()

        drawBubble(canvas, awake, elapsed)
        if (animate && isShown) postInvalidateDelayed(75L)
    }

    private fun drawAwakeFace(canvas: Canvas) {
        val bounds = sprite.bounds
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width().toFloat() / sprite.intrinsicWidth, bounds.height().toFloat() / sprite.intrinsicHeight)
        drawEye(canvas, 12f, 33f, 5f)
        drawEye(canvas, 33f, 35f, 7f)
        paint.color = 0xFFE98E86.toInt()
        canvas.drawRect(9f, 43f, 14f, 45f, paint)
        canvas.drawRect(41f, 46f, 47f, 48f, paint)
        canvas.restore()
    }

    private fun drawEye(canvas: Canvas, x: Float, y: Float, size: Float) {
        paint.color = 0xFF452624.toInt()
        canvas.drawRect(x + 1, y, x + size - 1, y + 8, paint)
        canvas.drawRect(x, y + 2, x + size, y + 7, paint)
        paint.color = 0xFFFFF9E9.toInt()
        canvas.drawRect(x + 1, y + 1, x + 3, y + 3, paint)
    }

    private fun drawBubble(canvas: Canvas, awake: Boolean, elapsed: Long) {
        val hover = sin(elapsed % 2_000L / 2_000.0 * 2.0 * PI).toFloat() * pixel
        canvas.save()
        canvas.translate(width - 20 * pixel, 3 * pixel + hover)
        canvas.scale(pixel, pixel)
        paint.color = 0xFF9A674C.toInt()
        canvas.drawRect(2f, 0f, 17f, 13f, paint)
        canvas.drawRect(0f, 2f, 19f, 11f, paint)
        canvas.drawRect(3f, 12f, 8f, 16f, paint)
        paint.color = 0xFFFFF7E4.toInt()
        canvas.drawRect(2f, 2f, 17f, 11f, paint)
        canvas.drawRect(4f, 11f, 7f, 14f, paint)
        if (awake) {
            paint.color = 0xFFD95F75.toInt()
            canvas.drawRect(5f, 4f, 8f, 7f, paint)
            canvas.drawRect(10f, 4f, 13f, 7f, paint)
            canvas.drawRect(5f, 6f, 13f, 8f, paint)
            canvas.drawRect(7f, 8f, 11f, 9f, paint)
            canvas.drawRect(8f, 9f, 10f, 10f, paint)
            paint.color = 0xFFFFB5BE.toInt()
            canvas.drawRect(6f, 5f, 8f, 6f, paint)
        } else {
            paint.color = 0xFF638447.toInt()
            val float = if (elapsed % 1_600L in 800L..1_599L) 1f else 0f
            canvas.drawRect(6f + float, 4f, 12f + float, 5f, paint)
            canvas.drawRect(9f + float, 5f, 11f + float, 7f, paint)
            canvas.drawRect(7f + float, 7f, 9f + float, 9f, paint)
            canvas.drawRect(6f + float, 9f, 12f + float, 10f, paint)
        }
        canvas.restore()
    }
}
