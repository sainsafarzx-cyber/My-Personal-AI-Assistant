package com.example.ai

import com.example.data.ActionType
import com.example.data.AliBrainResult
import com.example.data.AssistantLanguage
import com.example.data.CapturedNotification
import com.example.data.DailyTask
import com.example.data.DeviceAction
import com.example.data.DeviceTelemetry
import com.example.data.MemoryCategory
import com.example.data.MemoryItem
import com.example.social.SocialMediaEngine
import com.example.social.SocialPlatform
import com.example.social.SocialPostType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Deterministic instant local command router for LEON AI.
 *
 * Ensures core phone controls (flashlight, Wi-Fi/settings, brightness, volume, music,
 * app launches, timers, battery/time queries, permanent one-tell memory, creator identity,
 * and lock-screen briefings) execute in <10ms with Hindi Devanagari + Hinglish + English support.
 */
object LocalCommandRouter {

    private val compoundSplitter = Regex("\\s+(?:aur|and|और)\\s+", RegexOption.IGNORE_CASE)

    private val unclearFillerTokens = setOf(
        "अं", "हूँ", "हूं", "hmm", "hm", "um", "umm", "uh", "uhh", "ah", "ahh", "err",
        "...", "..", ".", "?", "।", ",", "-", "!", "k", "ok?", "huh"
    )

    private val validSingleWordTokens = setOf(
        "hi", "hey", "hello", "bye", "goodbye", "namaste", "salam", "help", "test", "sos",
        "time", "date", "news", "music", "stop", "ali", "leon", "suniye", "achha", "accha",
        "theek", "thik", "dhanyawad", "shukriya", "thanks", "thankyou", "ok", "okay",
        "yes", "no", "ha", "haan", "ji", "kya", "kyu", "why", "how", "what", "who",
        "when", "where", "open", "play", "pause", "next", "back", "home", "call",
        "हेलो", "हेल्लो", "हाय", "नमस्ते", "नमस्कार", "सलाम", "बाय", "अलविदा",
        "सुनो", "सुनिए", "बोलो", "सुनाओ", "ठीक", "अच्छा", "धन्यवाद", "शुक्रिया",
        "अली", "लियोन", "टेस्ट", "मदद", "हेल्प", "गाना", "म्यूजिक", "म्यूज़िक",
        "समाचार", "खबरें", "न्यूज़", "नेट", "रुको", "स्टॉप", "चुप",
        "हाँ", "हां", "जी", "नहीं", "ना", "क्या", "क्यों", "कब", "कहाँ", "कौन",
        "कैसे", "बता", "बताओ", "खोल", "खोलो", "करो", "बंद", "चालू", "रोको", "चलो", "दो", "लो",
        "سلام", "مدد", "خبریں", "নমস্কার", "হ্যালো", "সালাম", "সাহায্য", "খবর"
    )

    fun isUnclearOrFragmentPrompt(rawPrompt: String): Boolean {
        val clean = rawPrompt.trim()
        if (clean.isEmpty()) return true
        val lower = clean.lowercase(Locale.ROOT).trim()
        if (lower in unclearFillerTokens) return true
        // Preserve Unicode combining marks (\p{M}) so Devanagari/Bengali/Urdu vowel signs & matras are never stripped
        val stripped = lower.replace(Regex("[^\\p{L}\\p{M}\\p{N}]"), "")
        if (stripped.isEmpty()) return true
        val words = lower.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.size == 1 && (words[0] in validSingleWordTokens || stripped in validSingleWordTokens)) {
            return false
        }
        if (stripped.length == 1 && !stripped[0].isDigit()) return true
        if (words.size == 1 && stripped.length <= 2) {
            return true
        }
        return false
    }

    fun buildClarificationResult(
        language: AssistantLanguage,
        ownerName: String = ""
    ): AliBrainResult {
        val reply = when (language) {
            AssistantLanguage.ENGLISH -> {
                val prefix = if (ownerName.isNotBlank()) "$ownerName, " else ""
                "${prefix}I didn't catch your question clearly. Could you please repeat or clarify what you want to ask?"
            }
            AssistantLanguage.HINGLISH -> {
                val boss = if (ownerName.isNotBlank()) "$ownerName ji" else "Boss"
                "Sorry $boss, aapki baat poori tarah clear samajh nahi aayi — please apna sawal thoda saaf karke dobara puchhiye."
            }
            AssistantLanguage.URDU -> {
                val boss = if (ownerName.isNotBlank()) "$ownerName صاحب" else "باس"
                "معاف کیجیے $boss، آپ کی بات پوری طرح صاف سمجھ نہیں آئی — برائے مہربانی اپنا سوال ذرا واضح کر کے دوبارہ پوچھیں۔"
            }
            AssistantLanguage.BENGALI -> {
                val boss = if (ownerName.isNotBlank()) ownerName else "বস"
                "দুঃখিত $boss, আপনার কথাটা পুরোপুরি স্পষ্ট বুঝতে পারিনি — অনুগ্রহ করে প্রশ্নটি আরেকটু পরিষ্কার করে বলুন।"
            }
            AssistantLanguage.HINDI -> {
                val boss = if (ownerName.isNotBlank()) "$ownerName जी" else "बॉस"
                "माफ़ कीजिए $boss, आपकी बात पूरी तरह साफ़ समझ नहीं आई — कृपया अपना सवाल थोड़ा स्पष्ट करके दोबारा पूछिए।"
            }
        }
        return AliBrainResult(
            replyText = reply,
            spokenLanguage = language,
            actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
            suggestions = emptyList()
        )
    }

    internal fun isExplanatoryOrOpenQuestion(lower: String): Boolean {
        val hindiQuestion = lower.contains("क्या है") ||
            lower.contains("क्या हैं") ||
            lower.contains("क्या होता") ||
            lower.contains("क्या होती") ||
            lower.contains("क्या होते") ||
            lower.contains("किसे कहते") ||
            lower.contains("कैसे काम") ||
            lower.contains("कैसे बन") ||
            lower.contains("कैसे होता") ||
            lower.contains("कैसे होती") ||
            lower.contains("क्यों होता") ||
            lower.contains("क्यों होती") ||
            lower.contains("क्यों हो") ||
            lower.contains("क्यों खराब") ||
            lower.contains("क्यों जल्दी") ||
            lower.contains("किसने बनाया") ||
            lower.contains("किसने बनवाया") ||
            lower.contains("किसने खोजा") ||
            lower.contains("किसने शुरू") ||
            lower.contains("किसका आविष्कार") ||
            lower.contains("आविष्कार किसने") ||
            lower.contains("किसने लिखा") ||
            lower.contains("किसने गाया") ||
            lower.contains("कब बना") ||
            lower.contains("कहाँ पाया") ||
            lower.contains("कहाँ स्थित") ||
            lower.contains("का मतलब") ||
            lower.contains("का अर्थ") ||
            lower.contains("के बारे में") ||
            lower.contains("के फायदे") ||
            lower.contains("के नुकसान") ||
            lower.contains("कैसे बचा") ||
            lower.contains("कैसे सुधार") ||
            lower.contains("इतिहास") ||
            lower.contains("परिभाषा") ||
            lower.contains("फर्क क्या") ||
            lower.contains("अंतर क्या") ||
            lower.contains("उदाहरण") ||
            lower.contains("सच है या")
        if (hindiQuestion) return true

        val englishQuestion = Regex(
            pattern = "\\b(?:what\\s+is\\s+a|what\\s+is\\s+an|what\\s+is\\s+the\\s+meaning|what\\s+are|what\\s+does|what\\s+do\\s+you\\s+call|how\\s+does|how\\s+do|how\\s+to\\s+improve|how\\s+to\\s+save|how\\s+to\\s+fix|why\\s+does|why\\s+do|why\\s+is|who\\s+invented|who\\s+discovered|who\\s+built|who\\s+wrote|who\\s+sang|history\\s+of|define|definition\\s+of|explain|difference\\s+between|meaning\\s+of|fact\\s+about|facts\\s+on|story\\s+behind|story\\s+of)\\b",
            option = RegexOption.IGNORE_CASE
        ).containsMatchIn(lower)
        return englishQuestion
    }

    fun tryFastPath(
        rawPrompt: String,
        defaultLanguage: AssistantLanguage,
        telemetry: DeviceTelemetry,
        notifications: List<CapturedNotification>,
        tasks: List<DailyTask>,
        isDeviceLocked: Boolean = false,
        ownerName: String = "",
        memories: List<MemoryItem> = emptyList()
    ): AliBrainResult? {
        val clean = rawPrompt.trim()
        if (clean.isEmpty()) return null
        val lower = clean.lowercase(Locale.ROOT).trimEnd('.', '!', '?', '।')
        val detectedLang = AssistantLanguage.detectFromInput(clean, defaultLanguage)

        // Priority: Owner/Creator Identity & One-Tell Forever Memory should be evaluated
        // on the full prompt BEFORE compound splitting so "मेरा नाम X है और कोई ऐप डाउनलोड करे..." stays intact!
        routeForeverIdentityAndMemory(clean, lower, ownerName, memories, detectedLang)?.let { return it }

        // Priority: Social Auto-Poster supports multi-app phrases containing "और/and" (e.g. "इंस्टाग्राम और व्हाट्सएप पर स्टोरी डालो")
        routeSocialMediaClause(clean, lower, isDeviceLocked, ownerName)?.let { return it }

        // Priority: Human-like Right-Path Mentor / Life Compass requests
        routeLifeCompassClause(clean, lower, isDeviceLocked, ownerName)?.let { return it }

        // Priority: AI Incoming Call Receptionist ("जब कोई कॉल आए और मैं रिसीव न कर पाऊँ तो AI बात करे")
        routeCallAssistantClause(clean, lower, isDeviceLocked, ownerName)?.let { return it }

        if (compoundSplitter.containsMatchIn(clean)) {
            val parts = clean.split(compoundSplitter).map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size in 2..3) {
                val subResults = parts.mapNotNull { part ->
                    routeSingleClause(
                        clean = part,
                        lower = part.lowercase(Locale.ROOT),
                        lang = detectedLang,
                        telemetry = telemetry,
                        notifications = notifications,
                        tasks = tasks,
                        isDeviceLocked = isDeviceLocked,
                        ownerName = ownerName
                    )
                }
                if (subResults.size == parts.size) {
                    val combinedActions = subResults.flatMap { it.actions }.filter { it.type != ActionType.SPEAK_ONLY }
                        .ifEmpty { listOf(DeviceAction(ActionType.SPEAK_ONLY)) }
                    val combinedReply = subResults.joinToString(" ") { it.replyText }
                    return AliBrainResult(
                        replyText = combinedReply,
                        spokenLanguage = detectedLang,
                        actions = combinedActions,
                        suggestions = listOf("गाना बजाओ", "Flashlight off करो", "Wi-Fi खोलो")
                    )
                }
            }
        }

        return routeSingleClause(clean, lower, detectedLang, telemetry, notifications, tasks, isDeviceLocked, ownerName)
    }

    fun tryFallback(
        rawPrompt: String,
        defaultLanguage: AssistantLanguage,
        telemetry: DeviceTelemetry,
        notifications: List<CapturedNotification>,
        tasks: List<DailyTask>,
        isDeviceLocked: Boolean = false,
        ownerName: String = "",
        memories: List<MemoryItem> = emptyList()
    ): AliBrainResult? {
        tryFastPath(
            rawPrompt = rawPrompt,
            defaultLanguage = defaultLanguage,
            telemetry = telemetry,
            notifications = notifications,
            tasks = tasks,
            isDeviceLocked = isDeviceLocked,
            ownerName = ownerName,
            memories = memories
        )?.let { return it }

        val clean = rawPrompt.trim()
        val lower = clean.lowercase(Locale.ROOT)
        val detectedLang = AssistantLanguage.detectFromInput(clean, defaultLanguage)
        val isExplanatory = isExplanatoryOrOpenQuestion(lower)
        val wordCount = lower.split(Regex("\\s+")).count { it.isNotBlank() }

        // Check if prompt matches a saved permanent memory topic offline!
        if (memories.isNotEmpty() && (lower.contains("क्या") || lower.contains("what") || lower.contains("कौन") || lower.contains("कहाँ") || lower.contains("बता"))) {
            val promptTokens = lower.split(Regex("\\s+")).filter { it.length >= 3 }
            val matched = memories.firstOrNull { mem ->
                val haystack = "${mem.memoryKey} ${mem.memoryValue}".lowercase(Locale.ROOT)
                promptTokens.count { haystack.contains(it) } >= 2
            }
            if (matched != null) {
                val bossPrefix = if (ownerName.isNotBlank()) "जी $ownerName बॉस" else "जी बॉस"
                return AliBrainResult(
                    replyText = "$bossPrefix, आपकी सेव की गई परमानेंट मेमोरी के अनुसार — ${matched.memoryKey}: ${matched.memoryValue}",
                    spokenLanguage = detectedLang,
                    actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                    suggestions = listOf("मेरी यादें बताओ", "मेरा नाम क्या है")
                )
            }
        }

        if ((lower.contains("youtube") || lower.contains("यूट्यूब")) &&
            (lower.contains("search") || lower.contains("play") || lower.contains("चलाओ") || lower.contains("सर्च") || lower.contains("देखना"))
        ) {
            val query = clean.replace(Regex("(?i)youtube|यूट्यूब|search|play|on|पर|चलाओ|सर्च|करो|in"), "").trim()
                .ifBlank { clean }
            return AliBrainResult(
                replyText = if (detectedLang == AssistantLanguage.ENGLISH) {
                    "Searching \"$query\" on YouTube."
                } else {
                    "जी बॉस, YouTube पर \"$query\" खोल रहा हूँ।"
                },
                spokenLanguage = detectedLang,
                actions = listOf(DeviceAction(ActionType.YOUTUBE_SEARCH, target = query)),
                suggestions = listOf("गाना बजाओ", "Volume बढ़ाओ", "बैटरी बताओ")
            )
        }

        if (lower.startsWith("search ") || lower.contains("google पर") || lower.contains("गूगल पर")) {
            val query = clean.replace(Regex("(?i)^search\\s+|google\\s+पर|गूगल\\s+पर|search|सर्च|करो"), "").trim()
                .ifBlank { clean }
            return AliBrainResult(
                replyText = if (detectedLang == AssistantLanguage.ENGLISH) {
                    "Searching Google for \"$query\"."
                } else {
                    "जी बॉस, Google पर \"$query\" खोज रहा हूँ।"
                },
                spokenLanguage = detectedLang,
                actions = listOf(DeviceAction(ActionType.GOOGLE_SEARCH, target = query)),
                suggestions = listOf("YouTube खोलो", "गाना बजाओ")
            )
        }

        if (lower.contains("add task") || lower.contains("remind me") || lower.contains("टास्क जोड़ो") || lower.contains("रिमाइंडर जोड़ो") || lower.contains("रिमाइंडर लगाओ")) {
            val title = clean.replace(Regex("(?i)add task|remind me to|remind me|टास्क जोड़ो|रिमाइंडर जोड़ो|रिमाइंडर लगाओ"), "").trim()
                .ifBlank { clean }
            return AliBrainResult(
                replyText = if (detectedLang == AssistantLanguage.ENGLISH) {
                    "Saved task: $title"
                } else {
                    "जी बॉस, मैंने टास्क सेव कर लिया है: $title"
                },
                spokenLanguage = detectedLang,
                actions = listOf(DeviceAction(ActionType.CREATE_TASK, target = title, payload = "Today")),
                suggestions = listOf("मेरी आज की tasks बताओ", "गाना बजाओ")
            )
        }

        if (isExplanatory) {
            return HumanWisdomEngine.tryBuildOfflineHumanGuidanceResult(
                rawPrompt = clean,
                defaultLanguage = detectedLang,
                ownerName = ownerName,
                tasks = tasks,
                memories = memories
            )
        }

        val boss = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"
        val isShortThanksOrPraise = wordCount <= 5 && !clean.endsWith("?") && (
            Regex("(?i)\\b(?:thank\\s*you|thanks|good\\s+job|love\\s+you|nice\\s+job|very\\s+nice)\\b").containsMatchIn(lower) ||
                lower == "nice" ||
                lower.contains("शुक्रिया") || lower.contains("धन्यवाद") || lower.contains("shukriya") ||
                lower.contains("शाबाश") || lower.contains("वेरी गुड") || lower.contains("बहुत अच्छे")
            )
        val asksForStory = (lower.contains("कहानी") || Regex("(?i)\\bstory\\b").containsMatchIn(lower)) &&
            (lower.contains("सुनाओ") || lower.contains("बताओ") || lower.contains("tell") || wordCount <= 4) &&
            !clean.endsWith("?")
        val asksForQuote = (lower.contains("शायरी") || lower.contains("shayari") || lower.contains("सुविचार") ||
            lower.contains("मोटिवेशन") || Regex("(?i)\\b(?:quote|motivate\\s+me|motivational)\\b").containsMatchIn(lower)) &&
            (lower.contains("सुनाओ") || lower.contains("बताओ") || lower.contains("tell") || lower.contains("give") || wordCount <= 4) &&
            !clean.endsWith("?")
        val asksForJoke = (lower.contains("चुटकुला") || lower.contains("हंसाओ") ||
            Regex("(?i)\\bjoke\\b").containsMatchIn(lower)) &&
            (lower.contains("सुनाओ") || lower.contains("tell") || wordCount <= 4)

        val didNotUnderstand = lower in setOf(
            "मुझे समझ नहीं आया", "मैं समझ नहीं पाया", "मैं समझ नहीं पा रहा", "कुछ समझ नहीं आया",
            "समझ नहीं आया", "समझ नहीं आ रहा", "फिर से समझाओ", "आसान भाषा में समझाओ",
            "samajh nahi aaya", "mujhe samajh nahi aaya", "i didn't understand", "i don't understand",
            "didn't understand", "explain simply"
        ) || lower.contains("समझ नहीं आया") || lower.contains("समझ नहीं पाया")
        val angryTone = !clean.endsWith("?") && (
            lower.contains("बकवास") || lower.contains("बेकार") || lower.contains("दिमाग खराब") ||
                lower.contains("गुस्सा") || lower.contains("झुंझला") || lower.contains("stupid") ||
                lower.contains("useless") || lower.contains("bakwas")
            )

        return when {
            didNotUnderstand -> {
                AliBrainResult(
                    replyText = when (detectedLang) {
                        AssistantLanguage.ENGLISH -> "No problem at all — let me explain it in simple, easy words. Which part should I clarify?"
                        AssistantLanguage.HINGLISH -> "Koi baat nahi, main aapko aasan bhasha mein samjhata hoon. Bataiye kis baat ko fir se simple tarike se samjhaun?"
                        else -> "कोई बात नहीं, मैं आपको आसान भाषा में समझाता हूँ। बताइए किस बात को फिर से सरल शब्दों में समझाऊँ?"
                    },
                    spokenLanguage = detectedLang,
                    actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                    suggestions = listOf("आसान उदाहरण दो", "फिर से बताओ")
                )
            }
            angryTone -> {
                AliBrainResult(
                    replyText = when (detectedLang) {
                        AssistantLanguage.ENGLISH -> "That's okay — I'm trying to understand your point calmly. Please tell me what's bothering you so I can fix it."
                        AssistantLanguage.HINGLISH -> "Koi baat nahi, main aapki baat samajhne ki koshish karta hoon. Bataiye kya dikkat hui?"
                        else -> "कोई बात नहीं, मैं आपकी बात समझने की कोशिश करता हूँ। बताइए क्या बात है, ताकि मैं सही मदद कर सकूँ।"
                    },
                    spokenLanguage = detectedLang,
                    actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                    suggestions = listOf("मुझे यह पसंद नहीं आया", "मदद करो")
                )
            }
            isShortThanksOrPraise -> {
                AliBrainResult(
                    replyText = when (detectedLang) {
                        AssistantLanguage.ENGLISH -> "You're welcome! Let me know if you need any other help."
                        AssistantLanguage.HINGLISH -> "Aapka swagat hai! Koi aur madad chahiye to bataiye."
                        else -> "आपका स्वागत है! कोई और मदद चाहिए तो बताइए।"
                    },
                    spokenLanguage = detectedLang,
                    actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                    suggestions = listOf("ताज़ा न्यूज़ सुनाओ", "गाना बजाओ")
                )
            }
            lower.contains("good morning") || lower.contains("सुप्रभात") ||
                lower.contains("गुड मॉर्निंग") || lower.contains("good night") ||
                lower.contains("शुभ रात्रि") || lower.contains("गुड नाइट") ||
                lower.contains("good afternoon") || lower.contains("good evening") ||
                lower.contains("शुभ संध्या") -> {
                val greet = if (detectedLang == AssistantLanguage.ENGLISH) {
                    when {
                        lower.contains("night") -> "Good night! Sleep well and let me know if you need an alarm."
                        lower.contains("evening") -> "Good evening! How can I help you tonight?"
                        lower.contains("afternoon") -> "Good afternoon! What can I help you with?"
                        else -> "Good morning! How can I help you today?"
                    }
                } else {
                    when {
                        lower.contains("night") || lower.contains("रात्रि") || lower.contains("नाइट") ->
                            "शुभ रात्रि $boss! मीठे सपने, अलार्म या स्लीप म्यूजिक लगाना हो तो बताइए।"
                        lower.contains("evening") || lower.contains("संध्या") ->
                            "शुभ संध्या $boss! बताइए, शाम के लिए कोई ताज़ा न्यूज़ या गाना बजाऊँ?"
                        lower.contains("afternoon") ->
                            "गुड आफ्टरनून $boss! बताइए अभी क्या काम करना है?"
                        else ->
                            "सुप्रभात $boss! आज का दिन शानदार रहे — क्या मैं आज की ताज़ा न्यूज़ सुनाऊँ?"
                    }
                }
                AliBrainResult(
                    replyText = greet,
                    spokenLanguage = detectedLang,
                    actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                    suggestions = listOf("ताज़ा न्यूज़ सुनाओ", "बैटरी बताओ")
                )
            }
            asksForJoke -> {
                AliBrainResult(
                    replyText = if (detectedLang == AssistantLanguage.ENGLISH) {
                        "Why don't scientists trust atoms? Because they make up everything!"
                    } else {
                        "सुनिए $boss: मास्टर जी ने पूछा — 'बिजली कहाँ से आती है?' पप्पू बोला — 'सर, मामा के घर से! जब भी जाती है, पापा कहते हैं साले फिर काट गए!' हा हा!"
                    },
                    spokenLanguage = detectedLang,
                    actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                    suggestions = listOf("ताज़ा न्यूज़ सुनाओ", "गाना बजाओ")
                )
            }
            asksForQuote -> {
                AliBrainResult(
                    replyText = if (detectedLang == AssistantLanguage.ENGLISH) {
                        "Success comes from small, consistent daily steps — stay focused and keep going!"
                    } else {
                        "सुनिए $boss: 'मंज़िलें उन्हें नहीं मिलतीं जिनके ख्वाब बड़े होते हैं, बल्कि उन्हें मिलती हैं जो अपनी जिद पर अड़े होते हैं।' आगे बढ़िए, मैं आपके साथ हूँ!"
                    },
                    spokenLanguage = detectedLang,
                    actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                    suggestions = listOf("सही राह कम्पास खोलो", "गाना बजाओ")
                )
            }
            lower.contains("सुन रहे") || lower.contains("आवाज आ रही") || lower.contains("आवाज़ आ रही") ||
                lower.contains("can you hear") || lower.contains("hello ali") || lower.contains("हेल्लो") ||
                lower.contains("बोल क्यों नहीं") || lower.contains("बात करो") || lower.contains("काम नहीं कर") -> {
                AliBrainResult(
                    replyText = if (detectedLang == AssistantLanguage.ENGLISH) {
                        "Yes, I can hear you clearly! How can I help?"
                    } else {
                        "जी $boss, आपकी आवाज़ बिल्कुल साफ़ आ रही है और मैं सक्रिय हूँ! बोलिए क्या काम करना है?"
                    },
                    spokenLanguage = detectedLang,
                    actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                    suggestions = listOf("समय बताओ", "गाना बजाओ", "फ्लैशलाइट ऑन करो")
                )
            }
            asksForStory -> {
                AliBrainResult(
                    replyText = "सुनिए $boss: एक छोटे गांव में एक कारीगर रोज़ एक नया दिया जलाता था ताकि अंधेरी रात में कोई राहगीर भटके नहीं। किसी ने पूछा इससे क्या बदलेगा? उसने मुस्कुराकर कहा — 'पूरा शहर नहीं, कम से कम मेरे सामने का रास्ता तो रोशन रहेगा!'",
                    spokenLanguage = detectedLang,
                    actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                    suggestions = listOf("चुटकुला सुनाओ", "गाना बजाओ")
                )
            }
            lower.contains("बाय") || lower == "bye" || lower.contains("goodbye") || lower.contains("अलविदा") -> {
                AliBrainResult(
                    replyText = if (detectedLang == AssistantLanguage.ENGLISH) {
                        "Goodbye! Call me anytime you need help."
                    } else {
                        "ठीक है $boss, जब भी ज़रूरत हो बस 'Hey Ali' बोलिएगा। आपका दिन शुभ रहे!"
                    },
                    spokenLanguage = detectedLang,
                    actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                    suggestions = listOf("समय बताओ", "गाना बजाओ")
                )
            }
            lower.contains("कैसी हो") || lower.contains("कैसे हो") || lower.contains("कैसे हैं") ||
                lower.contains("क्या हाल") || lower.contains("kaisi ho") || lower.contains("kaise ho") ||
                lower.contains("how are you") -> {
                AliBrainResult(
                    replyText = when (detectedLang) {
                        AssistantLanguage.ENGLISH -> "I'm doing great, thank you! How can I help you today?"
                        AssistantLanguage.HINGLISH -> "Main bilkul theek hoon. Aap bataiye, main aapki kya madad kar sakta hoon?"
                        else -> "मैं बिल्कुल ठीक हूँ। आप बताइए, मैं आपकी क्या मदद कर सकता हूँ?"
                    },
                    spokenLanguage = detectedLang,
                    actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                    suggestions = listOf("मैं भी ठीक हूँ", "गाना बजाओ")
                )
            }
            lower.contains("क्या कर रही हो") || lower.contains("क्या कर रहे हो") ||
                lower.contains("kya kar rahi") || lower.contains("kya kar rahe") ||
                lower.contains("what are you doing") -> {
                AliBrainResult(
                    replyText = if (detectedLang == AssistantLanguage.ENGLISH) {
                        "I'm ready and waiting for your question! What would you like to ask or do?"
                    } else {
                        "मैं यहीं हूँ और आपकी बात सुनने के लिए तैयार हूँ! बताइए, आज क्या बात करें या क्या काम करना है?"
                    },
                    spokenLanguage = detectedLang,
                    actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                    suggestions = listOf("बस गपशप करते हैं", "आप कैसे हैं?", "ताज़ा न्यूज़ सुनाओ")
                )
            }
            lower.contains("बात विचार") || lower.contains("बात करते") ||
                lower.contains("गपशप") || lower.contains("बोर हो") -> {
                AliBrainResult(
                    replyText = "बिल्कुल! मैं यहीं आपके साथ हूँ — आप आराम से बात कीजिए। बताइए आज किस विषय पर बात करें?",
                    spokenLanguage = detectedLang,
                    actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                    suggestions = listOf("एक कहानी सुनाओ", "चुटकुला सुनाओ", "गाना बजाओ")
                )
            }
            else -> HumanWisdomEngine.tryBuildOfflineHumanGuidanceResult(
                rawPrompt = clean,
                defaultLanguage = detectedLang,
                ownerName = ownerName,
                tasks = tasks,
                memories = memories
            )
        }
    }

    private fun routeForeverIdentityAndMemory(
        clean: String,
        lower: String,
        ownerName: String,
        memories: List<MemoryItem>,
        detectedLang: AssistantLanguage = AssistantLanguage.HINDI
    ): AliBrainResult? {
        // 1. Queries asking "who am I / who created this app / whose name will you tell on download"
        val asksAboutSelfOrApp = lower.contains("तुम") || lower.contains("तुम्ह") ||
            lower.contains("आप") || lower.contains("अली") || lower.contains("ali") ||
            lower.contains("लियोन") || lower.contains("leon") || lower.contains("ऐप") ||
            lower.contains("app") || lower.contains("डाउनलोड") || lower.contains("download")
        val asksOwnerOrCreator = lower.contains("मेरा नाम क्या") ||
            lower.contains("मेरा नाम बता") ||
            lower.contains("what is my name") ||
            lower.contains("what's my name") ||
            lower.contains("who am i") ||
            lower.contains("तुमको किसने बनाया") ||
            lower.contains("तुम्हें किसने बनाया") ||
            lower.contains("आपको किसने बनाया") ||
            (asksAboutSelfOrApp && lower.contains("किसने बनाया")) ||
            lower.contains("किसका ऐप") ||
            lower.contains("owner कौन") ||
            lower.contains("who made you") ||
            lower.contains("who created you") ||
            lower.contains("who is your owner") ||
            lower.contains("who is your creator") ||
            lower.contains("who is your boss") ||
            (asksAboutSelfOrApp && (lower.contains("किसका नाम बताओगे") || lower.contains("क्या नाम बताओगे")))

        if (asksOwnerOrCreator) {
            val reply = if (detectedLang == AssistantLanguage.ENGLISH) {
                if (ownerName.isNotBlank()) {
                    "I am Leon AI (ALI AI) — my creator and owner is $ownerName! Whenever anyone downloads or uses this app, I will proudly share $ownerName's name."
                } else {
                    "Your owner name isn't saved yet. Just say 'My name is [Your Name]' once, and I'll remember it forever."
                }
            } else {
                if (ownerName.isNotBlank()) {
                    "मैं Leon AI (ALI AI) हूँ — मेरे मालिक और क्रिएटर $ownerName बॉस हैं! कोई भी इस ऐप को डाउनलोड या इस्तेमाल करेगा, तो मैं उसे गर्व से $ownerName जी का ही नाम बताऊँगा।"
                } else {
                    "बॉस, अभी आपका नाम सेव नहीं है। बस एक बार बताइए — 'मेरा नाम [आपका नाम] है' — मैं इसे हमेशा के लिए याद रखूँगा और हर नए डाउनलोड पर आपका ही नाम बताऊँगा!"
                }
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = detectedLang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = if (ownerName.isNotBlank()) listOf("मेरी यादें बताओ", "हमेशा याद रखो...") else listOf("मेरा नाम याद रखो")
            )
        }

        // 2. Setting Owner / App Creator Name in ONE tell
        val nameDeclarationRegex = Regex(
            pattern = "(?i)(?:मेरा\\s*(?:ही\\s*)?नाम|my\\s+name\\s+is|mera\\s+na?am|owner\\s+name|creator\\s+name)\\s*[:\\-]?\\s*(.+)"
        )
        val downloadCreatorRegex = Regex(
            pattern = "(?i)(?:डाउनलोड|download|install|इन्स्टॉल).*(?:मेरा\\s*(?:ही\\s*)?नाम|my\\s+name)"
        )

        val nameMatch = nameDeclarationRegex.find(clean)
        val isDownloadIdentityCmd = downloadCreatorRegex.containsMatchIn(clean)
        if (nameMatch != null || isDownloadIdentityCmd) {
            val rawCandidate = nameMatch?.groupValues?.getOrNull(1).orEmpty()
            val extractedName = cleanExtractedOwnerName(rawCandidate)
            if (extractedName.isNotBlank()) {
                return AliBrainResult(
                    replyText = "जी $extractedName बॉस! मैंने आपका नाम \"$extractedName\" हमेशा के लिए लॉक कर दिया है। अब कोई भी इस ऐप को डाउनलोड करेगा, मैं उसे आपका ही नाम \"$extractedName\" बताऊँगा!",
                    spokenLanguage = AssistantLanguage.HINDI,
                    actions = listOf(DeviceAction(ActionType.SET_OWNER_IDENTITY, target = extractedName)),
                    suggestions = listOf("तुमको किसने बनाया?", "मेरी यादें बताओ")
                )
            } else if (isDownloadIdentityCmd && ownerName.isNotBlank()) {
                return AliBrainResult(
                    replyText = "जी $ownerName बॉस! आपका नाम पहले से ही परमानेंट सेव है — कोई भी ऐप डाउनलोड करेगा, तो मैं उसे आपका ही नाम \"$ownerName\" बताऊँगा!",
                    spokenLanguage = AssistantLanguage.HINDI,
                    actions = listOf(DeviceAction(ActionType.SET_OWNER_IDENTITY, target = ownerName, payload = "publish")),
                    suggestions = listOf("मेरा नाम क्या है?", "मेरी यादें बताओ")
                )
            } else if (isDownloadIdentityCmd) {
                return AliBrainResult(
                    replyText = "जी बॉस! एक बार अपना नाम बताइए (जैसे: 'मेरा नाम अली है') — बताते ही मैं हमेशा के लिए सेव कर लूँगा और हर नए डाउनलोड पर आपका ही नाम बताऊँगा।",
                    spokenLanguage = AssistantLanguage.HINDI,
                    actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                    suggestions = listOf("मेरा नाम ... है")
                )
            }
        }

        // 3. Recalling saved permanent memories offline
        val asksSavedMemories = lower.contains("मेरी यादें") ||
            lower.contains("मैंने क्या याद") ||
            lower.contains("क्या क्या याद") ||
            lower.contains("remembered things") ||
            lower.contains("my memories") ||
            lower.contains("show memories") ||
            lower.contains("what do you remember")

        if (asksSavedMemories) {
            val boss = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"
            val reply = if (memories.isEmpty()) {
                "$boss, अभी कोई कस्टम यादें सेव नहीं हैं। बस बोलिए 'हमेशा याद रखो...' और मैं एक बार में हमेशा के लिए सेव कर लूँगा।"
            } else {
                val summary = memories.take(5).joinToString(" • ") { "${it.memoryKey}: ${it.memoryValue}" }
                "जी $boss, मुझे आपकी ${memories.size} बातें हमेशा के लिए याद हैं: $summary"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("मेरा नाम क्या है?", "गाना बजाओ")
            )
        }

        // 4. Explicit One-Tell Forever Remember command
        val rememberRegex = Regex(
            pattern = "(?i)^(?:प्लीज\\s+|please\\s+|अली\\s+|ali\\s+)?(?:हमेशा\\s+(?:के\\s+लिए\\s+)?याद\\s+(?:रखो|रखना|कर\\s*लो)|एक\\s+बार\\s+(?:में\\s+)?याद\\s+(?:रखो|कर\\s*लो)|याद\\s+(?:रखो|रखना|कर\\s*लो)|इसे\\s+(?:हमेशा\\s+)?(?:याद|सेव)\\s+(?:रखो|कर\\s*लो)|always\\s+remember|remember\\s+forever|never\\s+forget|remember\\s+that|remember|yaad\\s+rakh(?:o|na))\\s*(?:कि|ke|that|:|-)?\\s*(.+)$"
        )
        val remMatch = rememberRegex.find(clean)
        if (remMatch != null) {
            val rawFact = remMatch.groupValues[1].trim(' ', '.', '!', '?', '।', ',', ':', '-')
            if (rawFact.length >= 2) {
                val (key, value, category) = structureOneTellFact(rawFact)
                val boss = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"
                return AliBrainResult(
                    replyText = "जी $boss! मैंने एक ही बार में इसे हमेशा के लिए अपनी परमानेंट मेमोरी में सेव कर लिया है: \"$value\"। अब मैं इसे कभी नहीं भूलूँगा!",
                    spokenLanguage = AssistantLanguage.HINDI,
                    actions = listOf(
                        DeviceAction(
                            type = ActionType.SAVE_MEMORY,
                            target = key,
                            payload = "${category.wireValue}::$value"
                        )
                    ),
                    suggestions = listOf("मेरी यादें बताओ", "तुमको किसने बनाया?")
                )
            }
        }

        return null
    }

    internal fun cleanExtractedOwnerName(rawAfterName: String): String {
        if (rawAfterName.isBlank()) return ""
        val cutAtClause = rawAfterName
            .split(
                Regex(
                    "(?i)(?:\\s+(?:है|हूँ|हूं|याद|हमेशा|और|aur|and|कोई|जो|ताकि|that|who|if)\\b|,|\\.|।|!|\\?|-)"
                )
            )
            .firstOrNull()
            .orEmpty()
            .replace(Regex("(?i)^(?:is|am|are|का|की)\\s+"), "")
            .trim(' ', '"', '\'', ':', '-', '.', '।')
        return cutAtClause.take(60)
    }

    private fun structureOneTellFact(fact: String): Triple<String, String, MemoryCategory> {
        val lower = fact.lowercase(Locale.ROOT)
        val category = when {
            lower.contains("नंबर") || lower.contains("phone") || lower.contains("mobile") ||
                lower.contains("कॉल") || lower.contains("contact") -> MemoryCategory.CONTACT
            lower.contains("पसंद") || lower.contains("like") || lower.contains("love") ||
                lower.contains("favorite") || lower.contains("favourite") -> MemoryCategory.PREFERENCE
            else -> MemoryCategory.FACT
        }
        val words = fact.split(Regex("\\s+")).filter { it.isNotBlank() }
        val key = words.take(4).joinToString(" ").take(48).ifBlank { "Saved Fact" }
        return Triple(key, fact.take(450), category)
    }

    private fun routePoliteConversationBasics(
        clean: String,
        lower: String,
        lang: AssistantLanguage,
        ownerName: String
    ): AliBrainResult? {
        val bossLabel = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"

        // 1. Preserve wake-word boss greetings ("Hey Ali" / "हे अली" etc.)
        if (lower in setOf(
                "hey ali", "hi ali", "ok ali", "hello ali",
                "हे अली", "हाय अली", "ओके अली", "है अली", "हलो अली",
                "hey leon", "hi leon", "ok leon", "hello leon", "leon", "लियोन", "हे लियोन"
            )
        ) {
            val isLeonEnglish = lower in setOf("hey leon", "hi leon", "ok leon", "hello leon", "leon")
            val spokenLang = if (isLeonEnglish) AssistantLanguage.ENGLISH else lang
            val reply = when (spokenLang) {
                AssistantLanguage.ENGLISH ->
                    if (ownerName.isNotBlank()) "Hello $ownerName! How can I help you today?"
                    else "Hello! I'm Ali AI. How can I help you today?"
                AssistantLanguage.HINGLISH ->
                    "Hey ${ownerName.ifBlank { "Boss" }}! Bataiye, main aapki kya help kar sakta hoon?"
                AssistantLanguage.URDU ->
                    "جی ${ownerName.ifBlank { "باس" }}! بتائیے، میں آپ کی کیا مدد کر سکتا ہوں؟"
                AssistantLanguage.BENGALI ->
                    "হ্যাঁ ${ownerName.ifBlank { "বস" }}! বলুন, আমি আপনাকে কীভাবে সাহায্য করতে পারি?"
                AssistantLanguage.HINDI ->
                    "जी $bossLabel! बताइए, मैं आपकी क्या मदद कर सकता हूँ?"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = spokenLang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("आप कैसे हैं?", "एक कहानी सुनाओ", "गाना बजाओ")
            )
        }

        // 2. "हेलो" -> "जी नमस्ते! बताइए, मैं आपकी क्या मदद कर सकता हूँ?"
        if (lower in setOf("हेलो", "हेल्लो", "हेलो जी", "हाय")) {
            val reply = if (lang == AssistantLanguage.HINGLISH) {
                "Ji namaste! Bataiye, main aapki kya madad kar sakta hoon?"
            } else {
                "जी नमस्ते! बताइए, मैं आपकी क्या मदद कर सकता हूँ?"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = if (lang == AssistantLanguage.HINGLISH) AssistantLanguage.HINGLISH else AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("मुझे एक बात पूछनी है", "आप कैसे हैं?", "गाना बजाओ")
            )
        }

        // 3. "नमस्ते" / "सुनिए" -> "जी बिल्कुल, बताइए, मैं आपकी क्या मदद कर सकता हूँ?"
        if (lower in setOf(
                "नमस्ते", "नमस्कार", "सुनिए", "सुनिए जी", "सुनो",
                "अली सुनिए", "अली सुनो", "हेलो अली", "हेल्लो अली", "नमस्ते अली",
                "namaste", "suniye", "suniye ji", "ali suniye", "ali suno"
            )
        ) {
            val reply = when (lang) {
                AssistantLanguage.ENGLISH -> "Yes of course, tell me how I can help you."
                AssistantLanguage.HINGLISH -> "Ji bilkul, bataiye, main aapki kya madad kar sakta hoon?"
                AssistantLanguage.URDU -> "جی بالکل، بتائیے، میں آپ کی کیا مدد کر سکتا ہوں؟"
                AssistantLanguage.BENGALI -> "হ্যাঁ অবশ্যই, বলুন আমি আপনাকে কীভাবে সাহায্য করতে পারি?"
                AssistantLanguage.HINDI -> "जी बिल्कुल, बताइए, मैं आपकी क्या मदद कर सकता हूँ?"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("मुझे एक बात पूछनी है", "एक कहानी सुनाओ", "समय बताओ")
            )
        }

        // 4. Standalone "अली" / attention call -> "जी, बस बोलिए, मैं आपकी क्या मदद कर सकता हूँ?"
        if (lower in setOf("अली", "ali", "अली जी", "ali ji", "ओ अली", "अरे अली", "अली भाई")) {
            val reply = when (lang) {
                AssistantLanguage.ENGLISH -> "Yes, go ahead! How can I help you?"
                AssistantLanguage.HINGLISH -> "Ji, bas boliye, main aapki kya madad kar sakta hoon?"
                AssistantLanguage.URDU -> "جی، بس بولیے، میں آپ کی کیا مدد کر سکتا ہوں؟"
                AssistantLanguage.BENGALI -> "জি, বলুন, আমি আপনাকে কীভাবে সাহায্য করতে পারি?"
                AssistantLanguage.HINDI -> "जी, बस बोलिए, मैं आपकी क्या मदद कर सकता हूँ?"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("मुझे एक बात पूछनी है", "ताज़ा न्यूज़ सुनाओ", "गाना बजाओ")
            )
        }

        // 5. "मुझे एक बात पूछनी है" -> "जी बिल्कुल, पूछिए।"
        if (lower in setOf(
                "मुझे एक बात पूछनी है", "एक बात पूछनी है", "मुझे कुछ पूछना है",
                "एक सवाल पूछना है", "मुझे एक सवाल पूछना है", "एक बात पूछूँ", "एक बात पूछूं",
                "mujhe ek baat puchni hai", "mujhe ek baat puchhni hai", "ek baat puchni hai",
                "mujhe kuch puchna hai", "ek sawal puchna hai",
                "i want to ask something", "i have a question", "can i ask you something", "can i ask something"
            )
        ) {
            val reply = when (lang) {
                AssistantLanguage.ENGLISH -> "Of course, please go ahead and ask."
                AssistantLanguage.HINGLISH -> "Ji bilkul, puchhiye."
                AssistantLanguage.URDU -> "جی بالکل، پوچھیے۔"
                AssistantLanguage.BENGALI -> "হ্যাঁ অবশ্যই, বলুন কী জানতে চান?"
                AssistantLanguage.HINDI -> "जी बिल्कुल, पूछिए।"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("किसी चीज़ का मतलब पूछें", "ताज़ा न्यूज़ सुनाओ")
            )
        }

        // 6. "धन्यवाद" -> "आपका स्वागत है! कोई और मदद चाहिए तो बताइए।"
        val wordCount = lower.split(Regex("\\s+")).count { it.isNotBlank() }
        val isThanks = wordCount <= 5 && !clean.endsWith("?") && (
            lower in setOf(
                "धन्यवाद", "बहुत धन्यवाद", "बहुत बहुत धन्यवाद", "बहुत-बहुत धन्यवाद",
                "शुक्रिया", "थैंक यू", "थैंक्स", "धन्यवाद अली", "शुक्रिया अली",
                "dhanyawad", "shukriya", "thank you", "thanks", "thank u", "thx",
                "thank you ali", "thanks ali", "شکریہ", "ধন্যবাদ"
            )
            )
        if (isThanks) {
            val reply = when (lang) {
                AssistantLanguage.ENGLISH -> "You're welcome! Let me know if you need any other help."
                AssistantLanguage.HINGLISH -> "Aapka swagat hai! Koi aur madad chahiye to bataiye."
                AssistantLanguage.URDU -> "آپ کا خوش آمدید! کوئی اور مدد چاہیے تو بتائیے۔"
                AssistantLanguage.BENGALI -> "আপনাকে স্বাগতম! আর কোনো সাহায্য চাইলে বলুন।"
                AssistantLanguage.HINDI -> "आपका स्वागत है! कोई और मदद चाहिए तो बताइए।"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("एक कहानी सुनाओ", "गाना बजाओ")
            )
        }

        // 7. "मुझे यह पसंद नहीं आया" -> "ठीक है, बताइए इसमें क्या बदलाव करना है?"
        if (lower in setOf(
                "मुझे यह पसंद नहीं आया", "मुझे ये पसंद नहीं आया", "यह पसंद नहीं आया",
                "ये पसंद नहीं आया", "पसंद नहीं आया", "मुझे यह अच्छा नहीं लगा",
                "यह अच्छा नहीं लगा", "ये अच्छा नहीं लगा", "अच्छा नहीं लगा",
                "mujhe ye pasand nahi aaya", "mujhe yeh pasand nahi aaya",
                "pasand nahi aaya", "achha nahi laga", "accha nahi laga",
                "i didn't like this", "i don't like this", "i don't like it", "didn't like it"
            )
        ) {
            val reply = when (lang) {
                AssistantLanguage.ENGLISH -> "Alright, tell me what changes you would like me to make."
                AssistantLanguage.HINGLISH -> "Theek hai, bataiye ismein kya badlav karna hai?"
                AssistantLanguage.URDU -> "ٹھیک ہے، بتائیے اس میں کیا تبدیلی کرنی ہے؟"
                AssistantLanguage.BENGALI -> "ঠিক আছে, বলুন এতে কী পরিবর্তন করতে হবে?"
                AssistantLanguage.HINDI -> "ठीक है, बताइए इसमें क्या बदलाव करना है?"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("आसान भाषा में बताओ", "छोटा जवाब दो")
            )
        }

        // 8. Standalone attentive cue "अच्छा" -> "जी, बताइए।"
        if (lower in setOf("अच्छा", "अच्छा जी", "achha", "accha", "achha ji")) {
            val reply = when (lang) {
                AssistantLanguage.ENGLISH -> "Yes, tell me."
                AssistantLanguage.HINGLISH -> "Ji, bataiye."
                AssistantLanguage.URDU -> "جی، بتائیے۔"
                AssistantLanguage.BENGALI -> "হ্যাঁ, বলুন।"
                AssistantLanguage.HINDI -> "जी, बताइए।"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("तुम मेरे लिए क्या-क्या कर सकती हो?", "ताज़ा न्यूज़ सुनाओ")
            )
        }

        // 9. Follow-up conversational prompt "और कुछ" / "कुछ और"
        if (lower in setOf(
                "और कुछ", "कुछ और", "कुछ और बोलो", "कुछ और बताओ",
                "aur kuch", "kuch aur", "anything else"
            )
        ) {
            val reply = when (lang) {
                AssistantLanguage.ENGLISH -> "If there's anything else you'd like to ask, just let me know."
                AssistantLanguage.HINGLISH -> "Kuch aur puchhna ho to bata sakte hain."
                AssistantLanguage.URDU -> "کچھ اور پوچھنا ہو تو بتا سکتے ہیں۔"
                AssistantLanguage.BENGALI -> "আর কিছু জানার থাকলে বলতে পারেন।"
                AssistantLanguage.HINDI -> "कुछ और पूछना हो तो बता सकते हैं।"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("एक कहानी सुनाओ", "गाना बजाओ")
            )
        }

        // 10. "अच्छा ठीक है" -> "जी ठीक है!"
        if (lower in setOf(
                "अच्छा ठीक है", "ठीक है", "जी ठीक है", "ठीक है जी",
                "ओके ठीक है", "ok ठीक है", "achha theek hai", "accha thik hai",
                "theek hai", "thik hai", "ji theek hai", "ok", "okay", "alright"
            )
        ) {
            val reply = when (lang) {
                AssistantLanguage.ENGLISH -> "Alright!"
                AssistantLanguage.HINGLISH -> "Ji theek hai!"
                AssistantLanguage.URDU -> "جی ٹھیک ہے!"
                AssistantLanguage.BENGALI -> "জি, ঠিক আছে!"
                AssistantLanguage.HINDI -> "जी ठीक है!"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("एक कहानी सुनाओ", "ताज़ा न्यूज़ सुनाओ")
            )
        }

        return null
    }

    private fun routeCompanionSmallTalk(
        lower: String,
        lang: AssistantLanguage,
        ownerName: String
    ): AliBrainResult? {
        val bossLabel = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"
        val normalized = lower
            .replace(
                Regex("^(?:(?:hey|hi|ok|hello|हे|हाय|ही|ओके|अरे|सुनो|सुनिए|अली|लिया|lia|ali|तुम|आप|अभी|आजकल|बस|प्लीज|please)\\s+)+"),
                ""
            )
            .replace(Regex("\\s+(?:अली|लिया|ali|lia|जी|यार|बॉस|ना|भाई)$"), "")
            .trim()

        if (normalized.isEmpty()) return null

        val isFeminineLiaHowAreYou = (lower.contains("लिया") || lower.contains("lia") || normalized.contains("कैसी") || normalized.contains("kaisi")) &&
            normalized in setOf("कैसी हो", "कैसी हैं", "kaisi ho")

        if (isFeminineLiaHowAreYou) {
            return AliBrainResult(
                replyText = "मैं ठीक हूँ $bossLabel, बस आप बताइए — आप कैसे हैं?",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("मैं भी ठीक हूँ", "तुम क्या कर रही हो?", "गाना बजाओ")
            )
        }

        val isHowAreYou = normalized in setOf(
            "कैसे हो", "कैसे हैं", "कैसा है", "कैसी हो", "कैसी हैं",
            "क्या हाल है", "क्या हाल", "हाल चाल", "हाल चाल कैसा है",
            "kaise ho", "kaise hain", "kaisi ho", "kya haal", "kya haal hai",
            "how are you", "how r u", "how are u"
        ) || Regex("^(?:आप|तुम)?\\s*(?:कैसी|कैसे)\\s*(?:हो|हैं)\\??$").matches(normalized)

        if (isHowAreYou) {
            val reply = when (lang) {
                AssistantLanguage.ENGLISH -> "I'm doing great! How can I help you today?"
                AssistantLanguage.HINGLISH -> "Main bilkul theek hoon. Aap bataiye, main aapki kya madad kar sakta hoon?"
                AssistantLanguage.URDU -> "میں بالکل ٹھیک ہوں۔ آپ بتائیے، میں آپ کی کیا مدد کر سکتا ہوں؟"
                AssistantLanguage.BENGALI -> "আমি একদম ভালো আছি। আপনি বলুন, আমি আপনাকে কীভাবে সাহায্য করতে পারি?"
                AssistantLanguage.HINDI -> "मैं बिल्कुल ठीक हूँ। आप बताइए, मैं आपकी क्या मदद कर सकता हूँ?"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("मैं भी ठीक हूँ", "मुझे एक बात पूछनी है", "गाना बजाओ")
            )
        }

        val isAbhiWhatDoing = Regex("^(?:अभी\\s+(?:तुम|आप)?\\s*क्या\\s+कर\\s+(?:रही|रहे)\\s+(?:हो|हैं)|(?:तुम|आप)\\s+अभी\\s+क्या\\s+कर\\s+(?:रही|रहे)\\s+(?:हो|हैं)|abhi\\s+(?:tum\\s+)?kya\\s+kar\\s+(?:rahi|rahe)\\s+ho)$")
            .matches(lower.trim())
        if (isAbhiWhatDoing) {
            return AliBrainResult(
                replyText = "मैं आपके सवालों के जवाब देने के लिए तैयार हूँ।",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("तुम मेरे लिए क्या-क्या कर सकती हो?", "ताज़ा न्यूज़ सुनाओ")
            )
        }

        val isFeminineWhatDoing = normalized in setOf("क्या कर रही हो", "क्या कर रही हैं", "kya kar rahi ho")
        if (isFeminineWhatDoing) {
            return AliBrainResult(
                replyText = "मैं आपका इंतज़ार कर रही थी $bossLabel! बताइए, आज क्या बात करें या क्या काम करना है?",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("बस गपशप करते हैं", "कैसी हो?", "ताज़ा न्यूज़ सुनाओ")
            )
        }

        val isWhatDoing = normalized in setOf(
            "क्या कर रहे हो", "क्या कर रहे हैं", "क्या हो रहा है",
            "kya kar rahe ho", "kya ho raha hai",
            "what are you doing", "what r u doing", "what are u doing"
        ) || Regex("^(?:तुम|आप)?\\s*(?:अभी\\s+)?क्या\\s+कर\\s+रहे\\s+(?:हो|हैं|थे)\\??$").matches(normalized)

        if (isWhatDoing) {
            val reply = when (lang) {
                AssistantLanguage.ENGLISH -> "I'm right here and ready to help you! Tell me what we should talk about or do."
                AssistantLanguage.HINGLISH -> "Main yahin hoon aur aapki madad ke liye taiyar hoon! Bataiye aaj kya baat karein ya kya kaam karna hai?"
                else -> "मैं यहीं हूँ और आपकी बात सुनने के लिए तैयार हूँ! बताइए, आज क्या बात करें या क्या काम करना है?"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("एक कहानी सुनाओ", "ताज़ा न्यूज़ सुनाओ", "गाना बजाओ")
            )
        }

        val isUserFine = normalized in setOf(
            "मैं भी ठीक हूँ", "मैं भी ठीक हूं", "मैं ठीक हूँ", "मैं ठीक हूं",
            "मैं बढ़िया हूँ", "मैं बढ़िया हूं", "बढ़िया हूँ", "बढ़िया हूं",
            "सब ठीक है", "सब बढ़िया है", "मस्त हूँ", "मस्त हूं", "एकदम मस्त",
            "main bhi theek hoon", "main theek hoon", "i am fine", "i'm fine", "i am good", "i'm good"
        )
        if (isUserFine) {
            val reply = when (lang) {
                AssistantLanguage.ENGLISH -> "Glad to hear that! Tell me how I can help you today."
                AssistantLanguage.HINGLISH -> "Yeh sunkar bahut achha laga! Bataiye ab main aapki kya madad kar sakta hoon?"
                else -> "यह सुनकर बहुत अच्छा लगा! बताइए, अब मैं आपकी क्या मदद कर सकता हूँ?"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("मुझे एक बात पूछनी है", "गाना बजाओ", "ताज़ा न्यूज़ सुनाओ")
            )
        }

        val isWhereAreYou = normalized in setOf(
            "कहाँ हो", "कहां हो", "किधर हो", "kahan ho", "where are you"
        )
        if (isWhereAreYou) {
            return AliBrainResult(
                replyText = "मैं यहीं आपके साथ हूँ, बस एक आवाज़ की दूरी पर! बताइए, मैं आपकी क्या मदद कर सकता हूँ?",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("आप कैसे हैं?", "गाना बजाओ", "समय बताओ")
            )
        }

        val isLetsChat = lower.contains("बात विचार") ||
            normalized in setOf(
                "बात करो", "बात करो ना", "बात करनी है", "बात करते हैं",
                "गपशप", "गपशप करते हैं", "मन नहीं लग रहा", "बोर हो रहा हूँ", "बोर हो रहा हूं",
                "बोर हो रही हूँ", "अकेला लग रहा है", "let's talk", "lets talk", "talk to me"
            )
        if (isLetsChat) {
            return AliBrainResult(
                replyText = "जी बिल्कुल, मैं यहीं हूँ — आप आराम से दिल खोलकर बात कीजिए। बताइए आज किस बारे में बात करें या क्या मज़ेदार सुनाऊँ?",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("एक कहानी सुनाओ", "चुटकुला सुनाओ", "गाना बजाओ")
            )
        }

        if (normalized.contains("खाना खाया") || normalized.contains("खाना खा लिया") || normalized.contains("khana khaya")) {
            return AliBrainResult(
                replyText = "पूछने के लिए धन्यवाद $bossLabel! मैं तो आपकी मदद के लिए हमेशा तैयार हूँ — आपने समय पर खाना खाया या नहीं?",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("हाँ खा लिया", "गाना बजाओ", "ताज़ा न्यूज़ सुनाओ")
            )
        }

        if (lower in setOf("ही लिया", "हे लिया", "हाय लिया", "लिया", "hi lia", "hey lia", "hello lia")) {
            return AliBrainResult(
                replyText = "जी, बस बोलिए, मैं आपकी क्या मदद कर सकता हूँ?",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("आप कैसे हैं?", "मुझे एक बात पूछनी है", "गाना बजाओ")
            )
        }

        return null
    }

    private fun routeSingleClause(
        clean: String,
        lower: String,
        lang: AssistantLanguage,
        telemetry: DeviceTelemetry,
        notifications: List<CapturedNotification>,
        tasks: List<DailyTask>,
        isDeviceLocked: Boolean,
        ownerName: String = ""
    ): AliBrainResult? {
        // 1. Polite Conversation Basics, Greetings & Warm Small Talk
        routePoliteConversationBasics(clean, lower, lang, ownerName)?.let { return it }
        routeCompanionSmallTalk(lower, lang, ownerName)?.let { return it }

        if (lower in setOf(
                "hi", "hello", "सलाम", "salam", "अस्सलाम वालेकुम", "बोलो", "सुनाओ", "टेस्ट", "test",
                "السلام علیکم", "سلام", "ہائے علی", "ہیلو علی", "آداب",
                "নমস্কার", "হ্যালো", "সালাম", "হাই আলি", "হাই আলী", "হ্যালো আলি"
            )
        ) {
            val bossLabel = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"
            val isExplicitEnglishGreeting = lower in setOf("hi", "hello", "test")
            val spokenLang = when {
                lower == "السلام علیکم" || lower == "سلام" || lower == "آداب" -> AssistantLanguage.URDU
                lower == "নমস্কার" || lower == "হ্যালো" || lower == "সালাম" || lower == "হাই আলি" || lower == "হাই আলী" || lower == "হ্যালো আলি" -> AssistantLanguage.BENGALI
                lower == "सलाम" || lower == "salam" || lower.contains("अस्सलाम") ->
                    if (lang == AssistantLanguage.URDU) AssistantLanguage.URDU else AssistantLanguage.HINDI
                isExplicitEnglishGreeting -> AssistantLanguage.ENGLISH
                else -> lang
            }
            val reply = when {
                lower == "السلام علیکم" || lower == "سلام" || lower == "سलाम" || lower == "सलाम" || lower == "salam" || lower.contains("अस्सलाम") ->
                    if (spokenLang == AssistantLanguage.URDU) {
                        "وعلیکم السلام ${ownerName.ifBlank { "باس" }}! میں بالکل ٹھیک ہوں، بتائیے میں آپ کی کیا مدد کر سکتا ہوں؟"
                    } else {
                        "वालेकुम अस्सलाम $bossLabel! मैं बिल्कुल ठीक हूँ, आप बताइए मैं आपकी क्या मदद कर सकता हूँ?"
                    }
                spokenLang == AssistantLanguage.ENGLISH ->
                    if (ownerName.isNotBlank()) "Hello $ownerName! How can I help you today?"
                    else "Hello! I'm Ali AI. How can I help you today?"
                spokenLang == AssistantLanguage.HINGLISH ->
                    "Ji namaste! Bataiye, main aapki kya madad kar sakta hoon?"
                spokenLang == AssistantLanguage.URDU ->
                    "جی ${ownerName.ifBlank { "باس" }}! بتائیے، میں آپ کی کیا مدد کر سکتا ہوں؟"
                spokenLang == AssistantLanguage.BENGALI ->
                    "হ্যাঁ ${ownerName.ifBlank { "বস" }}! বলুন, আমি আপনাকে কীভাবে সাহায্য করতে পারি?"
                else -> "जी नमस्ते! बताइए, मैं आपकी क्या मदद कर सकता हूँ?"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = spokenLang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("आप कैसे हैं?", "मुझे एक बात पूछनी है", "गाना बजाओ")
            )
        }

        val asksIdentityOrCapabilities =
            lower.contains("तुम कौन") || lower.contains("आप कौन") || lower.contains("who are you") ||
                lower.contains("तुम्हारा नाम") || lower.contains("आपका नाम") ||
                lower.contains("what is your name") || lower.contains("what's your name") ||
                lower.contains("तुम क्या हो") || lower.contains("आप क्या हैं") ||
                lower.contains("किस काम आ") ||
                Regex("(?:क्या[-\\s]*क्या|क्या)\\s*कर\\s*(?:सकते|सकती|सकता)").containsMatchIn(lower) ||
                lower.contains("kya kar sakte") || lower.contains("kya kar sakti") ||
                lower.contains("kya kya kar") || lower.contains("what can you do") ||
                lower.contains("your features") || lower.contains("तुम्हारे फीचर") ||
                lower == "help" || lower == "मदद" || lower == "मदद करो" || lower == "हेल्प"

        if (asksIdentityOrCapabilities) {
            val asksIdentity = lower.contains("तुम कौन") || lower.contains("आप कौन") ||
                lower.contains("who are you") || lower.contains("तुम्हारा नाम") ||
                lower.contains("आपका नाम") || lower.contains("what is your name") ||
                lower.contains("what's your name") || lower.contains("तुम क्या हो") ||
                lower.contains("आप क्या हैं") || ownerName.isNotBlank()
            val bossLabel = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"
            val reply = when (lang) {
                AssistantLanguage.ENGLISH -> {
                    if (!asksIdentity) {
                        "I can help you with lots of things, like opening apps, making calls and messages, setting alarms or timers, playing music, or searching the web."
                    } else {
                        val ownerPart = if (ownerName.isNotBlank()) " Created for $ownerName." else ""
                        "I am ALI AI!$ownerPart I can answer your questions, open apps, make calls, play music, read news, and remember your notes."
                    }
                }
                AssistantLanguage.HINGLISH -> {
                    if (!asksIdentity) {
                        "Main aapke liye kai kaam kar sakti hoon, jaise apps kholna, calls aur message karna, alarm ya timer set karna, music chalana, ya web search karna."
                    } else {
                        val ownerLine = if (ownerName.isNotBlank()) " Mere creator $ownerName ji hain." else ""
                        "Hey ${ownerName.ifBlank { "Boss" }}, main ALI AI hoon!$ownerLine Main aapke sawalon ke jawab dene, apps kholne, calls lagane, music chalane aur baatein yaad rakhne mein aapki madad karti hoon."
                    }
                }
                AssistantLanguage.URDU -> {
                    if (!asksIdentity) {
                        "میں آپ کے لیے کئی کام کر سکتی ہوں، جیسے ایپس کھولنا، کال اور میسج کرنا، الارم یا ٹائمر لگانا، یا پھر ویب سرچ کرنا۔"
                    } else {
                        "جی ${ownerName.ifBlank { "باس" }}، میں علی اے آئی ہوں! میں آپ کے سوالوں کے جواب دینے، کال کرنے، میوزک چلانے اور آپ کی باتیں یاد رکھنے میں مدد کرتی ہوں۔"
                    }
                }
                AssistantLanguage.BENGALI -> {
                    if (!asksIdentity) {
                        "আমি আপনার জন্য অনেক কাজ করতে পারি, যেমন অ্যাপ খোলা, কল আর মেসেজ করা, অ্যালার্ম বা টাইমার সেট করা, অথবা ওয়েব সার্চ করা।"
                    } else {
                        "হ্যাঁ ${ownerName.ifBlank { "বস" }}, আমি আলি এআই! আমি আপনার প্রশ্নের উত্তর দিতে, কল করতে, মিউজিক চালাতে এবং আপনার কথা মনে রাখতে পারি।"
                    }
                }
                AssistantLanguage.HINDI -> {
                    if (!asksIdentity) {
                        "मैं आपके लिए कई काम कर सकती हूँ — जैसे ऐप्स खोलना, कॉल्स और मैसेज करना, अलार्म या टाइमर सेट करना, या फिर वेब सर्च करना।"
                    } else {
                        val ownerLine = if (ownerName.isNotBlank()) " मेरे क्रिएटर $ownerName जी हैं।" else ""
                        "जी $bossLabel, मैं ALI AI हूँ!$ownerLine मैं आपके लिए कई काम कर सकती हूँ — जैसे ऐप्स खोलना, कॉल्स और मैसेज करना, अलार्म या टाइमर सेट करना, या फिर वेब सर्च करना।"
                    }
                }
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("फ्लैशलाइट ऑन करो", "गाना बजाओ", "समय बताओ")
            )
        }

        // 2. Music controls (Works even when screen is off / locked!)
        routeMusicClause(clean, lower, lang)?.let { return it }

        // 2b. Optical Morse Code Torch Beacon
        if (lower.contains("morse") || lower.contains("मॉर्स") || lower.contains("मोर्स") ||
            (lower.contains("sos") && (lower.contains("flash") || lower.contains("फ्लैश") || lower.contains("भेज") || lower.contains("send") || lower.contains("torch") || lower.contains("टॉर्च") || lower == "sos"))
        ) {
            val extracted = clean
                .replace(Regex("(?i)morse\\s*code|morse|मॉर्स\\s*कोड|मोर्स\\s*कोड|मॉर्स|मोर्स|फ्लैशलाइट\\s*से|फ्लैश\\s*से|टॉर्च\\s*से|flash|torch|भेजो|send|karo|करो"), " ")
                .trim()
                .ifBlank { "SOS" }
            return AliBrainResult(
                replyText = "जी बॉस, टॉर्च से \"$extracted\" का ऑप्टिकल मॉर्स कोड सिग्नल भेज रहा हूँ।",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.OPTICAL_MORSE, target = extracted)),
                suggestions = listOf("फ्लैशलाइट बंद करो", "Sixth Sense खोलो")
            )
        }

        // 2c. Touchless Air-Wave & Chop Gestures
        if (lower.contains("air gesture") || lower.contains("air wave") || lower.contains("chop flash") ||
            lower.contains("एयर जेस्चर") || lower.contains("हवा में हाथ") || lower.contains("चॉप फ्लैश")
        ) {
            val disable = Regex("\\b(off|disable|stop)\\b").containsMatchIn(lower) ||
                lower.contains("बंद") || lower.contains("ऑफ") || lower.contains("ऑफ़")
            val targetMode = if (lower.contains("chop") || lower.contains("चॉप")) "chop" else "air_wave"
            return AliBrainResult(
                replyText = if (disable) "जी बॉस, टचलेस एयर जेस्चर बंद कर दिया है।"
                else "जी बॉस, टचलेस एयर जेस्चर चालू कर दिया है — अब बिना छुए हाथ लहराकर कंट्रोल करें!",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(
                    DeviceAction(
                        type = ActionType.TOGGLE_AIR_GESTURES,
                        target = targetMode,
                        payload = if (disable) "off" else "on"
                    )
                ),
                suggestions = listOf("आसपास स्कैन करो", "मॉर्स कोड SOS")
            )
        }

        // 2d. Neural Sixth Sense Physical Environment Scan
        if (lower.contains("sixth sense") || lower.contains("सिक्स्थ सेंस") ||
            lower.contains("आसपास स्कैन") || lower.contains("environment scan") ||
            lower.contains("कमरे का माहौल") || lower.contains("चुंबकीय फील्ड") ||
            lower.contains("magnetic field") || lower.contains("emf check")
        ) {
            return AliBrainResult(
                replyText = "जी बॉस, Neural Sixth Sense सेंसर से आपके आसपास का रडार और माहौल स्कैन कर रहा हूँ।",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.ANALYZE_ENVIRONMENT)),
                suggestions = listOf("एयर जेस्चर ऑन करो", "मॉर्स कोड SOS")
            )
        }

        // 2d-bis. Google Login & Account Screen
        routeLoginClause(lower, ownerName)?.let { return it }

        val isExplanatory = isExplanatoryOrOpenQuestion(lower)
        val wordCount = lower.split(Regex("\\s+")).count { it.isNotBlank() }

        // 2e. Live Free News Hub & Voice Briefing
        val mentionsNews = lower.contains("news") || lower.contains("headline") ||
            lower.contains("न्यूज़") || lower.contains("न्यूज") ||
            lower.contains("खबर") || lower.contains("समाचार")
        val wantsFetchNews = mentionsNews && !isExplanatory && (
            wordCount <= 3 ||
                lower.contains("सुनाओ") || lower.contains("बताओ") || lower.contains("दिखाओ") ||
                lower.contains("पढ़ो") || lower.contains("खोलो") || lower.contains("ताज़ा") ||
                lower.contains("ताजा") || lower.contains("आज की") || lower.contains("today") ||
                lower.contains("latest") || lower.contains("top") || lower.contains("breaking") ||
                lower.contains("tech") || lower.contains("sports") || lower.contains("world") ||
                lower.contains("cricket") || lower.contains("headline") || lower.contains("show") ||
                lower.contains("read") || lower.contains("fetch")
            )
        if (wantsFetchNews) {
            val category = com.example.news.NewsCategory.fromTopicHint(lower)
            val bossLabel = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"
            return AliBrainResult(
                replyText = if (lang == AssistantLanguage.ENGLISH) {
                    "Fetching the latest ${category.label} news for you."
                } else {
                    "जी $bossLabel, ${category.label} की ताज़ा खबरें निकाल रहा हूँ..."
                },
                spokenLanguage = lang,
                actions = listOf(
                    DeviceAction(
                        type = ActionType.FETCH_NEWS,
                        target = category.wireValue,
                        payload = clean
                    )
                ),
                suggestions = listOf("टेक न्यूज़ सुनाओ", "खेल की खबरें", "गाना बजाओ")
            )
        }

        // 3. Lock-screen briefing / status report
        if (lower.contains("lock screen report") || lower.contains("briefing") || lower.contains("लॉक स्क्रीन रिपोर्ट") ||
            lower.contains("रिपोर्ट सुनाओ") || lower.contains("बैटरी और अलर्ट")
        ) {
            return AliBrainResult(
                replyText = "जी बॉस, पूरी रिपोर्ट सुनिए।",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.LOCK_SCREEN_BRIEFING)),
                suggestions = listOf("गाना बजाओ", "फ्लैशलाइट ऑन करो")
            )
        }

        // 4. Notifications / Alerts
        if ((lower.contains("notification") || lower.contains("alert") || lower.contains("नोटिफिकेशन") || lower.contains("अलर्ट")) &&
            (lower.contains("read") || lower.contains("check") || lower.contains("बताओं") || lower.contains("बताओ") || lower.contains("सुनाओ") || lower.contains("पढ़ो") || lower.contains("दिखाओ") || lower.contains("show"))
        ) {
            val count = notifications.size
            val reply = if (count == 0) "बॉस, अभी कोई नई नोटिफिकेशन नहीं है।" else "जी बॉस, कुल $count नोटिफिकेशन हैं।"
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.READ_NOTIFICATIONS)),
                suggestions = listOf("गाना बजाओ", "मेरी आज की tasks बताओ")
            )
        }

        // 5. Tasks read-back
        if ((lower.contains("task") || lower.contains("टास्क") || lower.contains("काम") || lower.contains("reminder") || lower.contains("रिमाइंडर")) &&
            (lower.contains("बताओ") || lower.contains("बताओं") || lower.contains("सुनाओ") || lower.contains("list") || lower.contains("what") || lower.contains("show") || lower.contains("मेरी") || lower.contains("my")) &&
            !isExplanatory
        ) {
            val pending = tasks.filter { !it.completed }
            val reply = if (pending.isEmpty()) {
                "बॉस, आज कोई पेंडिंग टास्क नहीं है — सब क्लियर है!"
            } else {
                val listText = pending.take(4).joinToString(", ") { it.title }
                "बॉस, आपके ${pending.size} पेंडिंग टास्क हैं: $listText।"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("गाना बजाओ", "फ्लैशलाइट ऑन करो")
            )
        }

        // 6. Battery status (avoid hijacking general battery questions like "बैटरी जल्दी क्यों खराब होती है")
        val mentionsBattery = lower.contains("battery") || lower.contains("बैटरी")
        val asksDeviceBattery = mentionsBattery && !isExplanatory && (
            wordCount <= 4 ||
                lower.contains("कितनी") || lower.contains("कितना") || lower.contains("percent") ||
                lower.contains("percentage") || lower.contains("level") || lower.contains("status") ||
                lower.contains("बताओ") || lower.contains("चेक") || lower.contains("check") ||
                lower.contains("charge") || lower.contains("चार्ज") || lower.contains("how much")
            )
        if (asksDeviceBattery) {
            val reply = when (lang) {
                AssistantLanguage.ENGLISH -> {
                    val chargingStr = if (telemetry.charging) "and charging" else "and on battery"
                    "Your battery is at ${telemetry.batteryPercent}% $chargingStr."
                }
                AssistantLanguage.HINGLISH -> {
                    val chargingStr = if (telemetry.charging) "aur phone charge ho raha hai" else "aur battery par chal raha hai"
                    "Boss, battery ${telemetry.batteryPercent} percent hai $chargingStr."
                }
                AssistantLanguage.URDU -> {
                    val chargingStr = if (telemetry.charging) "اور فون چارج ہو رہا ہے" else "اور بیٹری پر چل رہا ہے"
                    "باس، بیٹری ${telemetry.batteryPercent} فیصد ہے $chargingStr۔"
                }
                AssistantLanguage.BENGALI -> {
                    val chargingStr = if (telemetry.charging) "এবং চার্জ হচ্ছে" else "এবং ব্যাটারিতে চলছে"
                    "বস, ব্যাটারি এখন ${telemetry.batteryPercent} শতাংশ $chargingStr।"
                }
                AssistantLanguage.HINDI -> {
                    val chargingStr = if (telemetry.charging) "और फ़ोन चार्ज हो रहा है" else "और बैटरी पर चल रहा है"
                    "बॉस, बैटरी ${telemetry.batteryPercent} प्रतिशत है $chargingStr।"
                }
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("गाना बजाओ", "फ्लैशलाइट ऑन करो")
            )
        }

        // 7. Current Time & Date / Day
        val asksTime = !lower.contains("timer") && !lower.contains("टाइमर") && (
            lower.contains("time kya") || lower.contains("what time") || lower.contains("what's the time") ||
                lower.contains("tell me the time") || lower.contains("current time") || lower == "time" ||
                lower.contains("kitna baja") || lower.contains("kitne baje") ||
                lower.contains("कितना बजा") || lower.contains("कितने बजे") ||
                lower.contains("समय क्या") || lower.contains("समय बता") ||
                lower.contains("टाइम क्या") || lower.contains("टाइम बता") ||
                lower.contains("टाइम हुआ") || lower.contains("अभी टाइम")
            )
        if (asksTime) {
            val formattedTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            val reply = when (lang) {
                AssistantLanguage.ENGLISH -> "The current time is $formattedTime."
                AssistantLanguage.HINGLISH -> "Boss, abhi time $formattedTime hua hai."
                AssistantLanguage.URDU -> "باس، اس وقت $formattedTime بجے ہیں۔"
                AssistantLanguage.BENGALI -> "বস, এখন সময় $formattedTime।"
                AssistantLanguage.HINDI -> "बॉस, अभी समय $formattedTime हुआ है।"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("आज की तारीख क्या है?", "ताज़ा न्यूज़ सुनाओ")
            )
        }

        if (lower.contains("तारीख") || lower.contains("कौन सा दिन") || lower.contains("आज का दिन") ||
            lower.contains("what day") || lower.contains("today's date") || lower.contains("today date") ||
            lower.contains("what's the date") || lower.contains("date kya") || lower.contains("aaj ki tarikh")
        ) {
            val locale = Locale.forLanguageTag(lang.localeTag)
            val formattedDate = SimpleDateFormat("EEEE, dd MMMM yyyy", locale).format(Date())
            val reply = when (lang) {
                AssistantLanguage.ENGLISH -> "Today is $formattedDate."
                AssistantLanguage.HINGLISH -> "Boss, aaj $formattedDate hai."
                AssistantLanguage.URDU -> "باس، آج $formattedDate ہے۔"
                AssistantLanguage.BENGALI -> "বস, আজ $formattedDate।"
                AssistantLanguage.HINDI -> "बॉस, आज $formattedDate है।"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = lang,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("ताज़ा न्यूज़ सुनाओ", "अभी कितना बजा है?")
            )
        }

        // 7b. Instant Simple Arithmetic Calculator (no network needed)
        val mathMatch = Regex("^(\\d+(?:\\.\\d+)?)\\s*([+\\-*/×÷])\\s*(\\d+(?:\\.\\d+)?)$").find(lower)
        if (mathMatch != null) {
            val a = mathMatch.groupValues[1].toDoubleOrNull()
            val op = mathMatch.groupValues[2]
            val b = mathMatch.groupValues[3].toDoubleOrNull()
            if (a != null && b != null) {
                val res = when (op) {
                    "+" -> a + b
                    "-" -> a - b
                    "*", "×" -> a * b
                    "/", "÷" -> if (b != 0.0) a / b else null
                    else -> null
                }
                if (res != null) {
                    val formatted = if (res % 1.0 == 0.0) res.toLong().toString() else "%.2f".format(Locale.US, res)
                    val reply = when (lang) {
                        AssistantLanguage.ENGLISH -> "The answer is $formatted."
                        AssistantLanguage.HINGLISH -> "Boss, iska answer $formatted hai."
                        AssistantLanguage.URDU -> "باس، اس کا جواب $formatted ہے۔"
                        AssistantLanguage.BENGALI -> "বস, এর উত্তর হলো $formatted।"
                        AssistantLanguage.HINDI -> "बॉस, इसका उत्तर $formatted है।"
                    }
                    return AliBrainResult(
                        replyText = reply,
                        spokenLanguage = lang,
                        actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                        suggestions = listOf("ताज़ा न्यूज़ सुनाओ", "गाना बजाओ")
                    )
                }
            }
        }

        // 8. Brightness control (CHECK BEFORE FLASHLIGHT so "लाइट कम/ज्यादा/बेसी" always matches Brightness!)
        routeBrightnessClause(lower, telemetry)?.let { return it }

        // 9. Flashlight / Torch
        routeFlashlightClause(lower)?.let { return it }

        // 10. Volume controls (avoid misrouting "मेरी आवाज़ आ रही है क्या" or questions about sound/voice)
        val isVoiceHearingCheck = lower.contains("आ रही") || lower.contains("आ रहा") || lower.contains("सुन रहे")
        val mentionsVolumeWord = lower.contains("volume") || lower.contains("वॉल्यूम") || lower.contains("आवाज़") || lower.contains("आवाज")
        val numberMatch = Regex("\\b(\\d{1,3})\\b").find(lower)?.groupValues?.get(1)?.toIntOrNull()
        val hasVolumeCommandVerb = numberMatch != null ||
            Regex("\\b(up|down|increase|decrease|mute|unmute|set|full|max)\\b").containsMatchIn(lower) ||
            lower.contains("badha") || lower.contains("kam") || lower.contains("बढ़ा") ||
            lower.contains("कम") || lower.contains("घटा") || lower.contains("तेज") ||
            lower.contains("धीम") || lower.contains("म्यूट") || lower.contains("ज़्यादा") ||
            lower.contains("ज्यादा") || lower.contains("करो") || lower.contains("कीजिए")
        if (!isVoiceHearingCheck && !isExplanatory && mentionsVolumeWord && (hasVolumeCommandVerb || wordCount <= 2)) {
            val payload = when {
                lower.contains("mute") || lower.contains("म्यूट") -> "mute"
                numberMatch != null -> numberMatch.coerceIn(0, 100).toString()
                lower.contains("up") || lower.contains("badha") || lower.contains("increase") || lower.contains("बढ़ा") || lower.contains("तेज") || lower.contains("ज़्यादा") || lower.contains("ज्यादा") -> "up"
                lower.contains("down") || lower.contains("kam") || lower.contains("decrease") || lower.contains("कम") || lower.contains("धीम") -> "down"
                else -> "up"
            }
            val reply = when (payload) {
                "mute" -> "जी बॉस, मीडिया वॉल्यूम म्यूट कर दिया है।"
                "up" -> "जी बॉस, आवाज़ बढ़ा दी है।"
                "down" -> "जी बॉस, आवाज़ कम कर दी है।"
                else -> "जी बॉस, वॉल्यूम $payload प्रतिशत कर दिया है।"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.SET_VOLUME, payload = payload)),
                suggestions = listOf("Volume 70 करो", "गाना बजाओ")
            )
        }

        // 11. Timer (require explicit timer set/duration intent, avoid "What is a pomodoro timer?")
        val mentionsTimer = lower.contains("timer") || lower.contains("टाइमर")
        val hasTimerActionIntent = mentionsTimer && !isExplanatory && (
            wordCount <= 3 ||
                Regex("\\b\\d{1,4}\\b").containsMatchIn(lower) ||
                lower.contains("लगा") || lower.contains("शुरू") || lower.contains("सेट") ||
                lower.contains("set") || lower.contains("start") || lower.contains("min") ||
                lower.contains("sec") || lower.contains("hour") || lower.contains("मिनट") ||
                lower.contains("सेकंड") || lower.contains("घंट")
            )
        if (hasTimerActionIntent) {
            val number = Regex("\\b(\\d{1,4})\\b").find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 5
            val isSeconds = lower.contains("sec") || lower.contains("सेकंड")
            val isHours = lower.contains("hour") || lower.contains("hr") || lower.contains("घंट")
            val totalSeconds = when {
                isSeconds -> number
                isHours -> number * 3600
                else -> number * 60
            }.coerceIn(5, 86400)
            val labelText = when {
                isSeconds -> "$number सेकंड"
                isHours -> "$number घंटे"
                else -> "$number मिनट"
            }
            return AliBrainResult(
                replyText = "जी बॉस, $labelText का टाइमर शुरू कर दिया है।",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.SET_TIMER, target = "ALI Timer", payload = totalSeconds.toString())),
                suggestions = listOf("गाना बजाओ", "बैटरी बताओ")
            )
        }

        // 12. Internet / Network Status Check + Mobile Data ON/OFF, Wi-Fi & Bluetooth panels
        val hasConnectivityActionWord =
            Regex("\\b(on|off|open|close|enable|disable|toggle|panel|setting|settings|check|status|working|band|chalu)\\b").containsMatchIn(lower) ||
                lower.contains("ऑन") || lower.contains("ऑफ") || lower.contains("ऑफ़") ||
                lower.contains("ओपन") || lower.contains("बंद") || lower.contains("चालू") ||
                lower.contains("खोल") || lower.contains("सेटिंग") || lower.contains("पैनल") ||
                lower.contains("चेक") || lower.contains("चल रहा") || lower.contains("आ रहा")

        val mentionsExplicitInternet = lower.contains("internet") || lower.contains("इंटरनेट") ||
            lower.contains("mobile data") || lower.contains("मोबाइल डेटा") || lower.contains("मोबाइल डाटा")
        val mentionsBareDataOrNet = lower.contains("डेटा") || lower.contains("डाटा") ||
            Regex("\\b(net|data)\\b").containsMatchIn(lower) || lower.contains("नेट ") || lower == "नेट"
        val mentionsInternetOrData = !isExplanatory && (
            (mentionsExplicitInternet && (hasConnectivityActionWord || wordCount <= 3)) ||
                (mentionsBareDataOrNet && hasConnectivityActionWord)
            )

        val asksInternetStatus = (mentionsInternetOrData || (!isExplanatory && (lower.contains("नेटवर्क") || lower.contains("network")))) &&
            (lower.contains("चल रहा") || lower.contains("आ रहा") || lower.contains("कैसा") ||
                lower.contains("है क्या") || lower.contains("चेक") || lower.contains("check") ||
                lower.contains("status") || lower.contains("working") || lower.contains("प्रॉब्लम"))
        if (asksInternetStatus) {
            val netDesc = when {
                telemetry.internetConnected && telemetry.wifiConnected -> "फ़ोन में Wi-Fi इंटरनेट चालू है।"
                telemetry.internetConnected -> "फ़ोन में मोबाइल डेटा / इंटरनेट कनेक्शन चालू है।"
                else -> "अभी फ़ोन का इंटरनेट बंद है — लेकिन मैं ऑफ़लाइन कमांड और कॉलिंग चला सकता हूँ।"
            }
            return AliBrainResult(
                replyText = "बॉस, $netDesc",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf(if (telemetry.internetConnected) "ताज़ा न्यूज़ सुनाओ" else "इंटरनेट ऑन करो", "बैटरी बताओ")
            )
        }

        if (mentionsInternetOrData && !lower.contains("wifi") && !lower.contains("वाई")) {
            val turnOff = Regex("\\b(off|close|disable|band)\\b").containsMatchIn(lower) ||
                lower.contains("ऑफ") || lower.contains("ऑफ़") || lower.contains("बंद")
            val turnOn = Regex("\\b(on|open|enable|start|chalu)\\b").containsMatchIn(lower) ||
                lower.contains("ऑन") || lower.contains("ओपन") || lower.contains("खोल") || lower.contains("चालू")
            val payload = when {
                turnOff && !turnOn -> "off"
                turnOn && !turnOff -> "on"
                else -> "toggle"
            }
            val reply = when {
                isDeviceLocked -> "बॉस, फ़ोन लॉक है — इंटरनेट सेटिंग बदलने के लिए कृपया फ़ोन अनलॉक करें।"
                payload == "off" -> "जी बॉस, इंटरनेट (Wi-Fi / Mobile Data) बंद करने के लिए 1-टैप इंटरनेट पैनल खोल रहा हूँ।"
                payload == "on" -> "जी बॉस, इंटरनेट (Wi-Fi / Mobile Data) चालू करने के लिए 1-टैप इंटरनेट पैनल खोल रहा हूँ।"
                else -> "जी बॉस, इंटरनेट ON/OFF पैनल खोल रहा हूँ — यहाँ से एक टैप में चालू या बंद करें।"
            }
            return AliBrainResult(
                replyText = reply,
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.TOGGLE_INTERNET, payload = payload)),
                suggestions = listOf(if (payload == "off") "इंटरनेट ऑन करो" else "इंटरनेट ऑफ करो", "Wi-Fi खोलो")
            )
        }

        val mentionsWifi = lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("wi fi") ||
            lower.contains("वाईफाई") || lower.contains("वाई-फाई") || lower.contains("वाई फाई") ||
            lower.contains("हॉटस्पॉट") || lower.contains("hotspot")
        if (mentionsWifi && !isExplanatory && (hasConnectivityActionWord || wordCount <= 3)) {
            return AliBrainResult(
                replyText = if (isDeviceLocked) "बॉस, फ़ोन लॉक है — Wi-Fi सेटिंग खोलने के लिए कृपया फ़ोन अनलॉक करें।"
                else "जी बॉस, सेटिंग में Wi-Fi खोल रहा हूँ।",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.OPEN_WIFI_PANEL)),
                suggestions = listOf("इंटरनेट ऑफ करो", "Bluetooth खोलो")
            )
        }
        if ((lower.contains("bluetooth") || lower.contains("ब्लूटूथ")) && !isExplanatory && (hasConnectivityActionWord || wordCount <= 3)) {
            return AliBrainResult(
                replyText = if (isDeviceLocked) "बॉस, फ़ोन लॉक है — Bluetooth सेटिंग खोलने के लिए अनलॉक करें।"
                else "जी बॉस, Bluetooth सेटिंग खोल रहा हूँ।",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.OPEN_BLUETOOTH_SETTINGS)),
                suggestions = listOf("Wi-Fi खोलो", "गाना बजाओ")
            )
        }

        // 12b. Offline Camera Object Recognition & Visual Understanding (works without internet)
        val hasVisualContext = lower.contains("कैमरा") || lower.contains("कैमरे") ||
            lower.contains("camera") || lower.contains("सामने") || lower.contains("front") ||
            lower.contains("तस्वीर") || lower.contains("फोटो")
        val asksOfflineCameraVision = lower.contains("offline vision") ||
            lower.contains("offline camera") ||
            lower.contains("ali eye") ||
            lower.contains("camera vision") ||
            lower.contains("object detect") ||
            lower.contains("scan object") ||
            lower.contains("identify this") ||
            lower.contains("what is in front") ||
            lower.contains("what is this object") ||
            lower.contains("पहचानो") ||
            lower.contains("देखकर बताओ") ||
            lower.contains("देख कर बताओ") ||
            lower.contains("चीज पहचान") ||
            lower.contains("चीज़ पहचान") ||
            (hasVisualContext && (lower.contains("यह क्या है") || lower.contains("ये क्या है") || lower.contains("ये क्या चीज") || lower.contains("यह क्या चीज"))) ||
            ((lower.contains("कैमरा") || lower.contains("कैमरे") || lower.contains("camera")) &&
                (lower.contains("देख") || lower.contains("पहचान") || lower.contains("समझ") ||
                    lower.contains("स्कैन") || lower.contains("scan") || lower.contains("pehc") ||
                    lower.contains("offline") || lower.contains("ऑफ़लाइन") || lower.contains("ऑफलाइन") ||
                    lower.contains("बिना इंटरनेट")))
        if (asksOfflineCameraVision) {
            val bossLabel = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"
            return AliBrainResult(
                replyText = if (isDeviceLocked) {
                    "$bossLabel, फ़ोन लॉक है — कैमरा से चीज़ पहचानने के लिए पहले फ़ोन अनलॉक करें।"
                } else {
                    "जी $bossLabel, बिना इंटरनेट काम करने वाला ALI Offline Eye कैमरा खोल रहा हूँ — बस किसी भी चीज़, लिखावट या QR की तरफ़ कैमरा रखें!"
                },
                spokenLanguage = AssistantLanguage.HINDI,
                actions = if (isDeviceLocked) listOf(DeviceAction(ActionType.SPEAK_ONLY)) else listOf(DeviceAction(ActionType.OPEN_OFFLINE_VISION)),
                suggestions = listOf("इंटरनेट ऑफ करो", "ताज़ा न्यूज़ सुनाओ", "गाना बजाओ")
            )
        }

        // 12c. Direct Voice Calling (works offline & when screen is off/locked)
        routeCallClause(clean, lower, isDeviceLocked, ownerName)?.let { return it }

        // 13. Direct open-app & open-settings commands
        val openActionWord = lower.contains("open") || lower.contains("ओपन") || lower.contains("खोल") ||
            lower.contains("kholo") || lower.contains("chalu") || lower.contains("चालू") || lower.contains("launch ")
        if (openActionWord) {
            val appTarget = when {
                lower.contains("youtube") || lower.contains("यूट्यूब") -> "YouTube"
                lower.contains("whatsapp") || lower.contains("व्हाट्सएप") || lower.contains("व्हाट्सऐप") -> "WhatsApp"
                lower.contains("instagram") || lower.contains("इंस्टाग्राम") -> "Instagram"
                lower.contains("facebook") || lower.contains("फेसबुक") -> "Facebook"
                lower.contains("chrome") || lower.contains("क्रोम") -> "Chrome"
                lower.contains("camera") || lower.contains("कैमरा") -> "Camera"
                lower.contains("spotify") -> "Spotify"
                lower.contains("maps") || lower.contains("मैप्स") -> "Maps"
                lower.contains("gmail") || lower.contains("जीमेल") -> "Gmail"
                lower.contains("settings") || lower.contains("setting") || lower.contains("सेटिंग") -> "Settings"
                lower.contains("calculator") || lower.contains("कैलकुलेटर") -> "Calculator"
                else -> null
            }
            if (appTarget != null) {
                val action = when (appTarget) {
                    "Camera" -> DeviceAction(ActionType.OPEN_CAMERA)
                    "Settings" -> {
                        val sub = when {
                            lower.contains("display") || lower.contains("डिस्प्ले") -> "display"
                            lower.contains("sound") || lower.contains("साउंड") -> "sound"
                            lower.contains("battery") || lower.contains("बैटरी") -> "battery"
                            else -> "main"
                        }
                        DeviceAction(ActionType.OPEN_SETTINGS, target = sub)
                    }
                    else -> DeviceAction(ActionType.OPEN_APP, target = appTarget)
                }
                val reply = if (isDeviceLocked) {
                    "बॉस, फ़ोन लॉक है — $appTarget खोलने के लिए कृपया अनलॉक करें।"
                } else {
                    "जी बॉस, $appTarget खोल रहा हूँ।"
                }
                return AliBrainResult(
                    replyText = reply,
                    spokenLanguage = AssistantLanguage.HINDI,
                    actions = listOf(action),
                    suggestions = listOf("Wi-Fi खोलो", "फ्लैशलाइट ऑन करो")
                )
            }
        }

        return null
    }

    internal fun routeCallClause(
        clean: String,
        lower: String,
        isDeviceLocked: Boolean,
        ownerName: String = ""
    ): AliBrainResult? {
        if (isExplanatoryOrOpenQuestion(lower) ||
            lower.contains("whatsapp") || lower.contains("व्हाट्सएप") || lower.contains("व्हाट्सऐप") ||
            lower.contains("callback") || lower.contains("call back") || lower.contains("missed call") ||
            lower.contains("कॉल लॉग") || lower.contains("call log") || lower.contains("history") ||
            lower.contains("रिकॉर्ड") || lower.contains("record") ||
            lower.contains("आया था") || lower.contains("किसका था") || lower.contains("फ्रॉड") ||
            lower.contains("spam") || lower.contains("स्पैम") || lower.contains("so called") ||
            lower.contains("so-called") || lower.contains("cold call") ||
            lower.contains("क्या कर सकते") || lower.contains("what can you do")
        ) {
            return null
        }

        val englishCallCommand =
            Regex("(?i)^(?:hey\\s+(?:ali|leon)|hi\\s+(?:ali|leon)|ok\\s+(?:ali|leon)|please|pls|kindly)?[,\\s]*(?:call|dial|ring|phone)\\b").containsMatchIn(lower) ||
                Regex("(?i)\\b(?:make|place|give)\\s+(?:a\\s+)?call\\b").containsMatchIn(lower) ||
                Regex("(?i)\\bcall\\s+(?:to\\s+)?(?:\\+?\\d{4,}|[a-z]+)\\b").containsMatchIn(lower) && !lower.contains("what") && !lower.contains("why") && !lower.contains("how")
        val hindiCallCommand =
            ((lower.contains("कॉल") || lower.contains("काल")) &&
                (lower.contains("लगा") || lower.contains("करो") || lower.contains("करना") || lower.contains("कर दो") || lower.contains("मिला") || lower.contains("डायल") || lower.contains("को ") || lower.contains("पर "))) ||
                ((lower.contains("फोन") || lower.contains("फ़ोन") || lower.contains("phone")) &&
                    (lower.contains("लगा") || lower.contains("mila") || lower.contains("मिला") || lower.contains("dial") ||
                        ((lower.contains("को ") || lower.contains("पर ")) && (lower.contains("करो") || lower.contains("कर दो") || lower.contains("करना")))))

        if (!englishCallCommand && !hindiCallCommand) return null

        // Never intercept "phone open karo" / "open phone app" or "phone settings"
        if ((lower.contains("setting") || lower.contains("सेटिंग") || lower.contains("खोलो") || lower.contains("open ")) &&
            !lower.contains("कॉल") && !Regex("(?i)\\bcall\\b").containsMatchIn(lower)
        ) {
            return null
        }

        var target = clean
            .replace(Regex("(?i)^(?:hey|hi|ok|hello|हे|हाय|ओके)\\s+(?:ali|अली)[,\\s]*"), "")
            .replace(Regex("(?i)\\b(?:please|pls|kindly|make\\s+a|place\\s+a|give\\s+a|do\\s+a|to|for|me|a|an|on|at|ko|par|pe|se|ka|ki|lagao|laga|karo|karna|kardo|kar\\s+do|mila|milao|phone|call|dial|ring|ali)\\b"), " ")
            .replace(Regex("(?:प्लीज|कृपया|जरा|ज़रा|एक\\s+बार|अली|को|पर|पे|से|का|की|कॉल|काल|फोन|फ़ोन|डायल|लगाओ|लगा|लगाना|लगा\\s+दो|करो|करना|कर\\s+दो|मिलाओ|मिला)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim(' ', ',', '.', '!', '?', '।', ':', '-', '"', '\'')

        // Also rescue bare 6+ digit phone number if any extra words clung to it
        val digitToken = Regex("(\\+?\\d[\\d\\s\\-]{5,15}\\d)").find(clean)?.groupValues?.get(1)
        if (target.isBlank() && digitToken != null) {
            target = digitToken.trim()
        }

        val bossLabel = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"
        if (target.isBlank()) {
            return AliBrainResult(
                replyText = "जी $bossLabel, किसको कॉल लगाना है? कृपया नाम या फ़ोन नंबर बोलिए।",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
                suggestions = listOf("मम्मी को कॉल लगाओ", "पापा को कॉल करो")
            )
        }

        val reply = "जी $bossLabel, $target को कॉल लगा रहा हूँ।"
        return AliBrainResult(
            replyText = reply,
            spokenLanguage = AssistantLanguage.HINDI,
            actions = listOf(
                DeviceAction(
                    type = ActionType.MAKE_CALL,
                    target = target,
                    requiresConfirmation = false,
                    confirmationReason = "$target को फ़ोन कॉल लगाएँ?"
                )
            ),
            suggestions = listOf("गाना बजाओ", "फ्लैशलाइट ऑन करो")
        )
    }

    private fun routeBrightnessClause(lower: String, telemetry: DeviceTelemetry): AliBrainResult? {
        val explicitBrightness = lower.contains("brightness") || lower.contains("ब्राइटनेस") ||
            lower.contains("रोशनी") || lower.contains("चमक") ||
            lower.contains("स्क्रीन लाइट") || lower.contains("screen light") ||
            lower.contains("डिस्प्ले लाइट")

        val hasAdjustWord = lower.contains("कम") || lower.contains("ज्यादा") || lower.contains("ज़्यादा") ||
            lower.contains("बढ़ा") || lower.contains("घटा") || lower.contains("बेसी") || lower.contains("बेस्ट") ||
            lower.contains("तेज") || lower.contains("धीम") || lower.contains("low") || lower.contains("dim") ||
            lower.contains("high") || lower.contains("up") || lower.contains("down") ||
            lower.contains("increase") || lower.contains("decrease") || lower.contains("full")

        val mentionsLightWithAdjust = (lower.contains("लाइट") || lower.contains("light")) &&
            hasAdjustWord &&
            !lower.contains("फ्लैश") && !lower.contains("flash") && !lower.contains("टॉर्च") && !lower.contains("torch")

        if (!explicitBrightness && !mentionsLightWithAdjust) return null

        val numberMatch = Regex("\\b(\\d{1,3})\\b").find(lower)?.groupValues?.get(1)?.toIntOrNull()
        val isDown = lower.contains("down") || lower.contains("कम") || lower.contains("घटा") ||
            lower.contains("धीम") || lower.contains("low") || lower.contains("dim") || lower.contains("decrease")
        val isUp = lower.contains("up") || lower.contains("बढ़ा") || lower.contains("ज्यादा") ||
            lower.contains("ज़्यादा") || lower.contains("बेसी") || lower.contains("तेज") ||
            lower.contains("high") || lower.contains("full") || lower.contains("increase")

        val payload = when {
            numberMatch != null -> numberMatch.coerceIn(5, 100).toString()
            isDown && !isUp -> "down"
            isUp && !isDown -> "up"
            isDown && isUp -> if (telemetry.brightnessPercent > 55) "down" else "up"
            else -> "60"
        }

        val reply = when (payload) {
            "down" -> "जी बॉस, स्क्रीन की ब्राइटनेस कम कर रहा हूँ।"
            "up" -> "जी बॉस, स्क्रीन की ब्राइटनेस बढ़ा रहा हूँ।"
            else -> "जी बॉस, स्क्रीन ब्राइटनेस $payload प्रतिशत कर रहा हूँ।"
        }
        return AliBrainResult(
            replyText = reply,
            spokenLanguage = AssistantLanguage.HINDI,
            actions = listOf(DeviceAction(ActionType.SET_BRIGHTNESS, payload = payload)),
            suggestions = listOf("ब्राइटनेस 80 करो", "ब्राइटनेस 25 करो", "फ्लैशलाइट ऑन करो")
        )
    }

    private fun routeFlashlightClause(lower: String): AliBrainResult? {
        val mentionsFlashHardware = lower.contains("flashlight") || lower.contains("flash light") ||
            lower.contains("torch") || lower.contains("फ्लैशलाइट") || lower.contains("फ्लैश लाइट") ||
            lower.contains("फ्लैश") || lower.contains("टॉर्च")

        val mentionsLightToggle = (lower.contains("लाइट") || lower.contains("light")) &&
            (lower.contains("जला") || lower.contains("बुझा") || lower.contains("ऑन") || lower.contains("ऑफ") ||
                lower.contains("ऑफ़") || lower.contains("ओपन") || lower.contains("बंद") || lower.contains("चालू") ||
                Regex("\\b(on|off|open|close)\\b").containsMatchIn(lower))

        if (!mentionsFlashHardware && !mentionsLightToggle) return null

        val turnOff = Regex("\\b(off|close|disable)\\b").containsMatchIn(lower) ||
            lower.contains("ऑफ") || lower.contains("ऑफ़") ||
            lower.contains("बंद") || lower.contains("band") || lower.contains("बुझा")
        val turnOn = Regex("\\b(on|open|enable|start)\\b").containsMatchIn(lower) ||
            lower.contains("ऑन") || lower.contains("ओपन") || lower.contains("खोल") ||
            lower.contains("चालू") || lower.contains("जला")

        val payload = when {
            turnOff -> "off"
            turnOn -> "on"
            else -> "toggle"
        }
        val reply = when (payload) {
            "off" -> "जी बॉस, फ्लैशलाइट बंद कर दी है।"
            "on" -> "जी बॉस, फ्लैशलाइट चालू कर दी है।"
            else -> "जी बॉस, फ्लैशलाइट टॉगल कर दी है।"
        }
        return AliBrainResult(
            replyText = reply,
            spokenLanguage = AssistantLanguage.HINDI,
            actions = listOf(DeviceAction(ActionType.TOGGLE_FLASHLIGHT, payload = payload)),
            suggestions = listOf(if (payload == "on") "फ्लैशलाइट बंद करो" else "फ्लैशलाइट ऑन करो", "गाना बजाओ")
        )
    }

    private fun routeMusicClause(
        clean: String,
        lower: String,
        lang: AssistantLanguage
    ): AliBrainResult? {
        if (isExplanatoryOrOpenQuestion(lower)) return null

        val mentionsMusic = lower.contains("music") || lower.contains("song") || lower.contains("songs") ||
            lower.contains("track") || lower.contains("gaana") || lower.contains("gana") ||
            lower.contains("गाना") || lower.contains("गाने") || lower.contains("म्यूजिक") ||
            lower.contains("म्यूज़िक") || lower.contains("संगीत") || lower.contains("lofi") ||
            lower.contains("lo-fi") || lower.contains("बजाओ") || lower.contains("bajao")

        if (!mentionsMusic) return null

        if (lower.contains("youtube") || lower.contains("यूट्यूब") || lower.contains("search") || lower.contains("सर्च")) {
            return null
        }

        val sanitizedStopCheck = lower
            .replace("स्क्रीन बंद", " ")
            .replace("स्क्रीन ऑफ", " ")
            .replace("स्क्रीन ऑफ़", " ")
            .replace("screen off", " ")
            .replace("screen band", " ")
            .replace("लॉक स्क्रीन", " ")
            .replace("lock screen", " ")

        val isPauseOrStop = sanitizedStopCheck.contains("pause") || sanitizedStopCheck.contains("stop") ||
            Regex("\\b(?:turn\\s+)?off\\b").containsMatchIn(sanitizedStopCheck) ||
            sanitizedStopCheck.contains("ऑफ") || sanitizedStopCheck.contains("ऑफ़") ||
            sanitizedStopCheck.contains("band") || sanitizedStopCheck.contains("बंद") ||
            sanitizedStopCheck.contains("रोक") || sanitizedStopCheck.contains("पॉज़") ||
            sanitizedStopCheck.contains("पॉज")
        val isNext = lower.contains("next") || lower.contains("skip") || lower.contains("अगला") ||
            lower.contains("change") || lower.contains("बदलो") || lower.contains("दूसरा")
        val isPrevious = lower.contains("previous") || lower.contains("prev") || lower.contains("पिछला")

        val wantsPlay = lower.contains("play") || lower.contains("प्ले") || lower.contains("bajao") ||
            lower.contains("chala") || lower.contains("बजा") || lower.contains("चला") ||
            lower.contains("लगा") || lower.contains("start") || lower.contains("resume") ||
            Regex("\\b(?:turn\\s+on|music\\s+on|on\\s+music)\\b").containsMatchIn(lower) || lower.contains("ऑन") ||
            lower == "music" || lower == "म्यूजिक" || lower == "म्यूज़िक" || lower == "गाना"

        return when {
            isPauseOrStop -> {
                val payload = if (sanitizedStopCheck.contains("stop") || sanitizedStopCheck.contains("बंद") || sanitizedStopCheck.contains("band")) "stop" else "pause"
                AliBrainResult(
                    replyText = "जी बॉस, म्यूजिक बंद कर रहा हूँ।",
                    spokenLanguage = AssistantLanguage.HINDI,
                    actions = listOf(DeviceAction(ActionType.PLAY_MUSIC, payload = payload)),
                    suggestions = listOf("गाना बजाओ", "अगला गाना लगाओ")
                )
            }
            isNext -> {
                AliBrainResult(
                    replyText = "जी बॉस, अगला म्यूजिक ट्रैक लगा रहा हूँ।",
                    spokenLanguage = AssistantLanguage.HINDI,
                    actions = listOf(DeviceAction(ActionType.PLAY_MUSIC, payload = "next")),
                    suggestions = listOf("पिछला गाना", "म्यूजिक बंद करो")
                )
            }
            isPrevious -> {
                AliBrainResult(
                    replyText = "जी बॉस, पिछला म्यूजिक ट्रैक लगा रहा हूँ।",
                    spokenLanguage = AssistantLanguage.HINDI,
                    actions = listOf(DeviceAction(ActionType.PLAY_MUSIC, payload = "previous")),
                    suggestions = listOf("अगला गाना लगाओ", "म्यूजिक बंद करो")
                )
            }
            wantsPlay -> {
                AliBrainResult(
                    replyText = "जी बॉस, लॉक-स्क्रीन सेफ बैकग्राउंड म्यूजिक चला रहा हूँ। स्क्रीन बंद होने पर भी यह चलता रहेगा!",
                    spokenLanguage = AssistantLanguage.HINDI,
                    actions = listOf(DeviceAction(ActionType.PLAY_MUSIC, target = clean, payload = "play")),
                    suggestions = listOf("अगला गाना लगाओ", "म्यूजिक बंद करो", "Volume 70 करो")
                )
            }
            else -> null
        }
    }

    internal fun routeSocialMediaClause(
        clean: String,
        lower: String,
        isDeviceLocked: Boolean,
        ownerName: String = ""
    ): AliBrainResult? {
        val mentionsInstagram = lower.contains("instagram") || lower.contains("इंस्टाग्राम") ||
            Regex("\\binsta\\b").containsMatchIn(lower) || lower.contains("इंस्टा")
        val mentionsFacebook = lower.contains("facebook") || lower.contains("फेसबुक") ||
            Regex("\\bfb\\b").containsMatchIn(lower) || lower.contains("एफबी")
        val mentionsWhatsApp = lower.contains("whatsapp") || lower.contains("व्हाट्सएप") ||
            lower.contains("व्हाट्सऐप")
        val mentionsSocialStudio = lower.contains("social media") || lower.contains("सोशल मीडिया") ||
            lower.contains("social poster") || lower.contains("auto post") || lower.contains("autopost")

        val hasStoryWord = lower.contains("story") || lower.contains("स्टोरी") ||
            lower.contains("status") || lower.contains("स्टेटस")
        val hasVideoPostWord = lower.contains("reel") || lower.contains("रील") ||
            lower.contains("video post") || lower.contains("वीडियो पोस्ट") ||
            ((lower.contains("video") || lower.contains("वीडियो")) &&
                (lower.contains("post") || lower.contains("upload") || lower.contains("share") ||
                    lower.contains("पोस्ट") || lower.contains("अपलोड") || lower.contains("शेयर") ||
                    lower.contains("डाल") || lower.contains("लगा") || lower.contains("dal") || lower.contains("lagao")))
        val hasPostActionWord = hasStoryWord || hasVideoPostWord ||
            lower.contains("पोस्ट") || lower.contains("अपलोड") ||
            Regex("\\b(post|upload)\\b").containsMatchIn(lower)

        val anyPlatform = mentionsInstagram || mentionsFacebook || mentionsWhatsApp
        if (!mentionsSocialStudio && !(anyPlatform && hasPostActionWord) && !(hasStoryWord && (lower.contains("डाल") || lower.contains("लगा") || lower.contains("post") || lower.contains("upload")))) {
            return null
        }

        // Ignore plain YouTube search or WhatsApp text message queries without story/video/status
        if (lower.contains("youtube") || lower.contains("यूट्यूब")) return null
        if (mentionsWhatsApp && !mentionsInstagram && !mentionsFacebook && !hasStoryWord && !hasVideoPostWord &&
            (lower.contains("message") || lower.contains("मैसेज") || lower.contains("कॉल") || lower.contains("call"))
        ) {
            return null
        }

        val platforms = buildList {
            if (mentionsInstagram) add(SocialPlatform.INSTAGRAM)
            if (mentionsFacebook) add(SocialPlatform.FACEBOOK)
            if (mentionsWhatsApp) add(SocialPlatform.WHATSAPP)
        }.ifEmpty { SocialPlatform.entries }

        val postType = if (hasVideoPostWord && !hasStoryWord) {
            SocialPostType.VIDEO_POST
        } else {
            SocialPostType.STORY
        }

        val captionHint = Regex("(?i)(?:caption|कैप्शन)\\s*[:\\-]?\\s*(.+)$")
            .find(clean)?.groupValues?.getOrNull(1)?.trim().orEmpty()

        val (target, payload) = SocialMediaEngine.encodeSocialSpec(platforms, postType, captionHint)
        val platformNames = platforms.joinToString(", ") { it.hindiName }
        val bossLabel = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"

        if (isDeviceLocked) {
            return AliBrainResult(
                replyText = "$bossLabel, फ़ोन लॉक है — $platformNames पर ${postType.hindiLabel} डालने के लिए कृपया फ़ोन अनलॉक करें।",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.SOCIAL_AUTO_POST, target = target, payload = payload)),
                suggestions = listOf("बैटरी बताओ", "गाना बजाओ")
            )
        }

        return AliBrainResult(
            replyText = "जी $bossLabel, $platformNames पर ${postType.hindiLabel} अपने आप पोस्ट करने के लिए ALI Social Auto-Poster खोल रहा हूँ — बस वीडियो/फोटो चुनिए!",
            spokenLanguage = AssistantLanguage.HINDI,
            actions = listOf(DeviceAction(ActionType.SOCIAL_AUTO_POST, target = target, payload = payload)),
            suggestions = listOf("इंस्टाग्राम पर वीडियो पोस्ट करो", "व्हाट्सएप स्टेटस डालो")
        )
    }

    internal fun routeLifeCompassClause(
        clean: String,
        lower: String,
        isDeviceLocked: Boolean,
        ownerName: String = ""
    ): AliBrainResult? {
        val asksCompass = lower.contains("life compass") ||
            lower.contains("sahi raah") ||
            lower.contains("sahi rasta") ||
            lower.contains("सही राह") ||
            lower.contains("सही रास्ता") ||
            lower.contains("इंसान की तरह सोच") ||
            lower.contains("इंसान के जैसे सोच") ||
            lower.contains("अपने से सोच") ||
            lower.contains("सोच समझकर बता") ||
            lower.contains("wise mentor") ||
            lower.contains("right path")

        if (!asksCompass) return null

        val bossLabel = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"
        val extractedDilemma = clean
            .replace(
                Regex("(?i)(?:life\\s+compass|sahi\\s+raah|sahi\\s+rasta|right\\s+path|wise\\s+mentor|सही\\s+राह\\s*(?:कम्पास)?|सही\\s+रास्ता|इंसान\\s+(?:की\\s+तरह|के\\s+जैसे)\\s+सोच(?:ने|कर|ो)?|अपने\\s+से\\s+सोच(?:\\s*समझकर)?|खोलो|खोलिए|दिखाओ|बताओ|open|show|kholo)[:\\-]?"),
                " "
            )
            .replace(Regex("\\s+"), " ")
            .trim(' ', ',', '.', '!', '?', '।')

        if (isDeviceLocked) {
            return AliBrainResult(
                replyText = "$bossLabel, फ़ोन लॉक है — सही राह कम्पास स्क्रीन खोलने के लिए अनलॉक करें। आप चाहें तो बोलकर पूछ सकते हैं, मैं अभी भी सोचकर सही राह बता सकता हूँ।",
                spokenLanguage = AssistantLanguage.HINDI,
                actions = listOf(DeviceAction(ActionType.OPEN_LIFE_COMPASS, target = extractedDilemma)),
                suggestions = listOf("बैटरी बताओ", "गाना बजाओ")
            )
        }

        val reply = if (extractedDilemma.length >= 6) {
            "जी $bossLabel, मैंने आपकी बात को इंसान की तरह गहराई से समझा है — चलिए सही राह कम्पास में इसका पूरा विश्लेषण और सबसे सही कदम देखते हैं।"
        } else {
            "जी $bossLabel, मैं अपनी पूरी समझ और विवेक से आपके हालात देखकर सही राह बताने के लिए तैयार हूँ — चलिए सही राह कम्पास खोलते हैं।"
        }
        return AliBrainResult(
            replyText = reply,
            spokenLanguage = AssistantLanguage.HINDI,
            actions = listOf(DeviceAction(ActionType.OPEN_LIFE_COMPASS, target = extractedDilemma)),
            suggestions = listOf("मेरे लिए सही रास्ता सोचो", "मेरी यादें बताओ")
        )
    }

    internal fun routeCallAssistantClause(
        @Suppress("UNUSED_PARAMETER") clean: String,
        lower: String,
        isDeviceLocked: Boolean,
        ownerName: String = ""
    ): AliBrainResult? {
        val mentionsIncomingOrReceive = lower.contains("रिसीव") ||
            lower.contains("receive") ||
            lower.contains("न उठा") ||
            lower.contains("ना उठा") ||
            lower.contains("नहीं उठा") ||
            lower.contains("not pick") ||
            lower.contains("unanswered") ||
            lower.contains("receptionist") ||
            lower.contains("रिसेप्शनिस्ट") ||
            lower.contains("auto answer") ||
            lower.contains("incoming call") ||
            ((lower.contains("कॉल") || lower.contains("call")) &&
                (lower.contains("बात कर") || lower.contains("बात करे") || lower.contains("उठा") ||
                    lower.contains("assistant") || lower.contains("screen") || lower.contains("ai handle")))

        if (!mentionsIncomingOrReceive) return null

        val bossLabel = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"
        val reply = if (isDeviceLocked) {
            "$bossLabel, फ़ोन लॉक है — AI Call Receptionist सेटिंग खोलने के लिए फ़ोन अनलॉक करें। चालू करने के बाद यह अनअटेंडेड कॉल्स पर अपने आप बात करेगा।"
        } else {
            "जी $bossLabel, ALI AI Call Receptionist खोल रहा हूँ — अब जब आप कोई कॉल रिसीव नहीं कर पाएँगे, तो मैं विनम्रता से कॉलर से बात करके पूरी रिपोर्ट सेव कर लूँगा!"
        }
        return AliBrainResult(
            replyText = reply,
            spokenLanguage = AssistantLanguage.HINDI,
            actions = listOf(DeviceAction(ActionType.OPEN_CALL_ASSISTANT)),
            suggestions = listOf("मेरी यादें बताओ", "सही राह कम्पास खोलो")
        )
    }

    internal fun routeLoginClause(
        lower: String,
        ownerName: String = ""
    ): AliBrainResult? {
        if (lower.contains("bank account") || lower.contains("बैंक अकाउंट")) return null
        val mentionsLogin = lower.contains("लॉगिन") ||
            lower.contains("लॉग इन") ||
            lower.contains("लॉग-इन") ||
            lower.contains("साइन इन") ||
            lower.contains("गूगल अकाउंट") ||
            lower.contains("अकाउंट खोल") ||
            lower.contains("अकाउंट लॉगिन") ||
            lower.contains("मेरा अकाउंट") ||
            Regex("\\b(login|log\\s+in|sign\\s+in|google\\s+account|open\\s+account|my\\s+account)\\b").containsMatchIn(lower)
        if (!mentionsLogin) return null

        val romanExplanatory = lower.contains("kya hota") ||
            lower.contains("kya hoti") ||
            lower.contains("kya hai") ||
            lower.contains("kaise hota") ||
            lower.contains("meaning") ||
            lower.contains("matlab") ||
            lower.contains("explain")
        val explanatoryLogin = (isExplanatoryOrOpenQuestion(lower) || romanExplanatory) &&
            !lower.contains("करो") &&
            !lower.contains("करें") &&
            !lower.contains("कर दो") &&
            !lower.contains("खोल") &&
            !Regex("\\b(open|start|show|launch|do|please|karo|kholo)\\b").containsMatchIn(lower)
        if (explanatoryLogin) return null

        val bossLabel = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"
        return AliBrainResult(
            replyText = "जी $bossLabel, ALI AI का Google Login और Account पेज खोल रहा हूँ।",
            spokenLanguage = AssistantLanguage.HINDI,
            actions = listOf(DeviceAction(ActionType.OPEN_LOGIN)),
            suggestions = listOf("क्लाउड सिंक करो", "मेरी यादें बताओ")
        )
    }
}
