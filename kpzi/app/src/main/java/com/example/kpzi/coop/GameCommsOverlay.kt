package com.example.kpzi.coop

import android.Manifest
import android.app.Activity
import android.app.Dialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.drawable.RippleDrawable
import android.widget.ImageView
import androidx.core.view.ViewCompat
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import android.view.View
import android.view.ViewGroup
import android.view.ContextThemeWrapper
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.kpzi.data.local.SettingsPreferences
import com.example.kpzi.ui.i18n.AppLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import okhttp3.WebSocket
import java.io.File
import java.io.IOException
import java.util.Locale

internal data class GameCommsSession(
    val code: String, val token: String, val memberId: Int, val chat: Boolean, val voice: Boolean,
    val language: AppLanguage = AppLanguage.THAI,
    val createdAt: Long = 0L,
    val showPlayerNameTags: Boolean = true,
) {
    companion object {
        fun decode(status: JSONObject, ticket: JSONObject, pid: Int, now: Long): GameCommsSession? {
            val code = status.optString("code")
            val token = ticket.optString("token")
            val stamp = status.optLong("updatedAt")
            val memberId = ticket.optInt("memberId")
            val chat = ticket.optBoolean("chatEnabled")
            val voice = ticket.optBoolean("voiceEnabled")
            val state = status.optString("state")
            val playing = state == "joined_farm" || state == "hosting" || state.startsWith("hosting:") ||
                state == "host_farm_loaded" || state == "client:Connected"
            if (!playing || status.optInt("players") < 1 || status.optInt("gamePid") != pid ||
                now - stamp !in 0..30_000 || stamp < ticket.optLong("createdAt") ||
                code != ticket.optString("code") || !code.matches(Regex("[0-9]{6}")) ||
                !token.matches(Regex("[A-Za-z0-9_-]{32}")) || memberId < 1) return null
            val language = AppLanguage.entries.find { it.code == ticket.optString("uiLanguage") } ?: AppLanguage.THAI
            return GameCommsSession(code, token, memberId, chat, voice, language,
                ticket.optLong("createdAt"), ticket.optBoolean("showPlayerNameTags", true))
        }

        fun read(context: Context): GameCommsSession? = runCatching {
            val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "kpzi-coop")
            val status = JSONObject(File(dir, "status.json").readText())
            val ticket = JSONObject(File(dir, "session.used.json").readText())
            decode(status, ticket, Process.myPid(), System.currentTimeMillis())
        }.getOrNull()
    }
}

/** Called by the SMAPI activity via Java reflection. All entry points run on Android's UI thread. */
object GameCommsOverlay {
    private val overlays = mutableMapOf<Activity, GameRoomControls>()

    @JvmStatic fun attach(activity: Activity) = overlays.getOrPut(activity) { GameRoomControls(activity) }.resume()
    @JvmStatic fun pause(activity: Activity) { overlays[activity]?.pause() }
    @JvmStatic fun detach(activity: Activity) { overlays.remove(activity)?.close() }
    @JvmStatic fun micAllowed(activity: Activity) { overlays[activity]?.micResult(true) }
    @JvmStatic fun micDenied(activity: Activity) { overlays[activity]?.micResult(false) }
    @JvmStatic fun nameTagSnapshot(code: String, member: Int, createdAt: Long, revision: Long): String? =
        GamePlayerTagState.read(code, member, createdAt, revision)
}

internal fun Context.dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()

internal fun Context.rounded(color: Int, radius: Int) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(radius).toFloat()
}

internal val CommsSurface = Color.rgb(252, 232, 191)
internal val CommsText = Color.rgb(68, 35, 22)
internal val CommsSecondary = Color.rgb(113, 73, 47)
internal val CommsAccent = Color.rgb(41, 87, 43)
internal val CommsActiveSurface = Color.rgb(218, 229, 165)

internal fun Context.commsIcon(resource: Int, tint: Int) = ImageView(this).apply {
    setImageResource(resource)
    imageTintList = ColorStateList.valueOf(tint)
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
}

internal fun Context.commsRipple(fill: Int, radius: Int) = RippleDrawable(
    ColorStateList.valueOf(Color.argb(33, 87, 43, 25)), rounded(fill, radius), rounded(Color.WHITE, radius),
)

private class GameRoomControls(private val activity: Activity) : ServiceConnection {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val api = CoopApi()
    private var session: GameCommsSession? = null
    private var revoked: GameCommsSession? = null
    private var refresh: Job? = null
    private var rosterJob: Job? = null
    private var rosterSocket: WebSocket? = null
    private var rosterLive = false
    private var rosterUnavailable = false
    private var players: List<CoopPlayer>? = null
    private var showPlayerNameTags: Boolean? = null
    private var dialog: Dialog? = null
    private var voice: Messenger? = null
    private var binding = false
    private var voiceCode: String? = null
    private var mic = false
    private var connected = false
    private var pendingUntil = 0L
    private var granted: GameCommsSession? = null
    private var asking: GameCommsSession? = null
    private var lastVoiceError: String? = null
    private var soundBusy = false
    private val moderating = mutableSetOf<Int>()
    private val own get() = players?.find { it.id == session?.memberId }

    private val voiceReplies = Messenger(Handler(Looper.getMainLooper()) { answer ->
        val room = session
        if (answer.what == CoopVoiceService.QueryVoice && refresh != null && room?.voice == true) {
            val current = answer.data.getString(CoopVoiceService.RoomCode)
            if (current == room.code && voiceCode != current) {
                levels(room).all.forEach { (key, value) ->
                    if (value is Int) key.toIntOrNull()?.let { sendLevel(room, it, value) }
                }
            }
            voiceCode = current
            connected = current == room.code && answer.data.getBoolean("connected")
            mic = connected && answer.data.getBoolean(CoopVoiceService.UseMic)
            val error = answer.data.getString("error")
            if (error != null && error != lastVoiceError && (current == room.code || pendingUntil > now())) show(error)
            if (current == room.code || error != null) pendingUntil = 0L
            lastVoiceError = error
            render()
        }
        true
    })

    private var language = AppLanguage.THAI
    private var voiceContext = localizedContext(language)
    private var hud = makeHud()
    private val root get() = hud.root

    private fun localizedContext(language: AppLanguage) = ContextThemeWrapper(activity, activity.theme).apply {
        applyOverrideConfiguration(Configuration(activity.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(language.code))
        })
    }

    private fun makeHud() = GameVoiceHud(
        context = voiceContext,
        roster = GameRoomRoster(voiceContext, ::readLevel, ::writeLevel, ::moderate),
        onToggle = ::togglePlayers,
        onMic = { session?.takeIf { it.voice }?.let(::toggleMic) },
        onListen = ::toggleListening,
        onChat = { session?.takeIf { it.chat }?.let(::openChat) },
        onExit = { session?.let { command(CoopVoiceService.StopVoice, it.code) } },
    )
    init {
        attachHud()
    }

    private fun attachHud() {
        activity.addContentView(root, FrameLayout.LayoutParams(-1, -1))
        ViewCompat.requestApplyInsets(root)
    }

    private fun now() = android.os.SystemClock.elapsedRealtime()

    fun resume() {
        if (refresh != null) return
        refresh = scope.launch {
            launch {
                SettingsPreferences(activity.applicationContext).settingsFlow
                    .map { it.showPlayerNameTags }
                    .distinctUntilChanged()
                    .catch { if (it !is IOException) throw it }
                    .collect { enabled ->
                        showPlayerNameTags = enabled
                        publishPlayerTags()
                    }
            }
            while (true) {
                val gameRoom = withContext(Dispatchers.IO) { GameCommsSession.read(activity) }
                if (gameRoom != null && gameRoom != revoked) revoked = null
                val current = gameRoom?.takeUnless { it == revoked }
                if (current != session) {
                    session?.let { command(CoopVoiceService.StopVoice, it.code) }
                    setSession(current)
                }
                granted?.let {
                    if (it == current) openVoice(it, true)
                    granted = null
                }
                if (current?.voice == true) command(CoopVoiceService.QueryVoice, current.code)
                delay(850)
            }
        }
    }

    fun pause() {
        refresh?.cancel()
        refresh = null
        GamePlayerTagState.clear(this)
        setSession(null)
    }

    fun close() {
        pause()
        scope.cancel()
        (root.parent as? ViewGroup)?.removeView(root)
    }

    fun micResult(allowed: Boolean) {
        val requested = asking ?: return
        asking = null
        if (allowed) granted = requested else show(voiceContext.getString(R.string.voice_permission))
    }

    private fun togglePlayers() {
        root.expand(!root.expanded)
        render()
    }

    private fun toggleMic(room: GameCommsSession) {
        if (own?.serverMuted == true) {
            show(voiceContext.getString(R.string.voice_locked_notice))
            return
        }
        if (voiceCode == room.code && (own?.isMicActive == true || mic)) {
            command(CoopVoiceService.MuteVoice, room.code)
        } else if (ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            openVoice(room, true)
        } else if (asking == null) {
            asking = room
            ActivityCompat.requestPermissions(activity, arrayOf(Manifest.permission.RECORD_AUDIO), 9137)
        }
    }

    private fun openVoice(room: GameCommsSession, useMic: Boolean) {
        if (now() < pendingUntil || (useMic && own?.serverMuted == true)) return
        if (CoopVoiceService.open(activity, room.code, room.token, useMic)) {
            pendingUntil = now() + 2_000
        } else show(voiceContext.getString(R.string.voice_open_error))
    }

    private fun toggleListening() {
        val room = session?.takeIf { it.voice } ?: return
        val player = own
        if (player?.serverDeafened == true) {
            show(voiceContext.getString(R.string.voice_sound_locked))
            return
        }
        if (soundBusy) return
        scope.launch {
            soundBusy = true
            try {
                val enabled = voiceCode != room.code || player?.selfDeafened == true
                api.setListening(room.code, room.token, enabled)
                if (session == room && enabled && voiceCode != room.code) openVoice(room, false)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (session == room) show(voiceContext.getString(R.string.voice_change_error))
            } finally {
                soundBusy = false
            }
        }
    }

    private fun moderate(id: Int, action: String) {
        val room = session ?: return
        if (own?.isHost != true || !moderating.add(id)) return
        scope.launch {
            try {
                api.moderate(room.code, room.token, id, action)
            } catch (e: CancellationException) {
                throw e
            } catch (e: CoopApiException) {
                if (session == room) show(voiceContext.getString(
                    if (e.httpStatus == 403) R.string.voice_host_only else R.string.voice_moderation_error,
                ))
            } catch (_: Exception) {
                if (session == room) show(voiceContext.getString(R.string.voice_moderation_error))
            } finally {
                moderating.remove(id)
            }
        }
    }

    private fun levels(room: GameCommsSession) =
        activity.getSharedPreferences("coop_voice_levels_${room.code}", Context.MODE_PRIVATE)

    private fun readLevel(id: Int) = session?.let { levels(it).getInt(id.toString(), 100) } ?: 100

    private fun writeLevel(id: Int, value: Int) {
        val room = session ?: return
        levels(room).edit().putInt(id.toString(), value).apply()
        sendLevel(room, id, value)
    }

    private fun sendLevel(room: GameCommsSession, id: Int, value: Int) =
        command(CoopVoiceService.SetVolume, room.code) {
            putInt("player", id)
            putInt("level", value.coerceAtLeast(0))
        }

    private fun setSession(current: GameCommsSession?) {
        if (current == session) return
        session = current
        GamePlayerTagState.clear(this)
        rosterJob?.cancel()
        rosterJob = null
        rosterSocket?.cancel()
        rosterSocket = null
        rosterLive = false
        rosterUnavailable = false
        players = null
        voiceCode = null
        mic = false
        connected = false
        pendingUntil = 0
        dialog?.dismiss()
        root.expand(false, animate = false)
        if (current != null && current.language != language) {
            (root.parent as? ViewGroup)?.removeView(root)
            language = current.language
            voiceContext = localizedContext(language)
            hud = makeHud()
            attachHud()
        }
        root.visibility = if (current == null) View.GONE else View.VISIBLE
        if (current == null) {
            if (binding) activity.unbindService(this)
            binding = false
            voice = null
            return
        }
        if (current.voice && !binding) {
            binding = activity.bindService(Intent(activity, CoopVoiceService::class.java), this, Context.BIND_AUTO_CREATE)
        } else if (!current.voice && binding) {
            activity.unbindService(this)
            binding = false
            voice = null
        }
        render()
        publishPlayerTags()
        rosterJob = scope.launch { watchRoster(current) }
    }

    private suspend fun watchRoster(room: GameCommsSession) {
        var nextHttp = 0L
        var nextHello = 0L
        var nextKeepAlive = 0L
        var socketStarted = 0L
        var retries = 0
        while (session == room) {
            val clock = now()
            if (!rosterLive && rosterSocket != null && clock - socketStarted >= 7_000L) {
                rosterSocket?.cancel()
                rosterSocket = null
                nextHello = clock + 3_000
            }
            if (rosterSocket == null && clock >= nextHello) {
                nextHello = clock + (1_000L shl retries.coerceAtMost(4))
                retries++
                socketStarted = clock
                rosterSocket = CoopRosterStream.open(room.token, { socket, lobby ->
                    scope.launch {
                        if (session != room || rosterSocket !== socket) return@launch
                        rosterLive = true
                        retries = 0
                        accept(lobby)
                    }
                }, { socket, closed ->
                    scope.launch {
                        if (session != room || rosterSocket !== socket) return@launch
                        if (closed != null) {
                            endRoom(room, closed)
                        } else {
                            rosterLive = false
                            rosterSocket = null
                            rosterUnavailable = true
                            publishPlayerTags()
                            render()
                        }
                    }
                })
            }
            if (clock >= nextKeepAlive && rosterSocket?.send(CoopRosterStream.keepAlive) == true) nextKeepAlive = clock + 8_000
            if (!rosterLive && clock >= nextHttp) {
                nextHttp = clock + 3_000
                try {
                    val lobby = api.lobby(room.code, room.token)
                    if (!rosterLive && session == room) accept(lobby)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!rosterLive && session == room) {
                        if (e is CoopApiException && e.httpStatus in listOf(401, 404, 410)) {
                            endRoom(room, false)
                        } else {
                            rosterUnavailable = true
                            publishPlayerTags()
                            render()
                        }
                    }
                }
            }
            delay(400)
        }
    }

    private fun endRoom(room: GameCommsSession, kicked: Boolean) {
        revoked = room
        command(CoopVoiceService.StopVoice, room.code)
        setSession(null)
        show(if (kicked) "เจ้าของห้องนำคุณออกจากห้อง" else "ช่องสื่อสารของห้องปิดแล้ว")
    }

    private fun accept(lobby: CoopLobby) {
        players = lobby.players
        rosterUnavailable = false
        publishPlayerTags()
        render()
    }

    private fun publishPlayerTags() {
        val room = session ?: return
        GamePlayerTagState.publish(this, room, showPlayerNameTags ?: room.showPlayerNameTags,
            players.takeUnless { rosterUnavailable }, realtime = rosterLive)
    }

    private fun render() {
        val room = session ?: return
        hud.render(room, players, mic, voiceCode == room.code, connected, rosterUnavailable)
    }

    private fun command(action: Int, code: String, dataForAction: Bundle.() -> Unit = {}) {
        val service = voice ?: return
        runCatching {
            service.send(Message.obtain(null, action).apply {
                replyTo = voiceReplies
                data = Bundle().apply {
                    putString(CoopVoiceService.RoomCode, code)
                    dataForAction()
                }
            })
        }
    }

    override fun onServiceConnected(name: ComponentName, service: IBinder) {
        if (!binding) return
        voice = Messenger(service)
        session?.let { command(CoopVoiceService.QueryVoice, it.code) }
    }

    override fun onServiceDisconnected(name: ComponentName) {
        voice = null
        voiceCode = null
        mic = false
        connected = false
        render()
    }

    private fun show(text: String) = Toast.makeText(activity, text, Toast.LENGTH_SHORT).show()

    private fun openChat(room: GameCommsSession) {
        if (dialog?.isShowing == true) return
        dialog = GameRoomChat(activity, room).open { dialog = null }
    }
}
