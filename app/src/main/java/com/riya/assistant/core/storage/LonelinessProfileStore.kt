package com.riya.assistant.core.storage

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

enum class CharacterType(val label: String) {
    AMMA("Amma"),
    NANA("Nana"),
    SISTER("Sister"),
    BROTHER("Brother"),
    GIRLFRIEND("Girlfriend"),
    BOYFRIEND("Boyfriend")
}

data class LonelinessProfile(
    val enabled: Boolean = false,
    val registered: Boolean = false,
    val userName: String = "",
    val characterName: String = "",
    val characterType: CharacterType = CharacterType.AMMA,
    val age: Int = 18,
    val allowFlirting: Boolean = false,
    val allowSexualContent: Boolean = false,
    val languages: Set<String> = setOf("English"),
    val profession: String = ""
) {
    val isAdult: Boolean get() = age >= 18
    val isRomanticType: Boolean
        get() = characterType == CharacterType.GIRLFRIEND || characterType == CharacterType.BOYFRIEND
}

class LonelinessProfileStore(context: Context) {
    private val prefs: SharedPreferences = runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "vega_loneliness_private",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }.getOrElse {
        context.getSharedPreferences("vega_loneliness_private_fallback", Context.MODE_PRIVATE)
    }

    fun load(): LonelinessProfile = LonelinessProfile(
        enabled = prefs.getBoolean("enabled", false),
        registered = prefs.getBoolean("registered", false),
        userName = prefs.getString("user_name", "") ?: "",
        characterName = prefs.getString("char_name", "") ?: "",
        characterType = runCatching {
            CharacterType.valueOf(prefs.getString("char_type", CharacterType.AMMA.name)!!)
        }.getOrDefault(CharacterType.AMMA),
        age = prefs.getInt("age", 18),
        allowFlirting = prefs.getBoolean("allow_flirting", false),
        allowSexualContent = prefs.getBoolean("allow_sexual", false),
        languages = prefs.getStringSet("languages", setOf("English")) ?: setOf("English"),
        profession = prefs.getString("profession", "") ?: ""
    )

    fun save(profile: LonelinessProfile) {
        val safeFlirt = profile.isAdult && profile.isRomanticType && profile.allowFlirting
        val safeSexual = profile.isAdult && profile.isRomanticType && profile.allowSexualContent
        prefs.edit()
            .putBoolean("enabled", profile.enabled)
            .putBoolean("registered", profile.registered)
            .putString("user_name", profile.userName.trim())
            .putString("char_name", profile.characterName.trim())
            .putString("char_type", profile.characterType.name)
            .putInt("age", profile.age.coerceIn(13, 120))
            .putBoolean("allow_flirting", safeFlirt)
            .putBoolean("allow_sexual", safeSexual)
            .putStringSet("languages", profile.languages.ifEmpty { setOf("English") })
            .putString("profession", profile.profession.trim())
            .apply()
    }

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("enabled", enabled).apply()
    }

    fun clearAllLocalData() {
        prefs.edit().clear().apply()
    }
}
