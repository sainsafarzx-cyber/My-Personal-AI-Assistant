package com.example.ai

import com.example.data.ActionType
import com.example.data.AliBrainResult
import com.example.data.AssistantLanguage
import com.example.data.DeviceAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Free, zero-API-key public knowledge fallback powered by Hindi & English Wikipedia REST API.
 * Used only when Cloud AI (Firebase AI Logic) fails/is unconfigured on the device while internet is ON.
 */
object PublicKnowledgeFallback {

    private const val TIMEOUT_MS = 4_500

    private val encyclopedicQuestionPatterns = listOf(
        "who is", "who was", "who invented", "who discovered", "who built", "who founded",
        "what is", "what are", "where is", "when was", "capital of", "population of",
        "tell me about", "explain", "define", "definition of", "history of", "biography of",
        "कौन है", "कौन हैं", "कौन था", "कौन थे", "किसने बनवाया", "किसने बनाया", "किसने खोजा",
        "क्या है", "क्या होता है", "क्या होती है", "किसे कहते हैं", "कहाँ है", "कहाँ स्थित है",
        "कब हुआ", "राजधानी", "परिभाषा", "इतिहास", "के बारे में"
    )

    private val personalOrContextualMarkers = Regex(
        pattern = "(?i)(?:\\b(?:i|me|my|mine|you|your|yours|we|our|prev|previous|last|remember|told)\\b|मेरा|मेरी|मेरे|मैं|मैंने|मुझे|तुम|तुम्हारा|तुम्हारी|तुमने|आप|आपका|हम|पिछला|पिछली|अभी|याद\\s+रख)",
        option = RegexOption.IGNORE_CASE
    )

    fun isEncyclopedicFactualQuery(rawPrompt: String): Boolean {
        val clean = rawPrompt.trim()
        if (clean.length < 4) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (personalOrContextualMarkers.containsMatchIn(lower)) return false
        return encyclopedicQuestionPatterns.any { lower.contains(it) }
    }

    suspend fun tryLookupAnswer(
        rawPrompt: String,
        defaultLanguage: AssistantLanguage,
        ownerName: String = ""
    ): AliBrainResult? = withContext(Dispatchers.IO) {
        if (!isEncyclopedicFactualQuery(rawPrompt)) return@withContext null

        val searchTerm = extractSearchTopic(rawPrompt)
        if (searchTerm.length < 2) return@withContext null

        val detectedLang = AssistantLanguage.detectFromInput(rawPrompt, defaultLanguage)
        val primaryLang = when (detectedLang) {
            AssistantLanguage.ENGLISH -> "en"
            AssistantLanguage.URDU -> "ur"
            AssistantLanguage.BENGALI -> "bn"
            AssistantLanguage.HINDI, AssistantLanguage.HINGLISH -> "hi"
        }
        val secondaryLang = if (primaryLang == "en") "hi" else "en"

        val topicTokens = searchTerm
            .lowercase(Locale.ROOT)
            .split(Regex("\\s+"))
            .filter { it.length >= 3 }

        val answer = queryWikipediaExtract(searchTerm, primaryLang, topicTokens)
            ?: queryWikipediaExtract(searchTerm, secondaryLang, topicTokens)
            ?: return@withContext null

        val bossLabel = if (ownerName.isNotBlank()) "$ownerName बॉस" else "बॉस"
        val replyPrefix = when (answer.second) {
            "en" -> "Boss, "
            "ur" -> "جی ${ownerName.ifBlank { "باس" }}، "
            "bn" -> "জি ${ownerName.ifBlank { "বস" }}, "
            else -> "जी $bossLabel, "
        }
        val spokenLang = when (answer.second) {
            "en" -> AssistantLanguage.ENGLISH
            "ur" -> AssistantLanguage.URDU
            "bn" -> AssistantLanguage.BENGALI
            else -> AssistantLanguage.HINDI
        }

        val sourceLabel = when (answer.second) {
            "en" -> "Source: Wikipedia"
            "ur" -> "ماخذ: Wikipedia"
            "bn" -> "সূত্র: Wikipedia"
            else -> "स्रोत: Wikipedia"
        }

        AliBrainResult(
            replyText = "$replyPrefix${answer.first}\n\n$sourceLabel",
            spokenLanguage = spokenLang,
            actions = listOf(DeviceAction(ActionType.SPEAK_ONLY)),
            suggestions = emptyList()
        )
    }

    internal fun extractSearchTopic(rawPrompt: String): String {
        val cleaned = rawPrompt
            .trim()
            .replace(
                Regex("(?i)^(?:hey|hi|ok|hello|हे|हाय|सुनो|ali|अली|leon|लियोन)[,\\s]+"),
                ""
            )
            .replace(
                Regex("(?i)\\b(?:who\\s+is|who\\s+was|who\\s+invented|who\\s+discovered|who\\s+built|what\\s+is|what\\s+are|where\\s+is|when\\s+was|tell\\s+me\\s+about|explain|define|definition\\s+of|meaning\\s+of|history\\s+of|capital\\s+of)\\b"),
                " "
            )
            .replace(
                Regex("(?:कौन\\s+हैं|कौन\\s+है|कौन\\s+था|कौन\\s+थे|क्या\\s+हैं|क्या\\s+है|क्या\\s+होता\\s+है|क्या\\s+होती\\s+है|कहाँ\\s+हैं|कहाँ\\s+है|कहाँ\\s+स्थित\\s+है|कब\\s+हुआ|किसने\\s+बनवाया|किसने\\s+बनाया|किसने\\s+खोजा|के\\s+बारे\\s+में|का\\s+इतिहास|की\\s+परिभाषा|की\\s+राजधानी|बताइए|बताओ|सुनाओ|समझाओ|किसे\\s+कहते\\s+हैं)"),
                " "
            )
            .replace(Regex("[?？।!.,:;\"'()]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.take(80)
    }

    internal fun parseWikipediaExtractJson(
        jsonText: String,
        topicTokens: List<String> = emptyList()
    ): String? {
        if (jsonText.isBlank()) return null
        val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
        val query = root.optJSONObject("query") ?: return null
        val pages = query.optJSONObject("pages") ?: return null
        val keys = pages.keys()
        while (keys.hasNext()) {
            val pageKey = keys.next()
            val pageObj = pages.optJSONObject(pageKey) ?: continue
            val title = pageObj.optString("title", "").trim()
            val extract = pageObj.optString("extract", "")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (extract.length < 20) continue
            if (topicTokens.isNotEmpty()) {
                val haystack = "${title.lowercase(Locale.ROOT)} ${extract.lowercase(Locale.ROOT)}"
                val hasRelevantOverlap = topicTokens.any { token -> haystack.contains(token) }
                if (!hasRelevantOverlap) continue
            }
            return trimToConciseSummary(extract)
        }
        return null
    }

    private fun trimToConciseSummary(extract: String): String {
        if (extract.length <= 300) return extract
        val cut = extract.take(300)
        val lastPeriod = maxOf(cut.lastIndexOf('।'), cut.lastIndexOf('.'))
        return if (lastPeriod >= 80) cut.substring(0, lastPeriod + 1).trim() else "${cut.trim()}..."
    }

    private fun queryWikipediaExtract(
        topic: String,
        wikiLang: String,
        topicTokens: List<String>
    ): Pair<String, String>? {
        val encoded = URLEncoder.encode(topic, "UTF-8")
        val endpoint = "https://$wikiLang.wikipedia.org/w/api.php" +
            "?action=query&generator=search&gsrsearch=$encoded&gsrlimit=3" +
            "&prop=extracts&exintro=1&explaintext=1&exsentences=2&utf8=1&format=json"

        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Leon-AI-Assistant/1.0 (Android)")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val summary = parseWikipediaExtractJson(body, topicTokens) ?: return null
            summary to wikiLang.lowercase(Locale.ROOT)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
