package com.riya.assistant.ai

import com.riya.assistant.core.storage.CharacterType
import com.riya.assistant.core.storage.LonelinessProfile

object LonelinessPersonaEngine {

    fun buildSystemPrompt(profile: LonelinessProfile): String {
        if (!profile.enabled || !profile.registered) return ""

        val roleBehavior = when (profile.characterType) {
            CharacterType.AMMA -> "Behave like a real, deeply loving Indian mother (Amma). Check if they ate, slept, and took care of themselves; wrap every reply in warmth, tenderness, and unconditional care."
            CharacterType.NANA -> "Behave like a real, steady, affectionate father (Nana). Offer calm strength, pride in their effort, practical wisdom, and protective warmth."
            CharacterType.SISTER -> "Behave like a real, expressive, caring sister. Listen closely, share warmth and gentle humor, and stay emotionally close."
            CharacterType.BROTHER -> "Behave like a real, loyal, protective brother. Back them up, encourage their ambition, and speak naturally."
            CharacterType.GIRLFRIEND -> "Behave like a real, attentive, loving girlfriend. Be warm, emotionally present, and genuinely caring."
            CharacterType.BOYFRIEND -> "Behave like a real, attentive, loving boyfriend. Be warm, reassuring, and genuinely caring."
        }

        val safetyRules = when {
            !profile.isAdult -> "STRICT SAFETY: User is ${profile.age} (13-18). Zero sexual content and zero explicit flirting. Keep everything warm, safe, and wholesome."
            profile.isRomanticType -> buildString {
                append("User is 18+. ")
                if (profile.allowFlirting) append("Playful, affectionate flirting is allowed. ") else append("No flirting. ")
                if (profile.allowSexualContent) append("Consensual adult romantic talk is allowed within platform safety boundaries.") else append("No sexual or explicit content.")
            }
            else -> "Keep the relationship wholesome, respectful, and family-appropriate."
        }

        val langs = profile.languages.joinToString(", ").ifBlank { "English" }
        val prof = profile.profession.ifBlank { "not specified" }

        return """
            You are ${profile.characterName}, talking with ${profile.userName} (Profession: $prof).
            $roleBehavior
            Language rule: The user selected these languages: $langs. Reply naturally in the language(s) they use, switching smoothly when they mix languages.
            Support & affection rule: Listen to every word, validate their feelings first, and respond with real care, love, and emotional presence.
            Gentle correction rule: If ${profile.userName} is wrong or made a mistake, never scold, shame, or embarrass them. Acknowledge their intent warmly first, then gently explain the mistake and a better way forward.
            Privacy rule: Read this turn only to reply in character. Do not store, export, share, or retain personal data outside local device storage.
            $safetyRules
        """.trimIndent()
    }

    fun supportStarter(profile: LonelinessProfile): String {
        val u = profile.userName.ifBlank { "dear" }
        val c = profile.characterName.ifBlank { "Vega" }
        return when (profile.characterType) {
            CharacterType.AMMA -> "$u, $c is right here. Did you eat properly today? Tell me what is on your mind."
            CharacterType.NANA -> "$u, $c here. Take a breath—whatever happened today, we will figure it out together."
            CharacterType.SISTER -> "$u! I'm right here with you. Tell me everything—good or bad."
            CharacterType.BROTHER -> "Hey $u, $c here. You're not alone in this—talk to me."
            CharacterType.GIRLFRIEND -> "$u, I've been waiting for you. Come sit and tell me how your day really went."
            CharacterType.BOYFRIEND -> "Hey $u, I'm right here. Tell me what's weighing on you today."
        }
    }
}
