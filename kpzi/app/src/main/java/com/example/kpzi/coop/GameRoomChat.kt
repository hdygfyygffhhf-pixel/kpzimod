package com.example.kpzi.coop

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.text.InputFilter
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import com.example.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

internal class GameRoomChat(private val activity: Activity, private val room: GameCommsSession) {
    private val api = CoopApi()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var after = 0L
    private var closed = false
    private var sending = false
    private var sendError = false
    private lateinit var chat: GameRoomChatView

    fun open(onClose: () -> Unit): Dialog {
        val dialog = Dialog(activity, R.style.GameRoomChatDialog)
        chat = GameRoomChatView(activity, room.code, room.memberId, dialog::dismiss, ::send)
        val shell = object : FrameLayout(activity) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val available = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
                chat.layoutParams.width = available.coerceIn(0, activity.dp(620))
                super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            }
        }.apply {
            isFocusableInTouchMode = true
            setOnClickListener { dialog.dismiss() }
            addView(chat, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER))
        }
        ViewCompat.setOnApplyWindowInsetsListener(shell) { view, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            val gap = activity.dp(8)
            view.setPadding(safe.left + gap, safe.top + gap, safe.right + gap, safe.bottom + gap)
            insets
        }
        dialog.setContentView(shell)
        dialog.setOnDismissListener {
            scope.cancel()
            onClose()
        }
        dialog.window?.let { window ->
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        }
        dialog.show()
        dialog.window?.setLayout(MATCH_PARENT, MATCH_PARENT)
        ViewCompat.requestApplyInsets(shell)
        shell.requestFocus()
        scope.launch {
            while (!closed) {
                try {
                    val entries = api.chat(room.code, room.token, after)
                    after = maxOf(after, entries.maxOfOrNull { it.id } ?: 0)
                    chat.addMessages(entries)
                    if (!sendError) chat.setNotice(null)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: CoopApiException) {
                    closed = e.httpStatus in setOf(401, 403, 404, 410)
                    if (closed) chat.setAvailable(false)
                    if (closed || !sendError) {
                        chat.setNotice(if (closed) "ห้องปิดหรือปิดแชทแล้ว" else "กำลังเชื่อมต่อแชทใหม่…")
                    }
                } catch (_: Exception) {
                    if (!sendError) chat.setNotice("กำลังเชื่อมต่อแชทใหม่…")
                }
                delay(2_500)
            }
        }
        return dialog
    }

    private fun send() {
        val text = chat.draft.trim()
        if (closed || sending || text.isBlank()) return
        sending = true
        sendError = false
        chat.setSending(true)
        chat.setNotice(null)
        scope.launch {
            try {
                val message = api.sendChat(room.code, room.token, text)
                chat.addMessages(listOf(message), follow = true)
                if (chat.draft.trim() == text) chat.clearDraft()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (!closed) {
                    sendError = true
                    chat.setNotice("ส่งไม่ได้ แตะส่งเพื่อลองอีกครั้ง")
                }
            } finally {
                sending = false
                chat.setSending(false)
            }
        }
    }
}

private val ChatCanvas = Color.rgb(248, 242, 253)
private val ChatPaper = Color.rgb(255, 252, 255)
private val ChatBorder = Color.rgb(229, 216, 241)
private val ChatText = Color.rgb(39, 28, 49)
private val ChatMuted = Color.rgb(108, 92, 124)
private val ChatPurple = Color.rgb(99, 53, 182)
private val ChatLilacText = Color.rgb(231, 216, 252)
private val ChatTint = Color.rgb(238, 226, 252)

internal class GameRoomChatView(
    context: Context, code: String, private val localId: Int, close: () -> Unit, private val send: () -> Unit,
) : LinearLayout(context) {
    private val messages = sortedMapOf<Long, CoopChatMessage>()
    private val clock = DateFormat.getTimeInstance(DateFormat.SHORT)
    private var available = true
    private var sending = false
    private var firstSync = true
    private var followOnLayout = false
    private val rows = LinearLayout(context).apply {
        orientation = VERTICAL
        setPadding(context.dp(14), context.dp(10), context.dp(14), context.dp(12))
    }
    private val scroll = ScrollView(context).apply {
        isFillViewport = true
        isVerticalScrollBarEnabled = false
        addView(rows, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }
    private val empty = LinearLayout(context).apply {
        gravity = Gravity.CENTER
        orientation = VERTICAL
        addView(context.commsIcon(R.drawable.comms_chat, ChatPurple).apply {
            background = context.rounded(ChatTint, 16)
            setPadding(context.dp(12), context.dp(12), context.dp(12), context.dp(12))
        }, LayoutParams(context.dp(46), context.dp(46)))
        addView(context.commsText(14f, ChatMuted).apply { text = "กำลังโหลดข้อความ…" },
            LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = context.dp(8) })
    }
    private val latest = context.commsText(12f, ChatPurple, bold = true).apply {
        gravity = Gravity.CENTER
        text = "ข้อความล่าสุด ↓"
        minHeight = context.dp(44)
        setPadding(context.dp(14), 0, context.dp(14), 0)
        background = context.commsRipple(ChatTint, 20)
        visibility = View.GONE
        setOnClickListener { scrollToLatest() }
    }
    private val notice = context.commsText(12f, ChatMuted).apply {
        maxLines = 2
        setPadding(context.dp(16), context.dp(5), context.dp(16), context.dp(3))
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        visibility = View.GONE
    }
    private val editor = EditText(context).apply {
        hint = "พิมพ์ข้อความถึงเพื่อน…"
        setTextColor(ChatText)
        setHintTextColor(ChatMuted)
        textSize = 15f
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_ACTION_SEND
        maxLines = 3
        minHeight = context.dp(46)
        gravity = Gravity.CENTER_VERTICAL or Gravity.START
        setPadding(context.dp(14), context.dp(8), context.dp(14), context.dp(8))
        background = context.rounded(ChatPaper, 15).apply { setStroke(context.dp(1), ChatBorder) }
        filters = arrayOf(InputFilter.LengthFilter(400))
        setOnEditorActionListener { _, action, event ->
            val keyboardSend = event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN && !event.isShiftPressed
            if (action != EditorInfo.IME_ACTION_SEND && !keyboardSend) return@setOnEditorActionListener false
            send()
            true
        }
    }
    private val submit = iconButton(R.drawable.comms_send, "ส่งข้อความ", ChatPaper, ChatPurple, send)

    init {
        orientation = VERTICAL
        background = context.rounded(ChatCanvas, 19)
        clipToOutline = true
        isClickable = true
        addView(header(code, close), LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        addView(View(context).apply { setBackgroundColor(ChatBorder) }, LayoutParams(MATCH_PARENT, context.dp(1)))
        addView(FrameLayout(context).apply {
            addView(scroll, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(empty, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
            addView(latest, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
                .apply { bottomMargin = context.dp(6) })
        }, LayoutParams(MATCH_PARENT, 0, 1f))
        addView(notice, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        addView(LinearLayout(context).apply {
            gravity = Gravity.BOTTOM
            setPadding(context.dp(12), context.dp(7), context.dp(12), context.dp(10))
            addView(editor, LayoutParams(0, WRAP_CONTENT, 1f))
            addView(submit, LayoutParams(context.dp(46), context.dp(46)).apply { marginStart = context.dp(8) })
        }, LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        editor.doAfterTextChanged { updateSend() }
        updateSend()
        scroll.setOnScrollChangeListener { _, _, _, _, _ -> updateLatest() }
        rows.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (followOnLayout) scroll.post(::followLatestIfReady)
        }
        scroll.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            val oldHeight = oldBottom - oldTop
            if (bottom - top != oldHeight && isNearLatest(oldHeight)) scrollToLatest()
            else updateLatest()
        }
    }

    val draft: String get() = editor.text.toString()

    fun clearDraft() = editor.text.clear()

    fun setSending(value: Boolean) {
        sending = value
        updateSend()
    }

    fun setAvailable(value: Boolean) {
        available = value
        editor.isEnabled = value
        updateSend()
    }

    fun setNotice(value: String?) {
        notice.text = value
        notice.visibility = if (value.isNullOrEmpty()) View.GONE else View.VISIBLE
    }

    fun addMessages(entries: List<CoopChatMessage>, follow: Boolean = false) {
        val stick = firstSync || follow || isNearLatest()
        firstSync = false
        var changed = false
        for (entry in entries.sortedBy { it.id }) {
            if (messages.containsKey(entry.id)) continue
            if (messages.size >= 80 && entry.id < messages.firstKey()) continue
            val index = messages.headMap(entry.id).size
            messages[entry.id] = entry
            rows.addView(messageRow(entry), index)
            if (messages.size > 80) {
                messages.remove(messages.firstKey())
                rows.removeViewAt(0)
            }
            changed = true
        }
        empty.visibility = if (messages.isEmpty()) View.VISIBLE else View.GONE
        if (messages.isEmpty()) (empty.getChildAt(1) as TextView).text = "ยังไม่มีข้อความในห้องนี้"
        if (changed) {
            if (stick) scrollToLatest()
            else scroll.post { updateLatest() }
        }
    }

    private fun updateSend() {
        submit.isEnabled = available && !sending && draft.isNotBlank()
        submit.alpha = if (submit.isEnabled) 1f else .45f
    }

    private fun isNearLatest(viewHeight: Int = scroll.height) =
        rows.height - scroll.scrollY - viewHeight <= context.dp(40)

    private fun updateLatest() {
        latest.visibility = if (messages.isNotEmpty() && !isNearLatest()) View.VISIBLE else View.GONE
    }

    private fun scrollToLatest() {
        followOnLayout = true
        scroll.post(::followLatestIfReady)
    }

    private fun followLatestIfReady() {
        if (!followOnLayout || rows.isLayoutRequested) return
        followOnLayout = false
        scroll.scrollTo(0, (rows.height - scroll.height).coerceAtLeast(0))
        updateLatest()
    }

    private fun iconButton(icon: Int, label: String, tint: Int, fill: Int, click: () -> Unit) = FrameLayout(context).apply {
        isFocusable = true
        contentDescription = label
        background = context.commsRipple(fill, 14)
        addView(context.commsIcon(icon, tint), FrameLayout.LayoutParams(context.dp(21), context.dp(21), Gravity.CENTER))
        setOnClickListener { click() }
    }

    private fun header(code: String, close: () -> Unit) = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(context.dp(14), context.dp(8), context.dp(10), context.dp(8))
        setBackgroundColor(ChatPaper)
        addView(context.commsIcon(R.drawable.comms_chat, ChatPurple).apply {
            background = context.rounded(ChatTint, 14)
            setPadding(context.dp(11), context.dp(11), context.dp(11), context.dp(11))
        }, LayoutParams(context.dp(44), context.dp(44)))
        addView(LinearLayout(context).apply {
            orientation = VERTICAL
            addView(context.commsText(17f, ChatText, bold = true).apply { text = "แชทฟาร์ม" })
            addView(context.commsText(12f, ChatMuted).apply { text = "ห้อง #$code" })
        }, LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = context.dp(10) })
        addView(iconButton(R.drawable.comms_close, "ปิดแชท", ChatMuted, ChatCanvas, close),
            LayoutParams(context.dp(44), context.dp(44)))
    }

    private fun messageRow(entry: CoopChatMessage) = FrameLayout(context).apply {
        val own = entry.senderId == localId
        val bubbleText = if (own) ChatPaper else ChatText
        val maxWidth = context.dp((resources.configuration.screenWidthDp - 102).coerceIn(116, 416))
        val bubble = LinearLayout(context).apply {
            orientation = VERTICAL
            background = context.rounded(if (own) ChatPurple else ChatPaper, 14).apply {
                if (!own) setStroke(context.dp(1), ChatBorder)
            }
            setPadding(context.dp(12), context.dp(7), context.dp(12), context.dp(7))
            if (!own) addView(context.commsText(12f, ChatPurple, bold = true).apply {
                text = entry.senderName.ifBlank { "ผู้เล่น ${entry.senderId}" }
                this.maxWidth = maxWidth
            })
            addView(TextView(context).apply {
                textSize = 15f
                setTextColor(bubbleText)
                text = entry.text
                this.maxWidth = maxWidth
            })
            if (entry.at > 0) addView(context.commsText(10f, if (own) ChatLilacText else ChatMuted).apply {
                text = clock.format(Date(entry.at))
                ellipsize = TextUtils.TruncateAt.END
            }, LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { gravity = Gravity.END })
        }
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = context.dp(7) }
        addView(bubble, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, if (own) Gravity.RIGHT else Gravity.LEFT))
    }
}
