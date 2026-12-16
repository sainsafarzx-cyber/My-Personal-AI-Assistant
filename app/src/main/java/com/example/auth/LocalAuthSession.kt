package com.example.auth

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.util.UUID

data class LocalSessionUser(
    val uid: String,
    val displayName: String,
    val email: String?,
    val phoneNumber: String?,
    val provider: String,
    val signedInAtMillis: Long
)

/**
 * Persisted device-local authenticated session used when Firebase cloud auth is unavailable
 * in a sideloaded APK build or when a user signs in via simple local Mobile/Gmail login.
 * Firestore cloud sync remains strictly gated behind real FirebaseAuth users.
 */
object LocalAuthSession {
    private const val PREFS_NAME = "leon_local_auth_session"
    private const val KEY_UID = "uid"
    private const val KEY_DISPLAY_NAME = "display_name"
    private const val KEY_EMAIL = "email"
    private const val KEY_PHONE = "phone"
    private const val KEY_PROVIDER = "provider"
    private const val KEY_SIGNED_IN_AT = "signed_in_at"

    private val _sessionFlow = MutableStateFlow<LocalSessionUser?>(null)
    val sessionFlow: StateFlow<LocalSessionUser?> = _sessionFlow.asStateFlow()

    @Volatile
    private var loadedFromPrefs = false

    fun current(context: Context): LocalSessionUser? {
        if (!loadedFromPrefs) {
            synchronized(this) {
                if (!loadedFromPrefs) {
                    _sessionFlow.value = readFromPrefs(context.applicationContext ?: context)
                    loadedFromPrefs = true
                }
            }
        }
        return _sessionFlow.value
    }

    fun isValidEmail(rawEmail: String): Boolean {
        val clean = rawEmail.trim()
        val at = clean.indexOf('@')
        val dot = clean.lastIndexOf('.')
        return clean.length >= 5 && at > 0 && dot > at + 1 && dot < clean.length - 1 && !clean.contains(' ')
    }

    fun signInWithGoogleEmail(
        context: Context,
        displayNameInput: String,
        emailInput: String
    ): LocalSessionUser {
        val cleanEmail = emailInput.trim().lowercase()
        val derivedName = displayNameInput.trim().ifBlank {
            cleanEmail.substringBefore('@')
                .replace('.', ' ')
                .replace('_', ' ')
                .trim()
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                .ifBlank { "ALI AI User" }
        }
        val uid = "local_google_${shortHash(cleanEmail)}"
        val user = LocalSessionUser(
            uid = uid,
            displayName = derivedName.take(50),
            email = cleanEmail,
            phoneNumber = null,
            provider = "google_local",
            signedInAtMillis = System.currentTimeMillis()
        )
        save(context, user)
        return user
    }

    fun signInWithPhone(
        context: Context,
        displayNameInput: String,
        normalizedPhone: String
    ): LocalSessionUser {
        val digits = normalizedPhone.filter(Char::isDigit).ifBlank { UUID.randomUUID().toString() }
        val cleanName = displayNameInput.trim().ifBlank { "ALI AI User" }
        val uid = "local_phone_${shortHash(digits)}"
        val user = LocalSessionUser(
            uid = uid,
            displayName = cleanName.take(50),
            email = null,
            phoneNumber = normalizedPhone,
            provider = "phone_local",
            signedInAtMillis = System.currentTimeMillis()
        )
        save(context, user)
        return user
    }

    fun clear(context: Context) {
        val appCtx = context.applicationContext ?: context
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
        loadedFromPrefs = true
        _sessionFlow.value = null
    }

    private fun save(context: Context, user: LocalSessionUser) {
        val appCtx = context.applicationContext ?: context
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_UID, user.uid)
            .putString(KEY_DISPLAY_NAME, user.displayName)
            .putString(KEY_EMAIL, user.email)
            .putString(KEY_PHONE, user.phoneNumber)
            .putString(KEY_PROVIDER, user.provider)
            .putLong(KEY_SIGNED_IN_AT, user.signedInAtMillis)
            .apply()
        loadedFromPrefs = true
        _sessionFlow.value = user
    }

    private fun readFromPrefs(appCtx: Context): LocalSessionUser? {
        val sp = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val uid = sp.getString(KEY_UID, null)?.takeIf { it.isNotBlank() } ?: return null
        return LocalSessionUser(
            uid = uid,
            displayName = sp.getString(KEY_DISPLAY_NAME, null)?.takeIf { it.isNotBlank() } ?: "ALI AI User",
            email = sp.getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() },
            phoneNumber = sp.getString(KEY_PHONE, null)?.takeIf { it.isNotBlank() },
            provider = sp.getString(KEY_PROVIDER, null) ?: "local",
            signedInAtMillis = sp.getLong(KEY_SIGNED_IN_AT, 0L)
        )
    }

    private fun shortHash(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.take(10).joinToString("") { "%02x".format(it) }
    }
}
