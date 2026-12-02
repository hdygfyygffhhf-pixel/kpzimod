package com.example.kpzi.coop

import android.content.Context
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** Transparent host for the compact toolbar, roster, and selected member controls. */
internal class GameCommsDock(
    context: Context,
    private val toolbar: View,
    private val panel: View,
    private val dismiss: () -> Unit,
) : FrameLayout(context) {
    private var safe = Insets.NONE
    private val anchor = Rect()
    private var roster: GameRoomRoster? = null
    private val mascot = VoiceCorgi(context).apply {
        visibility = GONE
        translationZ = context.dp(4).toFloat()
    }
    var expanded = false
        private set

    init {
        clipChildren = false
        clipToPadding = false
        addView(toolbar)
        addView(panel)
        addView(mascot)
        panel.visibility = GONE
        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            requestLayout()
            insets
        }
    }

    fun attachMenu(source: GameRoomRoster) {
        roster = source
        addView(source.sideMenu)
    }

    fun showSpeaking(active: Boolean) = mascot.showSpeaking(active)

    fun expand(show: Boolean, animate: Boolean = true) {
        if (expanded == show && animate) return
        if (!show) roster?.resetMenu()
        expanded = show
        panel.animate().cancel()
        mascot.visibility = if (show) VISIBLE else GONE
        panel.isEnabled = show
        panel.importantForAccessibility =
            if (show) IMPORTANT_FOR_ACCESSIBILITY_AUTO else IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        if (!animate || !voiceMotionEnabled()) {
            panel.alpha = if (show) 1f else 0f
            panel.translationY = 0f
            panel.visibility = if (show) VISIBLE else GONE
            return
        }
        if (show && panel.visibility != VISIBLE) {
            panel.alpha = 0f
            panel.translationY = -context.dp(5).toFloat()
            panel.visibility = VISIBLE
        }
        panel.animate().alpha(if (show) 1f else 0f).translationY(if (show) 0f else -context.dp(5).toFloat())
            .setInterpolator(DecelerateInterpolator()).setDuration(175).withEndAction {
                if (!expanded) panel.visibility = GONE
            }.start()
    }

    private fun edge() = safe.left + context.dp(60)
    private fun top() = safe.top + context.dp(5)
    private fun panelTop() = top() + toolbar.measuredHeight + context.dp(6)
    private fun sideLeft() = edge() + panel.measuredWidth + context.dp(6)
    private fun bottomLimit(height: Int) = height - safe.bottom - minOf(height / 5, context.dp(96))

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(width, height)
        // Keep the original left toolbar clearance and space for the game's edge controls.
        val right = width - safe.right - context.dp(if (width > height) 54 else 8)
        val available = (right - edge()).coerceAtLeast(0)
        toolbar.measure(atMost(available), exactly(context.dp(40)))
        if (panel.visibility == GONE) return

        val panelWidth = minOf(available, context.dp(284))
        val sideRoom = right - edge() - panelWidth - context.dp(6)
        roster?.placeMenuBeside(sideRoom >= context.dp(172))
        val vertical = (bottomLimit(height) - panelTop()).coerceIn(0, context.dp(260))
        panel.measure(exactly(panelWidth), atMost(vertical))
        if (mascot.visibility == VISIBLE) {
            mascot.measure(exactly(minOf(context.dp(94), panelWidth)), exactly(context.dp(43)))
        }
        roster?.sideMenu?.takeIf { it.visibility == VISIBLE }?.let { menu ->
            menu.measure(exactly(minOf(sideRoom, context.dp(206)).coerceAtLeast(0)), atMost(vertical))
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        toolbar.layout(edge(), top(), edge() + toolbar.measuredWidth, top() + toolbar.measuredHeight)
        if (panel.visibility == GONE) return
        panel.layout(edge(), panelTop(), edge() + panel.measuredWidth, panelTop() + panel.measuredHeight)
        if (mascot.visibility == VISIBLE) {
            val right = panel.right - context.dp(13)
            val bottom = panelTop() + context.dp(4)
            mascot.layout(right - mascot.measuredWidth, bottom - mascot.measuredHeight, right, bottom)
        }
        roster?.sideMenu?.takeIf { it.visibility == VISIBLE }?.let { menu ->
            val selectedTop = roster?.selectedRow?.takeIf { it.isShown }?.let { row ->
                row.getDrawingRect(anchor)
                offsetDescendantRectToMyCoords(row, anchor)
                anchor.top - context.dp(6)
            } ?: panelTop()
            val maxTop = (bottomLimit(height) - menu.measuredHeight).coerceAtLeast(panelTop())
            val menuTop = selectedTop.coerceIn(panelTop(), maxTop)
            menu.layout(sideLeft(), menuTop, sideLeft() + menu.measuredWidth, menuTop + menu.measuredHeight)
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN && !toolbar.contains(event)) {
            val insideMenu = roster?.sideMenu?.contains(event) == true
            if (expanded && (panel.contains(event) || insideMenu)) {
                super.dispatchTouchEvent(event)
                return true
            }
            if (expanded) dismiss()
            // An outside tap still reaches the game. The mascot is decorative.
            return false
        }
        return super.dispatchTouchEvent(event)
    }

    private fun exactly(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
    private fun atMost(size: Int) = MeasureSpec.makeMeasureSpec(size, MeasureSpec.AT_MOST)

    private fun View.contains(event: MotionEvent) =
        visibility == VISIBLE && event.x >= x && event.x < x + width && event.y >= y && event.y < y + height
}
