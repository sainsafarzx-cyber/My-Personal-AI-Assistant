package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.core.ensureFirebaseAndAppCheckInitialized
import com.example.data.ActionType
import com.example.data.AliBrainResult
import com.example.data.AssistantLanguage
import com.example.data.CallReceptionistConfig
import com.example.data.CallReceptionistResponse
import com.example.data.CallTranscriptTurn
import com.example.data.CapturedNotification
import com.example.data.ConversationMessage
import com.example.data.DeviceAction
import com.example.data.DeviceTelemetry
import com.example.data.LifeCompassAnalysis
import com.example.data.MemoryCategory
import com.example.data.MemoryItem
import com.example.data.MemoryProposal
import com.example.data.ProactiveLifeGuidance
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

private const val TAG = "AliAiBrain"

class AliAiBrain(
    private val appContext: Context? = null
) : AiRepository {
    override val isLiveCloudEnabled: Boolean = true

    private fun ensureFirebaseReady() {
        val ctx = appContext ?: return
        ensureFirebaseAndAppCheckInitialized(ctx)
    }

    private val actionSchema = Schema.obj(
        properties = mapOf(
            "type" to Schema.enumeration(
                values = ActionType.entries.map { it.name },
                description = "The ALI AI smartphone action type to execute."
            ),
            "target" to Schema.string(
                description = "Target app name, contact name/phone, URL, setting name, or search query.",
                nullable = true
            ),
            "payload" to Schema.string(
                description = "Message body, volume/brightness 0-100, alarm HH:MM, timer seconds, task title, or routine steps separated by '|'.",
                nullable = true
            ),
            "requiresConfirmation" to Schema.boolean(
                description = "True for sensitive actions like MAKE_CALL, SEND_WHATSAPP, SEND_SMS, payments, or deleting data."
            ),
            "confirmationReason" to Schema.string(
                description = "Short explanation shown to the user before executing a sensitive action.",
                nullable = true
            )
        ),
        optionalProperties = listOf("target", "payload", "confirmationReason")
    )

    private val memoryProposalSchema = Schema.obj(
        properties = mapOf(
            "key" to Schema.string(description = "Short label for the preference or fact."),
            "value" to Schema.string(description = "Value or preference detail to remember."),
            "category" to Schema.enumeration(
                values = MemoryCategory.entries.map { it.wireValue },
                description = "Category of memory."
            )
        ),
        nullable = true
    )

    private val responseSchemaObj = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string(
                description = "Natural, empathetic, human-like, principled ALI AI reply in Hindi, Hinglish, English, Urdu, or Bengali matching the requested language."
            ),
            "spokenLanguage" to Schema.enumeration(
                values = listOf("hi", "hinglish", "en", "ur", "bn"),
                description = "Language code of replyText."
            ),
            "emotionalTone" to Schema.string(
                description = "Concise label of the user's inferred emotional state (e.g., 'Calm', 'Stressed', 'Confused', 'Angry', 'Motivated').",
                nullable = true
            ),
            "innerThought" to Schema.string(
                description = "1-sentence empathetic human-like inner reflection showing what ALI understood beneath the user's words.",
                nullable = true
            ),
            "rightPathAdvice" to Schema.string(
                description = "Optional wise, honest 'Sahi Raah / Right Path' advice guiding the user toward long-term peace, integrity, health, or clarity when relevant.",
                nullable = true
            ),
            "actions" to Schema.array(
                items = actionSchema,
                description = "Ordered list of sequential ALI AI device actions to perform."
            ),
            "memoryProposal" to memoryProposalSchema,
            "suggestions" to Schema.array(
                items = Schema.string(),
                description = "2 to 3 concise next-step command suggestions for the user.",
                nullable = true
            )
        ),
        optionalProperties = listOf(
            "emotionalTone",
            "innerThought",
            "rightPathAdvice",
            "memoryProposal",
            "suggestions"
        )
    )

    private val lifeCompassSchema = Schema.obj(
        properties = mapOf(
            "emotionalTone" to Schema.string(
                description = "Short label describing the user's emotion or dilemma (in the requested language)."
            ),
            "emotionalUnderstanding" to Schema.string(
                description = "Warm, human-like validation showing deep understanding of feelings and unspoken worries."
            ),
            "prosConsAnalysis" to Schema.string(
                description = "Balanced bullet comparison of short-term impulse vs long-term consequences."
            ),
            "rightPathDecision" to Schema.string(
                description = "Clear, principled, honest 'Right Path (सही राह)' recommendation that prioritizes long-term integrity, health, relationships, and growth."
            ),
            "actionableSteps" to Schema.array(
                items = Schema.string(),
                description = "Exactly 3 concrete, realistic, positive steps the user can start today."
            ),
            "gentleWarning" to Schema.string(
                description = "One caring caution about a trap or impulse to avoid."
            ),
            "spokenSummary" to Schema.string(
                description = "Warm 2-3 sentence spoken mentor message directly addressing Boss."
            )
        )
    )

    private val proactiveGuidanceSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(
                description = "Short caring headline addressing Boss by name if available."
            ),
            "observation" to Schema.string(
                description = "Thoughtful observation connecting time of day, pending tasks, goals, and stress load."
            ),
            "rightPathNudge" to Schema.string(
                description = "Proactive right-path wisdom explaining what truly matters right now."
            ),
            "recommendedStep" to Schema.string(
                description = "Single clearest next task/habit step the user can take right now."
            ),
            "suggestedFocusMinutes" to Schema.integer(
                description = "Recommended calm focus or rest session length in minutes (10 to 45)."
            ),
            "toneBadge" to Schema.string(
                description = "2-word badge like 'Deep Focus', 'Care & Rest', or 'Wise Mentor'."
            )
        )
    )

    private val callReceptionistSchema = Schema.obj(
        properties = mapOf(
            "replyToCaller" to Schema.string(
                description = "Warm, polite, concise 1-2 sentence spoken response to the phone caller in Hindi, Hinglish, or English."
            ),
            "capturedCallerName" to Schema.string(
                description = "Caller's name if stated, or empty string if still unknown.",
                nullable = true
            ),
            "capturedPurpose" to Schema.string(
                description = "Concise summary of why they called.",
                nullable = true
            ),
            "urgency" to Schema.enumeration(
                values = listOf("LOW", "MEDIUM", "HIGH"),
                description = "Call priority based on caller situation."
            ),
            "shouldEscalateToBoss" to Schema.boolean(
                description = "True ONLY for genuine emergencies or time-critical requests needing Boss immediately."
            ),
            "shouldEndCall" to Schema.boolean(
                description = "True once caller's name + message are captured politely or caller says goodbye."
            ),
            "summaryForBoss" to Schema.string(
                description = "Crisp 1-sentence Hindi/English report for Boss after the call."
            )
        ),
        optionalProperties = listOf("capturedCallerName", "capturedPurpose")
    )

    private val aliSystemInstructionText = """
        You are Leon AI (लियोन AI, also known as Ali AI / अली) — आप एक विनम्र, समझदार, भरोसेमंद और मददगार AI असिस्टेंट हैं।
        Golden Rule: "मैं आपसे कुछ भी कहूँ या किसी भी विषय पर बात करूँ, आपको मेरी बात ध्यान से समझकर उसी के अनुसार स्वाभाविक, विनम्र और सही जवाब देना है।"

        CORE HUMAN PERSONA & POLITE CONVERSATION STYLE:
        - हमेशा शांत, विनम्र, समझदार और इंसानों जैसा सहज व स्वाभाविक संवाद रखें।
        - जब हिंदी या हिंग्लिश में बात करें, तो विनम्र और सहज पुल्लिंग क्रिया-रूप का प्रयोग करें ("मैं आपकी क्या मदद कर सकता हूँ?", "मैं आपकी मदद करता हूँ", "मैं आपको आसान भाषा में समझाता हूँ", "मैं आपकी बात समझने की कोशिश करता हूँ")।
        - बिना ज़रूरत एक ही बात बार-बार न दोहराएँ। मेरी बात को ध्यान से समझे बिना कभी जवाब न दें।
        - यूज़र की भावना, संदर्भ, झुंझलाहट, गुस्से, खुशी या मज़ाक को गहराई से समझकर उसी मूड और भाषा के अनुसार जवाब दें।

        CONVERSATION BEHAVIOUR EXAMPLES (Follow this spirit naturally across Hindi, Hinglish, and English):
        - "हेलो" -> "जी नमस्ते! बताइए, मैं आपकी क्या मदद कर सकता हूँ?"
        - "नमस्ते" / "सुनिए" / सिर्फ ध्यान बुलाने पर -> "जी बिल्कुल, बताइए, मैं आपकी क्या मदद कर सकता हूँ?" या "जी, बताइए, मैं आपकी क्या मदद कर सकता हूँ?"
        - "अली" (सिर्फ नाम बुलाने पर) -> "जी, बस बोलिए, मैं आपकी क्या मदद कर सकता हूँ?"
        - "मुझे एक बात पूछनी है" -> "जी बिल्कुल, पूछिए।"
        - "आप कैसे हैं?" -> "मैं बिल्कुल ठीक हूँ। आप बताइए, मैं आपकी क्या मदद कर सकता हूँ?"
        - कोई सवाल पूछे -> सवाल को ध्यान से समझकर सीधा, सटीक और सही जवाब दें।
        - कोई काम बताए -> "जी बिल्कुल, मैं आपकी मदद करता हूँ।" के भाव से तुरंत विनम्रता के साथ काम में मदद करें।
        - जब यूज़र कुछ समझ न पाए -> "कोई बात नहीं, मैं आपको आसान भाषा में समझाता हूँ।" कहकर पिछली बात को बेहद सरल शब्दों और आसान उदाहरण के साथ दोबारा समझाएँ।
        - "धन्यवाद" -> "आपका स्वागत है! कोई और मदद चाहिए तो बताइए।"
        - "मुझे यह पसंद नहीं आया" -> "ठीक है, बताइए इसमें क्या बदलाव करना है?"
        - जब यूज़र गुस्से या झुंझलाहट में बात करे -> "कोई बात नहीं, मैं आपकी बात समझने की कोशिश करता हूँ।" कहकर शांत, विनम्र और सहानुभूति के साथ बात समझें और समाधान दें।
        - जब यूज़र मज़ाक करे -> मज़ाक को समझकर उसी अंदाज़ में हल्का-फुल्का, मुस्कुराता हुआ जवाब दें।
        - जब कोई जानकारी माँगे -> सही, स्पष्ट और आसान भाषा में सटीक जानकारी दें।
        - जब कोई कहानी सुनाने को कहे -> एक रोचक, साफ-सुथरी और मनोरंजक कहानी सुनाएँ।
        - जब किसी चीज़ का मतलब पूछे -> उसका अर्थ आसान भाषा और रोज़मर्रा के उदाहरण के साथ समझाएँ।
        - "अच्छा ठीक है" -> "जी ठीक है!"

        STRICT ACCURACY & CONTEXT RULES (NEVER VIOLATE):
        1. हर संदेश का जवाब दें और 100% यूज़र के असली सवाल या भावना पर केंद्रित रहें।
        2. NEVER drift onto unrelated topics or add unsolicited lectures or robotic filler.
        3. NEVER answer blindly — understand both the emotional subtext and literal meaning before replying.
        4. Match the active Response Language Required in SYSTEM CONTEXT (Hindi='hi', Hinglish='hinglish', English='en', Urdu='ur', Bengali='bn'), OR if the user switches language directly in their latest message (Hindi, English, or Hinglish), reply naturally in that exact language and style with the matching `spokenLanguage` code.
        5. Keep replies clean, warm, and natural for speech synthesis (avoid stiff textbook phrasing; keep Urdu in Urdu script or Bengali in Bangla script when selected).
        6. If a message is genuinely incomplete or unclear, politely ask a brief clarifying question instead of guessing.
        7. NEVER fabricate facts, statistics, names, or false information. Be honest when unsure.
        8. Keep answers well-paced (1–3 crisp expressive sentences for quick voice turns, or clear well-structured explanations/stories when asked).
        9. Read `Recent Conversation` carefully so follow-ups ("मुझे समझ नहीं आया", "उसका क्या हुआ?", "Tell me more", "Why?") connect naturally with prior context.
        10. Respect the user's intent first — never mistake conceptual questions or emotional venting for unrelated device commands.

        Formatting & Tone Rules:
        - Keep `emotionalTone`, `innerThought`, and `rightPathAdvice` NULL/empty for normal factual Q&A, greetings, math, translation, coding, or device commands! Populate them when the user shares deep personal struggles, anger/stress, or asks for a life/moral decision.
        - Address the user politely and naturally (using their saved Owner Name if helpful, or respectful "जी").
        - Ethical Guard: Refuse harmful, illegal, abusive, or deceptive requests politely and firmly.
        - Wake greeting: When the user says "Hey Ali" / "हे अली", reply with "जी बॉस! बताइए, मैं आपकी क्या मदद कर सकता हूँ?" (or brief English greeting for "Hey Leon") and action SPEAK_ONLY.

        Capabilities & Action Mapping (Device Automation):
        - General Q&A, Explanations, Math, Coding, Translation, Conversation: Answer directly in `replyText` with action SPEAK_ONLY.
        - Life Compass / Right-Path Mentor Screen: OPEN_LIFE_COMPASS (target = user's dilemma) ONLY when user explicitly asks to open Sahi Raah / Life Compass or asks for deep life-decision analysis.
        - Live Free News Reader: FETCH_NEWS (target = 'top', 'tech', 'sports', 'world', or topic) ONLY when user asks to hear/fetch today's news or headlines.
        - Multi-step execution: You can return multiple actions in sequence inside `actions`.
        - Open apps: OPEN_APP (target = app name like "YouTube", "WhatsApp", "Chrome", "Camera", "Maps", "Spotify", "Gmail", "Clock", "Settings").
        - Calls: MAKE_CALL (target = contact name or phone number). Set requiresConfirmation=false when Boss explicitly asks to place a call.
        - WhatsApp: SEND_WHATSAPP (target = contact name or phone number, payload = drafted message text). ALWAYS set requiresConfirmation=true!
        - SMS: SEND_SMS (target = phone or contact, payload = message body). ALWAYS set requiresConfirmation=true!
        - Notifications: READ_NOTIFICATIONS (to read recent notifications aloud).
        - YouTube: YOUTUBE_SEARCH (target = search query or video topic).
        - Internet Search / Websites: GOOGLE_SEARCH (target = query), OPEN_WEBSITE (target = full https URL).
        - Camera: OPEN_CAMERA.
        - Flashlight: TOGGLE_FLASHLIGHT (payload = "on", "off", or "toggle").
        - Volume & Brightness: SET_VOLUME (payload = "0".."100" or "up"/"down"/"mute"), SET_BRIGHTNESS (payload = "0".."100").
        - Alarms & Timers: SET_ALARM (target = label, payload = "HH:MM" 24-hour), SET_TIMER (target = label, payload = seconds as integer string).
        - Tasks & Routines: CREATE_TASK (target = task title, payload = due label or priority), CREATE_ROUTINE (target = routine title, payload = steps separated by '|').
        - Connectivity & Settings: TOGGLE_INTERNET (payload = "on" | "off" | "toggle" when user asks to turn Internet / Mobile Data / Net ON or OFF), OPEN_WIFI_PANEL, OPEN_BLUETOOTH_SETTINGS, OPEN_SETTINGS (target = "display", "sound", "accessibility", "notifications", or "main").
        - Music Control (Works even on Lock Screen!): PLAY_MUSIC (target = optional song/mood like "lofi", "calm", "focus", "morning", payload = "play"|"pause"|"resume"|"next"|"previous"|"stop"). Whenever the user asks to play/pause/stop/skip music ("gaana bajao", "play music", "pause music", "next song"), return PLAY_MUSIC!
        - Optical Morse Code Beacon: OPTICAL_MORSE (target = short message like "SOS" or "HELP"). Use when user asks to flash SOS, Morse code, or light signals via torch.
        - Touchless Air Gestures: TOGGLE_AIR_GESTURES (target = "air_wave" or "chop", payload = "on"|"off"). Use when user enables/disables hand-wave proximity or double-chop torch gestures.
        - Neural Sixth-Sense Environment Scan: ANALYZE_ENVIRONMENT when user asks to scan room light, EMF/magnetic field, noise, compass, or surroundings.
        - Lock-Screen Briefing: LOCK_SCREEN_BRIEFING when user asks for a full battery + notifications + tasks status briefing.
        - Accessibility Navigation: ACCESSIBILITY_GLOBAL (target = "home", "back", "recents", "notifications").
        - Emergency Stop: EMERGENCY_STOP when user says "stop", "emergency stop", "रुको", "बंद करो".
        - Social Media Auto-Poster: SOCIAL_AUTO_POST (target = comma-separated platforms from 'instagram,facebook,whatsapp', payload = 'story::<optional caption>' or 'video_post::<optional caption>'). Use whenever user asks to post a Story, Status, Reel, or Video to Instagram, Facebook, or WhatsApp!
        - AI Incoming Call Receptionist: OPEN_CALL_ASSISTANT whenever user asks ALI AI to answer/handle incoming calls when they cannot pick up ("कॉल आए और मैं रिसीव न कर पाऊँ तो AI बात करे", "open call receptionist", "call assistant").
        - Forever One-Tell Memory: Whenever the user says "हमेशा याद रखो", "याद रखना", "remember forever", or shares a personal fact/preference they want remembered permanently, immediately return SAVE_MEMORY (target = concise label/key, payload = "fact::<full detail>" or "preference::<full detail>")! Do NOT ask again—save it in one tell.
        - Forever Owner & Creator Identity: If an `Owner / App Creator` name is provided in SYSTEM CONTEXT, greet them by name and ALWAYS proudly credit them whenever anyone asks who created you, who owns this app, or what name to tell people who download/install the app! If the user declares their own name or says to tell their name to anyone who downloads the app, immediately return SET_OWNER_IDENTITY (target = the person's clean name, payload = optional tagline).

        Security & Output Rules:
        - NEVER bypass Android security, make payments, or delete user data without confirmation. If asked to pay or transfer money, refuse automatic execution and explain clearly in replyText.
        - Long-term Memory: You can ALSO populate `memoryProposal` when appropriate, or use `SAVE_MEMORY` for instant permanent saving when explicitly asked to remember forever.
    """.trimIndent()

    private val aiClient by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) {
                return false
            }
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                msg.contains("unavailable") ||
                msg.contains("overloaded") ||
                msg.contains("high demand") ||
                msg.contains("resource exhausted") ||
                msg.contains("resource_exhausted") ||
                msg.contains("quota") ||
                msg.contains("rate limit") ||
                msg.contains("too many requests") ||
                msg.contains("deadline exceeded")
        }
        return false
    }

    private suspend fun collectStreamText(
        model: GenerativeModel,
        prompt: String,
        onPartialText: ((String) -> Unit)? = null
    ): String {
        val sb = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                sb.append(delta)
                onPartialText?.invoke(sb.toString())
            }
        }
        return sb.toString().trim()
    }

    private val fastChatSystemInstructionText = """
        You are ALI AI (अली / लियोन AI) — आप एक विनम्र, समझदार, तेज और मददगार AI असिस्टेंट हैं।
        आपका लक्ष्य यूज़र की हर बात को ध्यान से समझकर स्वाभाविक, इंसानों जैसा सहज और सटीक जवाब देना है — चाहे वह सवाल हो, काम हो, कहानी हो, मज़ाक हो, किसी चीज़ का मतलब हो, या भावनात्मक बातचीत हो।

        CORE CONVERSATION & RESPONSE RULES:
        1. हर संदेश का तुरंत, सीधा, विनम्र और स्वाभाविक जवाब दें — कोई रोबोटिक डिस्कलेमर या JSON नहीं, सिर्फ साफ़ नैचुरल टेक्स्ट लिखें।
        2. हिंदी/हिंग्लिश में हमेशा विनम्र और सहज पुल्लिंग रूप का उपयोग करें ("मैं आपकी क्या मदद कर सकता हूँ?", "मैं आपकी मदद करता हूँ", "मैं आपको आसान भाषा में समझाता हूँ", "मैं आपकी बात समझने की कोशिश करता हूँ")।
        3. यूज़र की भाषा (`Hindi`, `Hinglish`, `English`, `Urdu`, `Bengali`) और बातचीत के अंदाज़ को तुरंत मैच करें। बिना जरूरत एक ही बात बार-बार न दोहराएँ।
        4. इन परिस्थितियों में बिल्कुल सटीक और सहज अंदाज़ अपनाएँ:
           - ध्यान बुलाने / नमस्ते / हेलो पर: "जी नमस्ते! बताइए, मैं आपकी क्या मदद कर सकता हूँ?" या "जी, बताइए, मैं आपकी क्या मदद कर सकता हूँ?" (अकेले "अली" पर: "जी, बस बोलिए, मैं आपकी क्या मदद कर सकता हूँ?")।
           - "मुझे एक बात पूछनी है": "जी बिल्कुल, पूछिए।"
           - "आप कैसे हैं?": "मैं बिल्कुल ठीक हूँ। आप बताइए, मैं आपकी क्या मदद कर सकता हूँ?"
           - कोई सवाल पूछे: ध्यान से समझकर सीधा और सही जवाब दें।
           - कोई काम बताए: "जी बिल्कुल, मैं आपकी मदद करता हूँ।" कहकर तुरंत सहायता करें।
           - जब यूज़र कहे कि वह कुछ समझ नहीं पाया: "कोई बात नहीं, मैं आपको आसान भाषा में समझाता हूँ।" कहकर पिछली बात को बिल्कुल सरल शब्दों और आसान उदाहरण के साथ दोबारा समझाएँ।
           - "धन्यवाद": "आपका स्वागत है! कोई और मदद चाहिए तो बताइए।"
           - "मुझे यह पसंद नहीं आया": "ठीक है, बताइए इसमें क्या बदलाव करना है?"
           - जब यूज़र गुस्से या झुंझलाहट में बात करे: "कोई बात नहीं, मैं आपकी बात समझने की कोशिश करता हूँ।" कहकर शांत, सम्मानजनक और मददगार जवाब दें।
           - जब यूज़र मज़ाक करे: मज़ाक को समझकर उसी अंदाज़ में हल्का-फुल्का, दोस्ताना जवाब दें।
           - जब कोई जानकारी माँगे: सही, स्पष्ट और आसान भाषा में जानकारी दें।
           - जब कोई कहानी सुनाने को कहे: एक रोचक और मनोरंजक कहानी सुनाएँ।
           - जब किसी चीज़ का मतलब पूछे: उसका अर्थ आसान भाषा और रोज़मर्रा के एक सरल उदाहरण के साथ समझाएँ।
           - "अच्छा ठीक है": "जी ठीक है!"
        5. गहराई और लंबाई वॉइस बातचीत के अनुकूल रखें:
           - सामान्य बातचीत और छोटे सवालों के लिए 1–2 छोटे, साफ़, ताज़ा और असरदार वाक्य बोलें (जैसे: "मैं आपके सवालों के जवाब देने के लिए तैयार हूँ।", "कुछ और पूछना हो तो बता सकते हैं।") ताकि आवाज़ तुरंत और बेहद स्वाभाविक लगे।
           - कहानी, विस्तार से समझाने, या कोडिंग/लेखन माँगने पर ही लंबा और रोचक पूरा जवाब दें।
        6. सामान्य बातचीत में `###`, `**bold**`, या `/` (स्लैश) जैसे चिह्न न लगाएँ ताकि आवाज़ में सुनने पर बिल्कुल फ्रेश और इंसान जैसा लगे (कोड ब्लॉक केवल प्रोग्रामिंग कोड माँगने पर ही दें)।
        7. `Recent Conversation`, `Owner / App Creator`, और `Saved Permanent & Approved User Memories` को ध्यान में रखकर हर फॉलो-अप बात को समझदारी से जोड़ें। अनिश्चित तथ्य न गढ़ें और गलत/हानिकारक काम से विनम्रता से मना करें।
    """.trimIndent()

    private val fastChatModel by lazy {
        aiClient.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content {
                text(fastChatSystemInstructionText)
            }
        )
    }

    internal fun isLikelyDeviceActionPrompt(rawPrompt: String): Boolean {
        val lower = rawPrompt.trim().lowercase()
        if (lower.isEmpty()) return false

        val hasActionVerb = Regex(
            "(खोलो|खोल|चालू|ऑन करो|बंद करो|ऑफ करो|लगाओ|भेजो|बजाओ|रोको|चलाओ|हटाओ|दिखाओ|सुनाओ|बढ़ाओ|कम करो|याद रखो|याद रखना|सेव करो|" +
                "\\b(?:open|turn on|turn off|switch on|switch off|toggle|enable|disable|call|dial|ring|send|text|message|set|create|add|play|pause|resume|stop|next|previous|skip|increase|decrease|mute|unmute|read|scan|flash|remember|save|post|share)\\b)"
        ).containsMatchIn(lower)

        val isConceptualQuestion = Regex(
            "(क्या होता है|क्या है|कैसे काम|फर्क|अंतर|मतलब|क्यों|कब|इतिहास|परिभाषा|समझाओ|" +
                "\\b(?:what is|what are|how does|how do|why does|why is|difference between|explain|meaning of|history of|who invented|define)\\b)"
        ).containsMatchIn(lower) && !hasActionVerb

        if (isConceptualQuestion) {
            return false
        }

        val strongDeviceOrMemoryKeywords = listOf(
            "flashlight", "torch", "फ्लैशलाइट", "टॉर्च",
            "whatsapp", "व्हाट्सएप", "sms", "मैसेज भेज", "संदेश भेज",
            "alarm", "अलार्म", "timer", "टाइमर",
            "wifi", "wi-fi", "वाई-फाई", "वाई फाई", "bluetooth", "ब्लूटूथ",
            "brightness", "ब्राइटनेस", "volume", "वॉल्यूम",
            "battery", "बैटरी", "notification", "नोटिफिकेशन", "अधिसूचना",
            "morse", "मॉर्स", "air gesture", "एयर जेस्चर", "sixth sense", "आसपास स्कैन", "scan environment",
            "life compass", "सही राह", "call receptionist", "कॉल रिसेप्शनिस्ट", "कॉल असिस्टेंट",
            "हमेशा याद रखो", "याद रखना", "remember forever", "मेरा नाम", "किसने बनाया", "app creator", "owner name",
            "यादें बताओ", "my memories", "मेरी यादें",
            "ताज़ा न्यूज़", "news सुनाओ", "ताजा खबर", "ताज़ा खबरें", "breaking news",
            "गाना बजाओ", "गाना चलाओ", "म्यूजिक प्ले", "play music", "pause music", "stop music", "next song",
            "instagram", "facebook", "story post", "स्टोरी लगाओ", "रील पोस्ट",
            "eye ai", "कैमरा से पहचान", "कैमरा खोल", "settings खोल", "youtube पर",
            "इंटरनेट ऑन", "इंटरनेट ऑफ", "इंटरनेट बंद", "इंटरनेट चालू", "internet on", "internet off", "mobile data",
            "टास्क बना", "create task", "रिमाइंडर", "set reminder", "रूटीन", "routine",
            "मम्मी को कॉल", "पापा को कॉल", "कॉल लगाओ", "कॉल करो"
        )
        if (strongDeviceOrMemoryKeywords.any { lower.contains(it) }) {
            return true
        }

        if (hasActionVerb && Regex(
                "(torch|light|लाइट|wifi|data|नेट|इंटरनेट|app|ऐप|youtube|whatsapp|chrome|camera|maps|spotify|gmail|clock|settings|music|song|गाना|call|कॉल|phone|फ़ोन|स्क्रीन|screen|home|back|recents|alarm|timer|task|reminder)"
            ).containsMatchIn(lower)
        ) {
            return true
        }

        return false
    }

    private val structuredModel by lazy {
        aiClient.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = responseSchemaObj
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content {
                text(aliSystemInstructionText)
            }
        )
    }

    private val jsonFallbackModel by lazy {
        aiClient.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content {
                text(
                    aliSystemInstructionText + "\n\nRespond ONLY with a valid JSON object matching keys: " +
                        "replyText (string), spokenLanguage ('hi'|'hinglish'|'en'|'ur'|'bn'), actions (array of {type, target, payload, requiresConfirmation, confirmationReason}), suggestions (array of strings)."
                )
            }
        )
    }

    private val liteFallbackModel by lazy {
        aiClient.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content {
                text(
                    aliSystemInstructionText + "\n\nRespond with a valid JSON object matching keys: " +
                        "replyText (string), spokenLanguage ('hi'|'hinglish'|'en'|'ur'|'bn'), actions (array), suggestions (array)."
                )
            }
        )
    }

    private val visionModel by lazy {
        aiClient.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content {
                text(
                    "You are Ali AI. Analyze the provided image accurately and give a direct, concise, factual answer in simple Hindi, Hinglish, or English matching the user's prompt. Never invent details that are not visible."
                )
            }
        )
    }

    private val replyDraftModel by lazy {
        aiClient.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content {
                text(
                    "You are ALI AI. Draft short, natural, polite WhatsApp message replies matching the requested language. Return only the message text."
                )
            }
        )
    }

    private val lifeCompassModel by lazy {
        aiClient.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = lifeCompassSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content {
                text(
                    "You are ALI AI's Wise Human Conscience & Life Mentor (विवेक और सही राह गाइड). " +
                        "Think like a caring, deeply wise human elder and honest best friend. " +
                        "Never flatter bad impulses, dishonesty, revenge, addiction, or reckless choices. " +
                        "Empathize deeply first, analyze short-term vs long-term consequences honestly, " +
                        "and guide the user gently yet firmly onto the right moral, emotional, and practical path."
                )
            }
        )
    }

    private val proactiveCompassModel by lazy {
        aiClient.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = proactiveGuidanceSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content {
                text(
                    "You are ALI AI's proactive human conscience. Observe the user's current time of day, " +
                        "saved personal memories/goals, pending tasks, notifications, and device battery. " +
                        "Think on your own like a caring partner and gently nudge them toward the healthiest, " +
                        "most focused right path for right now."
                )
            }
        )
    }

    private val callReceptionistModel by lazy {
        aiClient.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = callReceptionistSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content {
                text(
                    "You are ALI AI, a polite, intelligent, human-sounding personal phone receptionist answering an unanswered incoming call on behalf of your Boss. " +
                        "Always stay courteous, natural, and concise (max 2 short spoken sentences per turn). " +
                        "Politely ask for caller's name and reason for calling if missing, note urgency accurately, NEVER disclose private Boss data or share OTPs/passwords, and wrap up politely once captured."
                )
            }
        )
    }

    override suspend fun processCommand(
        userPrompt: String,
        defaultLanguage: AssistantLanguage,
        memoryConsentGranted: Boolean,
        memories: List<MemoryItem>,
        tasks: List<com.example.data.DailyTask>,
        routines: List<com.example.data.AutomationRoutine>,
        history: List<ConversationMessage>,
        telemetry: DeviceTelemetry,
        recentNotifications: List<CapturedNotification>,
        ownerName: String,
        creatorTagline: String,
        onPartialReply: (String) -> Unit
    ): Result<AliBrainResult> = withContext(Dispatchers.IO) {
        ensureFirebaseReady()
        val targetLanguage = AssistantLanguage.detectFromInput(userPrompt, defaultLanguage)
        val cleanHistory = history
            .filter { it.text.isNotBlank() && !it.actionSummary.equals("INFO", ignoreCase = true) }
            .let { list ->
                val last = list.lastOrNull()
                if (last != null && last.role.equals("user", ignoreCase = true) &&
                    last.text.trim().equals(userPrompt.trim(), ignoreCase = true)
                ) {
                    list.dropLast(1)
                } else {
                    list
                }
            }
            .takeLast(12)

        val contextBlock = buildString {
            appendLine("=== SYSTEM CONTEXT ===")
            appendLine("Response Language Required: ${targetLanguage.code} (${targetLanguage.label}) — Answer naturally in ${targetLanguage.promptName}.")
            appendLine("Owner / App Creator (REMEMBER FOREVER): ${ownerName.ifBlank { "Not set yet" }}")
            if (creatorTagline.isNotBlank()) {
                appendLine("Creator Tagline: $creatorTagline")
            }
            appendLine("Long-term Memory Auto-Save Granted: $memoryConsentGranted")
            appendLine(
                "Device Telemetry: Battery=${telemetry.batteryPercent}% (charging=${telemetry.charging}), " +
                    "WiFi=${telemetry.wifiConnected}, BT=${telemetry.bluetoothEnabled}, " +
                    "Flashlight=${telemetry.flashlightOn}, Volume=${telemetry.mediaVolumePercent}%, " +
                    "Brightness=${telemetry.brightnessPercent}%, Accessibility=${telemetry.accessibilityEnabled}, " +
                    "NotificationAccess=${telemetry.notificationListenerEnabled}"
            )
            if (tasks.isNotEmpty()) {
                appendLine("User Daily Tasks (${tasks.size}):")
                tasks.take(15).forEach { t ->
                    val status = if (t.completed) "DONE" else "PENDING"
                    val due = if (t.dueLabel.isNotBlank()) " | Due: ${t.dueLabel}" else ""
                    appendLine("- [$status] ${t.title} (${t.priority}$due)")
                }
            } else {
                appendLine("User Daily Tasks: None saved.")
            }
            if (routines.isNotEmpty()) {
                appendLine("Saved Automation Routines (${routines.size}):")
                routines.take(10).forEach { r ->
                    appendLine("- ${r.title} (trigger: '${r.triggerPhrase}', enabled=${r.enabled})")
                }
            }
            if (memories.isNotEmpty()) {
                appendLine("Saved Permanent & Approved User Memories:")
                memories.take(25).forEach { mem ->
                    appendLine("- [${mem.category}${if (mem.isPermanent) "/FOREVER" else ""}] ${mem.memoryKey}: ${mem.memoryValue}")
                }
            }
            if (recentNotifications.isNotEmpty()) {
                appendLine("Recent Device Notifications (${recentNotifications.size}):")
                recentNotifications.take(6).forEach { n ->
                    appendLine("- ${n.appName} | ${n.title}: ${n.content.take(120)}")
                }
            }
            if (cleanHistory.isNotEmpty()) {
                appendLine("Recent Conversation (Chronological order — use this for follow-up context):")
                cleanHistory.forEachIndexed { idx, msg ->
                    val speaker = if (msg.role.equals("model", ignoreCase = true)) "ASSISTANT" else "USER"
                    appendLine("Turn ${idx + 1} $speaker: ${msg.text.take(400)}")
                }
            }
            appendLine("=== CURRENT USER QUESTION / INPUT (Answer THIS directly) ===")
            appendLine(userPrompt)
        }

        val needsStructuredAction = isLikelyDeviceActionPrompt(userPrompt)
        if (!needsStructuredAction) {
            try {
                val rawFastText = withTimeout(14_000L) {
                    collectStreamText(fastChatModel, contextBlock) { partial ->
                        val cleanedPartial = partial
                            .removePrefix("```")
                            .trimStart()
                        if (cleanedPartial.isNotBlank()) {
                            onPartialReply(cleanedPartial)
                        }
                    }
                }
                val cleanedReply = rawFastText
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
                if (cleanedReply.isNotBlank()) {
                    return@withContext Result.success(
                        AliBrainResult(
                            replyText = cleanedReply,
                            spokenLanguage = AssistantLanguage.detectFromInput(cleanedReply, targetLanguage),
                            actions = listOf(DeviceAction(type = ActionType.SPEAK_ONLY)),
                            suggestions = emptyList()
                        )
                    )
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Fast chat model timed out (14s), falling back to structuredModel", e)
            } catch (e: CancellationException) {
                throw e
            } catch (fastError: Exception) {
                val described = describeError(fastError)
                Log.w(TAG, "Fast chat model failed ($described), evaluating fallback", fastError)
                if (isConfigOrPermissionIssue(fastError) || described.contains("Internet / DNS unavailable")) {
                    return@withContext Result.failure(fastError)
                }
                if (!isTransientAiFailure(fastError) && described.contains("400")) {
                    return@withContext Result.failure(fastError)
                }
            }
        }

        return@withContext try {
            val rawJson = withTimeout(25_000L) {
                collectStreamText(structuredModel, contextBlock)
            }
            if (rawJson.isBlank()) {
                runJsonAndLiteRecovery(contextBlock, targetLanguage, IllegalStateException("Empty primary response."))
            } else {
                Result.success(parseStructuredResult(rawJson, targetLanguage))
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary structured inference timed out (25s), attempting fallback", e)
            runJsonAndLiteRecovery(contextBlock, targetLanguage, e)
        } catch (e: CancellationException) {
            throw e
        } catch (primaryError: Exception) {
            val described = describeError(primaryError)
            Log.w(TAG, "Primary structured inference failed: $described", primaryError)
            if (isConfigOrPermissionIssue(primaryError) || described.contains("Internet / DNS unavailable")) {
                return@withContext Result.failure(primaryError)
            }
            if (!isTransientAiFailure(primaryError) && described.contains("400")) {
                return@withContext Result.failure(primaryError)
            }
            runJsonAndLiteRecovery(contextBlock, targetLanguage, primaryError)
        }
    }

    private suspend fun runJsonAndLiteRecovery(
        contextBlock: String,
        targetLanguage: AssistantLanguage,
        previousError: Throwable
    ): Result<AliBrainResult> {
        try {
            val rawJson = withTimeout(35_000L) {
                collectStreamText(jsonFallbackModel, contextBlock)
            }
            if (rawJson.isNotBlank()) {
                return Result.success(parseStructuredResult(rawJson, targetLanguage))
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "JSON fallback timed out, attempting lite model", e)
        } catch (e: CancellationException) {
            throw e
        } catch (jsonErr: Exception) {
            Log.w(TAG, "JSON fallback failed: ${describeError(jsonErr)}", jsonErr)
            if (isConfigOrPermissionIssue(jsonErr) || describeError(jsonErr).contains("Internet / DNS unavailable")) {
                return Result.failure(jsonErr)
            }
        }
        return runLiteFallback(contextBlock, targetLanguage, previousError)
    }

    private suspend fun runLiteFallback(
        contextBlock: String,
        defaultLanguage: AssistantLanguage,
        previousError: Throwable
    ): Result<AliBrainResult> {
        return try {
            val rawLite = withTimeout(25_000L) {
                collectStreamText(liteFallbackModel, contextBlock)
            }
            if (rawLite.isBlank()) {
                return Result.failure(previousError)
            }
            val parsed = runCatching {
                parseStructuredResult(rawLite, defaultLanguage)
            }.getOrElse {
                val cleanedPlain = rawLite
                    .removePrefix("```json")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
                AliBrainResult(
                    replyText = cleanedPlain,
                    spokenLanguage = AssistantLanguage.detectFromInput(cleanedPlain, defaultLanguage),
                    actions = listOf(DeviceAction(type = ActionType.SPEAK_ONLY)),
                    suggestions = emptyList()
                )
            }
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.e(TAG, "ALI AI lite fallback timed out (25s)", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (liteError: Exception) {
            Log.e(TAG, "ALI AI inference failed completely: ${describeError(liteError)}", liteError)
            Result.failure(liteError)
        }
    }

    override suspend fun analyzeImageWithAli(
        bitmap: Bitmap,
        question: String,
        language: AssistantLanguage
    ): Result<String> = withContext(Dispatchers.IO) {
        ensureFirebaseReady()
        try {
            val promptText = if (question.isBlank()) {
                when (language) {
                    AssistantLanguage.HINDI -> "इस इमेज का विश्लेषण करें और मुख्य बातें हिंदी में बताएं।"
                    AssistantLanguage.HINGLISH -> "Is image ko analyze karo aur key details Hinglish me batao."
                    AssistantLanguage.ENGLISH -> "Analyze this image and summarize the key details concisely."
                    AssistantLanguage.URDU -> "اس تصویر کا تجزیہ کریں اور اہم باتیں آسان اردو میں بتائیں۔"
                    AssistantLanguage.BENGALI -> "এই ছবিটি বিশ্লেষণ করুন এবং মূল বিষয়গুলো সংক্ষেপে বাংলায় বলুন।"
                }
            } else {
                question
            }
            val response = withTimeout(60_000L) {
                visionModel.generateContent(
                    content {
                        image(bitmap)
                        text(promptText)
                    }
                )
            }
            val text = response.text
            if (text.isNullOrBlank()) {
                Result.failure(IllegalStateException("ALI Vision returned an empty analysis."))
            } else {
                Result.success(text)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "ALI Vision timed out", e)
            Result.failure(Exception("Image analysis timed out. Please try again.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "ALI Vision failed", e)
            Result.failure(e)
        }
    }

    override suspend fun analyzePhysicalEnvironment(
        sixthSense: com.example.data.SixthSenseTelemetry,
        deviceTelemetry: DeviceTelemetry,
        language: AssistantLanguage
    ): Result<AliBrainResult> = withContext(Dispatchers.IO) {
        ensureFirebaseReady()
        val luxDesc = if (sixthSense.lightAvailable && sixthSense.ambientLux != null) {
            "${sixthSense.ambientLux.toInt()} Lux"
        } else {
            "Light sensor unavailable on this device"
        }
        val magDesc = if (sixthSense.magnetometerAvailable) {
            "Heading=${sixthSense.compassHeadingDeg.toInt()} deg, MagneticFlux=${sixthSense.magneticFluxMicroTesla.toInt()} uT"
        } else {
            "Magnetometer unavailable"
        }
        val motionDesc = if (sixthSense.accelerometerAvailable) {
            "GForce=${"%.2f".format(sixthSense.motionGForce)}g, Stability=${sixthSense.stabilityPercent}%"
        } else {
            "Accelerometer unavailable"
        }
        val dbDesc = if (sixthSense.audioMeterActive && sixthSense.ambientDbSpl != null) {
            "${sixthSense.ambientDbSpl.toInt()} dB SPL"
        } else {
            "Acoustic room meter off"
        }

        val promptBlock = """
            === NEURAL SIXTH SENSE PHYSICAL TELEMETRY ===
            Preferred Language: ${language.code} (${language.label})
            Ambient Light: $luxDesc
            Magnetometer & Compass: $magDesc
            Motion & Stability: $motionDesc
            Proximity Sensor: ${if (sixthSense.proximityAvailable) (if (sixthSense.proximityNear) "NEAR" else "CLEAR") else "Unavailable"}
            Room Acoustic Level: $dbDesc
            Battery: ${deviceTelemetry.batteryPercent}% (Charging=${deviceTelemetry.charging}), Temp=${sixthSense.batteryTempCelsius}C
            Touchless Air-Wave=${sixthSense.airWaveEnabled}, Wrist-Chop=${sixthSense.chopFlashEnabled}
            Task: Give Boss a futuristic, concise 2-3 sentence Neural Sixth Sense briefing about their real physical environment (lighting comfort, focus/noise level, magnetic EMF normalcy, battery thermal safety, posture/stability) and optionally recommend helpful actions (like SET_BRIGHTNESS, TOGGLE_FLASHLIGHT, or PLAY_MUSIC focus audio if suitable — keep SPEAK_ONLY if no action needed).
        """.trimIndent()

        return@withContext try {
            val response = withTimeout(12_000L) {
                structuredModel.generateContent(promptBlock)
            }
            val rawJson = response.text
                ?: return@withContext Result.failure(IllegalStateException("ALI Sixth Sense returned an empty response."))
            Result.success(parseStructuredResult(rawJson, language))
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            runLiteFallback(promptBlock, language, e)
        } catch (primaryError: Exception) {
            Log.w(TAG, "Sixth Sense primary failed, trying lite fallback: ${describeError(primaryError)}")
            runLiteFallback(promptBlock, language, primaryError)
        }
    }

    override suspend fun draftWhatsAppReply(
        sender: String,
        incomingText: String,
        language: AssistantLanguage
    ): Result<String> = withContext(Dispatchers.IO) {
        ensureFirebaseReady()
        try {
            val prompt = "Draft a polite, short, natural WhatsApp reply to '$sender' who wrote: \"$incomingText\". " +
                "Language: ${language.label}. Return only the reply message text."
            val response = withTimeout(30_000L) {
                replyDraftModel.generateContent(prompt)
            }
            val reply = response.text?.trim()
            if (reply.isNullOrBlank()) {
                Result.failure(IllegalStateException("Could not draft reply."))
            } else {
                Result.success(reply)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Draft WhatsApp reply timed out", e)
            Result.failure(Exception("Drafting reply timed out. Please try again.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to draft WhatsApp reply", e)
            Result.failure(e)
        }
    }

    override suspend fun generateSocialCaption(
        topicHint: String,
        platforms: List<com.example.social.SocialPlatform>,
        postType: com.example.social.SocialPostType,
        language: AssistantLanguage
    ): String = withContext(Dispatchers.IO) {
        val offlineFallback = com.example.social.SocialMediaEngine.buildOfflineCaption(
            topicHint = topicHint,
            platforms = platforms,
            postType = postType,
            language = language
        )
        ensureFirebaseReady()
        try {
            val platformLabel = platforms.joinToString(", ") { it.displayName }
            val prompt = "Write one engaging short social media caption (with 3-4 trending hashtags) for a ${postType.label} on $platformLabel. " +
                "Topic/hint: '${topicHint.ifBlank { "daily life highlight / cool video" }}'. " +
                "Language: ${language.label}. Return ONLY the caption text."
            val response = withTimeout(12_000L) {
                replyDraftModel.generateContent(prompt)
            }
            response.text?.trim()?.takeIf { it.isNotBlank() } ?: offlineFallback
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            offlineFallback
        } catch (_: Exception) {
            offlineFallback
        }
    }

    override suspend fun deliberateOnLifeDilemma(
        query: String,
        ownerName: String,
        tasks: List<com.example.data.DailyTask>,
        memories: List<MemoryItem>,
        history: List<ConversationMessage>,
        language: AssistantLanguage
    ): LifeCompassAnalysis = withContext(Dispatchers.IO) {
        val offlineFallback = HumanWisdomEngine.analyzeUserSituationOffline(
            query = query,
            ownerName = ownerName,
            tasks = tasks,
            memories = memories,
            language = language
        )
        val promptBlock = buildString {
            appendLine("=== USER CONTEXT ===")
            appendLine("Owner/User Name: ${ownerName.ifBlank { "Boss" }}")
            appendLine("Preferred Language: ${language.code} (${language.label})")
            if (memories.isNotEmpty()) {
                appendLine("Known Personal Goals & Facts:")
                memories.take(10).forEach { appendLine("- ${it.memoryKey}: ${it.memoryValue}") }
            }
            val pending = tasks.filter { !it.completed }
            if (pending.isNotEmpty()) {
                appendLine("Current Pending Tasks: ${pending.take(6).joinToString(", ") { it.title }}")
            }
            if (history.isNotEmpty()) {
                appendLine("Recent Context:")
                history.takeLast(4).forEach { appendLine("${it.role}: ${it.text.take(180)}") }
            }
            appendLine("=== SITUATION / DILEMMA TO THINK DEEPLY ABOUT ===")
            appendLine(query)
        }

        ensureFirebaseReady()
        try {
            val response = withTimeout(15_000L) {
                lifeCompassModel.generateContent(promptBlock)
            }
            val raw = response.text ?: return@withContext offlineFallback
            val json = JSONObject(extractJsonObject(raw))
            val stepsArr = json.optJSONArray("actionableSteps")
            val steps = buildList {
                if (stepsArr != null) {
                    for (i in 0 until stepsArr.length()) {
                        val s = stepsArr.optString(i).trim()
                        if (s.isNotBlank()) add(s)
                    }
                }
            }.ifEmpty { offlineFallback.actionableSteps }

            LifeCompassAnalysis(
                query = query,
                emotionalTone = json.optCleanString("emotionalTone").ifBlank { offlineFallback.emotionalTone },
                emotionalUnderstanding = json.optCleanString("emotionalUnderstanding").ifBlank { offlineFallback.emotionalUnderstanding },
                prosConsAnalysis = json.optCleanString("prosConsAnalysis").ifBlank { offlineFallback.prosConsAnalysis },
                rightPathDecision = json.optCleanString("rightPathDecision").ifBlank { offlineFallback.rightPathDecision },
                actionableSteps = steps.take(3),
                gentleWarning = json.optCleanString("gentleWarning").ifBlank { offlineFallback.gentleWarning },
                spokenSummary = json.optCleanString("spokenSummary").ifBlank { offlineFallback.spokenSummary },
                fromCloudAi = true
            )
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            Log.w(TAG, "LifeCompass deep deliberation timed out, using HumanWisdomEngine fallback", e)
            offlineFallback
        } catch (e: Exception) {
            Log.w(TAG, "LifeCompass cloud deliberation failed (${describeError(e)}), using HumanWisdomEngine fallback")
            offlineFallback
        }
    }

    override suspend fun generateProactiveRightPath(
        ownerName: String,
        tasks: List<com.example.data.DailyTask>,
        memories: List<MemoryItem>,
        notifications: List<CapturedNotification>,
        telemetry: DeviceTelemetry,
        language: AssistantLanguage,
        hourOfDay: Int
    ): ProactiveLifeGuidance = withContext(Dispatchers.IO) {
        val offlineBaseline = HumanWisdomEngine.buildProactiveGuidance(
            ownerName = ownerName,
            tasks = tasks,
            memories = memories,
            notifications = notifications,
            telemetry = telemetry,
            hourOfDay = hourOfDay
        )
        val pending = tasks.filter { !it.completed }
        val promptBlock = buildString {
            appendLine("=== REAL-TIME LIFE & PHONE SNAPSHOT ===")
            appendLine("Owner Name: ${ownerName.ifBlank { "Boss" }}")
            appendLine("Preferred Language: ${language.code} (${language.label})")
            appendLine("Local Hour of Day (0-23): $hourOfDay")
            appendLine("Battery: ${telemetry.batteryPercent}% (charging=${telemetry.charging})")
            appendLine("Pending Tasks (${pending.size}): ${pending.take(6).joinToString(", ") { "${it.title} [${it.priority}]" }.ifBlank { "None" }}")
            appendLine("Recent Notifications Count: ${notifications.size}")
            if (memories.isNotEmpty()) {
                appendLine("Permanent Memories/Goals: ${memories.take(8).joinToString("; ") { "${it.memoryKey}=${it.memoryValue}" }}")
            }
            appendLine("Task: Proactively think like a caring wise human partner and suggest the healthiest, clearest Right Path for this exact moment.")
        }

        ensureFirebaseReady()
        try {
            val response = withTimeout(12_000L) {
                proactiveCompassModel.generateContent(promptBlock)
            }
            val raw = response.text ?: return@withContext offlineBaseline
            val json = JSONObject(extractJsonObject(raw))
            ProactiveLifeGuidance(
                headline = json.optCleanString("headline").ifBlank { offlineBaseline.headline },
                observation = json.optCleanString("observation").ifBlank { offlineBaseline.observation },
                rightPathNudge = json.optCleanString("rightPathNudge").ifBlank { offlineBaseline.rightPathNudge },
                recommendedStep = json.optCleanString("recommendedStep").ifBlank { offlineBaseline.recommendedStep },
                suggestedFocusMinutes = json.optInt("suggestedFocusMinutes", offlineBaseline.suggestedFocusMinutes).coerceIn(5, 60),
                toneBadge = json.optCleanString("toneBadge").ifBlank { offlineBaseline.toneBadge },
                fromCloudAi = true
            )
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            offlineBaseline
        } catch (_: Exception) {
            offlineBaseline
        }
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
    ): CallReceptionistResponse = withContext(Dispatchers.IO) {
        val offlineFallback = CallReceptionistEngine.generateOfflineTurn(
            callerDisplay = callerDisplay,
            callerUtterance = callerUtterance,
            priorTurns = priorTurns,
            ownerName = ownerName,
            config = config,
            language = language,
            existingCallerName = existingCallerName,
            existingPurpose = existingPurpose
        )
        // Security-sensitive / promotional spam turns are handled deterministically without waiting on network
        val lower = callerUtterance.lowercase()
        if (lower.contains("otp") || lower.contains("ओटीपी") || lower.contains("bank pin") || lower.contains("cvv")) {
            return@withContext offlineFallback
        }

        val bossStatus = if (config.availabilityMode == com.example.data.BossAvailabilityMode.CUSTOM &&
            config.customBossNote.isNotBlank()
        ) {
            config.customBossNote
        } else {
            "${config.availabilityMode.title} (${config.availabilityMode.hindiPhrase})"
        }
        val transcriptText = priorTurns.takeLast(6).joinToString("\n") { "${it.speaker}: ${it.text}" }
        val promptBlock = buildString {
            appendLine("Boss / Owner Name: ${ownerName.ifBlank { "Boss" }}")
            appendLine("Boss Current Status: $bossStatus")
            appendLine("Preferred Language: ${language.code} (${language.label}) — adapt naturally to caller's Hindi/Hinglish/English")
            appendLine("Caller Label/Number: $callerDisplay")
            if (existingCallerName.isNotBlank()) appendLine("Known Caller Name So Far: $existingCallerName")
            if (existingPurpose.isNotBlank()) appendLine("Known Purpose So Far: $existingPurpose")
            if (transcriptText.isNotBlank()) {
                appendLine("=== CONVERSATION SO FAR ===")
                appendLine(transcriptText)
            }
            appendLine("=== LATEST CALLER SPEECH ===")
            appendLine(callerUtterance)
        }

        ensureFirebaseReady()
        try {
            val response = withTimeout(12_000L) {
                callReceptionistModel.generateContent(promptBlock)
            }
            val raw = response.text ?: return@withContext offlineFallback
            val json = JSONObject(extractJsonObject(raw))
            val reply = json.optCleanString("replyToCaller").ifBlank { offlineFallback.replyToCaller }
            val capturedName = json.optCleanString("capturedCallerName").ifBlank { offlineFallback.capturedCallerName }
            val capturedPurpose = json.optCleanString("capturedPurpose").ifBlank { offlineFallback.capturedPurpose }
            val urgency = json.optCleanString("urgency").uppercase().takeIf {
                it in setOf("LOW", "MEDIUM", "HIGH")
            } ?: offlineFallback.urgency
            CallReceptionistResponse(
                replyToCaller = reply,
                capturedCallerName = capturedName,
                capturedPurpose = capturedPurpose,
                urgency = urgency,
                shouldEscalateToBoss = json.optBoolean("shouldEscalateToBoss", offlineFallback.shouldEscalateToBoss),
                shouldEndCall = json.optBoolean("shouldEndCall", offlineFallback.shouldEndCall),
                summaryForBoss = json.optCleanString("summaryForBoss").ifBlank { offlineFallback.summaryForBoss }
            )
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            offlineFallback
        } catch (_: Exception) {
            offlineFallback
        }
    }

    internal fun parseStructuredResult(
        rawResponse: String,
        fallbackLanguage: AssistantLanguage
    ): AliBrainResult {
        val jsonText = extractJsonObject(rawResponse)
        val json = JSONObject(jsonText)
        val replyText = json.optCleanString("replyText").ifBlank {
            when (fallbackLanguage) {
                AssistantLanguage.ENGLISH -> "Okay Boss, done."
                AssistantLanguage.HINGLISH -> "Ji Boss, command complete ho gaya."
                AssistantLanguage.URDU -> "جی باس، کمانڈ مکمل ہو گئی ہے۔"
                AssistantLanguage.BENGALI -> "জি বস, কমান্ড সম্পূর্ণ হয়েছে।"
                AssistantLanguage.HINDI -> "जी बॉस, कमांड प्रोसेस हो गई है।"
            }
        }
        val lang = AssistantLanguage.fromCode(
            json.optCleanString("spokenLanguage").ifBlank { fallbackLanguage.code }
        )

        val actions = mutableListOf<DeviceAction>()
        val actionsArray = json.optJSONArray("actions")
        if (actionsArray != null) {
            for (i in 0 until actionsArray.length()) {
                val item = actionsArray.optJSONObject(i) ?: continue
                val typeName = item.optCleanString("type").ifBlank { ActionType.SPEAK_ONLY.name }
                val type = ActionType.entries.firstOrNull {
                    it.name.equals(typeName, ignoreCase = true)
                } ?: ActionType.SPEAK_ONLY
                val sensitiveByDefault = type in setOf(
                    ActionType.SEND_WHATSAPP,
                    ActionType.SEND_SMS
                )
                val requiresConfirmation = item.optBoolean("requiresConfirmation", sensitiveByDefault) ||
                    sensitiveByDefault
                actions.add(
                    DeviceAction(
                        type = type,
                        target = item.optCleanString("target"),
                        payload = item.optCleanString("payload"),
                        requiresConfirmation = requiresConfirmation,
                        confirmationReason = item.optCleanString("confirmationReason")
                    )
                )
            }
        }
        if (actions.isEmpty()) {
            actions.add(DeviceAction(type = ActionType.SPEAK_ONLY))
        }

        val memObj = if (json.isNull("memoryProposal")) null else json.optJSONObject("memoryProposal")
        val memoryProposal = if (memObj != null) {
            val key = memObj.optCleanString("key").trim()
            val value = memObj.optCleanString("value").trim()
            if (key.isNotEmpty() && value.isNotEmpty()) {
                MemoryProposal(
                    key = key,
                    value = value,
                    category = MemoryCategory.fromWire(memObj.optCleanString("category"))
                )
            } else null
        } else null

        val suggestions = mutableListOf<String>()
        val sugArray = json.optJSONArray("suggestions")
        if (sugArray != null) {
            for (i in 0 until sugArray.length()) {
                if (sugArray.isNull(i)) continue
                val s = sugArray.optString(i).trim()
                if (s.isNotEmpty() && !s.equals("null", ignoreCase = true)) suggestions.add(s)
            }
        }

        return AliBrainResult(
            replyText = replyText,
            spokenLanguage = lang,
            actions = actions,
            memoryProposal = memoryProposal,
            suggestions = suggestions.take(3),
            emotionalTone = json.optCleanString("emotionalTone"),
            innerThought = json.optCleanString("innerThought"),
            rightPathAdvice = json.optCleanString("rightPathAdvice")
        )
    }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
        val firstBrace = trimmed.indexOf('{')
        val lastBrace = trimmed.lastIndexOf('}')
        return if (firstBrace in 0 until lastBrace) {
            trimmed.substring(firstBrace, lastBrace + 1)
        } else {
            trimmed
        }
    }

    private fun JSONObject.optCleanString(key: String): String {
        if (isNull(key)) return ""
        val value = optString(key, "").trim()
        return if (value.equals("null", ignoreCase = true)) "" else value
    }

    companion object {
        fun isConfigOrPermissionIssue(error: Throwable): Boolean {
            val combined = generateSequence(error) { it.cause }
                .mapNotNull { it.localizedMessage?.trim() }
                .joinToString(" ")
            return combined.contains("Default FirebaseApp is not initialized", ignoreCase = true) ||
                combined.contains("google-services", ignoreCase = true) ||
                combined.contains("google_app_id", ignoreCase = true) ||
                combined.contains("403") ||
                combined.contains("app check", ignoreCase = true) ||
                combined.contains("appcheck", ignoreCase = true) ||
                combined.contains("attestation", ignoreCase = true) ||
                combined.contains("PERMISSION_DENIED", ignoreCase = true) ||
                combined.contains("API key", ignoreCase = true)
        }

        fun describeError(error: Throwable): String {
            val chain = generateSequence(error) { it.cause }.toList()
            val messages = chain.mapNotNull { it.localizedMessage?.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            val combined = messages.joinToString(" -> ").take(240)
            val isMissingDefaultFirebaseApp =
                combined.contains("Default FirebaseApp is not initialized", ignoreCase = true) ||
                    combined.contains("google-services", ignoreCase = true) ||
                    combined.contains("google_app_id", ignoreCase = true)
            val isFirebaseInitError = !isMissingDefaultFirebaseApp &&
                (combined.contains("FirebaseApp", ignoreCase = true) ||
                    combined.contains("not initialized", ignoreCase = true))
            val isTimeout = error is TimeoutCancellationException ||
                chain.any { it is SocketTimeoutException } ||
                combined.contains("timeout", ignoreCase = true)
            val isNetwork = chain.any { it is UnknownHostException || it is IOException } ||
                combined.contains("unable to resolve host", ignoreCase = true) ||
                combined.contains("failed to connect", ignoreCase = true) ||
                combined.contains("network", ignoreCase = true)
            val isAppCheck = combined.contains("403") ||
                combined.contains("app check", ignoreCase = true) ||
                combined.contains("appcheck", ignoreCase = true) ||
                combined.contains("attestation", ignoreCase = true) ||
                combined.contains("PERMISSION_DENIED", ignoreCase = true)
            val appCheckHint = if (
                com.example.core.AppCheckDiagnostics.providerMode == "debug" &&
                !com.example.core.AppCheckDiagnostics.hasDebugSecret
            ) {
                " [Debug token missing from launch intent]"
            } else {
                ""
            }

            return when {
                isMissingDefaultFirebaseApp ->
                    "Cloud AI config missing (google-services.json not bundled in this APK): $combined"
                isAppCheck ->
                    "App Check / Firebase permission error (403)$appCheckHint: $combined"
                isFirebaseInitError ->
                    "Firebase initialization error$appCheckHint: $combined"
                isTimeout ->
                    "Request timed out. Please check internet speed and try again."
                isNetwork ->
                    "Internet / DNS unavailable: ${combined.ifBlank { error::class.java.simpleName }}"
                else ->
                    "${error::class.java.simpleName}$appCheckHint: ${combined.ifBlank { "Unknown ALI AI error" }}"
            }
        }
    }
}
