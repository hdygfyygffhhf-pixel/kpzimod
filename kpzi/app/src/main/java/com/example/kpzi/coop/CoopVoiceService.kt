package com.example.kpzi.coop

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.util.concurrent.TimeUnit
import java.util.concurrent.ConcurrentHashMap

data class CoopVoiceStatus(val code: String? = null, val connected: Boolean = false, val mic: Boolean = false, val error: String? = null)

class CoopVoiceService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val client = OkHttpClient.Builder().pingInterval(10, TimeUnit.SECONDS).build()
    @Volatile private var connection: WebSocket? = null
    @Volatile private var playback: CoopVoicePlayback? = null
    private var capture: CoopVoiceCapture? = null
    private var generation = 0
    private var attempt = 0
    private var code: String? = null
    private var token: String? = null
    private var micRequested = false
    private var serverMuted = false
    private var muteRevision = 0L
    @Volatile private var hearing = true
    private val levels = ConcurrentHashMap<Int, Int>()
    private fun preferences(room: String) = getSharedPreferences("coop_voice_levels_$room", Context.MODE_PRIVATE)
    private data class MicReport(val code: String, val token: String, val enabled: Boolean, val revision: Long, val generation: Int)
    private val micReport = MutableStateFlow<MicReport?>(null)

    private val control = Messenger(Handler(Looper.getMainLooper()) { request ->
        when (request.what) {
            QueryVoice -> {
                val state = mutableStatus.value
                val answer = Message.obtain(null, QueryVoice).apply {
                    data = Bundle().apply {
                        putString(RoomCode, state.code)
                        putBoolean("connected", state.connected)
                        putBoolean(UseMic, state.mic)
                        putString("error", state.error)
                    }
                }
                runCatching { request.replyTo?.send(answer) }
            }
            SetVolume -> if (code == request.data.getString(RoomCode) && code != null) {
                val player = request.data.getInt("player")
                if (player > 0) levels[player] = request.data.getInt("level", 100).coerceIn(0, 200)
            }
            StopVoice -> if (code == request.data.getString(RoomCode) && code != null) finish()
            MuteVoice -> if (code == request.data.getString(RoomCode) && code != null) mute()
        }
        true
    })

    override fun onCreate() {
        super.onCreate()
        instance = this
        scope.launch {
            val api = CoopApi()
            micReport.filterNotNull().collect { report ->
                // Keep writes ordered when the user toggles the microphone during a request.
                while (micReport.value == report) {
                    try {
                        api.setMic(report.code, report.token, report.enabled, report.revision)
                        break
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: CoopApiException) {
                        if (e.httpStatus in 400..499 && e.httpStatus != 429) break
                    } catch (_: Exception) {
                        // A transient connection error may be reported before the socket closes.
                    }
                    delay(1_500)
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder = control.binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            Exit -> finish()
            Mute -> mute()
            Open -> {
                val nextCode = intent.getStringExtra(RoomCode)
                val nextToken = intent.getStringExtra(RoomToken)
                if (nextCode?.matches(Regex("[0-9]{6}")) != true || nextToken?.matches(Regex("[A-Za-z0-9_-]{32}")) != true) {
                    finish()
                    return START_NOT_STICKY
                }
                val newRoom = code != nextCode || token != nextToken
                if (newRoom) {
                    clearAudio()
                    serverMuted = false
                    muteRevision = 0
                    hearing = true
                    levels.clear()
                    preferences(nextCode).all.forEach { (player, level) ->
                        if (level is Int) player.toIntOrNull()?.let { levels[it] = level.coerceIn(0, 200) }
                    }
                }
                code = nextCode
                token = nextToken
                micRequested = !serverMuted && intent.getBooleanExtra(UseMic, false) &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                try {
                    foreground()
                    if (newRoom || connection == null) {
                        attempt = 0
                        connect()
                    } else syncMic()
                } catch (_: Exception) {
                    finish("เปิดช่องเสียงไม่ได้ ลองอีกครั้งจากหน้าห้อง")
                }
            }
            else -> finish()
        }
        return START_NOT_STICKY
    }

    private fun foreground() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(Channel, "เสียงเล่นด้วยกัน", NotificationManager.IMPORTANCE_LOW))
        val builder = Notification.Builder(this, Channel)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setColor(0xFF537239.toInt())
            .setContentTitle("เสียงเล่นด้วยกัน · #$code")
            .setContentText(if (micRequested) "เปิดไมค์อยู่" else "ปิดไมค์ · ฟังเพื่อน")
            .setOnlyAlertOnce(true)
            .setOngoing(true)
        if (micRequested) builder.addAction(action("ปิดไมค์", Mute, 488))
        builder.addAction(action("ออกจากเสียง", Exit, 489))
        var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        if (micRequested && android.os.Build.VERSION.SDK_INT >= 30) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        ServiceCompat.startForeground(this, 481, builder.build(), type)
    }

    private fun action(title: String, action: String, request: Int) = Notification.Action.Builder(
        null, title,
        PendingIntent.getService(this, request, Intent(this, CoopVoiceService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
    ).build()

    private fun connect() {
        val room = code ?: return
        val key = token ?: return
        val version = ++generation
        mutableStatus.value = CoopVoiceStatus(code = room)
        connection = client.newWebSocket(Request.Builder().url(CoopConfig.VOICE_WS).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send((byteArrayOf(0x4b, 0x40) + key.toByteArray(Charsets.US_ASCII)).toByteString())
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                if (bytes.size < 2 || bytes[0] != 0x4b.toByte()) return
                when (bytes[1].toInt() and 255) {
                    0xc0 -> scope.launch {
                        if (version != generation || connection !== webSocket || mutableStatus.value.connected) return@launch
                        try {
                            applyPolicy(bytes)
                            if (hearing) openPlayback()
                            attempt = 0
                            mutableStatus.value = CoopVoiceStatus(code = room, connected = true)
                            syncMic()
                            foreground()
                            while (version == generation && connection === webSocket) {
                                delay(8_000)
                                if (connection === webSocket) webSocket.send(KeepAlive)
                            }
                        } catch (_: Exception) { finish("เปิดเสียงไม่ได้") }
                    }
                    0xc1 -> if (connection === webSocket && hearing) playback?.offer(bytes.toByteArray())
                    0xc3 -> scope.launch {
                        if (version != generation || connection !== webSocket) return@launch
                        try {
                            applyPolicy(bytes)
                            if (hearing && mutableStatus.value.connected) openPlayback()
                            syncMic()
                            foreground()
                        } catch (_: Exception) { finish("เปิดเสียงไม่ได้") }
                    }
                    0xc2 -> scope.launch { if (version == generation) finish("ห้องปิดหรือไม่ได้เปิดเสียง") }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = reconnect(version)
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = reconnect(version)
        })
        scope.launch {
            delay(7_000)
            if (version == generation && !mutableStatus.value.connected) reconnect(version)
        }
    }

    private fun reconnect(version: Int) {
        scope.launch {
            if (version != generation || code == null) return@launch
            clearAudio()
            attempt = (attempt + 1).coerceAtMost(8)
            mutableStatus.value = CoopVoiceStatus(code = code)
            val next = generation
            delay(1_250L * attempt)
            if (next == generation && code != null) connect()
        }
    }

    private fun openPlayback() {
        if (playback == null) playback = CoopVoicePlayback { id -> levels[id] ?: 100 }
    }

    private fun applyPolicy(bytes: ByteString) {
        if (bytes.size < 7) return
        val flags = bytes[2].toInt()
        val nextRevision = (3..6).fold(0L) { revision, i ->
            (revision shl 8) or (bytes[i].toLong() and 255L)
        }
        serverMuted = flags and 1 != 0
        if (serverMuted || (muteRevision != 0L && nextRevision != muteRevision)) micRequested = false
        muteRevision = nextRevision
        hearing = flags and 6 == 0
        if (!hearing) {
            playback?.close()
            playback = null
        }
    }

    private fun syncMic() {
        if (!mutableStatus.value.connected) return
        val room = code ?: return
        val key = token ?: return
        val socket = connection ?: return
        if (micRequested && capture == null) {
            try {
                capture = CoopVoiceCapture(send = { data ->
                    if (socket.queueSize() <= 8_000) socket.send(data.toByteString())
                }, onError = { scope.launch { if (connection === socket) mute("เปิดไมค์ไม่ได้") } })
            } catch (_: Exception) { mute("เปิดไมค์ไม่ได้"); return }
        } else if (!micRequested) {
            capture?.close()
            capture = null
        }
        mutableStatus.value = CoopVoiceStatus(code = room, connected = true, mic = micRequested)
        micReport.value = MicReport(room, key, micRequested, muteRevision, generation)
    }

    private fun mute(error: String? = null) {
        if (code == null) return
        micRequested = false
        syncMic()
        foreground()
        if (error != null) mutableStatus.value = mutableStatus.value.copy(error = error)
    }

    private fun clearAudio() {
        micReport.value = null
        generation++
        capture?.close()
        capture = null
        playback?.close()
        playback = null
        connection?.cancel()
        connection = null
    }

    private fun finish(error: String? = null) {
        clearAudio()
        code = null
        token = null
        mutableStatus.value = CoopVoiceStatus(error = error)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) = finish()

    override fun onDestroy() {
        clearAudio()
        if (instance === this) instance = null
        mutableStatus.value = CoopVoiceStatus(error = mutableStatus.value.error)
        scope.cancel()
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
        super.onDestroy()
    }

    companion object {
        private const val Channel = "kpzi_coop_voice"
        private const val Open = "com.example.kpzi.voice.OPEN"
        private const val Mute = "com.example.kpzi.voice.MUTE"
        private const val Exit = "com.example.kpzi.voice.EXIT"
        internal const val QueryVoice = 1
        internal const val StopVoice = 2
        internal const val MuteVoice = 3
        internal const val SetVolume = 4
        internal const val RoomCode = "room"
        private const val RoomToken = "token"
        internal const val UseMic = "mic"
        private val KeepAlive = byteArrayOf(0x4b, 0x42).toByteString()
        @Volatile private var instance: CoopVoiceService? = null
        private val mutableStatus = MutableStateFlow(CoopVoiceStatus())
        val status = mutableStatus.asStateFlow()

        fun open(context: Context, ticket: CoopTicket, mic: Boolean) = open(context, ticket.code, ticket.token, mic)

        internal fun open(context: Context, code: String, token: String, mic: Boolean): Boolean {
            mutableStatus.value = mutableStatus.value.copy(error = null)
            return runCatching {
                ContextCompat.startForegroundService(context, Intent(context, CoopVoiceService::class.java)
                    .setAction(Open).putExtra(RoomCode, code).putExtra(RoomToken, token)
                    .putExtra(UseMic, mic))
                true
            }.getOrElse {
                mutableStatus.value = mutableStatus.value.copy(error = "เปิดช่องเสียงไม่ได้ ลองใหม่จากหน้าห้อง")
                false
            }
        }

        fun stop(code: String) {
            val service = instance ?: return
            service.scope.launch {
                if (service.code == code) service.finish()
            }
        }
    }
}
