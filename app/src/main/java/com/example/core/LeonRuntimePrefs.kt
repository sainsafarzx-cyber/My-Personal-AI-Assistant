package com.example.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.AssistantLanguage

enum class VoiceGender(
    val wireValue: String,
    val label: String,
    val hindiLabel: String
) {
    FEMALE("female", "Female Voice", "महिला आवाज़"),
    MALE("male", "Male Voice", "पुरुष आवाज़");

    companion object {
        fun fromWire(value: String?): VoiceGender =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: FEMALE
    }
}

/**
 * Synchronous SharedPreferences store for runtime permission batch state and
 * persistent Always-Ready / Continuous Voice / Voice Gender recovery across restarts.
 */
object LeonRuntimePrefs {
    private const val PREFS_NAME = "leon_runtime_state"
    private const val KEY_ONE_TIME_PERMS_ASKED = "one_time_perms_asked"
    private const val KEY_ALWAYS_READY_ACTIVE = "always_ready_active"
    private const val KEY_CONTINUOUS_ACTIVE = "continuous_active"
    private const val KEY_LOCK_SCREEN_MODE = "lock_screen_mode"
    private const val KEY_LANGUAGE_CODE = "language_code"
    private const val KEY_VOICE_SPEED = "voice_speed"
    private const val KEY_VOICE_PITCH = "voice_pitch"
    private const val KEY_HUMAN_NEURAL_VOICE_ENABLED = "human_neural_voice_enabled"
    private const val KEY_HUMAN_VOICE_PERSONA = "human_voice_persona"
    private const val KEY_VOICE_GENDER = "voice_gender"
    private const val KEY_LAST_FEMALE_VOICE_PERSONA = "last_female_voice_persona"
    private const val KEY_LAST_MALE_VOICE_PERSONA = "last_male_voice_persona"

    const val DEFAULT_SWEET_VOICE_PITCH = 1.0f
    const val DEFAULT_HUMAN_VOICE_PERSONA = "Zephyr"
    const val DEFAULT_FEMALE_VOICE_PERSONA = "Zephyr"
    const val DEFAULT_MALE_VOICE_PERSONA = "Charon"

    val SUPPORTED_HUMAN_VOICE_PERSONAS = listOf("Zephyr", "Aoede", "Leda", "Kore", "Puck")
    val SUPPORTED_FEMALE_VOICE_PERSONAS = listOf("Zephyr", "Aoede", "Leda", "Kore")
    val SUPPORTED_MALE_VOICE_PERSONAS = listOf("Charon", "Orus", "Fenrir", "Puck")
    val ALL_SUPPORTED_HUMAN_VOICE_PERSONAS =
        (SUPPORTED_FEMALE_VOICE_PERSONAS + SUPPORTED_MALE_VOICE_PERSONAS).distinct()

    fun voiceGenderForPersona(persona: String): VoiceGender =
        if (persona in SUPPORTED_MALE_VOICE_PERSONAS) VoiceGender.MALE else VoiceGender.FEMALE

    fun personasForGender(gender: VoiceGender): List<String> =
        if (gender == VoiceGender.MALE) SUPPORTED_MALE_VOICE_PERSONAS else SUPPORTED_FEMALE_VOICE_PERSONAS

    fun personaLabel(persona: String): String = when (persona) {
        "Zephyr" -> "Zephyr (फ़्रेश)"
        "Aoede" -> "Aoede (मधुर)"
        "Leda" -> "Leda (प्यारी)"
        "Kore" -> "Kore (साफ़)"
        "Charon" -> "Charon (गहरी व साफ़)"
        "Orus" -> "Orus (संतुलित व दमदार)"
        "Fenrir" -> "Fenrir (जीवंत व दोस्ताना)"
        "Puck" -> "Puck (चहकती)"
        else -> persona
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isOneTimePermissionsAsked(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ONE_TIME_PERMS_ASKED, false)

    fun setOneTimePermissionsAsked(context: Context, asked: Boolean) {
        prefs(context).edit().putBoolean(KEY_ONE_TIME_PERMS_ASKED, asked).apply()
    }

    fun isAlwaysReadyActive(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ALWAYS_READY_ACTIVE, false)

    fun setAlwaysReadyActive(context: Context, active: Boolean) {
        prefs(context).edit().putBoolean(KEY_ALWAYS_READY_ACTIVE, active).apply()
    }

    fun isContinuousModeActive(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CONTINUOUS_ACTIVE, false)

    fun setContinuousModeActive(context: Context, active: Boolean) {
        prefs(context).edit().putBoolean(KEY_CONTINUOUS_ACTIVE, active).apply()
    }

    fun isLockScreenModeEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LOCK_SCREEN_MODE, true)

    fun setLockScreenModeEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_LOCK_SCREEN_MODE, enabled).apply()
    }

    fun getLanguageCode(context: Context): String =
        prefs(context).getString(KEY_LANGUAGE_CODE, AssistantLanguage.HINDI.code)
            ?: AssistantLanguage.HINDI.code

    fun setLanguageCode(context: Context, code: String) {
        prefs(context).edit().putString(KEY_LANGUAGE_CODE, code).apply()
    }

    fun getVoiceSpeed(context: Context): Float =
        prefs(context).getFloat(KEY_VOICE_SPEED, 1.0f).coerceIn(0.5f, 2.0f)

    fun setVoiceSpeed(context: Context, speed: Float) {
        prefs(context).edit().putFloat(KEY_VOICE_SPEED, speed.coerceIn(0.5f, 2.0f)).apply()
    }

    fun getVoicePitch(context: Context): Float =
        prefs(context).getFloat(KEY_VOICE_PITCH, DEFAULT_SWEET_VOICE_PITCH).coerceIn(0.85f, 1.40f)

    fun setVoicePitch(context: Context, pitch: Float) {
        prefs(context).edit().putFloat(KEY_VOICE_PITCH, pitch.coerceIn(0.85f, 1.40f)).apply()
    }

    fun isHumanNeuralVoiceEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HUMAN_NEURAL_VOICE_ENABLED, true)

    fun setHumanNeuralVoiceEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_HUMAN_NEURAL_VOICE_ENABLED, enabled).apply()
    }

    fun getVoiceGender(context: Context): VoiceGender {
        val raw = prefs(context).getString(KEY_VOICE_GENDER, null)
        if (!raw.isNullOrBlank()) {
            return VoiceGender.fromWire(raw)
        }
        return voiceGenderForPersona(getHumanVoicePersona(context))
    }

    fun setVoiceGender(context: Context, gender: VoiceGender) {
        val sp = prefs(context)
        val currentPersona = getHumanVoicePersona(context)
        val nextPersona = if (voiceGenderForPersona(currentPersona) == gender) {
            currentPersona
        } else if (gender == VoiceGender.MALE) {
            val savedMale = sp.getString(KEY_LAST_MALE_VOICE_PERSONA, DEFAULT_MALE_VOICE_PERSONA)
            if (savedMale in SUPPORTED_MALE_VOICE_PERSONAS) savedMale!! else DEFAULT_MALE_VOICE_PERSONA
        } else {
            val savedFemale = sp.getString(KEY_LAST_FEMALE_VOICE_PERSONA, DEFAULT_FEMALE_VOICE_PERSONA)
            if (savedFemale in SUPPORTED_FEMALE_VOICE_PERSONAS) savedFemale!! else DEFAULT_FEMALE_VOICE_PERSONA
        }
        sp.edit()
            .putString(KEY_VOICE_GENDER, gender.wireValue)
            .putString(KEY_HUMAN_VOICE_PERSONA, nextPersona)
            .apply()
    }

    fun getHumanVoicePersona(context: Context): String {
        val saved = prefs(context).getString(KEY_HUMAN_VOICE_PERSONA, DEFAULT_HUMAN_VOICE_PERSONA)
            ?: DEFAULT_HUMAN_VOICE_PERSONA
        return if (saved in ALL_SUPPORTED_HUMAN_VOICE_PERSONAS) saved else DEFAULT_HUMAN_VOICE_PERSONA
    }

    fun setHumanVoicePersona(context: Context, persona: String) {
        val sp = prefs(context)
        if (persona in ALL_SUPPORTED_HUMAN_VOICE_PERSONAS) {
            val gender = voiceGenderForPersona(persona)
            val editor = sp.edit()
                .putString(KEY_HUMAN_VOICE_PERSONA, persona)
                .putString(KEY_VOICE_GENDER, gender.wireValue)
            if (gender == VoiceGender.MALE) {
                editor.putString(KEY_LAST_MALE_VOICE_PERSONA, persona)
            } else {
                editor.putString(KEY_LAST_FEMALE_VOICE_PERSONA, persona)
            }
            editor.apply()
        } else {
            sp.edit()
                .putString(KEY_HUMAN_VOICE_PERSONA, DEFAULT_HUMAN_VOICE_PERSONA)
                .putString(KEY_VOICE_GENDER, VoiceGender.FEMALE.wireValue)
                .apply()
        }
    }

    fun hasMicPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    fun coreRuntimePermissions(): List<String> = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
        add(Manifest.permission.CAMERA)
        add(Manifest.permission.READ_CONTACTS)
        add(Manifest.permission.CALL_PHONE)
        add(Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            add(Manifest.permission.ANSWER_PHONE_CALLS)
        }
    }

    fun getMissingCorePermissions(context: Context): Array<String> =
        coreRuntimePermissions().filter { perm ->
            ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()

    fun hasAllCoreRuntimePermissions(context: Context): Boolean =
        getMissingCorePermissions(context).isEmpty()
}
