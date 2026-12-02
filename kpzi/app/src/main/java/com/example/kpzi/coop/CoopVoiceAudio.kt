package com.example.kpzi.coop

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.os.Process
import java.util.ArrayDeque
import kotlin.concurrent.thread

internal const val VoiceSamples = 320 // 20 ms at 16 kHz
internal const val VoiceBytes = VoiceSamples * 2
private const val VoiceRate = 16_000
/** Voice activity detection: frames louder than this RMS count as speech. */
private const val VadThresholdRms = 600.0
/** Keep sending briefly after speech stops so words do not clip. */
private const val VadHangoverMs = 250L

/** One small jitter queue per speaker, mixed into one Android audio stream. */
internal class CoopVoicePlayback(private val level: (Int) -> Int) : AutoCloseable {
    private val queues = mutableMapOf<Int, ArrayDeque<ShortArray>>()
    private val track = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        .setAudioFormat(AudioFormat.Builder().setSampleRate(VoiceRate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setBufferSizeInBytes(AudioTrack.getMinBufferSize(VoiceRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            .coerceAtLeast(VoiceBytes * 2))
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()
    @Volatile private var running = true

    init {
        if (track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            error("เปิดลำโพงไม่ได้")
        }
        thread(name = "kpzi-voice-out", isDaemon = true) {
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
                track.play()
                val sum = IntArray(VoiceSamples)
                val samples = ShortArray(VoiceSamples)
                while (running) {
                    sum.fill(0)
                    synchronized(queues) {
                        val iterator = queues.entries.iterator()
                        while (iterator.hasNext()) {
                            val (id, queue) = iterator.next()
                            val gain = level(id)
                            queue.pollFirst()?.let { frame ->
                                if (gain != 0) for (i in sum.indices) sum[i] += frame[i] * gain / 100
                            }
                            if (queue.isEmpty()) iterator.remove()
                        }
                    }
                    for (i in sum.indices) samples[i] = sum[i].coerceIn(-32768, 32767).toShort()
                    if (track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING) < 0) break
                }
            } finally {
                runCatching { track.stop() }
                track.release()
            }
        }
    }

    fun offer(packet: ByteArray) {
        if (!running || packet.size != 6 + VoiceBytes) return
        val id = (2..5).fold(0) { value, i -> (value shl 8) or (packet[i].toInt() and 255) }
        if (level(id) == 0) return
        val frame = ShortArray(VoiceSamples) { i ->
            val offset = 6 + i * 2
            ((packet[offset].toInt() and 255) or (packet[offset + 1].toInt() shl 8)).toShort()
        }
        synchronized(queues) {
            val queue = queues.getOrPut(id) { ArrayDeque() }
            if (queue.size >= 5) queue.removeFirst()
            queue.addLast(frame)
        }
    }

    override fun close() { running = false }
}

internal class CoopVoiceCapture @SuppressLint("MissingPermission") constructor(
    send: (ByteArray) -> Unit,
    onError: () -> Unit,
) : AutoCloseable {
    private val recorder = AudioRecord(
        MediaRecorder.AudioSource.VOICE_COMMUNICATION, VoiceRate, AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
        AudioRecord.getMinBufferSize(VoiceRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            .coerceAtLeast(VoiceBytes * 2),
    )
    @Volatile private var running = true

    init {
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            error("เปิดไมค์ไม่ได้")
        }
        thread(name = "kpzi-voice-in", isDaemon = true) {
            var echo: AcousticEchoCanceler? = null
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
                echo = runCatching { AcousticEchoCanceler.create(recorder.audioSessionId)?.apply { enabled = true } }.getOrNull()
                if (running) recorder.startRecording()
                val pcm = ByteArray(VoiceBytes)
                val packet = ByteArray(2 + VoiceBytes).apply { this[0] = 0x4b; this[1] = 0x41 }
                var lastLoudAt = 0L
                while (running) {
                    var count = 0
                    while (running && count < pcm.size) {
                        val read = recorder.read(pcm, count, pcm.size - count, AudioRecord.READ_BLOCKING)
                        if (read <= 0) error("อ่านไมค์ไม่ได้")
                        count += read
                    }
                    if (running && count == pcm.size) {
                        // Voice activity detection: only send frames that carry speech.
                        // Keeps the relay's speaking flag truthful and saves bandwidth.
                        var sum = 0L
                        for (i in 0 until VoiceSamples) {
                            val s = ((pcm[i * 2].toInt() and 0xFF) or (pcm[i * 2 + 1].toInt() shl 8)).toShort().toInt()
                            sum += s * s
                        }
                        val rms = kotlin.math.sqrt(sum.toDouble() / VoiceSamples)
                        val now = System.currentTimeMillis()
                        if (rms > VadThresholdRms) lastLoudAt = now
                        if (now - lastLoudAt < VadHangoverMs) {
                            pcm.copyInto(packet, 2)
                            send(packet)
                        }
                    }
                }
            } catch (_: Exception) {
                if (running) onError()
            } finally {
                runCatching { recorder.stop() }
                echo?.release()
                recorder.release()
            }
        }
    }

    override fun close() {
        running = false
        runCatching { recorder.stop() }
    }
}
