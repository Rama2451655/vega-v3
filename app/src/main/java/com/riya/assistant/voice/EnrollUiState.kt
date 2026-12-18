package com.riya.assistant.voice

/** Where the voice-enrollment popup is. IDLE = the popup is closed / showing the intro. */
enum class EnrollPhase { IDLE, PREPARING, GET_READY, LISTENING, PROCESSING, SAMPLE_OK, SAMPLE_RETRY, DONE, FAILED }

data class EnrollUi(
    val phase: EnrollPhase = EnrollPhase.IDLE,
    val step: Int = 0,
    val total: Int = 8,
    val phrase: String = "",
    val style: String = "",
    val message: String = "",
    val quality: String = "",
    /** 0..100 match strength of the final "say it once more" test (shown like a Voice Match score). */
    val testScore: Int = -1,
    /** True during the last "say it once more" check that proves the voiceprint works. */
    val isTest: Boolean = false
)

/** One place for the enrollment plan, so the popup text, the recorder and the learning code always agree. */
object EnrollPlan {
    /** Wake-phrase samples (Siri style) + whole-sentence samples (Alexa / Google style: commands are longer than a name). */
    const val WAKE_SAMPLES = 8
    const val SENTENCE_SAMPLES = 3
    const val TOTAL = WAKE_SAMPLES + SENTENCE_SAMPLES
    const val MIN_KEPT = 7
    val SENTENCES = listOf("What's the weather today", "Open YouTube and play music", "Set an alarm for seven")
}
