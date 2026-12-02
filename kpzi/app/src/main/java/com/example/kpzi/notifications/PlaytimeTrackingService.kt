package com.example.kpzi.notifications

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.os.SystemClock
import com.example.kpzi.KpziContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The embedded game holds this binding only while its playable activity is resumed. */
class PlaytimeTrackingService : Service() {
    private val container by lazy { KpziContainer.getInstance(applicationContext) }
    private data class Interval(val start: Long, val elapsedStart: Long) {
        fun end() = start + (SystemClock.elapsedRealtime() - elapsedStart).coerceAtLeast(0L)
    }
    private var interval: Interval? = null
    private var ticker: Job? = null

    override fun onBind(intent: Intent): IBinder {
        val gameId = intent.getStringExtra("gameId") ?: return Binder()
        if (interval != null) return Binder()
        val playing = Interval(System.currentTimeMillis(), SystemClock.elapsedRealtime())
        interval = playing
        enqueue {
            recover(container)
            container.settingsPreferences.startPlaytimeSession(
                playing.start, container.installedModRepository.getAllInstalledModsOnce().count { it.isEnabled }, "SMAPI", gameId,
            )
            val total = container.settingsPreferences.settingsFlow.first().totalPlaytimeSeconds
            if (interval === playing) container.notificationHelper.notifyPlaytimeUpdate(total, playing.start)
        }
        ticker = scope.launch {
            while (interval === playing) {
                delay(10_000)
                if (interval !== playing) break
                val end = playing.end()
                ordered.withLock {
                    container.settingsPreferences.checkpointPlaytime(end)
                    val settings = container.settingsPreferences.settingsFlow.first()
                    if (interval === playing && settings.activePlaytimeStartMs == playing.start) {
                        container.notificationHelper.notifyPlaytimeUpdate(settings.totalPlaytimeSeconds, playing.start)
                    }
                }
            }
        }
        return Binder()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        finishInterval()
        return false
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) finishInterval()
        stopSelf(startId)
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) = finishInterval()

    override fun onDestroy() {
        finishInterval()
        super.onDestroy()
    }

    private fun finishInterval() {
        val end = interval?.end() ?: return
        interval = null
        ticker?.cancel()
        container.notificationHelper.cancelPlaytimeNotification()
        enqueue { record(container, end, interruptedOnly = false) }
    }

    companion object {
        const val ACTION_STOP = "com.example.kpzi.action.STOP_PLAYTIME"
        // Outlive a destroyed service so a quick unbind/rebind writes stop before start.
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val ordered = Mutex()
        private fun enqueue(operation: suspend () -> Unit) {
            scope.launch { ordered.withLock { operation() } }
        }

        suspend fun recover(container: KpziContainer) {
            record(container, System.currentTimeMillis(), interruptedOnly = true)
        }

        private suspend fun record(container: KpziContainer, end: Long, interruptedOnly: Boolean) {
            val session = container.settingsPreferences.stopPlaytimeSession(end, interruptedOnly) ?: return
            container.playStatsRepository.recordCompletedSession(
                session.startedAtMs, session.endedAtMs, session.durationSeconds, session.activeModCount, session.launchMode,
            )
        }
    }
}
