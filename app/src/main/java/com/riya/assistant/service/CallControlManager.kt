package com.riya.assistant.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.InCallService
import android.telecom.VideoProfile
import androidx.core.content.ContextCompat

object CallControlManager {

    fun resolveCallerName(context: Context, rawNumber: String): String {
        val clean = rawNumber.filter { it.isDigit() || it == '+' }
        if (clean.isBlank()) return "an unknown caller"
        if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CONTACTS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(clean))
            val name = context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { c -> if (c.moveToFirst()) c.getString(0)?.trim() else null }
            if (!name.isNullOrBlank()) return name
        }
        return clean.toCharArray().joinToString(" ")
    }

    fun announceCallWaiting(context: Context, callerDisplay: String, languageTag: String = "en-IN") {
        val clean = callerDisplay.trim().ifBlank { "an unknown caller" }
        val phrase = when {
            languageTag.lowercase().startsWith("te") -> "మరో కాల్ వస్తోంది: $clean."
            languageTag.lowercase().startsWith("hi") -> "एक और कॉल आ रही है: $clean."
            else -> "Another incoming call from $clean."
        }
        CallVoice.announceInstant(context, phrase) {
            if (NexaOverlayService.canDrawOverlay(context)) {
                NexaOverlayService.showPopup(
                    context = context,
                    state = com.riya.assistant.core.model.AssistantState.SPEAKING,
                    headline = phrase,
                    subText = "Say \"answer\", \"hold\", or \"reject\""
                )
            }
        }
    }

    fun hangup(svc: NexaInCallService?): Boolean {
        val calls = svc?.currentCalls().orEmpty()
        val target = calls.firstOrNull { it.state == Call.STATE_ACTIVE }
            ?: calls.firstOrNull { it.state == Call.STATE_RINGING }
            ?: calls.firstOrNull { it.state == Call.STATE_HOLDING }
            ?: return false
        return runCatching {
            if (target.state == Call.STATE_RINGING) target.reject(false, null) else target.disconnect()
            true
        }.getOrDefault(false)
    }

    fun hold(svc: NexaInCallService?): Boolean {
        val target = svc?.currentCalls()?.firstOrNull { it.state == Call.STATE_ACTIVE } ?: return false
        return runCatching { target.hold(); true }.getOrDefault(false)
    }

    fun unhold(svc: NexaInCallService?): Boolean {
        val target = svc?.currentCalls()?.firstOrNull { it.state == Call.STATE_HOLDING } ?: return false
        return runCatching { target.unhold(); true }.getOrDefault(false)
    }

    fun setMuted(svc: NexaInCallService?, mute: Boolean): Boolean {
        val s = svc ?: return false
        return runCatching { s.setMuted(mute); true }.getOrDefault(false)
    }

    fun mergeConference(svc: NexaInCallService?): Boolean {
        val calls = svc?.currentCalls().orEmpty()
        if (calls.size < 2) return false
        val active = calls.firstOrNull { it.state == Call.STATE_ACTIVE } ?: return false
        val held = calls.firstOrNull { it.state == Call.STATE_HOLDING } ?: return false
        return runCatching {
            active.conference(held)
            true
        }.getOrDefault(false)
    }

    fun upgradeOrStartVideoCall(context: Context, svc: NexaInCallService?, phoneOrName: String = ""): Boolean {
        val active = svc?.currentCalls()?.firstOrNull { it.state == Call.STATE_ACTIVE }
        if (active != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val upgraded = runCatching {
                active.videoCall?.sendSessionModifyRequest(
                    VideoProfile(VideoProfile.STATE_BIDIRECTIONAL)
                )
                true
            }.getOrDefault(false)
            if (upgraded) return true
        }
        val clean = phoneOrName.filter { it.isDigit() || it == '+' }
        if (clean.isNotBlank()) {
            val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$clean")).apply {
                putExtra("android.telecom.extra.START_CALL_WITH_VIDEO_STATE", VideoProfile.STATE_BIDIRECTIONAL)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) return true
        }
        // Fallback to WhatsApp video call intent
        val digits = clean.trimStart('0').let { if (it.length == 10) "91$it" else it }
        val waUri = if (digits.isNotBlank()) Uri.parse("https://wa.me/$digits") else Uri.parse("https://wa.me/")
        return runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, waUri).setPackage("com.whatsapp").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }
}
