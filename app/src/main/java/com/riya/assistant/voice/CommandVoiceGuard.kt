package com.riya.assistant.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.ParcelFileDescriptor
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max

/**
 * "Only my voice" for COMMANDS (the wake word is checked by the wake service).
 *
 * Phones give the microphone to one recorder at a time, so recording "beside" the speech recognizer can make it hear silence.
 * Instead, this class is the ONLY recorder: it records the microphone itself and passes the same audio to the recognizer through
 * a pipe (RecognizerIntent.EXTRA_AUDIO_SOURCE, Android 13+). The command that is understood is then exactly the audio that is
 * compared with your voiceprint, with no second recorder involved.
 */
class CommandVoiceGuard(private val context: Context) {

    private class Session {
        val ring = FloatArray(SR * 8)
        @Volatile var pos = 0
        @Volatile var filled = 0
        @Volatile var run = true
        @Volatile var loudSamples = 0          // samples that sound like speech
        @Volatile var writeStartedAt = 0L      // > 0 while a write to the recognizer pipe is in progress
        @Volatile var prefetch: Future<OwnerVoiceprintEngine.OwnerCheck?>? = null
    }

    @Volatile private var current: Session? = null
    private val pool = Executors.newSingleThreadExecutor { r -> Thread(r).apply { isDaemon = true } }

    /** True when this phone / Android version can pass our audio to the recognizer. */
    fun feedSupported(): Boolean = android.os.Build.VERSION.SDK_INT >= 33

    /**
     * Opens the microphone and returns the read end of a pipe for the recognizer, or null if the microphone could not be opened
     * (the caller then lets the recognizer listen normally).
     */
    @SuppressLint("MissingPermission")
    @Synchronized
    fun startFed(): ParcelFileDescriptor? {
        stop()
        val minBuf = AudioRecord.getMinBufferSize(SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) return null
        val rec = runCatching {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, SR, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, max(minBuf * 2, SR))
        }.getOrNull() ?: return null
        if (rec.state != AudioRecord.STATE_INITIALIZED) { runCatching { rec.release() }; return null }
        val pipe = runCatching { ParcelFileDescriptor.createPipe() }.getOrNull()
        if (pipe == null) { runCatching { rec.release() }; return null }
        val readEnd = pipe[0]
        val writeEnd = pipe[1]
        val s = Session()
        current = s
        Thread {
            val out = ParcelFileDescriptor.AutoCloseOutputStream(writeEnd)
            val buf = ShortArray(512)
            val bytes = ByteArray(buf.size * 2)
            val started = System.currentTimeMillis()
            try {
                rec.startRecording()
                // hard stop after 15 s so the microphone is never held by accident
                while (s.run && System.currentTimeMillis() - started < 15_000L) {
                    val n = rec.read(buf, 0, buf.size)
                    if (n <= 0) break
                    var p = s.pos
                    var loud = 0
                    for (i in 0 until n) {
                        val v = buf[i]
                        s.ring[p] = v / 32768f
                        p = (p + 1) % s.ring.size
                        if (abs(v.toInt()) > 1500) loud++
                        bytes[2 * i] = (v.toInt() and 0xFF).toByte()
                        bytes[2 * i + 1] = ((v.toInt() shr 8) and 0xFF).toByte()
                    }
                    s.pos = p
                    s.filled = minOf(s.ring.size, s.filled + n)
                    s.loudSamples += loud
                    s.writeStartedAt = System.currentTimeMillis()
                    out.write(bytes, 0, n * 2)       // blocks if the recognizer does not read; the controller's watchdog notices
                    s.writeStartedAt = 0L
                }
            } catch (_: Throwable) {
            } finally {
                s.writeStartedAt = 0L
                runCatching { out.close() }           // the recognizer sees end of audio
                runCatching { rec.stop() }
                runCatching { rec.release() }
            }
        }.apply { isDaemon = true; start() }
        return readEnd
    }

    /** The user spoke (about 0.3 s of clearly loud audio) while this session was recording. */
    fun heardSpeech(): Boolean = (current?.loudSamples ?: 0) > SR * 3 / 10

    /** The recognizer is not reading the pipe (it ignores our audio): writing has been blocked for a while. */
    fun feedStalled(): Boolean {
        val t = current?.writeStartedAt ?: 0L
        return t > 0L && System.currentTimeMillis() - t > 1200L
    }

    private fun snapshot(s: Session): FloatArray {
        val n = s.filled
        val start = (s.pos - n + s.ring.size) % s.ring.size
        return FloatArray(n) { s.ring[(start + it) % s.ring.size] }
    }

    private fun check(pcm: FloatArray, csv: String, strict: Boolean): OwnerVoiceprintEngine.OwnerCheck? {
        if (pcm.size < SR / 2) return null
        var peak = 0f
        for (x in pcm) peak = max(peak, abs(x))
        if (peak < 0.002f) return null
        val c = OwnerVoiceprintEngine.verifyOwner(context, pcm, csv, noisy = false, strict = strict)
        // no usable speech vector (too short / model missing) is "could not verify", never "someone else"
        return if (c.embedding == null) null else c
    }

    /** Starts comparing as soon as you stop talking, so the result is ready when the words arrive (no extra wait). */
    @Synchronized
    fun prefetch(csv: String, strict: Boolean) {
        val s = current ?: return
        if (s.prefetch != null || s.filled < SR / 2) return
        val snap = snapshot(s)
        s.prefetch = pool.submit(Callable { check(snap, csv, strict) })
    }

    /** The full check of the command audio (null = could not get usable audio, so the caller must not block the owner). */
    @Synchronized
    fun verifyCheck(enrolledCsv: String, strict: Boolean = false): OwnerVoiceprintEngine.OwnerCheck? {
        val s = current ?: return null
        s.run = false
        current = null
        s.prefetch?.let { f -> return runCatching { f.get(1500, TimeUnit.MILLISECONDS) }.getOrNull() }
        return check(snapshot(s), enrolledCsv, strict)
    }

    fun verify(enrolledCsv: String): Boolean? = verifyCheck(enrolledCsv)?.let { it.trust != OwnerVoiceprintEngine.Trust.OTHER }

    /** Releases the microphone now. The recorded audio stays available for [verifyCheck] until the next session starts. */
    fun stop() { current?.run = false }

    private companion object { const val SR = 16_000 }
}
