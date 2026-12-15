package com.example.auth

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

private const val PHONE_AUTH_TAG = "PhoneAuth"

sealed class PhoneSignInOutcome {
    data object Success : PhoneSignInOutcome()
    data class Error(val message: String) : PhoneSignInOutcome()
}

object PhoneAuthHelper {

    fun normalizePhoneNumber(
        rawInput: String,
        defaultCountryCode: String = "+91"
    ): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val countryPrefix = defaultCountryCode.trim().let {
            if (it.startsWith("+")) it else "+$it"
        }

        val e164Candidate = if (trimmed.startsWith("+")) {
            "+" + trimmed.drop(1).filter(Char::isDigit)
        } else {
            val digitsOnly = trimmed.filter(Char::isDigit)
            when {
                digitsOnly.length == 10 -> "$countryPrefix$digitsOnly"
                digitsOnly.length == 11 && digitsOnly.startsWith("0") ->
                    "$countryPrefix${digitsOnly.drop(1)}"
                digitsOnly.length in 11..15 -> "+$digitsOnly"
                else -> return null
            }
        }

        val digitsAfterPlus = e164Candidate.drop(1)
        return if (digitsAfterPlus.length in 10..15 && digitsAfterPlus.firstOrNull() != '0') {
            e164Candidate
        } else {
            null
        }
    }

    fun isValidOtp(rawOtp: String): Boolean {
        val clean = rawOtp.trim()
        return clean.length == 6 && clean.all(Char::isDigit)
    }

    fun startVerification(
        context: android.content.Context,
        rawPhoneInput: String,
        countryCode: String = "+91",
        resendToken: PhoneAuthProvider.ForceResendingToken? = null,
        onAutoVerified: (PhoneAuthCredential) -> Unit,
        onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken, formattedPhone: String) -> Unit,
        onError: (String) -> Unit
    ) {
        val activity = context.findActivity()
        if (activity == null) {
            onError("OTP भेजने के लिए सक्रिय स्क्रीन उपलब्ध नहीं है।")
            return
        }

        val normalizedPhone = normalizePhoneNumber(rawPhoneInput, countryCode)
        if (normalizedPhone == null) {
            onError("कृपया 10 अंकों का सही मोबाइल नंबर लिखें (जैसे 9876543210 या +919876543210)।")
            return
        }

        try {
            Firebase.auth.setLanguageCode("hi")
            val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                    onAutoVerified(credential)
                }

                override fun onVerificationFailed(e: FirebaseException) {
                    Log.w(PHONE_AUTH_TAG, "Phone verification failed: ${e.message}", e)
                    onError(mapPhoneAuthError(e))
                }

                override fun onCodeSent(
                    verificationId: String,
                    token: PhoneAuthProvider.ForceResendingToken
                ) {
                    onCodeSent(verificationId, token, normalizedPhone)
                }
            }

            val optionsBuilder = PhoneAuthOptions.newBuilder(Firebase.auth)
                .setPhoneNumber(normalizedPhone)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(callbacks)

            if (resendToken != null) {
                optionsBuilder.setForceResendingToken(resendToken)
            }

            PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
        } catch (e: Exception) {
            Log.e(PHONE_AUTH_TAG, "Unable to initiate phone OTP", e)
            onError(mapPhoneAuthError(e))
        }
    }

    suspend fun verifyOtp(
        verificationId: String,
        rawOtpCode: String
    ): PhoneSignInOutcome {
        val cleanCode = rawOtpCode.trim()
        if (!isValidOtp(cleanCode)) {
            return PhoneSignInOutcome.Error("कृपया 6 अंकों का सही OTP कोड दर्ज करें।")
        }
        if (verificationId.isBlank()) {
            return PhoneSignInOutcome.Error("OTP सत्र समाप्त हो गया है — कृपया दोबारा OTP भेजें।")
        }
        val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
        return signInWithCredential(credential)
    }

    suspend fun signInWithCredential(credential: PhoneAuthCredential): PhoneSignInOutcome {
        return try {
            Firebase.auth.signInWithCredential(credential).await()
            PhoneSignInOutcome.Success
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(PHONE_AUTH_TAG, "Phone OTP sign-in failed", e)
            PhoneSignInOutcome.Error(mapPhoneAuthError(e))
        }
    }

    fun mapPhoneAuthError(e: Exception): String {
        val errorCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
        val msg = e.localizedMessage.orEmpty()
        return when {
            errorCode == "ERROR_INVALID_VERIFICATION_CODE" ->
                "गलत OTP कोड डाला गया है — कृपया SMS में आया 6 अंकों का कोड जांचें।"
            errorCode == "ERROR_SESSION_EXPIRED" ->
                "OTP की समय-सीमा समाप्त हो गई है — कृपया नया OTP भेजें।"
            errorCode == "ERROR_OPERATION_NOT_ALLOWED" || msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
                "Firebase Console में Phone Sign-In चालू नहीं है (Authentication → Sign-in method → Phone चालू करें), या अभी Google से लॉगिन करें।"
            e is FirebaseTooManyRequestsException ->
                "इस नंबर पर कई बार OTP भेजा जा चुका है — कृपया थोड़ी देर बाद कोशिश करें।"
            e is FirebaseAuthInvalidCredentialsException ->
                "मोबाइल नंबर या OTP अमान्य है — कृपया +91 के साथ सही नंबर लिखें।"
            else ->
                msg.ifBlank { "मोबाइल OTP लॉगिन असफल रहा, कृपया दोबारा कोशिश करें।" }
        }
    }
}
