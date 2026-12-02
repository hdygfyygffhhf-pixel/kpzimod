package com.example.kpzi.coop

import android.content.Context
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.R

internal class GameVoiceHud(
    private val context: Context,
    private val roster: GameRoomRoster,
    onToggle: () -> Unit,
    onMic: () -> Unit,
    onListen: () -> Unit,
    onChat: () -> Unit,
    onExit: () -> Unit,
) {
    private val count = context.commsText(14f, CommsText, bold = true).apply { gravity = Gravity.CENTER }
    private val micIcon = context.commsIcon(R.drawable.comms_mic_off, CommsRed)
    private val chevron = context.commsIcon(R.drawable.comms_chevron, VoiceWood)
    private val micButton = iconButton(micIcon, R.string.voice_mic_on, VoiceRose, onMic).apply { tag = "voice-mic" }
    private val arrowButton = iconButton(chevron, R.string.voice_expand, VoiceLilac, onToggle)
    private val countButton = LinearLayout(context).apply {
        gravity = Gravity.CENTER
        isFocusable = true
        background = context.voiceButton(VoiceCard, 8)
        addView(context.commsIcon(R.drawable.comms_people, VoiceWood), toolbarCell(16, 16))
        addView(count, toolbarCell(23))
        setOnClickListener { onToggle() }
    }
    private val toolbar = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(context.dp(6), context.dp(5), context.dp(6), context.dp(5))
        background = context.voiceWoodFrame()
        addView(countButton, toolbarCell(47))
        addView(micButton, toolbarCell(36).apply { marginStart = context.dp(3) })
        addView(arrowButton, toolbarCell(30).apply { marginStart = context.dp(3) })
    }
    private val listen = footerAction(R.drawable.comms_headphones, R.string.voice_join, onListen, VoiceSage, CommsAccent)
        .apply { box.tag = "voice-listening-toggle" }
    private val chat = footerAction(R.drawable.comms_chat, R.string.voice_text_chat, onChat, VoiceLilac, VoiceBerry)
        .apply { box.tag = "voice-chat-button" }
    private val exit = footerAction(R.drawable.comms_leave, R.string.voice_disconnect_label, onExit, VoiceRose, CommsRed)
        .apply {
            box.tag = "voice-leave"
            box.contentDescription = context.getString(R.string.voice_disconnect)
        }
    private var roomHasActions = false
    private val footer = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(listen.box, LinearLayout.LayoutParams(0, -1, 1f))
        addView(chat.box, LinearLayout.LayoutParams(0, -1, 1f).apply { marginStart = context.dp(4) })
        addView(exit.box, LinearLayout.LayoutParams(0, -1, 1f).apply { marginStart = context.dp(4) })
    }
    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = context.voiceWoodFrame(ornaments = true)
        setPadding(context.dp(8), context.dp(7), context.dp(8), context.dp(8))
        addView(roster, LinearLayout.LayoutParams(-1, -2, 1f))
        addView(footer, LinearLayout.LayoutParams(-1, context.dp(37)).apply { topMargin = context.dp(5) })
    }
    val root = GameCommsDock(context, toolbar, panel, onToggle).apply {
        attachMenu(roster)
        visibility = View.GONE
        translationZ = context.dp(8).toFloat()
    }

    init {
        roster.onInlineMenuChanged = ::updateFooterVisibility
    }

    private fun toolbarCell(width: Int, height: Int = -1) =
        LinearLayout.LayoutParams(context.dp(width), if (height < 0) height else context.dp(height))

    private fun iconButton(icon: ImageView, description: Int, fill: Int, onClick: () -> Unit) = FrameLayout(context).apply {
        isFocusable = true
        contentDescription = context.getString(description)
        background = context.voiceButton(fill, 8, buttonBorder(fill))
        setOnClickListener { onClick() }
        addView(icon, FrameLayout.LayoutParams(context.dp(17), context.dp(17), Gravity.CENTER))
    }

    private data class FooterAction(val box: LinearLayout, val label: TextView, val icon: ImageView)

    private fun footerAction(
        resource: Int,
        label: Int,
        onClick: () -> Unit,
        fill: Int = VoiceHoney,
        tint: Int = VoiceWood,
    ): FooterAction {
        val caption = context.commsText(10.5f, tint, bold = true).apply { setText(label) }
        val icon = context.commsIcon(resource, tint)
        val box = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            isFocusable = true
            contentDescription = context.getString(label)
            background = context.voiceButton(fill, 10, buttonBorder(fill))
            setPadding(context.dp(4), 0, context.dp(4), 0)
            addView(icon, toolbarCell(14, 14))
            addView(caption, LinearLayout.LayoutParams(-2, -2).apply { marginStart = context.dp(3) })
            setOnClickListener { onClick() }
        }
        return FooterAction(box, caption, icon)
    }

    fun render(
        room: GameCommsSession,
        players: List<CoopPlayer>?,
        localMic: Boolean,
        inVoice: Boolean,
        voiceReady: Boolean,
        rosterUnavailable: Boolean,
    ) {
        val own = players?.find { it.id == room.memberId }
        val visibleMic = room.voice && (own?.isMicActive ?: localMic)
        val playerCount = players?.count { it.online }
        count.text = playerCount?.toString() ?: "—"
        countButton.contentDescription = playerCount?.let { context.getString(R.string.voice_toolbar_count, it) }
            ?: context.getString(R.string.voice_loading_count)
        chevron.rotation = if (root.expanded) 180f else 0f
        arrowButton.contentDescription = context.getString(if (root.expanded) R.string.voice_collapse else R.string.voice_expand)
        micButton.visibility = if (room.voice) View.VISIBLE else View.GONE
        if (micButton.isActivated != visibleMic) {
            micButton.isActivated = visibleMic
            val tint = if (visibleMic) VoiceSage else VoiceRose
            micButton.background = context.voiceButton(tint, 8, buttonBorder(tint))
            micIcon.setImageResource(if (visibleMic) R.drawable.comms_mic else R.drawable.comms_mic_off)
            micIcon.imageTintList = ColorStateList.valueOf(if (visibleMic) CommsAccent else CommsRed)
        }
        micButton.contentDescription = context.getString(when {
            own?.serverMuted == true -> R.string.voice_mic_locked
            visibleMic -> R.string.voice_mic_off
            else -> R.string.voice_mic_on
        })
        listen.box.visibility = micButton.visibility
        chat.box.visibility = if (room.chat) View.VISIBLE else View.GONE
        exit.box.visibility = if (room.voice && inVoice) View.VISIBLE else View.GONE
        roomHasActions = room.voice || room.chat
        updateFooterVisibility()
        chat.box.contentDescription = context.getString(R.string.voice_open_chat)
        setFooterGap(chat.box, room.voice)
        setFooterGap(exit.box, room.voice || room.chat)
        val deafened = own?.serverDeafened == true || own?.selfDeafened == true
        if (listen.box.isActivated != deafened) {
            listen.box.isActivated = deafened
            val fill = if (deafened) VoiceRose else VoiceSage
            val tint = if (deafened) CommsRed else CommsAccent
            listen.box.background = context.voiceButton(fill, 10, buttonBorder(fill))
            listen.icon.imageTintList = ColorStateList.valueOf(tint)
            listen.label.setTextColor(tint)
        }
        listen.label.setText(when {
            own?.serverDeafened == true -> R.string.voice_deafened
            !inVoice -> R.string.voice_join
            !voiceReady -> R.string.voice_connecting
            own?.selfDeafened == true -> R.string.voice_undeafen
            else -> R.string.voice_deafen
        })
        listen.box.contentDescription = listen.label.text
        if (root.expanded) {
            root.showSpeaking(room.voice && players?.any { it.isSpeaking } == true)
            roster.render(players, room.memberId, room.voice, rosterUnavailable)
        }
    }

    private fun setFooterGap(view: View, afterAnotherButton: Boolean) {
        val params = view.layoutParams as LinearLayout.LayoutParams
        val gap = if (afterAnotherButton) context.dp(4) else 0
        if (params.marginStart != gap) {
            params.marginStart = gap
            view.layoutParams = params
        }
    }

    private fun updateFooterVisibility() {
        footer.visibility = if (roomHasActions && !roster.inlineMenuOpen) View.VISIBLE else View.GONE
    }

    private fun buttonBorder(fill: Int) = when (fill) {
        VoiceSage -> VoiceSageLine
        VoiceRose -> VoiceRoseLine
        VoiceLilac -> VoiceLilacLine
        else -> VoiceLine
    }
}
