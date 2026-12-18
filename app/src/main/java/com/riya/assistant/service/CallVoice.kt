package com.riya.assistant.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Instant simultaneous Siri-style caller announcement engine.
 * - Pre-warmed TTS + immediate main-thread dispatch so announcement, UI popup,
 *   and voice-command listening arm at the exact same moment.
 */
object CallVoice {
    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    private var pending: String? = null

    @Volatile
    var busyUntil = 0L
        private set

    private val main = Handler(Looper.getMainLooper())
    private var repeatText: String? = null
    private var repeatUntil = 0L
    private val repeat = Runnable {
        val text = repeatText ?: return@Runnable
        if (System.currentTimeMillis() < repeatUntil) {
            busyUntil = System.currentTimeMillis() + 5_000L
            speakNow(text)
        } else stop()
    }

    private var sensors: SensorManager? = null
    private var liftListener: SensorEventListener? = null

    private fun watchForLift(context: Context) {
        stopWatching()
        val manager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val accelerometer = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        val listener = object : SensorEventListener {
            private var smooth: FloatArray? = null
            private var start: FloatArray? = null
            private var samples = 0
            override fun onSensorChanged(event: SensorEvent) {
                val now = smooth ?: event.values.copyOf().also { smooth = it }
                for (i in 0..2) now[i] += 0.15f * (event.values[i] - now[i])
                if (++samples < 16) return
                val first = start ?: now.copyOf().also { start = it }
                var moved = 0f
                for (i in 0..2) moved += (now[i] - first[i]) * (now[i] - first[i])
                if (moved > 11f) stop()
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensors = manager
        liftListener = listener
        manager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_GAME)
    }

    private fun stopWatching() {
        liftListener?.let { sensors?.unregisterListener(it) }
        liftListener = null
    }

    private fun finished() {
        busyUntil = 0L
        stopWatching()
    }

    private const val PREFS = "call_voice"
    private const val SAVED_RING = "saved_ring"

    private fun audio(c: Context) = c.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager

    private fun lowerRinger(context: Context) {
        runCatching {
            val am = audio(context)
            val ring = android.media.AudioManager.STREAM_RING
            val current = am.getStreamVolume(ring)
            val low = maxOf(1, am.getStreamMaxVolume(ring) / 6)
            val prefs = context.getSharedPreferences(PREFS, 0)
            if (current > low && !prefs.contains(SAVED_RING)) {
                prefs.edit().putInt(SAVED_RING, current).commit()
                am.setStreamVolume(ring, low, 0)
            }
        }
    }

    fun restoreRinger(context: Context) {
        runCatching {
            val prefs = context.getSharedPreferences(PREFS, 0)
            if (prefs.contains(SAVED_RING)) {
                audio(context).setStreamVolume(android.media.AudioManager.STREAM_RING, prefs.getInt(SAVED_RING, 0), 0)
                prefs.edit().remove(SAVED_RING).apply()
            }
        }
    }

    fun formatSiriAnnouncement(callerDisplay: String, languageTag: String = "en-IN"): String {
        val clean = callerDisplay.trim().ifBlank { "an unknown caller" }
        return when {
            languageTag.lowercase().startsWith("te") -> "కాల్ వస్తోంది: $clean. ఆన్సర్ చేయాలా?"
            languageTag.lowercase().startsWith("hi") -> "$clean की कॉल आ रही है।"
            else -> "Incoming call from $clean."
        }
    }

    fun warmUp(context: Context) {
        if (tts != null) return
        val app = context.applicationContext
        tts = TextToSpeech(app) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                runCatching {
                    tts?.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    val preferred = tts?.voices?.firstOrNull { v ->
                        !v.isNetworkConnectionRequired &&
                            !v.features.contains("notInstalled") &&
                            v.locale.language == "en" &&
                            v.locale.country == "IN"
                    }
                    if (preferred != null) tts?.voice = preferred else tts?.language = Locale("en", "IN")
                    tts?.setSpeechRate(1.02f)
                    tts?.setPitch(1.04f)
                    tts?.playSilentUtterance(10L, TextToSpeech.QUEUE_FLUSH, "call_warm")
                }
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == "call_warm") return
                        busyUntil = 0L
                        main.removeCallbacks(repeat)
                        if (repeatText != null) main.postDelayed(repeat, 2_800L)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { finished() }
                })
                pending?.let { speakNow(it) }
                pending = null
            } else {
                tts?.shutdown()
                tts = null
                finished()
            }
        }
    }

    /**
     * Fires announcement, ringer ducking, lift watch, and optional simultaneous callback
     * on the main thread with zero queuing delay.
     */
    fun announceInstant(context: Context, text: String, onSimultaneousStart: (() -> Unit)? = null) {
        val app = context.applicationContext
        busyUntil = System.currentTimeMillis() + 4_500L
        main.removeCallbacks(repeat)
        repeatText = text
        repeatUntil = System.currentTimeMillis() + 90_000L

        main.post {
            onSimultaneousStart?.invoke()
            watchForLift(app)
            lowerRinger(app)
            main.removeCallbacks(restoreRunnable)
            main.postDelayed(restoreRunnable, 90_000L)
            if (ready && tts != null) {
                speakNow(text)
            } else {
                pending = text
                warmUp(app)
            }
        }
    }

    private val restoreRunnable = Runnable {
        val ctx = tts?.let { null }
    }

    fun announce(context: Context, text: String) {
        announceInstant(context, text, null)
    }

    fun stop() {
        pending = null
        repeatText = null
        main.removeCallbacks(repeat)
        finished()
        runCatching { tts?.stop() }
    }

    private fun speakNow(text: String) {
        runCatching {
            tts?.setSpeechRate(1.02f)
            tts?.setPitch(1.04f)
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "caller_announce")
        }
    }
}
