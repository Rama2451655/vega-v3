package com.riya.assistant.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.Spatializer
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.os.Build

enum class AudioOutputProfile(val label: String, val targetGainMb: Int, val bassStrength: Short, val virtStrength: Short) {
    BLUETOOTH("Bluetooth Hi-Res", 1500, 860, 1000),
    EARBUDS("Earbuds / Wired", 1500, 820, 1000),
    SPEAKER("Speaker Max Clarity", 1000, 500, 650)
}

enum class AtmosPreset(val label: String) {
    AUTO_ADAPTIVE("Auto Adaptive"),
    CINEMA_ATMOS("Cinema Atmos"),
    BASS_CLUB("Bass Club"),
    VOCAL_CLARITY("Vocal Clarity")
}

/**
 * Next-level Dolby Atmos-style 3D Spatial Audio & Mastering Engine v3.
 * Adds preset curves, thread-safe FX lifecycle, BT/earbud/speaker auto-switching,
 * and anti-clipping DynamicsProcessing limiting.
 */
object SpatialAudioEngine {
    private const val PREFS = "vega_spatial_audio"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_GAIN_MB = "gain_mb"
    private const val KEY_PRESET = "preset"

    private val lock = Any()
    private var loudness: LoudnessEnhancer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var equalizer: Equalizer? = null
    private var dynamics: DynamicsProcessing? = null
    private var callbackRegistered = false
    private var currentSessionId = 0

    fun isEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)

    fun setEnabled(ctx: Context, enabled: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) applyToSession(ctx, currentSessionId) else release()
    }

    fun getTargetGainMb(ctx: Context): Int =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_GAIN_MB, 1500)

    fun setTargetGainMb(ctx: Context, gainMb: Int) {
        val clamped = gainMb.coerceIn(0, 1500)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_GAIN_MB, clamped).apply()
        synchronized(lock) { runCatching { loudness?.setTargetGain(clamped) } }
    }

    fun getPreset(ctx: Context): AtmosPreset {
        val name = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PRESET, AtmosPreset.AUTO_ADAPTIVE.name)
        return runCatching { AtmosPreset.valueOf(name ?: AtmosPreset.AUTO_ADAPTIVE.name) }.getOrDefault(AtmosPreset.AUTO_ADAPTIVE)
    }

    fun setPreset(ctx: Context, preset: AtmosPreset) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_PRESET, preset.name).apply()
        if (isEnabled(ctx)) applyToSession(ctx, currentSessionId)
    }

    fun detectProfile(ctx: Context): AudioOutputProfile = runCatching {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val outs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        when {
            outs.any {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    it.type == 26
            } -> AudioOutputProfile.BLUETOOTH
            outs.any {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            } -> AudioOutputProfile.EARBUDS
            else -> AudioOutputProfile.SPEAKER
        }
    }.getOrDefault(AudioOutputProfile.SPEAKER)

    fun isHardwareSpatializerAvailable(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S_V2) return false
        return runCatching {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val sp = am.spatializer
            sp.immersiveAudioLevel != Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE && sp.isAvailable
        }.getOrDefault(false)
    }

    fun registerAutoRouteListener(ctx: Context) {
        if (callbackRegistered || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val app = ctx.applicationContext
        runCatching {
            val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.registerAudioDeviceCallback(object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                    if (isEnabled(app)) applyToSession(app, currentSessionId)
                }
                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                    if (isEnabled(app)) applyToSession(app, currentSessionId)
                }
            }, null)
            callbackRegistered = true
        }
    }

    fun applyToSession(ctx: Context, audioSessionId: Int = 0) {
        currentSessionId = audioSessionId
        if (!isEnabled(ctx)) return
        registerAutoRouteListener(ctx)

        synchronized(lock) {
            releaseLocked()
            val profile = detectProfile(ctx)
            val preset = getPreset(ctx)
            val effectiveGain = minOf(getTargetGainMb(ctx), profile.targetGainMb)

            val bassStrength = when (preset) {
                AtmosPreset.BASS_CLUB -> 1000.toShort()
                AtmosPreset.VOCAL_CLARITY -> (profile.bassStrength * 0.5f).toInt().toShort()
                AtmosPreset.CINEMA_ATMOS -> 880.toShort()
                AtmosPreset.AUTO_ADAPTIVE -> profile.bassStrength
            }
            val virtStrength = when (preset) {
                AtmosPreset.CINEMA_ATMOS -> 1000.toShort()
                AtmosPreset.VOCAL_CLARITY -> 550.toShort()
                else -> profile.virtStrength
            }

            runCatching {
                loudness = LoudnessEnhancer(audioSessionId).apply {
                    setTargetGain(effectiveGain)
                    enabled = true
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
                    val cfg = DynamicsProcessing.Config.Builder(
                        DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                        2,
                        true, 5,
                        true, 3,
                        true, 5,
                        true
                    ).build()
                    dynamics = DynamicsProcessing(0, audioSessionId, cfg).apply {
                        val limiter = DynamicsProcessing.Limiter(true, true, 0, 1f, 60f, 4f, -0.5f, 0f)
                        setLimiterAllChannelsTo(limiter)
                        enabled = true
                    }
                }
            }

            runCatching {
                bassBoost = BassBoost(0, audioSessionId).apply {
                    if (strengthSupported) setStrength(bassStrength)
                    enabled = true
                }
            }

            runCatching {
                virtualizer = Virtualizer(0, audioSessionId).apply {
                    if (strengthSupported) setStrength(virtStrength)
                    enabled = true
                }
            }

            runCatching {
                equalizer = Equalizer(0, audioSessionId).apply {
                    val bands = numberOfBands
                    val range = bandLevelRange
                    val minL = range[0]
                    val maxL = range[1]
                    for (b in 0 until bands) {
                        val curve = when (preset) {
                            AtmosPreset.BASS_CLUB -> when {
                                b == 0 -> 0.85f
                                b == bands - 1 -> 0.55f
                                else -> 0.30f
                            }
                            AtmosPreset.VOCAL_CLARITY -> when {
                                b == bands / 2 -> 0.78f
                                b == bands - 1 -> 0.55f
                                else -> 0.25f
                            }
                            AtmosPreset.CINEMA_ATMOS -> when {
                                b == 0 -> 0.72f
                                b == bands - 1 -> 0.75f
                                b == bands / 2 -> 0.35f
                                else -> 0.48f
                            }
                            AtmosPreset.AUTO_ADAPTIVE -> when (profile) {
                                AudioOutputProfile.BLUETOOTH -> if (b == 0) 0.65f else if (b == bands - 1) 0.60f else 0.35f
                                AudioOutputProfile.EARBUDS -> if (b == 0) 0.58f else if (b == bands - 1) 0.55f else 0.32f
                                AudioOutputProfile.SPEAKER -> if (b == 0) 0.22f else if (b == bands / 2) 0.52f else 0.38f
                            }
                        }
                        val level = (minL + (maxL - minL) * (0.5f + curve * 0.5f))
                            .toInt().coerceIn(minL.toInt(), maxL.toInt()).toShort()
                        setBandLevel(b.toShort(), level)
                    }
                    enabled = true
                }
            }
        }
    }

    fun spatialAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
                    setSpatializationBehavior(AudioAttributes.SPATIALIZATION_BEHAVIOR_AUTO)
                }
            }
            .build()

    fun statusSummary(ctx: Context): String {
        val p = detectProfile(ctx)
        val preset = getPreset(ctx)
        val hw = if (isHardwareSpatializerAvailable(ctx)) "HW Spatializer" else "3D Virtualizer"
        val db = minOf(getTargetGainMb(ctx), p.targetGainMb) / 100
        return "${p.label} · ${preset.label} · $hw · +${db} dB"
    }

    fun release() {
        synchronized(lock) { releaseLocked() }
    }

    private fun releaseLocked() {
        runCatching { loudness?.release() }; loudness = null
        runCatching { dynamics?.release() }; dynamics = null
        runCatching { bassBoost?.release() }; bassBoost = null
        runCatching { virtualizer?.release() }; virtualizer = null
        runCatching { equalizer?.release() }; equalizer = null
    }
}
