package com.example.ui

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.GoogleAuthHelper
import com.example.auth.GoogleSignInOutcome
import com.example.auth.LocalAuthSession
import com.example.auth.PhoneAuthHelper
import com.example.auth.PhoneSignInOutcome
import com.example.core.hasBundledGoogleServicesConfig
import com.example.data.CloudSyncState
import com.example.data.UiState
import com.example.data.UserPreferences
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.EmeraldTelemetry
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudSurface
import com.example.ui.theme.HudSurfaceElevated
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.OrbitronDisplayFont
import com.google.firebase.Firebase
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AuthGateScreen(
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isGoogleSigningIn by remember { mutableStateOf(false) }
    var isSendingOtp by remember { mutableStateOf(false) }
    var isVerifyingOtp by remember { mutableStateOf(false) }
    var authNotice by remember { mutableStateOf<String?>(null) }
    var authSuccessMessage by remember { mutableStateOf<String?>(null) }

    var showGmailFallbackForm by remember { mutableStateOf(false) }
    var googleNameInput by remember { mutableStateOf("") }
    var googleEmailInput by remember { mutableStateOf("") }

    var phoneInput by remember { mutableStateOf("") }
    var otpInput by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var sentPhoneFormatted by remember { mutableStateOf("") }
    var resendSecondsLeft by remember { mutableIntStateOf(0) }

    var instantPhoneFormatted by remember { mutableStateOf<String?>(null) }
    var instantPhoneNameInput by remember { mutableStateOf("") }

    LaunchedEffect(resendSecondsLeft) {
        if (resendSecondsLeft > 0) {
            delay(1_000L)
            resendSecondsLeft -= 1
        }
    }

    val anyBusy = isGoogleSigningIn || isSendingOtp || isVerifyingOtp

    val triggerSendOtp: (PhoneAuthProvider.ForceResendingToken?) -> Unit = { token ->
        val normalizedPhone = PhoneAuthHelper.normalizePhoneNumber(phoneInput, "+91")
        if (normalizedPhone == null) {
            authNotice = "कृपया 10 अंकों का सही मोबाइल नंबर डालें (जैसे 9876543210)।"
        } else if (!hasBundledGoogleServicesConfig(context)) {
            authNotice = null
            authSuccessMessage = "मोबाइल नंबर तैयार है: $normalizedPhone"
            instantPhoneFormatted = normalizedPhone
            verificationId = null
        } else {
            isSendingOtp = true
            authNotice = null
            authSuccessMessage = null
            PhoneAuthHelper.startVerification(
                context = context,
                rawPhoneInput = phoneInput,
                countryCode = "+91",
                resendToken = token,
                onAutoVerified = { credential ->
                    scope.launch {
                        when (val outcome = PhoneAuthHelper.signInWithCredential(credential)) {
                            is PhoneSignInOutcome.Success -> {
                                isSendingOtp = false
                                onAuthSuccess()
                            }
                            is PhoneSignInOutcome.Error -> {
                                isSendingOtp = false
                                instantPhoneFormatted = normalizedPhone
                                authNotice = null
                                authSuccessMessage = "सीधे लॉगिन के लिए नीचे बटन दबाएँ ($normalizedPhone)"
                            }
                        }
                    }
                },
                onCodeSent = { vId, newToken, formatted ->
                    isSendingOtp = false
                    verificationId = vId
                    resendToken = newToken
                    sentPhoneFormatted = formatted
                    resendSecondsLeft = 45
                    instantPhoneFormatted = null
                    authSuccessMessage = "OTP भेजा गया: $formatted"
                },
                onError = { _ ->
                    isSendingOtp = false
                    instantPhoneFormatted = normalizedPhone
                    verificationId = null
                    authNotice = null
                    authSuccessMessage = "सरल मोबाइल लॉगिन तैयार है: $normalizedPhone"
                }
            )
        }
    }

    val triggerVerifyOtp: () -> Unit = {
        val currentVerificationId = verificationId.orEmpty()
        isVerifyingOtp = true
        authNotice = null
        scope.launch {
            when (val outcome = PhoneAuthHelper.verifyOtp(currentVerificationId, otpInput)) {
                is PhoneSignInOutcome.Success -> {
                    isVerifyingOtp = false
                    onAuthSuccess()
                }
                is PhoneSignInOutcome.Error -> {
                    isVerifyingOtp = false
                    authNotice = outcome.message
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("account_login_screen"),
        contentPadding = PaddingValues(vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFF6B00).copy(alpha = 0.35f),
                                    NeuralViolet.copy(alpha = 0.20f),
                                    Color.Transparent
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_ali_fiery_eye_orb),
                        contentDescription = "ALI AI Cosmic Core",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ALI AI",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = OrbitronDisplayFont,
                            letterSpacing = 2.4.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ArcCyan
                    )
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Login Required",
                        tint = EmeraldTelemetry,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Surface(
                    color = NeuralViolet.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "ऐप खोलने के लिए लॉगिन ज़रूरी है • Login Required",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        item {
            AuthMethodsCard(
                phoneInput = phoneInput,
                onPhoneChange = { phoneInput = it },
                otpInput = otpInput,
                onOtpChange = { next ->
                    if (next.length <= 6 && next.all(Char::isDigit)) {
                        otpInput = next
                    }
                },
                verificationId = verificationId,
                sentPhoneFormatted = sentPhoneFormatted,
                resendSecondsLeft = resendSecondsLeft,
                instantPhoneFormatted = instantPhoneFormatted,
                instantPhoneNameInput = instantPhoneNameInput,
                onInstantPhoneNameChange = { instantPhoneNameInput = it },
                showGmailFallbackForm = showGmailFallbackForm,
                googleNameInput = googleNameInput,
                onGoogleNameChange = { googleNameInput = it },
                googleEmailInput = googleEmailInput,
                onGoogleEmailChange = { googleEmailInput = it },
                isGoogleSigningIn = isGoogleSigningIn,
                isSendingOtp = isSendingOtp,
                isVerifyingOtp = isVerifyingOtp,
                anyBusy = anyBusy,
                authNotice = authNotice,
                authSuccessMessage = authSuccessMessage,
                onGoogleSignIn = {
                    val canUseFirebaseGoogle =
                        hasBundledGoogleServicesConfig(context) &&
                            GoogleAuthHelper.resolveWebClientId(context) != null
                    if (!canUseFirebaseGoogle) {
                        authNotice = null
                        authSuccessMessage = "अपना नाम व Gmail लिखकर 1 सेकंड में लॉगिन करें।"
                        showGmailFallbackForm = true
                        return@AuthMethodsCard
                    }
                    isGoogleSigningIn = true
                    authNotice = null
                    authSuccessMessage = null
                    scope.launch {
                        when (val outcome = GoogleAuthHelper.signInWithGoogleInteractive(context, credentialManager)) {
                            is GoogleSignInOutcome.Success -> {
                                isGoogleSigningIn = false
                                onAuthSuccess()
                            }
                            is GoogleSignInOutcome.Cancelled -> {
                                isGoogleSigningIn = false
                                authNotice = "Google लॉगिन रद्द किया गया — आप नीचे Gmail या मोबाइल नंबर से आसानी से लॉगिन कर सकते हैं।"
                            }
                            is GoogleSignInOutcome.Error -> {
                                isGoogleSigningIn = false
                                showGmailFallbackForm = true
                                authNotice = null
                                authSuccessMessage = "सरल Google/Gmail लॉगिन: अपना Gmail डालकर तुरंत लॉगिन करें।"
                            }
                        }
                    }
                },
                onSubmitGmailFallback = {
                    if (!LocalAuthSession.isValidEmail(googleEmailInput)) {
                        authNotice = "कृपया सही Gmail / Email डालें (जैसे name@gmail.com)।"
                    } else {
                        authNotice = null
                        LocalAuthSession.signInWithGoogleEmail(
                            context = context,
                            displayNameInput = googleNameInput,
                            emailInput = googleEmailInput
                        )
                        onAuthSuccess()
                    }
                },
                onDismissGmailFallback = {
                    showGmailFallbackForm = false
                    authNotice = null
                    authSuccessMessage = null
                },
                onSendOtp = { triggerSendOtp(null) },
                onResendOtp = { triggerSendOtp(resendToken) },
                onVerifyOtp = triggerVerifyOtp,
                onConfirmInstantPhone = {
                    val phone = instantPhoneFormatted ?: return@AuthMethodsCard
                    authNotice = null
                    LocalAuthSession.signInWithPhone(
                        context = context,
                        displayNameInput = instantPhoneNameInput,
                        normalizedPhone = phone
                    )
                    onAuthSuccess()
                },
                onChangePhone = {
                    verificationId = null
                    instantPhoneFormatted = null
                    otpInput = ""
                    authNotice = null
                    authSuccessMessage = null
                }
            )
        }

        item {
            LoginBenefitsCard()
        }
    }
}

@Composable
fun AccountLoginScreen(
    viewModel: LeonViewModel,
    onBack: () -> Unit,
    onOpenMemoryVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val prefsState by viewModel.preferencesState.collectAsStateWithLifecycle()
    val prefs = (prefsState as? UiState.Success)?.data ?: UserPreferences()
    val isSignedIn = !cloudSyncState.signedInUid.isNullOrBlank()

    if (!isSignedIn) {
        AuthGateScreen(
            onAuthSuccess = { viewModel.onGoogleSignInSuccess() },
            modifier = modifier
        )
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("account_login_screen"),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("login_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Home",
                        tint = ArcCyan
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ALI AI ACCOUNT & LOGIN",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = OrbitronDisplayFont,
                            letterSpacing = 1.4.sp
                        ),
                        color = ArcCyan
                    )
                    Text(
                        text = "आपका अकाउंट सुरक्षित रूप से जुड़ा है",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            SignedInProfileCard(
                cloudSyncState = cloudSyncState,
                ownerName = prefs.ownerName,
                onSyncNow = { viewModel.syncCloudVaultNow() },
                onOpenMemoryVault = onOpenMemoryVault,
                onSignOut = { viewModel.signOutCloud(credentialManager) }
            )
        }

        item {
            LoginBenefitsCard()
        }
    }
}

@Composable
private fun AuthMethodsCard(
    phoneInput: String,
    onPhoneChange: (String) -> Unit,
    otpInput: String,
    onOtpChange: (String) -> Unit,
    verificationId: String?,
    sentPhoneFormatted: String,
    resendSecondsLeft: Int,
    instantPhoneFormatted: String?,
    instantPhoneNameInput: String,
    onInstantPhoneNameChange: (String) -> Unit,
    showGmailFallbackForm: Boolean,
    googleNameInput: String,
    onGoogleNameChange: (String) -> Unit,
    googleEmailInput: String,
    onGoogleEmailChange: (String) -> Unit,
    isGoogleSigningIn: Boolean,
    isSendingOtp: Boolean,
    isVerifyingOtp: Boolean,
    anyBusy: Boolean,
    authNotice: String?,
    authSuccessMessage: String?,
    onGoogleSignIn: () -> Unit,
    onSubmitGmailFallback: () -> Unit,
    onDismissGmailFallback: () -> Unit,
    onSendOtp: () -> Unit,
    onResendOtp: () -> Unit,
    onVerifyOtp: () -> Unit,
    onConfirmInstantPhone: () -> Unit,
    onChangePhone: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HudSurface),
        border = BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(ArcCyan, NeuralViolet))),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 760.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "ALI AI में लॉगिन करें",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Text(
                text = "अपने Google अकाउंट या मोबाइल नंबर से आसानी से लॉगिन करके ऐप खोलें।",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (!authNotice.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_error_banner")
                ) {
                    Text(
                        text = authNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (!authSuccessMessage.isNullOrBlank()) {
                Surface(
                    color = EmeraldTelemetry.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EmeraldTelemetry.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = authSuccessMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldTelemetry,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Method 1: Google Sign-In
            Button(
                onClick = onGoogleSignIn,
                enabled = !anyBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArcCyan,
                    contentColor = DeepObsidian
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("account_google_signin_button")
            ) {
                if (isGoogleSigningIn) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = DeepObsidian,
                        strokeWidth = 2.4.dp
                    )
                    Spacer(Modifier.size(10.dp))
                    Text("Google लॉगिन हो रहा है...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text("Google से लॉगिन करें (Sign in with Google)", fontWeight = FontWeight.Bold)
                }
            }

            if (showGmailFallbackForm) {
                Surface(
                    color = HudSurfaceElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = googleNameInput,
                            onValueChange = onGoogleNameChange,
                            label = { Text("आपका नाम (Your Name)") },
                            placeholder = { Text("जैसे: राहुल") },
                            singleLine = true,
                            enabled = !anyBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("google_name_input")
                        )
                        OutlinedTextField(
                            value = googleEmailInput,
                            onValueChange = onGoogleEmailChange,
                            label = { Text("Gmail / Email पता") },
                            placeholder = { Text("example@gmail.com") },
                            singleLine = true,
                            enabled = !anyBusy,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { onSubmitGmailFallback() }),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("google_email_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onSubmitGmailFallback,
                                enabled = !anyBusy && googleEmailInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldTelemetry,
                                    contentColor = DeepObsidian
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("google_email_submit_button")
                            ) {
                                Text("Gmail से लॉगिन करें", fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = onDismissGmailFallback,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("बंद करें")
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = HudBorder)
                Text(
                    text = "या मोबाइल नंबर से / OR",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = HudBorder)
            }

            // Method 2: Mobile Number (+ OTP when Firebase Phone Auth is available, else instant simple verification)
            if (verificationId == null && instantPhoneFormatted == null) {
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = onPhoneChange,
                    label = { Text("मोबाइल नंबर (Mobile Number)") },
                    placeholder = { Text("9876543210 या +919876543210") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = "Mobile Number",
                            tint = ArcCyan
                        )
                    },
                    prefix = {
                        if (!phoneInput.trim().startsWith("+")) {
                            Text("+91 ", color = ArcCyan, fontWeight = FontWeight.SemiBold)
                        }
                    },
                    singleLine = true,
                    enabled = !anyBusy,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { onSendOtp() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ArcCyan,
                        unfocusedBorderColor = HudBorder,
                        focusedLabelColor = ArcCyan
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("phone_number_input")
                )

                Button(
                    onClick = onSendOtp,
                    enabled = !anyBusy && phoneInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeuralViolet,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("send_otp_button")
                ) {
                    if (isSendingOtp) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.4.dp
                        )
                        Spacer(Modifier.size(10.dp))
                        Text("आगे बढ़ रहे हैं...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.size(8.dp))
                        Text("मोबाइल से लॉगिन करें (Continue)", fontWeight = FontWeight.Bold)
                    }
                }
            } else if (instantPhoneFormatted != null && verificationId == null) {
                Text(
                    text = "मोबाइल नंबर: $instantPhoneFormatted",
                    style = MaterialTheme.typography.titleSmall,
                    color = ArcCyan,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                OutlinedTextField(
                    value = instantPhoneNameInput,
                    onValueChange = onInstantPhoneNameChange,
                    label = { Text("आपका नाम (Optional Name)") },
                    placeholder = { Text("जैसे: राहुल") },
                    singleLine = true,
                    enabled = !anyBusy,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onConfirmInstantPhone() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldTelemetry,
                        unfocusedBorderColor = HudBorder,
                        focusedLabelColor = EmeraldTelemetry
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("instant_phone_name_input")
                )

                Button(
                    onClick = onConfirmInstantPhone,
                    enabled = !anyBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldTelemetry,
                        contentColor = DeepObsidian
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("instant_phone_confirm_button")
                ) {
                    Text("लॉगिन कन्फर्म करें व ऐप खोलें", fontWeight = FontWeight.Bold)
                }

                TextButton(
                    onClick = onChangePhone,
                    enabled = !anyBusy,
                    modifier = Modifier.testTag("change_phone_button")
                ) {
                    Text("नंबर बदलें", color = NeuralViolet)
                }
            } else {
                Text(
                    text = "$sentPhoneFormatted पर भेजा गया 6 अंकों का OTP दर्ज करें",
                    style = MaterialTheme.typography.bodySmall,
                    color = ArcCyan,
                    textAlign = TextAlign.Center
                )

                OutlinedTextField(
                    value = otpInput,
                    onValueChange = onOtpChange,
                    label = { Text("6 अंकों का OTP कोड") },
                    placeholder = { Text("123456") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = "OTP Code",
                            tint = EmeraldTelemetry
                        )
                    },
                    singleLine = true,
                    enabled = !anyBusy,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { onVerifyOtp() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldTelemetry,
                        unfocusedBorderColor = HudBorder,
                        focusedLabelColor = EmeraldTelemetry
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("otp_code_input")
                )

                Button(
                    onClick = onVerifyOtp,
                    enabled = !anyBusy && otpInput.length == 6,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldTelemetry,
                        contentColor = DeepObsidian
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("verify_otp_button")
                ) {
                    if (isVerifyingOtp) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = DeepObsidian,
                            strokeWidth = 2.4.dp
                        )
                        Spacer(Modifier.size(10.dp))
                        Text("सत्यापन हो रहा है...", fontWeight = FontWeight.Bold)
                    } else {
                        Text("OTP से लॉगिन करें (Verify & Open App)", fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onResendOtp,
                        enabled = !anyBusy && resendSecondsLeft == 0,
                        modifier = Modifier.testTag("resend_otp_button")
                    ) {
                        Text(
                            text = if (resendSecondsLeft > 0) {
                                "दोबारा भेजें (${resendSecondsLeft}s)"
                            } else {
                                "दोबारा OTP भेजें"
                            },
                            color = if (resendSecondsLeft == 0) ArcCyan else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    TextButton(
                        onClick = onChangePhone,
                        enabled = !anyBusy,
                        modifier = Modifier.testTag("change_phone_button")
                    ) {
                        Text("नंबर बदलें", color = NeuralViolet)
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginBenefitsCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = HudSurface),
        border = BorderStroke(1.dp, HudBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 760.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "लॉगिन क्यों ज़रूरी है?",
                style = MaterialTheme.typography.titleMedium,
                color = ArcCyan
            )
            LoginBenefitRow(
                icon = Icons.Rounded.Lock,
                title = "पूरी सुरक्षा व ऐप लॉक",
                subtitle = "लॉगिन के बिना कोई भी अनजान व्यक्ति आपका पर्सनल AI असिस्टेंट और डेटा नहीं खोल सकता।"
            )
            LoginBenefitRow(
                icon = Icons.Rounded.CloudDone,
                title = "क्लाउड बैकअप व सिंक",
                subtitle = "Google या मोबाइल नंबर से जुड़ने पर आपकी सभी यादें और वॉइस सेटिंग्स सुरक्षित रहती हैं।"
            )
            LoginBenefitRow(
                icon = Icons.Rounded.VerifiedUser,
                title = "ज़ीरो-ट्रस्ट प्राइवेसी",
                subtitle = "आपका डेटा सिर्फ़ आपके वेरीफ़ाइड अकाउंट तक सीमित रहता है।"
            )
        }
    }
}

@Composable
private fun SignedInProfileCard(
    cloudSyncState: CloudSyncState,
    ownerName: String,
    onSyncNow: () -> Unit,
    onOpenMemoryVault: () -> Unit,
    onSignOut: () -> Unit
) {
    val labelName = cloudSyncState.displayName?.takeIf { it.isNotBlank() }
        ?: ownerName.takeIf { it.isNotBlank() }
        ?: cloudSyncState.phoneNumber?.takeIf { it.isNotBlank() }
        ?: "ALI AI User"
    val identityContact = cloudSyncState.userEmail?.takeIf { it.isNotBlank() }
        ?: cloudSyncState.phoneNumber?.takeIf { it.isNotBlank() }
    val initialChar = labelName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
    val lastSyncText = cloudSyncState.lastSyncedAtMillis.takeIf { it > 0L }?.let { ts ->
        DateUtils.getRelativeTimeSpanString(ts, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = HudSurface),
        border = BorderStroke(1.2.dp, EmeraldTelemetry.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 760.dp)
            .testTag("account_profile_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(EmeraldTelemetry.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initialChar,
                        style = MaterialTheme.typography.headlineSmall,
                        color = EmeraldTelemetry,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = labelName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Verified Account",
                            tint = EmeraldTelemetry,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    identityContact?.let { contactInfo ->
                        Text(
                            text = contactInfo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val isCloudSignedIn = runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)
                    Text(
                        text = buildString {
                            append(if (isCloudSignedIn) "Cloud Sync चालू है" else "अकाउंट सक्रिय है")
                            if (!lastSyncText.isNullOrBlank()) {
                                append(" • अंतिम सिंक: $lastSyncText")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldTelemetry
                    )
                }
            }

            if (cloudSyncState.statusMessage.isNotBlank()) {
                Surface(
                    color = HudSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = cloudSyncState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSyncNow,
                    enabled = !cloudSyncState.isSyncing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArcCyan,
                        contentColor = DeepObsidian
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("account_sync_now_button")
                ) {
                    Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(if (cloudSyncState.isSyncing) "Syncing..." else "Sync Now")
                }

                OutlinedButton(
                    onClick = onOpenMemoryVault,
                    border = BorderStroke(1.dp, NeuralViolet),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("account_open_memory_button")
                ) {
                    Icon(Icons.Rounded.Psychology, contentDescription = null, tint = NeuralViolet, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Memories", color = NeuralViolet)
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_signout_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.size(8.dp))
                Text("लॉगआउट करें (Sign Out)", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun LoginBenefitRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ArcCyan,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
