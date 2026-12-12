package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

object AppCheckDiagnostics {
    @Volatile
    var hasDebugSecret: Boolean = false
        private set

    @Volatile
    var providerMode: String = "uninitialized"
        private set

    @Volatile
    var initError: String? = null
        private set

    internal fun record(hasDebugSecret: Boolean, providerMode: String, initError: String? = null) {
        this.hasDebugSecret = hasDebugSecret
        this.providerMode = providerMode
        this.initError = initError
    }
}

fun ensureFirebaseAndAppCheckInitialized(context: Context): Boolean {
    val appCtx = context.applicationContext ?: context
    if (FirebaseApp.getApps(appCtx).isEmpty()) {
        FirebaseApp.initializeApp(appCtx)
    }
    if (AppCheckDiagnostics.providerMode == "uninitialized" ||
        AppCheckDiagnostics.providerMode == "error"
    ) {
        configureAppCheck(appCtx, null)
    }
    return FirebaseApp.getApps(appCtx).isNotEmpty()
}

fun hasBundledGoogleServicesConfig(context: Context): Boolean {
    val appCtx = context.applicationContext ?: context
    val googleAppIdRes = appCtx.resources.getIdentifier(
        "google_app_id",
        "string",
        appCtx.packageName
    )
    return googleAppIdRes != 0 && appCtx.getString(googleAppIdRes).isNotBlank()
}

fun configureAppCheck(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext ?: context
    try {
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            val initialized = FirebaseApp.initializeApp(appCtx)
            if (initialized == null && FirebaseApp.getApps(appCtx).isEmpty()) {
                val missingConfig = !hasBundledGoogleServicesConfig(appCtx)
                val reason = if (missingConfig) {
                    "google_app_id string resource missing (google-services.json not merged)"
                } else {
                    "FirebaseApp.initializeApp returned null"
                }
                AppCheckDiagnostics.record(
                    hasDebugSecret = false,
                    providerMode = "error",
                    initError = reason
                )
                Log.e(TAG, reason)
                return
            }
        }

        if (BuildConfig.DEBUG) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = appCtx.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                // Synchronous commit() ensures the debug secret is persisted before factory install.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }
            val secretPresent = !prefs.getString(DEBUG_SECRET_KEY, null).isNullOrEmpty()

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            AppCheckDiagnostics.record(
                hasDebugSecret = secretPresent,
                providerMode = "debug"
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed (secretPresent=$secretPresent).")
        } else {
            val resId = appCtx.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                appCtx.packageName
            )
            if (resId != 0) {
                val siteKey = appCtx.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    AppCheckDiagnostics.record(
                        hasDebugSecret = true,
                        providerMode = "recaptcha"
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    AppCheckDiagnostics.record(
                        hasDebugSecret = false,
                        providerMode = "recaptcha_blank",
                        initError = "recaptcha_site_key is blank"
                    )
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                AppCheckDiagnostics.record(
                    hasDebugSecret = false,
                    providerMode = "recaptcha_missing",
                    initError = "recaptcha_site_key missing"
                )
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        AppCheckDiagnostics.record(
            hasDebugSecret = false,
            providerMode = "error",
            initError = e.localizedMessage ?: e::class.java.simpleName
        )
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
