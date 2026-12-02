package com.example.kpzi.coop

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import com.example.R

internal val CoopPlayer.isSpeaking get() = online && inVoice && speaking && !serverMuted
internal val CoopPlayer.isMicActive get() = online && inVoice && micOn && !serverMuted
internal val CommsRed = 0xFF9C3028.toInt()

private val Portraits = intArrayOf(
    R.drawable.comms_portrait_rabbit, R.drawable.comms_portrait_cat,
    R.drawable.comms_portrait_frog, R.drawable.comms_portrait_chick,
)

internal class GameRoomRoster(
    context: Context,
    private val localLevel: (Int) -> Int,
    private val setLevel: (Int, Int) -> Unit,
    private val moderate: (Int, String) -> Unit,
) : LinearLayout(context) {
    private val title = context.commsText(14f, CommsText, bold = true)
    private val summary = context.commsText(11f, CommsSecondary)
    private val latency = context.commsText(10.5f, CommsAccent, bold = true)
    private val latencyBars = VoiceSignalBars(context)
    private val empty = context.commsText(12f, CommsSecondary).apply {
        setPadding(context.dp(5), context.dp(8), context.dp(5), context.dp(8))
    }
    private val list = LinearLayout(context).apply { orientation = VERTICAL }
    private val listScroll = menuScroll().apply {
        addView(LinearLayout(context).apply {
            orientation = VERTICAL
            addView(empty)
            addView(list)
        }, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        setOnScrollChangeListener { _, _, _, _, _ -> if (beside && selected != null) sideMenu.requestLayout() }
    }
    private val inlineMenu = menuScroll().apply { visibility = GONE }
    val sideMenu = menuScroll().apply {
        visibility = GONE
        background = context.voiceWoodFrame(ornaments = true)
        setPadding(context.dp(7), context.dp(6), context.dp(7), context.dp(6))
    }
    private val rows = linkedMapOf<Int, PlayerRow>()
    private var lobby: List<CoopPlayer> = emptyList()
    private var selected: Int? = null
    private var memberMenu: MemberMenu? = null
    private var kickDialog: AlertDialog? = null
    private var localId = 0
    private var voice = false
    private var beside = false
    private val ownHost get() = lobby.any { it.id == localId && it.isHost }
    val selectedRow: View? get() = rows[selected]?.root
    val inlineMenuOpen: Boolean get() = selected != null && !beside
    var onInlineMenuChanged: () -> Unit = {}

    private val header = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = VoiceMeadow(context)
        setPadding(context.dp(4), 0, context.dp(4), context.dp(3))
        addView(FrameLayout(context).apply {
            background = context.voiceSurface(VoiceRose, 9, VoiceRoseLine)
            addView(context.commsIcon(R.drawable.comms_headphones, VoiceWood),
                FrameLayout.LayoutParams(context.dp(17), context.dp(17), Gravity.CENTER))
        }, LayoutParams(context.dp(31), context.dp(31)))
        addView(LinearLayout(context).apply {
            orientation = VERTICAL
            addView(title)
            addView(summary)
        }, LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = context.dp(7) })
        addView(LinearLayout(context).apply {
            tag = "voice-latency"
            gravity = Gravity.CENTER_VERTICAL
            background = context.voiceSurface(VoiceSage, 11, VoiceSageLine)
            setPadding(context.dp(2), 0, context.dp(5), 0)
            addView(latencyBars, LayoutParams(context.dp(22), MATCH_PARENT))
            addView(latency)
        }, LayoutParams(WRAP_CONTENT, context.dp(23)).apply { marginStart = context.dp(4) })
    }

    init {
        orientation = VERTICAL
        addView(header, LayoutParams(MATCH_PARENT, context.dp(45)).apply { bottomMargin = context.dp(3) })
        addView(listScroll, LayoutParams(MATCH_PARENT, 0, 1f))
        addView(inlineMenu, LayoutParams(MATCH_PARENT, 0, 1f))
    }

    private fun menuScroll() = ScrollView(context).apply {
        isFillViewport = false
        isNestedScrollingEnabled = true
    }

    fun placeMenuBeside(enabled: Boolean) {
        if (beside == enabled) return
        beside = enabled
        memberMenu?.let { attachMemberMenu(it) }
        updateMenuVisibility()
    }

    fun render(players: List<CoopPlayer>?, localId: Int, voiceEnabled: Boolean, unavailable: Boolean) {
        this.localId = localId
        voice = voiceEnabled
        lobby = players.orEmpty()
        val online = lobby.count { it.online }
        val microphones = lobby.count { it.isMicActive }
        val ping = lobby.find { it.id == localId && it.online }?.latencyMs
        title.text = if (players == null) context.getString(R.string.voice_roster_title)
            else context.getString(R.string.voice_online_header, online)
        summary.text = when {
            unavailable -> context.getString(R.string.voice_reconnecting)
            voice && players != null -> context.getString(R.string.voice_mic_counts, microphones, online - microphones)
            else -> ""
        }
        latency.text = ping?.let { context.getString(R.string.voice_latency, it) }
            ?: context.getString(R.string.voice_latency_missing)
        latencyBars.update(ping)

        val ids = lobby.map { it.id }
        if (ids != rows.keys.toList()) {
            val previous = rows.toMap()
            rows.clear()
            list.removeAllViews()
            ids.forEachIndexed { index, id ->
                val row = previous[id] ?: PlayerRow(id)
                rows[id] = row
                list.addView(row.root, LayoutParams(MATCH_PARENT, context.dp(40)).apply {
                    if (index > 0) topMargin = context.dp(4)
                })
            }
        }
        val showOptions = lobby.any { canOpenMenu(it.id) }
        for (player in lobby) rows.getValue(player.id).render(player, showOptions, canOpenMenu(player.id))
        empty.visibility = if (players.isNullOrEmpty()) VISIBLE else GONE
        empty.text = context.getString(when {
            unavailable -> R.string.voice_reconnecting
            players == null -> R.string.voice_loading_roster
            else -> R.string.voice_empty_roster
        })
        selected?.let { if (it !in ids || !canOpenMenu(it)) resetMenu() }
        refreshMenu()
    }

    private fun canOpenMenu(id: Int) = id != localId && (voice || ownHost)

    fun resetMenu() {
        selected = null
        kickDialog?.dismiss()
        kickDialog = null
        memberMenu?.let { (it.root.parent as? ViewGroup)?.removeView(it.root) }
        memberMenu = null
        updateMenuVisibility()
    }

    private fun updateMenuVisibility() {
        val hasSelection = selected != null
        val inline = inlineMenuOpen
        header.visibility = if (inline) GONE else VISIBLE
        listScroll.visibility = header.visibility
        val inlineVisibility = if (inline) VISIBLE else GONE
        if (inlineMenu.visibility != inlineVisibility) {
            inlineMenu.visibility = inlineVisibility
            onInlineMenuChanged()
        }
        sideMenu.visibility = if (hasSelection && beside) VISIBLE else GONE
    }

    private fun attachMemberMenu(menu: MemberMenu) {
        (menu.root.parent as? ViewGroup)?.removeView(menu.root)
        (if (beside) sideMenu else inlineMenu).addView(menu.root, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    private data class MemberActions(val id: Int, val localSound: Boolean, val moderate: Boolean)

    private fun refreshMenu() {
        val player = lobby.find { it.id == selected } ?: return
        val capabilities = MemberActions(player.id, voice, ownHost)
        if (memberMenu?.actions != capabilities) {
            if (!capabilities.moderate) kickDialog?.dismiss()
            memberMenu?.let { (it.root.parent as? ViewGroup)?.removeView(it.root) }
            memberMenu = MemberMenu(capabilities).also(::attachMemberMenu)
            updateMenuVisibility()
        }
        memberMenu?.update(player)
    }

    private fun openMember(id: Int) {
        if (!canOpenMenu(id)) return
        if (selected == id) {
            resetMenu()
            return
        }
        kickDialog?.dismiss()
        selected = id
        refreshMenu()
        if (beside) sideMenu.scrollTo(0, 0) else inlineMenu.scrollTo(0, 0)
    }

    private fun askToKick(player: CoopPlayer) {
        if (!ownHost || selected != player.id || player.id == localId || kickDialog?.isShowing == true) return
        val dialog = AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.voice_kick_title, player.displayName))
            .setMessage(context.getString(R.string.voice_kick_prompt, player.displayName))
            .setNegativeButton(R.string.voice_cancel, null)
            .setPositiveButton(R.string.voice_kick) { _, _ ->
                // Check the current roster again if the host role changed while confirming.
                if (ownHost && selected == player.id && lobby.any { it.id == player.id }) {
                    moderate(player.id, "kick")
                    resetMenu()
                }
            }.create()
        dialog.setOnDismissListener { if (kickDialog === dialog) kickDialog = null }
        kickDialog = dialog
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(CommsRed)
    }

    @Suppress("DEPRECATION") // Native compact Android switch in the game activity.
    private inner class MemberMenu(val actions: MemberActions) {
        private val avatar = PlayerPortrait(context)
        private val name = context.commsText(14f, CommsText, bold = true)
        private val status = context.commsText(10.5f, CommsAccent, bold = true)
        private val wave = VoiceWave(context)
        private val statusBadge = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(4), 0, context.dp(4), 0)
            addView(wave, LayoutParams(context.dp(15), context.dp(11)).apply { marginEnd = context.dp(2) })
            addView(status)
        }
        private val volume = context.commsText(11.5f, CommsText, bold = true)
        private val volumeBar = SeekBar(context).apply {
            tag = "voice-local-volume"
            max = 200
            progressTintList = ColorStateList.valueOf(CommsAccent)
            progressBackgroundTintList = ColorStateList.valueOf(VoiceLine)
            thumbTintList = ColorStateList.valueOf(VoiceCard)
            contentDescription = context.getString(R.string.voice_volume_range)
        }
        private var current: CoopPlayer? = null
        private var previous = Int.MIN_VALUE
        private var trackingVolume = false
        private var localMute: Switch? = null
        private var forcedMute: Switch? = null
        private var forcedDeafen: Switch? = null
        val root = LinearLayout(context).apply { orientation = VERTICAL }

        init {
            root.addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = context.voiceSurface(VoiceRose, 10, VoiceRoseLine)
                setPadding(context.dp(5), context.dp(4), context.dp(4), context.dp(4))
                addView(avatar, LayoutParams(context.dp(34), context.dp(34)))
                addView(LinearLayout(context).apply {
                    orientation = VERTICAL
                    addView(name)
                    addView(statusBadge, LayoutParams(WRAP_CONTENT, context.dp(16)))
                }, LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = context.dp(6) })
                addView(action("×", context.getString(R.string.voice_manage_close), ::resetMenu),
                    LayoutParams(context.dp(27), context.dp(28)))
            }, LayoutParams(MATCH_PARENT, context.dp(46)).apply { bottomMargin = context.dp(4) })

            if (actions.localSound) {
                volume.setPadding(context.dp(5), context.dp(3), 0, 0)
                root.addView(volume, LayoutParams(MATCH_PARENT, context.dp(19)))
                root.addView(volumeBar, LayoutParams(MATCH_PARENT, context.dp(26)))
                volumeBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                        if (!fromUser) return
                        setLevel(actions.id, progress)
                        previous = progress
                        volume.text = context.getString(R.string.voice_local_volume, progress)
                    }
                    override fun onStartTrackingTouch(bar: SeekBar) { trackingVolume = true }
                    override fun onStopTrackingTouch(bar: SeekBar) { trackingVolume = false }
                })
                localMute = addSwitch(R.string.voice_mute_locally) {
                    val saved = localLevel(actions.id)
                    setLevel(actions.id, if (saved < 0) -saved - 1 else -(saved + 1))
                    if (current != null) updateLocalVolume()
                }
            }
            if (actions.moderate) {
                if (voice) {
                    forcedMute = addSwitch(R.string.voice_force_mute) { control ->
                        val state = current ?: return@addSwitch
                        control.isChecked = state.serverMuted
                        if (ownHost) moderate(state.id, if (state.serverMuted) "unmute" else "mute")
                    }
                    forcedDeafen = addSwitch(R.string.voice_force_deafen) { control ->
                        val state = current ?: return@addSwitch
                        control.isChecked = state.serverDeafened
                        if (ownHost) moderate(state.id, if (state.serverDeafened) "undeafen" else "deafen")
                    }
                }
                addAction(R.string.voice_kick, CommsRed) { current?.let(::askToKick) }
            }
        }

        fun update(player: CoopPlayer) {
            if (current != player) {
                current = player
                val speaking = voice && player.isSpeaking
                name.text = player.displayName
                status.setText(when {
                    speaking -> R.string.voice_speaking
                    player.online -> R.string.voice_quiet
                    else -> R.string.voice_offline
                })
                statusBadge.background = context.voiceSurface(
                    if (speaking) VoiceSage else VoiceCard, 6,
                    if (speaking) VoiceSageLine else VoiceRoseLine,
                )
                wave.showSpeaking(speaking)
                avatar.bind(player, speaking)
                forcedMute?.isChecked = player.serverMuted
                forcedDeafen?.isChecked = player.serverDeafened
            }
            if (actions.localSound) updateLocalVolume()
        }

        private fun updateLocalVolume() {
            val saved = localLevel(actions.id)
            if (trackingVolume || previous == saved) return
            previous = saved
            val level = (if (saved < 0) -saved - 1 else saved).coerceIn(0, 200)
            volume.text = context.getString(R.string.voice_local_volume, level)
            volumeBar.progress = level
            volumeBar.isEnabled = saved >= 0
            localMute?.isChecked = saved < 0
        }

        private fun addSwitch(label: Int, click: (Switch) -> Unit): Switch = Switch(context).apply {
            setText(label)
            contentDescription = context.getString(label)
            textSize = 11.5f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(CommsText)
            showText = false
            switchMinWidth = context.dp(32)
            switchPadding = context.dp(4)
            thumbTintList = ColorStateList.valueOf(0xFFFFFDF6.toInt())
            trackTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(0xFF78A85D.toInt(), 0xFFB99D82.toInt()),
            )
            setPadding(context.dp(5), 0, context.dp(4), 0)
            background = context.voiceButton(VoiceCard, 7)
            setOnClickListener { click(this) }
            root.addView(this, LayoutParams(MATCH_PARENT, context.dp(28)).apply { topMargin = context.dp(2) })
        }

        private fun addAction(label: Int, color: Int, click: () -> Unit) {
            val text = context.getString(label)
            root.addView(action(text, text, click).apply {
                textSize = 11.5f
                setTextColor(color)
                background = context.voiceButton(VoiceRose, 8, VoiceRoseLine)
                gravity = Gravity.CENTER_VERTICAL
                setPadding(context.dp(6), 0, context.dp(4), 0)
            }, LayoutParams(MATCH_PARENT, context.dp(28)).apply { topMargin = context.dp(3) })
        }
    }

    private fun action(label: String, description: String, onClick: () -> Unit) =
        context.commsText(15f, CommsText, bold = true).apply {
            text = label
            gravity = Gravity.CENTER
            contentDescription = description
            background = context.voiceButton(VoiceHoney, 8)
            isFocusable = true
            setOnClickListener { onClick() }
        }

    private val CoopPlayer.displayName get() = name.ifBlank { context.getString(R.string.voice_player_name, id) }

    private inner class PlayerRow(private val id: Int) {
        private val avatar = PlayerPortrait(context)
        private val crown = context.commsIcon(R.drawable.comms_crown, VoiceGold)
        private val name = context.commsText(12.5f, CommsText, bold = true)
        private val detail = context.commsText(10.5f, CommsSecondary)
        private val wave = VoiceWave(context)
        private val mic = context.commsIcon(R.drawable.comms_mic_off, CommsRed)
        private val sound = context.commsIcon(R.drawable.comms_headphones, CommsSecondary)
        private val signal = VoiceSignalBars(context)
        private val options = action("⋯", "") { openMember(id) }
        private var previous: CoopPlayer? = null
        private var lastOptions = View.GONE
        private var lastLocal = false
        private var lastVoice = false
        val root = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(5), 0, context.dp(5), 0)
            addView(avatar, LayoutParams(context.dp(32), context.dp(32)))
            addView(LinearLayout(context).apply {
                orientation = VERTICAL
                addView(LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    addView(crown, LayoutParams(context.dp(11), context.dp(11)).apply { marginEnd = context.dp(3) })
                    addView(name, LayoutParams(0, WRAP_CONTENT, 1f))
                })
                addView(LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    addView(detail, LayoutParams(0, WRAP_CONTENT, 1f))
                    addView(wave, LayoutParams(context.dp(14), context.dp(13)).apply { marginStart = context.dp(2) })
                })
            }, LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = context.dp(6); marginEnd = context.dp(3) })
            addView(indicator(mic), LayoutParams(context.dp(19), context.dp(27)))
            addView(indicator(sound), LayoutParams(context.dp(19), context.dp(27)))
            addView(signal, LayoutParams(context.dp(22), context.dp(27)))
            addView(options, LayoutParams(context.dp(29), context.dp(33)).apply { marginStart = context.dp(3) })
        }

        private fun indicator(icon: View) = FrameLayout(context).apply {
            addView(icon, FrameLayout.LayoutParams(context.dp(14), context.dp(14), Gravity.CENTER))
        }

        fun render(player: CoopPlayer, showOptionsColumn: Boolean, showMenu: Boolean) {
            val menuVisibility = if (showMenu) VISIBLE else if (showOptionsColumn) INVISIBLE else GONE
            val local = player.id == localId
            if (previous == player && menuVisibility == lastOptions && local == lastLocal && voice == lastVoice) return

            val speaking = voice && player.isSpeaking
            name.text = player.displayName
            name.contentDescription = if (player.isHost) context.getString(R.string.voice_host_name, player.displayName)
                else player.displayName
            crown.visibility = if (player.isHost) VISIBLE else GONE
            val online = context.getString(if (player.online) R.string.voice_online else R.string.voice_offline)
            detail.text = when {
                speaking -> "$online · ${context.getString(R.string.voice_speaking)}"
                local -> "$online · ${context.getString(R.string.voice_you)}"
                else -> online
            }
            val states = mutableListOf(detail.text.toString())
            if (voice) {
                states += context.getString(if (player.isMicActive) R.string.voice_mic_enabled else R.string.voice_mic_disabled)
                states += context.getString(if (player.listening) R.string.voice_listening else R.string.voice_not_listening)
            }
            detail.contentDescription = states.joinToString(" · ")
            wave.showSpeaking(speaking)
            avatar.bind(player, speaking)
            if (previous == null || previous?.isSpeaking != player.isSpeaking || voice != lastVoice || local != lastLocal) {
                val fill = when {
                    speaking -> VoiceSpeakingFill
                    local -> VoiceSage
                    else -> VoiceCard
                }
                root.background = context.voiceSurface(fill, 8, if (speaking) VoiceSpeakingGold else VoiceLine).apply {
                    if (speaking) setStroke(context.dp(2), VoiceSpeakingGold)
                }
            }
            val indicatorsVisibility = if (voice) VISIBLE else GONE
            (mic.parent as View).visibility = indicatorsVisibility
            (sound.parent as View).visibility = indicatorsVisibility
            mic.setImageResource(if (player.isMicActive) R.drawable.comms_mic else R.drawable.comms_mic_off)
            mic.imageTintList = ColorStateList.valueOf(if (player.isMicActive) CommsAccent else CommsRed)
            sound.imageTintList = ColorStateList.valueOf(when {
                player.listening -> CommsAccent
                player.serverDeafened || player.selfDeafened -> CommsRed
                else -> CommsSecondary
            })
            sound.alpha = if (player.inVoice || player.serverDeafened) 1f else .58f
            signal.update(player.latencyMs.takeIf { player.online })
            options.visibility = menuVisibility
            options.contentDescription = context.getString(R.string.voice_manage, player.displayName)
            previous = player
            lastOptions = menuVisibility
            lastLocal = local
            lastVoice = voice
        }
    }
}

private class PlayerPortrait(context: Context) : FrameLayout(context) {
    private val portrait = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
    private val dot = View(context)
    private var lastId = 0
    private var lastName: String? = null
    private var online: Boolean? = null
    private var speaking: Boolean? = null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        addView(portrait, LayoutParams(context.dp(25), context.dp(25), Gravity.CENTER))
        addView(dot, LayoutParams(context.dp(8), context.dp(8), Gravity.END or Gravity.BOTTOM))
    }

    fun bind(player: CoopPlayer, active: Boolean) {
        if (lastId != player.id || lastName != player.name) {
            portrait.setImageResource(Portraits[Math.floorMod(player.id xor player.name.hashCode(), Portraits.size)])
            (portrait.drawable as? BitmapDrawable)?.setFilterBitmap(false)
            lastId = player.id
            lastName = player.name
        }
        if (online != player.online) {
            online = player.online
            dot.background = context.voiceSurface(if (player.online) 0xFF679746.toInt() else 0xFF8D7C69.toInt(), 4, VoiceCard)
        }
        if (speaking != active) {
            speaking = active
            val ring = context.voiceSurface(if (active) VoiceSage else VoiceHoney, 8, VoiceLine)
            if (active) ring.setStroke(context.dp(2), VoiceSpeakingBorder)
            background = ring
            animate().cancel()
            scaleX = 1f
            scaleY = 1f
            if (active && voiceMotionEnabled()) {
                scaleX = 1.06f
                scaleY = 1.06f
                animate().scaleX(1f).scaleY(1f).setDuration(190L).start()
            }
        }
    }
}

internal fun Context.commsText(size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
    textSize = size
    maxLines = 1
    ellipsize = TextUtils.TruncateAt.END
    setTextColor(color)
    if (bold) setTypeface(typeface, Typeface.BOLD)
}
