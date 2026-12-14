package com.example.ai

import android.graphics.Bitmap
import com.example.data.ActionType
import com.example.data.AliBrainResult
import com.example.data.AssistantLanguage
import com.example.data.CallReceptionistConfig
import com.example.data.CallReceptionistResponse
import com.example.data.CallTranscriptTurn
import com.example.data.CapturedNotification
import com.example.data.ConversationMessage
import com.example.data.DailyTask
import com.example.data.DeviceAction
import com.example.data.DeviceTelemetry
import com.example.data.LifeCompassAnalysis
import com.example.data.MemoryItem
import com.example.data.ProactiveLifeGuidance
import com.example.data.SixthSenseTelemetry
import com.example.social.SocialMediaEngine
import com.example.social.SocialPlatform
import com.example.social.SocialPostType

/**
 * Single AI abstraction for ALI AI / Leon AI so all callers route through one interface.
 */
interface AiRepository {
    val isLiveCloudEnabled: Boolean

    suspend fun processCommand(
        userPrompt: String,
        defaultLanguage: AssistantLanguage,
        memoryConsentGranted: Boolean,
        memories: List<MemoryItem>,
        tasks: List<DailyTask>,
        routines: List<com.example.data.AutomationRoutine>,
        history: List<ConversationMessage>,
        telemetry: DeviceTelemetry,
        recentNotifications: List<CapturedNotification>,
        ownerName: String = "",
        creatorTagline: String = "",
        onPartialReply: (String) -> Unit = {}
    ): Result<AliBrainResult>

    suspend fun analyzeImageWithAli(
        bitmap: Bitmap,
        question: String,
        language: AssistantLanguage,
        history: List<ConversationMessage> = emptyList()
    ): Result<String>

    suspend fun analyzePhysicalEnvironment(
        sixthSense: SixthSenseTelemetry,
        deviceTelemetry: DeviceTelemetry,
        language: AssistantLanguage
    ): Result<AliBrainResult>

    suspend fun draftWhatsAppReply(
        sender: String,
        incomingText: String,
        language: AssistantLanguage
    ): Result<String>

    suspend fun generateSocialCaption(
        topicHint: String,
        platforms: List<SocialPlatform>,
        postType: SocialPostType,
        language: AssistantLanguage
    ): String

    suspend fun deliberateOnLifeDilemma(
        query: String,
        ownerName: String,
        tasks: List<DailyTask>,
        memories: List<MemoryItem>,
        history: List<ConversationMessage>,
        language: AssistantLanguage
    ): LifeCompassAnalysis

    suspend fun generateProactiveRightPath(
        ownerName: String,
        tasks: List<DailyTask>,
        memories: List<MemoryItem>,
        notifications: List<CapturedNotification>,
        telemetry: DeviceTelemetry,
        language: AssistantLanguage,
        hourOfDay: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    ): ProactiveLifeGuidance

    suspend fun generateCallReceptionistTurn(
        callerDisplay: String,
        callerUtterance: String,
        priorTurns: List<CallTranscriptTurn>,
        ownerName: String,
        config: CallReceptionistConfig,
        language: AssistantLanguage,
        existingCallerName: String = "",
        existingPurpose: String = ""
    ): CallReceptionistResponse
}

/**
 * Sample & on-device placeholder implementation used when Firebase Cloud AI is disabled/declined.
 * Combines local command routing, Wikipedia public knowledge lookup (when online), human wisdom
 * guidance, and clearly labeled sample responses without invoking any Firebase AI RPCs or API keys.
 */
class LocalSampleAiRepository : AiRepository {
    override val isLiveCloudEnabled: Boolean = false

    override suspend fun processCommand(
        userPrompt: String,
        defaultLanguage: AssistantLanguage,
        memoryConsentGranted: Boolean,
        memories: List<MemoryItem>,
        tasks: List<DailyTask>,
        routines: List<com.example.data.AutomationRoutine>,
        history: List<ConversationMessage>,
        telemetry: DeviceTelemetry,
        recentNotifications: List<CapturedNotification>,
        ownerName: String,
        creatorTagline: String,
        onPartialReply: (String) -> Unit
    ): Result<AliBrainResult> {
        val clean = userPrompt.trim()
        val lang = AssistantLanguage.detectFromInput(clean, defaultLanguage)

        // 1. Check on-device command/companion/memory fallback first
        val localFallback = LocalCommandRouter.tryFallback(
            rawPrompt = clean,
            defaultLanguage = lang,
            telemetry = telemetry,
            notifications = recentNotifications,
            tasks = tasks,
            isDeviceLocked = false,
            ownerName = ownerName,
            memories = memories
        )
        if (localFallback != null) {
            return Result.success(localFallback)
        }

        // 2. Check free public encyclopedic lookup when internet is available
        if (telemetry.internetConnected) {
            val wikiResult = PublicKnowledgeFallback.tryLookupAnswer(
                rawPrompt = clean,
                defaultLanguage = lang,
                ownerName = ownerName
            )
            if (wikiResult != null) {
                return Result.success(wikiResult)
            }
        }

        // 3. Clearly labeled placeholder / sample response for generative AI queries
        val boss = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"
        val previewSnippet = clean.take(64)
        val replyText = if (lang == AssistantLanguage.ENGLISH) {
            "Sample Mode (Firebase required for live AI): I received your question \"$previewSnippet\". " +
                "Live Gemini responses are off because Firebase is not enabled, but device commands, " +
                "memory, news, and quick facts still work."
        } else {
            "सैंपल मोड (लाइव AI उत्तर के लिए Firebase ज़रूरी है): $boss, मैंने आपका सवाल \"$previewSnippet\" सुन लिया है। " +
                "अभी यह डेमो सैंपल उत्तर दे रहा है, लेकिन फोन कमांड, यादें, न्यूज़ और सामान्य जानकारी के सवाल सीधे काम करते हैं।"
        }

        return Result.success(
            AliBrainResult(
                replyText = replyText,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("ताज़ा न्यूज़ सुनाओ", "समय बताओ", "गाना बजाओ"),
                emotionalTone = if (lang == AssistantLanguage.ENGLISH) "Sample Mode" else "सैंपल मोड",
                innerThought = if (lang == AssistantLanguage.ENGLISH) {
                    "Firebase is disabled, so generative AI runs in labeled sample mode."
                } else {
                    "Firebase सक्रिय न होने के कारण अभी सैंपल मोड चल रहा है।"
                }
            )
        )
    }

    override suspend fun analyzeImageWithAli(
        bitmap: Bitmap,
        question: String,
        language: AssistantLanguage,
        history: List<ConversationMessage>
    ): Result<String> {
        val hint = if (question.isNotBlank()) " (सवाल: ${question.take(40)})" else ""
        val reply = if (language == AssistantLanguage.ENGLISH) {
            "Sample Mode (Firebase required for live AI): Photo received (${bitmap.width}x${bitmap.height}). " +
                "Enable Firebase for live Gemini image Q&A, or open Eye AI for offline object & text scanning."
        } else {
            "सैंपल मोड (लाइव AI विज़न के लिए Firebase ज़रूरी है): फोटो प्राप्त हुई (${bitmap.width}x${bitmap.height})$hint। " +
                "बिना Firebase के ऑफ़लाइन पहचान के लिए Eye AI कैमरा स्कैन का उपयोग करें।"
        }
        return Result.success(reply)
    }

    override suspend fun analyzePhysicalEnvironment(
        sixthSense: SixthSenseTelemetry,
        deviceTelemetry: DeviceTelemetry,
        language: AssistantLanguage
    ): Result<AliBrainResult> {
        val luxPart = sixthSense.ambientLux?.let { "${it.toInt()} Lux" } ?: "N/A"
        val magPart = if (sixthSense.magnetometerAvailable) {
            "${sixthSense.magneticFluxMicroTesla.toInt()} uT (${sixthSense.compassHeadingDeg.toInt()}°)"
        } else {
            "N/A"
        }
        val reply = if (language == AssistantLanguage.ENGLISH) {
            "Sample Mode (Firebase required for live AI summary): Light=$luxPart, Magnetic=$magPart, " +
                "Stability=${sixthSense.stabilityPercent}%, Battery=${deviceTelemetry.batteryPercent}% (${sixthSense.batteryTempCelsius}°C)."
        } else {
            "सैंपल मोड (लाइव AI विश्लेषण के लिए Firebase ज़रूरी है): रोशनी $luxPart, चुंबकीय क्षेत्र $magPart, " +
                "स्थिरता ${sixthSense.stabilityPercent}%, बैटरी ${deviceTelemetry.batteryPercent}% (${sixthSense.batteryTempCelsius}°C)।"
        }
        return Result.success(
            AliBrainResult(
                replyText = reply,
                spokenLanguage = language,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY))
            )
        )
    }

    override suspend fun draftWhatsAppReply(
        sender: String,
        incomingText: String,
        language: AssistantLanguage
    ): Result<String> {
        val cleanSender = sender.ifBlank { "Friend" }
        val draft = if (language == AssistantLanguage.ENGLISH) {
            "[Sample Mode] Hi $cleanSender, thanks for your message. I'll get back to you shortly!"
        } else {
            "[सैंपल मोड] नमस्ते $cleanSender जी, आपका संदेश मिल गया है। मैं थोड़ी देर में आपसे बात करता हूँ।"
        }
        return Result.success(draft)
    }

    override suspend fun generateSocialCaption(
        topicHint: String,
        platforms: List<SocialPlatform>,
        postType: SocialPostType,
        language: AssistantLanguage
    ): String {
        return SocialMediaEngine.buildOfflineCaption(
            topicHint = topicHint,
            platforms = platforms,
            postType = postType,
            language = language
        )
    }

    override suspend fun deliberateOnLifeDilemma(
        query: String,
        ownerName: String,
        tasks: List<DailyTask>,
        memories: List<MemoryItem>,
        history: List<ConversationMessage>,
        language: AssistantLanguage
    ): LifeCompassAnalysis {
        return HumanWisdomEngine.analyzeUserSituationOffline(
            query = query,
            ownerName = ownerName,
            tasks = tasks,
            memories = memories,
            language = language
        )
    }

    override suspend fun generateProactiveRightPath(
        ownerName: String,
        tasks: List<DailyTask>,
        memories: List<MemoryItem>,
        notifications: List<CapturedNotification>,
        telemetry: DeviceTelemetry,
        language: AssistantLanguage,
        hourOfDay: Int
    ): ProactiveLifeGuidance {
        return HumanWisdomEngine.buildProactiveGuidance(
            ownerName = ownerName,
            tasks = tasks,
            memories = memories,
            notifications = notifications,
            telemetry = telemetry,
            hourOfDay = hourOfDay
        )
    }

    override suspend fun generateCallReceptionistTurn(
        callerDisplay: String,
        callerUtterance: String,
        priorTurns: List<CallTranscriptTurn>,
        ownerName: String,
        config: CallReceptionistConfig,
        language: AssistantLanguage,
        existingCallerName: String,
        existingPurpose: String
    ): CallReceptionistResponse {
        return CallReceptionistEngine.generateOfflineTurn(
            callerDisplay = callerDisplay,
            callerUtterance = callerUtterance,
            priorTurns = priorTurns,
            ownerName = ownerName,
            config = config,
            language = language,
            existingCallerName = existingCallerName,
            existingPurpose = existingPurpose
        )
    }
}
