package com.riya.assistant.voice

import android.content.Context
import android.media.AudioManager
import com.riya.assistant.service.NexaAccessibilityService
import com.riya.assistant.service.NexaMediaNotificationListener

object InstantMediaCommands {

    enum class Action {
        NEXT,
        PREVIOUS,
        PAUSE,
        CONTINUE,
        REPEAT
    }

    private val wakeStrip = Regex(
        """^(?:(?:hey|hi|ok|okay)\s+)?(?:vega|veega|vaega|vegha|vaga|meghana|meghna|megha|nexa|riya)\b[,:!\s]*""",
        RegexOption.IGNORE_CASE
    )

    private val wakePrefixCheck = Regex(
        """^\s*(?:(?:hey|hi|ok|okay)\s+)?(?:vega|veega|vaega|vegha|vaga|meghana|meghna|megha|nexa|riya)\b""",
        RegexOption.IGNORE_CASE
    )

    private val namelessMediaPhrases = setOf(
        "next", "next song", "play next", "play next song", "next track", "skip", "skip song",
        "previous", "prev", "previous song", "play previous", "play previous song",
        "play previously song", "previously song", "previous track",
        "pass", "pause", "pause song", "pause music", "stop music",
        "continue", "resume", "play", "keep playing", "unpause",
        "repeat", "playagain", "play again", "replay", "restart", "restart song"
    )

    fun hasWakeName(raw: String): Boolean = wakePrefixCheck.containsMatchIn(raw.trim())

    fun isNamelessMediaCommand(raw: String): Boolean {
        val t = raw.lowercase().trim()
            .replace(Regex("[.,!?]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return t in namelessMediaPhrases
    }

    fun isMediaPlaying(context: Context): Boolean = runCatching {
        val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.isMusicActive || NexaMediaNotificationListener.pausedByNexa
    }.getOrDefault(false)

    /**
     * Returns true if a non-media utterance should be ignored while media is playing
     * because the user did not include Vega's wake name.
     */
    fun shouldBlockNonMediaWhilePlaying(context: Context, raw: String): Boolean {
        if (!isMediaPlaying(context)) return false
        if (isNamelessMediaCommand(raw)) return false
        return !hasWakeName(raw)
    }

    fun parse(raw: String): Action? {
        val t = wakeStrip.replace(raw.lowercase().trim(), "")
            .replace(Regex("[.,!?]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (t.isEmpty() || t.length > 48) return null

        return when (t) {
            "next", "next song", "play next", "play next song", "next track", "skip", "skip song" -> Action.NEXT
            "previous", "prev", "previous song", "play previous", "play previous song",
            "play previously song", "previously song", "previous track" -> Action.PREVIOUS
            "pass", "pause", "pause song", "pause music", "stop music" -> Action.PAUSE
            "continue", "resume", "play", "keep playing", "unpause" -> Action.CONTINUE
            "repeat", "playagain", "play again", "replay", "restart", "restart song" -> Action.REPEAT
            else -> null
        }
    }

    fun instantPartialDelayMs(partial: String): Long? {
        val action = parse(partial) ?: return null
        return when (action) {
            Action.NEXT, Action.PREVIOUS, Action.PAUSE -> 90L
            Action.CONTINUE, Action.REPEAT -> 110L
        }
    }

    /** Executes silently with no spoken response. Returns true if handled. */
    fun executeSilent(context: Context, raw: String): Boolean {
        val action = parse(raw) ?: return false
        val app = context.applicationContext
        NexaMediaNotificationListener.pausedByNexa = false
        val a11y = NexaAccessibilityService.instance

        when (action) {
            Action.NEXT -> {
                if (a11y != null && NexaAccessibilityService.isReelsAppActive()) {
                    a11y.swipeNextReel()
                } else {
                    NexaMediaNotificationListener.dispatchMediaAction(app, "next")
                }
            }
            Action.PREVIOUS -> {
                if (a11y != null && NexaAccessibilityService.isReelsAppActive()) {
                    a11y.swipePreviousReel()
                } else {
                    NexaMediaNotificationListener.dispatchMediaAction(app, "previous")
                }
            }
            Action.PAUSE -> {
                if (a11y != null && NexaAccessibilityService.isTapPauseAppActive()) {
                    a11y.tapScreenCenter()
                } else {
                    NexaMediaNotificationListener.dispatchMediaAction(app, "pause")
                }
            }
            Action.CONTINUE -> {
                if (a11y != null && NexaAccessibilityService.isTapPauseAppActive()) {
                    a11y.tapScreenCenter()
                } else {
                    NexaMediaNotificationListener.dispatchMediaAction(app, "play")
                }
            }
            Action.REPEAT -> {
                if (!NexaMediaNotificationListener.seekToAbsolute(app, 0L)) {
                    MediaExtras.handle(app, "restart the song")
                }
            }
        }
        return true
    }
}
