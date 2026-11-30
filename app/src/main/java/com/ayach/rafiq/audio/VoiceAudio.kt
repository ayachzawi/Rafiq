package com.ayach.rafiq.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** Peak level of a PCM16 little-endian buffer, 0..1. */
private fun peakOf(buf: ByteArray, from: Int = 0, to: Int = buf.size): Float {
    var peak = 0
    var i = from
    while (i + 1 < to) {
        val s = (buf[i].toInt() and 0xFF) or (buf[i + 1].toInt() shl 8)
        val a = abs(s.toShort().toInt())
        if (a > peak) peak = a
        i += 2
    }
    return peak / 32768f
}

/**
 * Puts the device in voice-call mode so the platform echo canceller can hear what we play,
 * and routes playback to the loudspeaker unless headphones are connected.
 */
class CallAudioMode(context: Context) {
    private val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var previousMode = am.mode

    @Suppress("DEPRECATION")
    fun enter() {
        previousMode = am.mode
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        val headphoneTypes = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_USB_HEADSET,
        )
        if (Build.VERSION.SDK_INT >= 31) {
            val devices = am.availableCommunicationDevices
            val target = devices.firstOrNull { it.type in headphoneTypes }
                ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            if (target != null) am.setCommunicationDevice(target)
        } else {
            val hasHeadset = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in headphoneTypes }
            am.isSpeakerphoneOn = !hasHeadset
        }
    }

    @Suppress("DEPRECATION")
    fun exit() {
        if (Build.VERSION.SDK_INT >= 31) am.clearCommunicationDevice()
        else am.isSpeakerphoneOn = false
        am.mode = previousMode
    }
}

/** Records 16 kHz mono PCM16 in 40 ms chunks. */
class MicRecorder(private val onChunk: (pcm: ByteArray, peak: Float) -> Unit) {
    private var record: AudioRecord? = null
    private var aec: AcousticEchoCanceler? = null
    private var ns: NoiseSuppressor? = null
    @Volatile private var running = false
    private var thread: Thread? = null

    @SuppressLint("MissingPermission") // caller checks RECORD_AUDIO before start()
    fun start() {
        val rate = 16000
        val chunkBytes = rate / 25 * 2 // 40 ms
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION, rate,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, chunkBytes * 4)
        )
        if (AcousticEchoCanceler.isAvailable()) aec = AcousticEchoCanceler.create(rec.audioSessionId)?.apply { enabled = true }
        if (NoiseSuppressor.isAvailable()) ns = NoiseSuppressor.create(rec.audioSessionId)?.apply { enabled = true }
        record = rec
        running = true
        rec.startRecording()
        thread = Thread({
            val buf = ByteArray(chunkBytes)
            while (running) {
                val n = rec.read(buf, 0, buf.size)
                if (n > 0) onChunk(buf.copyOf(n), peakOf(buf, 0, n))
            }
        }, "rafiq-mic").apply { start() }
    }

    fun stop() {
        running = false
        thread?.join(300)
        thread = null
        try { record?.stop() } catch (_: Exception) {}
        record?.release(); record = null
        aec?.release(); aec = null
        ns?.release(); ns = null
    }
}

/**
 * Streams 24 kHz mono PCM16 from the model. Writes in 20 ms slices so [onLevel]
 * roughly follows what is being heard (used to move the companion's mouth).
 */
class PcmPlayer(private val onLevel: (Float) -> Unit) {
    private val rate = 24000
    private val queue = LinkedBlockingQueue<ByteArray>()
    @Volatile private var running = false
    @Volatile private var generation = 0
    private var track: AudioTrack? = null
    private var thread: Thread? = null

    fun start() {
        val min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(min, rate / 5 * 2)) // ~200 ms
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track = t
        running = true
        t.play()
        thread = Thread({
            val slice = rate / 50 * 2 // 20 ms
            while (running) {
                val chunk = queue.poll(100, TimeUnit.MILLISECONDS)
                if (chunk == null) { onLevel(0f); continue }
                val gen = generation
                var off = 0
                while (off < chunk.size && running && gen == generation) {
                    val len = minOf(slice, chunk.size - off)
                    t.write(chunk, off, len)
                    onLevel(peakOf(chunk, off, off + len))
                    off += len
                }
            }
        }, "rafiq-player").apply { start() }
    }

    fun enqueue(pcm: ByteArray) { if (running) queue.offer(pcm) }

    /** Drops everything queued or buffered (user interrupted the companion). */
    fun flush() {
        generation++
        queue.clear()
        track?.let { try { it.pause(); it.flush(); it.play() } catch (_: Exception) {} }
        onLevel(0f)
    }

    fun stop() {
        running = false
        queue.clear()
        thread?.join(300)
        thread = null
        try { track?.stop() } catch (_: Exception) {}
        track?.release(); track = null
        onLevel(0f)
    }
}
