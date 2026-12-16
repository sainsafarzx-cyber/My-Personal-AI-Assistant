package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AliAiBrain
import com.example.ai.CallReceptionistEngine
import com.example.ai.HumanWisdomEngine
import com.example.ai.LocalCommandRouter
import com.example.data.ActionType
import com.example.data.AssistantLanguage
import com.example.data.BossAvailabilityMode
import com.example.data.CallReceptionistConfig
import com.example.data.CallTranscriptTurn
import com.example.data.CapturedNotification
import com.example.data.DailyTask
import com.example.data.DeviceAction
import com.example.data.DeviceTelemetry
import androidx.room.Room
import com.example.data.LeonDatabase
import com.example.data.LeonRepository
import com.example.data.MemoryCategory
import com.example.data.MemoryItem
import com.example.media.LeonMusicEngine
import com.example.sensors.SixthSenseEngine
import com.example.service.CallReceptionistBridge
import com.example.service.LockScreenPolicy
import com.example.social.SocialAutoPosterBridge
import com.example.social.SocialMediaEngine
import com.example.social.SocialPlatform
import com.example.social.SocialPostJob
import com.example.social.SocialPostType
import com.example.social.StagedSocialMedia
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private val composeRule = createAndroidComposeRule<MainActivity>()

    private val authSetupRule = object : ExternalResource() {
        override fun before() {
            val ctx = ApplicationProvider.getApplicationContext<Context>()
            val app = com.google.firebase.FirebaseApp.getApps(ctx).firstOrNull()
                ?: com.google.firebase.FirebaseApp.initializeApp(ctx)
            if (app != null) {
                val userInfo = com.google.firebase.auth.internal.zzz(
                    "test_uid_rahul_01",
                    "google.com",
                    "Rahul Boss",
                    null,
                    "rahul.boss@example.com",
                    "+919876543210",
                    true,
                    null
                )
                val fakeUser = com.google.firebase.auth.internal.zzad(app, listOf(userInfo))
                val tokenClass = Class.forName("com.google.android.gms.internal.firebase-auth-api.zzaia")
                val tokenObj = tokenClass.getConstructor(
                    String::class.java,
                    String::class.java,
                    java.lang.Long::class.java,
                    String::class.java
                ).newInstance("test-refresh-token", "test-access-token", 3600L, "Bearer")
                fakeUser::class.java.getMethod("zza", tokenClass).invoke(fakeUser, tokenObj)
                com.google.firebase.auth.FirebaseAuth.getInstance(app).updateCurrentUser(fakeUser)
            }
        }

        override fun after() {
            runCatching {
                com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
            }
        }
    }

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(authSetupRule).around(composeRule)

    @Test
    fun `read app name and wake greeting from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("ALI AI", context.getString(R.string.app_name))
        assertEquals(
            "जी बॉस! बताइए, मैं आपकी क्या मदद कर सकता हूँ?",
            context.getString(R.string.default_greeting_hi)
        )
    }

    @Test
    fun `main activity launches and renders hud and navigation tabs`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ALI AI").assertIsDisplayed()
        composeRule.onNodeWithText("अली • ALI AI").assertDoesNotExist()
        composeRule.onNodeWithTag("hud_menu_button").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_settings_button").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_orb_button").assertIsDisplayed()
        composeRule.onNodeWithTag("command_input").assertIsDisplayed()
        composeRule.onNodeWithTag("card_quick_chat").assertIsDisplayed()
        composeRule.onNodeWithTag("card_quick_image").assertIsDisplayed()
        composeRule.onNodeWithTag("card_quick_write").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_hud").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_chat").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_center_orb").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_memory").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_security").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_always_ready_toggle").assertDoesNotExist()
        composeRule.onNodeWithTag("emergency_stop_button").assertDoesNotExist()
        composeRule.onNodeWithTag("hud_chat_corner_toggle").assertDoesNotExist()
        composeRule.onNodeWithTag("hud_internet_toggle").assertDoesNotExist()
        composeRule.onNodeWithTag("chat_drawer_panel").assertDoesNotExist()
        composeRule.onNodeWithTag("welcome_start_button").assertDoesNotExist()

        // Open Features sheet from top-left Menu button -> Control Deck
        composeRule.onNodeWithTag("hud_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Control Deck & Routines").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ALI AI CONTROL DECK").assertIsDisplayed()
        composeRule.onNodeWithText("SMARTPHONE CONTROLS").assertIsDisplayed()
        composeRule.onNodeWithTag("music_toggle_button").assertIsDisplayed()
        composeRule.onNodeWithTag("music_next_button").assertIsDisplayed()
        composeRule.onNodeWithTag("internet_toggle_button").assertIsDisplayed()

        // Navigate back Home, open Features sheet -> Sixth Sense Radar
        composeRule.onNodeWithTag("nav_hud").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sixth Sense Radar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sixth_sense_title").assertIsDisplayed()
        composeRule.onNodeWithTag("sixth_sense_scan_button").assertIsDisplayed()
        composeRule.onNodeWithTag("sixth_sense_list").performScrollToIndex(4)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("morse_transmit_button").assertIsDisplayed()

        // Open Chat screen from bottom pill navigation
        composeRule.onNodeWithTag("nav_chat").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ALI AI Chat").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_input_field").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_send_button").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_voice_talk_button").assertIsDisplayed()

        // Open History (Memory Vault) tab
        composeRule.onNodeWithTag("nav_memory").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ALI MEMORY & FOREVER IDENTITY").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_identity_card").assertIsDisplayed()
        composeRule.onNodeWithTag("save_owner_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("memory_bottom_control_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_internet_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_chat_corner_toggle").assertIsDisplayed()

        // Toggle relocated chat drawer open & closed inside MemoryScreen
        composeRule.onNodeWithTag("hud_chat_corner_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_drawer_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_chat_corner_toggle").assertIsDisplayed()

        composeRule.onNodeWithTag("hud_chat_corner_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_drawer_panel").assertDoesNotExist()

        composeRule.onNodeWithTag("memory_list").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("always_ready_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("lock_screen_mode_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("lock_screen_briefing_button").assertIsDisplayed()

        // Open Settings (Security Vault) tab
        composeRule.onNodeWithTag("nav_security").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("SECURITY & PERMISSIONS VAULT").assertIsDisplayed()
        composeRule.onNodeWithText("Zero-Bypass Security Guarantee").assertIsDisplayed()
        composeRule.onNodeWithText("Halt All").assertIsDisplayed()
    }

    @Test
    fun `submitting Hey Ali hides message on home screen and renders it in Chat`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("command_input").performTextInput("Hey Ali")
        composeRule.onNodeWithTag("send_command_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("जी बॉस! बताइए, मैं आपकी क्या मदद कर सकता हूँ?")
            .assertDoesNotExist()

        composeRule.onNodeWithTag("nav_chat").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("जी बॉस! बताइए, मैं आपकी क्या मदद कर सकता हूँ?")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("जी बॉस! बताइए, मैं आपकी क्या मदद कर सकता हूँ?")
            .assertIsDisplayed()
    }

    @Test
    fun `ali structured parser handles null fields and enforces sensitive action confirmation`() {
        val brain = AliAiBrain()
        val raw = """
            ```json
            {
              "replyText": "जी बॉस, राहुल को WhatsApp मैसेज भेजने के लिए कन्फर्म करें।",
              "spokenLanguage": "hi",
              "actions": [
                {
                  "type": "SEND_WHATSAPP",
                  "target": "Rahul",
                  "payload": "Namaste!",
                  "requiresConfirmation": false,
                  "confirmationReason": null
                },
                {
                  "type": "TOGGLE_FLASHLIGHT",
                  "target": null,
                  "payload": "on",
                  "requiresConfirmation": false
                }
              ],
              "memoryProposal": null,
              "suggestions": ["Flashlight off करो", null]
            }
            ```
        """.trimIndent()

        val result = brain.parseStructuredResult(raw, AssistantLanguage.HINDI)
        assertEquals(AssistantLanguage.HINDI, result.spokenLanguage)
        assertEquals(2, result.actions.size)
        assertEquals(ActionType.SEND_WHATSAPP, result.actions[0].type)
        assertTrue(result.actions[0].requiresConfirmation)
        assertEquals("", result.actions[0].confirmationReason)
        assertEquals("", result.actions[1].target)
        assertEquals("on", result.actions[1].payload)
        assertNull(result.memoryProposal)
        assertEquals(listOf("Flashlight off करो"), result.suggestions)
    }

    @Test
    fun `ali error classifier preserves nested cause chain and error type`() {
        val dnsError = RuntimeException(
            "Request failed",
            java.net.UnknownHostException("Unable to resolve host firebasevertexai.googleapis.com")
        )
        val dnsDesc = AliAiBrain.describeError(dnsError)
        assertTrue(dnsDesc.contains("Internet / DNS unavailable"))
        assertTrue(dnsDesc.contains("Unable to resolve host"))

        val appCheckError = RuntimeException("HTTP 403 App Check token rejected")
        val appCheckDesc = AliAiBrain.describeError(appCheckError)
        assertTrue(appCheckDesc.contains("403"))
    }

    @Test
    fun `lock screen policy allows safe hands-free actions and gates sensitive ones`() {
        assertTrue(
            LockScreenPolicy.evaluate(DeviceAction(ActionType.SPEAK_ONLY), isDeviceLocked = true).allowed
        )
        assertTrue(
            LockScreenPolicy.evaluate(DeviceAction(ActionType.TOGGLE_FLASHLIGHT, payload = "on"), isDeviceLocked = true).allowed
        )
        assertTrue(
            LockScreenPolicy.evaluate(DeviceAction(ActionType.SET_VOLUME, payload = "70"), isDeviceLocked = true).allowed
        )
        assertTrue(
            LockScreenPolicy.evaluate(DeviceAction(ActionType.READ_NOTIFICATIONS), isDeviceLocked = true).allowed
        )
        assertTrue(
            LockScreenPolicy.evaluate(DeviceAction(ActionType.CREATE_TASK, target = "Drink water"), isDeviceLocked = true).allowed
        )
        assertTrue(
            LockScreenPolicy.evaluate(
                DeviceAction(ActionType.SET_BRIGHTNESS, payload = "50"),
                isDeviceLocked = true,
                canWriteSettings = true
            ).allowed
        )
        assertFalse(
            LockScreenPolicy.evaluate(
                DeviceAction(ActionType.SET_BRIGHTNESS, payload = "50"),
                isDeviceLocked = true,
                canWriteSettings = false
            ).allowed
        )

        val callDecisionAllowed = LockScreenPolicy.evaluate(
            DeviceAction(ActionType.MAKE_CALL, target = "Mom", requiresConfirmation = false),
            isDeviceLocked = true,
            allowLockScreenCalls = true
        )
        assertTrue(callDecisionAllowed.allowed)

        val callDecisionBlocked = LockScreenPolicy.evaluate(
            DeviceAction(ActionType.MAKE_CALL, target = "Mom", requiresConfirmation = true),
            isDeviceLocked = true,
            allowLockScreenCalls = false
        )
        assertFalse(callDecisionBlocked.allowed)
        assertTrue(callDecisionBlocked.reasonHindi.contains("बंद"))

        val whatsappDecision = LockScreenPolicy.evaluate(
            DeviceAction(ActionType.SEND_WHATSAPP, target = "Rahul", payload = "Hi", requiresConfirmation = true),
            isDeviceLocked = true
        )
        assertFalse(whatsappDecision.allowed)

        // When unlocked, all actions are permitted through lock screen guard
        assertTrue(
            LockScreenPolicy.evaluate(
                DeviceAction(ActionType.MAKE_CALL, target = "Mom", requiresConfirmation = true),
                isDeviceLocked = false
            ).allowed
        )
    }

    @Test
    fun `lock screen briefing summarizes battery notifications and pending tasks`() {
        val briefing = LockScreenPolicy.buildLockScreenBriefing(
            telemetry = DeviceTelemetry(batteryPercent = 82, charging = false),
            notifications = listOf(
                CapturedNotification(
                    key = "n1",
                    appName = "WhatsApp",
                    packageName = "com.whatsapp",
                    title = "Aman",
                    content = "Meeting 5 baje hai",
                    timestampMillis = 1000L
                )
            ),
            tasks = listOf(
                DailyTask(id = 1L, title = "Call client", completed = false),
                DailyTask(id = 2L, title = "Done task", completed = true)
            ),
            isDeviceLocked = true
        )
        assertTrue(briefing.contains("82"))
        assertTrue(briefing.contains("WhatsApp"))
        assertTrue(briefing.contains("1 पेंडिंग टास्क"))
        assertTrue(briefing.contains("Call client"))
    }

    @Test
    fun `lock screen policy allows music playback and background timers while locked`() {
        assertTrue(
            LockScreenPolicy.evaluate(
                DeviceAction(ActionType.PLAY_MUSIC, payload = "play"),
                isDeviceLocked = true
            ).allowed
        )
        assertTrue(
            LockScreenPolicy.evaluate(
                DeviceAction(ActionType.SET_TIMER, target = "Focus", payload = "300"),
                isDeviceLocked = true
            ).allowed
        )
        assertTrue(
            LockScreenPolicy.evaluate(
                DeviceAction(ActionType.LOCK_SCREEN_BRIEFING),
                isDeviceLocked = true
            ).allowed
        )
    }

    @Test
    fun `local command router handles music torch compound commands and offline fallbacks instantly`() {
        val telemetry = DeviceTelemetry(batteryPercent = 76, charging = true)

        val playMusic = LocalCommandRouter.tryFastPath(
            rawPrompt = "गाना बजाओ",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = true
        )
        assertEquals(ActionType.PLAY_MUSIC, playMusic?.actions?.firstOrNull()?.type)
        assertEquals("play", playMusic?.actions?.firstOrNull()?.payload)

        val pauseMusic = LocalCommandRouter.tryFastPath(
            rawPrompt = "Pause music",
            defaultLanguage = AssistantLanguage.ENGLISH,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = true
        )
        assertEquals(ActionType.PLAY_MUSIC, pauseMusic?.actions?.firstOrNull()?.type)
        assertEquals("pause", pauseMusic?.actions?.firstOrNull()?.payload)

        val compound = LocalCommandRouter.tryFastPath(
            rawPrompt = "Flashlight on करो और YouTube खोलो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(2, compound?.actions?.size)
        assertEquals(ActionType.TOGGLE_FLASHLIGHT, compound?.actions?.get(0)?.type)
        assertEquals(ActionType.OPEN_APP, compound?.actions?.get(1)?.type)

        val timer = LocalCommandRouter.tryFastPath(
            rawPrompt = "5 मिनट का टाइमर लगाओ",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = true
        )
        assertEquals(ActionType.SET_TIMER, timer?.actions?.firstOrNull()?.type)
        assertEquals("300", timer?.actions?.firstOrNull()?.payload)

        val offlineYt = LocalCommandRouter.tryFallback(
            rawPrompt = "YouTube पर अली सॉन्ग सर्च करो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.YOUTUBE_SEARCH, offlineYt?.actions?.firstOrNull()?.type)

        // General open-ended Q&A should still defer to ALI AI cloud brain
        val generalQuestion = LocalCommandRouter.tryFastPath(
            rawPrompt = "भारत का इतिहास संक्षेप में समझाओ",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertNull(generalQuestion)
    }

    @Test
    fun `leon music engine toggles playback and switches tracks cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LeonMusicEngine.setTtsSpeaking(true)
        val startMsg = LeonMusicEngine.handleAction(context, "calm", "play")
        LeonMusicEngine.setTtsSpeaking(false)
        assertTrue(LeonMusicEngine.isPlaying())
        assertTrue(startMsg.contains("Playing"))

        val nextMsg = LeonMusicEngine.handleAction(context, "", "next")
        assertTrue(LeonMusicEngine.isPlaying())
        assertTrue(nextMsg.contains("Switched"))

        val stopMsg = LeonMusicEngine.handleAction(context, "", "stop")
        assertFalse(LeonMusicEngine.isPlaying())
        assertTrue(stopMsg.contains("stopped"))
    }

    @Test
    fun `local command router handles Hindi flashlight wifi settings brightness and screen off music`() {
        val telemetry = DeviceTelemetry(
            batteryPercent = 80,
            brightnessPercent = 50,
            writeSettingsGranted = true
        )

        val torchOn = LocalCommandRouter.tryFastPath(
            rawPrompt = "फ्लैशलाइट ऑन करो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.TOGGLE_FLASHLIGHT, torchOn?.actions?.firstOrNull()?.type)
        assertEquals("on", torchOn?.actions?.firstOrNull()?.payload)

        val torchOpenSpaced = LocalCommandRouter.tryFastPath(
            rawPrompt = "फ्लैश लाइट ओपन करो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.TOGGLE_FLASHLIGHT, torchOpenSpaced?.actions?.firstOrNull()?.type)
        assertEquals("on", torchOpenSpaced?.actions?.firstOrNull()?.payload)

        val torchOff = LocalCommandRouter.tryFastPath(
            rawPrompt = "फ्लैशलाइट बंद करो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.TOGGLE_FLASHLIGHT, torchOff?.actions?.firstOrNull()?.type)
        assertEquals("off", torchOff?.actions?.firstOrNull()?.payload)

        val wifiInSettings = LocalCommandRouter.tryFastPath(
            rawPrompt = "सेटिंग में वाई-फाई खोलो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.OPEN_WIFI_PANEL, wifiInSettings?.actions?.firstOrNull()?.type)

        val wifiSpaced = LocalCommandRouter.tryFastPath(
            rawPrompt = "वाई फाई ओपन करो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.OPEN_WIFI_PANEL, wifiSpaced?.actions?.firstOrNull()?.type)

        val brightnessDown = LocalCommandRouter.tryFastPath(
            rawPrompt = "लाइट कम करो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.SET_BRIGHTNESS, brightnessDown?.actions?.firstOrNull()?.type)
        assertEquals("down", brightnessDown?.actions?.firstOrNull()?.payload)

        val brightnessUp = LocalCommandRouter.tryFastPath(
            rawPrompt = "लाइट ज्यादा करो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.SET_BRIGHTNESS, brightnessUp?.actions?.firstOrNull()?.type)
        assertEquals("up", brightnessUp?.actions?.firstOrNull()?.payload)

        val screenOffMusic = LocalCommandRouter.tryFastPath(
            rawPrompt = "स्क्रीन बंद होने के बाद म्यूजिक प्ले करो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = true
        )
        assertEquals(ActionType.PLAY_MUSIC, screenOffMusic?.actions?.firstOrNull()?.type)
        assertEquals("play", screenOffMusic?.actions?.firstOrNull()?.payload)

        // Neural Sixth Sense commands
        val morseCmd = LocalCommandRouter.tryFastPath(
            rawPrompt = "फ्लैशलाइट से SOS मॉर्स कोड भेजो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.OPTICAL_MORSE, morseCmd?.actions?.firstOrNull()?.type)
        assertEquals("SOS", morseCmd?.actions?.firstOrNull()?.target)

        val airGestureCmd = LocalCommandRouter.tryFastPath(
            rawPrompt = "एयर जेस्चर ऑन करो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.TOGGLE_AIR_GESTURES, airGestureCmd?.actions?.firstOrNull()?.type)
        assertEquals("on", airGestureCmd?.actions?.firstOrNull()?.payload)

        val envScanCmd = LocalCommandRouter.tryFastPath(
            rawPrompt = "आसपास स्कैन करो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.ANALYZE_ENVIRONMENT, envScanCmd?.actions?.firstOrNull()?.type)
    }

    @Test
    fun `optical morse encoder encodes ITU patterns accurately`() {
        assertEquals("··· ——— ···", SixthSenseEngine.encodeToMorse("SOS"))
        assertEquals("·—·· · ——— —· / ·— ··", SixthSenseEngine.encodeToMorse("LEON AI"))
    }

    @Test
    fun `local command router handles one-tell forever memory and owner creator identity even when locked`() {
        val telemetry = DeviceTelemetry(batteryPercent = 90)

        // 1. Tell owner name + download instruction once -> SET_OWNER_IDENTITY
        val setOwner = LocalCommandRouter.tryFastPath(
            rawPrompt = "मेरा नाम राहुल है, कोई ऐप डाउनलोड करे तो मेरा ही नाम बताना",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = true
        )
        assertNotNull(setOwner)
        assertEquals(ActionType.SET_OWNER_IDENTITY, setOwner?.actions?.firstOrNull()?.type)
        assertEquals("राहुल", setOwner?.actions?.firstOrNull()?.target)
        assertTrue(setOwner!!.replyText.contains("राहुल"))
        assertTrue(
            LockScreenPolicy.evaluate(setOwner.actions.first(), isDeviceLocked = true).allowed
        )

        // 2. Ask who created the app / whose name is shown on download
        val askCreator = LocalCommandRouter.tryFastPath(
            rawPrompt = "तुमको किसने बनाया और कोई ऐप डाउनलोड करे तो किसका नाम बताओगे?",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = true,
            ownerName = "राहुल"
        )
        assertNotNull(askCreator)
        assertTrue(askCreator!!.replyText.contains("राहुल"))

        // 3. One-tell permanent memory save & lock-screen safety
        val saveFact = LocalCommandRouter.tryFastPath(
            rawPrompt = "हमेशा याद रखो मेरी बाइक का नंबर UP32AB1234 है",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = true,
            ownerName = "राहुल"
        )
        assertNotNull(saveFact)
        val saveAction = saveFact!!.actions.first()
        assertEquals(ActionType.SAVE_MEMORY, saveAction.type)
        assertTrue(saveAction.payload.contains("UP32AB1234"))
        assertTrue(LockScreenPolicy.evaluate(saveAction, isDeviceLocked = true).allowed)

        // 4. Offline memory recall
        val savedMemories = listOf(
            MemoryItem(
                id = 1L,
                memoryKey = "मेरी बाइक का नंबर",
                memoryValue = "मेरी बाइक का नंबर UP32AB1234 है",
                category = MemoryCategory.CONTACT.wireValue,
                isPermanent = true
            )
        )
        val recallAll = LocalCommandRouter.tryFastPath(
            rawPrompt = "मेरी यादें बताओ",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = true,
            ownerName = "राहुल",
            memories = savedMemories
        )
        assertNotNull(recallAll)
        assertTrue(recallAll!!.replyText.contains("UP32AB1234"))

        val recallTopic = LocalCommandRouter.tryFallback(
            rawPrompt = "मेरी बाइक का नंबर क्या है?",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = true,
            ownerName = "राहुल",
            memories = savedMemories
        )
        assertNotNull(recallTopic)
        assertTrue(recallTopic!!.replyText.contains("UP32AB1234"))

        // 5. Personalized wake greeting uses saved owner name
        val ownerGreet = LocalCommandRouter.tryFastPath(
            rawPrompt = "Hey Ali",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = true,
            ownerName = "राहुल"
        )
        assertTrue(ownerGreet!!.replyText.contains("राहुल बॉस"))
    }

    @Test
    fun `repository upserts permanent memories and persists owner identity without duplicates`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LeonDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = LeonRepository(db, null)
            repo.ensureDefaultPreferences()

            val ownerRes = repo.setOwnerIdentity("अली मालिक", "Built with Love")
            assertTrue(ownerRes.isSuccess)
            assertEquals("अली मालिक", repo.getPreferencesOnce().ownerName)
            assertEquals("Built with Love", repo.getPreferencesOnce().creatorTagline)

            // Updating owner identity should update existing Owner & App Creator memory row, not duplicate
            repo.setOwnerIdentity("अली बॉस", "Creator Edition")
            val firstSave = repo.saveMemory("WiFi Password", "Leon@2026", MemoryCategory.FACT, isPermanent = true)
            assertTrue(firstSave.isSuccess)
            val secondSave = repo.saveMemory("wifi password", "Leon@2027", MemoryCategory.FACT, isPermanent = true)
            assertTrue(secondSave.isSuccess)

            val allMemories = repo.getMemoriesOnce()
            val ownerRows = allMemories.filter { it.memoryKey == LeonRepository.OWNER_IDENTITY_MEMORY_KEY }
            val wifiRows = allMemories.filter { it.memoryKey.equals("wifi password", ignoreCase = true) }

            assertEquals(1, ownerRows.size)
            assertTrue(ownerRows.first().memoryValue.contains("अली बॉस"))
            assertEquals(1, wifiRows.size)
            assertEquals("Leon@2027", wifiRows.first().memoryValue)
            assertTrue(wifiRows.first().isPermanent)
        } finally {
            db.close()
        }
    }

    @Test
    fun `notification icon resource is valid drawable and offline intro works immediately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val iconDrawable = androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_leon_notification)
        assertNotNull(iconDrawable)

        val intro = LocalCommandRouter.tryFastPath(
            rawPrompt = "तुम कौन हो और क्या कर सकते हो?",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = DeviceTelemetry(batteryPercent = 85),
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false,
            ownerName = "अली"
        )
        assertNotNull(intro)
        assertTrue(intro!!.replyText.contains("ALI AI"))
        assertTrue(intro.replyText.contains("अली"))
    }

    @Test
    fun `live news engine parses rss xml and builds hindi spoken digest`() {
        val sampleXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <title>Top stories - Google News</title>
                <item>
                  <title>भारत ने जीता शानदार क्रिकेट मैच - Amar Ujala</title>
                  <link>https://news.example.com/cricket</link>
                  <pubDate>Fri, 20 Nov 2026 06:00:00 GMT</pubDate>
                  <source url="https://www.amarujala.com">Amar Ujala</source>
                </item>
                <item>
                  <title>AI टेक्नोलॉजी में नया रिकॉर्ड - Dainik Bhaskar</title>
                  <link>https://news.example.com/ai</link>
                  <pubDate>Fri, 20 Nov 2026 05:15:00 GMT</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val parsed = com.example.news.LiveNewsEngine.parseRssXml(sampleXml.byteInputStream())
        assertEquals(2, parsed.size)
        assertEquals("भारत ने जीता शानदार क्रिकेट मैच", parsed[0].title)
        assertEquals("Amar Ujala", parsed[0].source)
        assertEquals("https://news.example.com/cricket", parsed[0].link)
        assertEquals("Dainik Bhaskar", parsed[1].source)

        val digest = com.example.news.LiveNewsEngine.buildSpokenDigest(
            articles = parsed,
            category = com.example.news.NewsCategory.TOP,
            ownerName = "राहुल"
        )
        assertTrue(digest.contains("राहुल बॉस"))
        assertTrue(digest.contains("खबर 1"))
        assertTrue(digest.contains("भारत ने जीता"))
    }

    @Test
    fun `leon speaker romanizes hindi cleanly for english fallback tts and routes news math date locally`() {
        val romanized = com.example.audio.LeonSpeaker.romanizeDevanagariForEnglishTts("जी बॉस! फ्लैशलाइट चालू है।")
        assertTrue(romanized.contains("Boss"))
        assertTrue(romanized.contains("Flashlight"))
        assertFalse(com.example.audio.LeonSpeaker.containsDevanagari(romanized))

        val telemetry = DeviceTelemetry(batteryPercent = 88)

        val topNews = LocalCommandRouter.tryFastPath(
            rawPrompt = "ताज़ा न्यूज़ सुनाओ",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = true
        )
        assertEquals(ActionType.FETCH_NEWS, topNews?.actions?.firstOrNull()?.type)
        assertEquals("top", topNews?.actions?.firstOrNull()?.target)
        assertTrue(LockScreenPolicy.evaluate(topNews!!.actions.first(), isDeviceLocked = true).allowed)

        val techNews = LocalCommandRouter.tryFastPath(
            rawPrompt = "tech news",
            defaultLanguage = AssistantLanguage.ENGLISH,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.FETCH_NEWS, techNews?.actions?.firstOrNull()?.type)
        assertEquals("tech", techNews?.actions?.firstOrNull()?.target)

        val mathRes = LocalCommandRouter.tryFastPath(
            rawPrompt = "25 + 15",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertTrue(mathRes!!.replyText.contains("40"))

        val dateRes = LocalCommandRouter.tryFastPath(
            rawPrompt = "आज की तारीख क्या है?",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertNotNull(dateRes)
        assertEquals(ActionType.SPEAK_ONLY, dateRes?.actions?.firstOrNull()?.type)
    }

    @Test
    fun `hud voice toggle and live news hub navigation work cleanly without blocking`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_memory").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_voice_toggle").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_internet_toggle").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("hud_news_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("news_screen_title").assertIsDisplayed()
        composeRule.onNodeWithTag("news_read_aloud_button").assertIsDisplayed()
        composeRule.onNodeWithTag("news_refresh_button").assertIsDisplayed()
        composeRule.onNodeWithTag("news_back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("memory_bottom_control_bar").assertIsDisplayed()
    }

    @Test
    fun `local command router routes internet and mobile data on off commands accurately`() {
        val telemetry = DeviceTelemetry(batteryPercent = 85, internetConnected = true)

        val netOff = LocalCommandRouter.tryFastPath(
            rawPrompt = "इंटरनेट ऑफ करो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.TOGGLE_INTERNET, netOff?.actions?.firstOrNull()?.type)
        assertEquals("off", netOff?.actions?.firstOrNull()?.payload)

        val netOn = LocalCommandRouter.tryFastPath(
            rawPrompt = "internet on karo",
            defaultLanguage = AssistantLanguage.HINGLISH,
            telemetry = telemetry.copy(internetConnected = false),
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.TOGGLE_INTERNET, netOn?.actions?.firstOrNull()?.type)
        assertEquals("on", netOn?.actions?.firstOrNull()?.payload)
    }

    @Test
    fun `leon speaker builds media stream params and coordinates foreground mic bridge safely`() {
        val params = com.example.audio.LeonSpeaker.buildSpeakParams()
        assertEquals(
            android.media.AudioManager.STREAM_MUSIC,
            params.getInt(android.speech.tts.TextToSpeech.Engine.KEY_PARAM_STREAM)
        )
        assertEquals(
            1.0f,
            params.getFloat(android.speech.tts.TextToSpeech.Engine.KEY_PARAM_VOLUME),
            0.01f
        )

        val cleaned = com.example.audio.LeonSpeaker.cleanForSpeech("**जी बॉस!** #समाचार तैयार हैं।")
        assertFalse(cleaned.contains("*"))
        assertFalse(cleaned.contains("#"))
        assertTrue(cleaned.contains("जी बॉस!"))

        com.example.service.VoiceServiceBridge.setForegroundMicActive(true)
        assertTrue(com.example.service.VoiceServiceBridge.foregroundMicActive.value)
        com.example.service.VoiceServiceBridge.setForegroundMicActive(false)
        assertFalse(com.example.service.VoiceServiceBridge.foregroundMicActive.value)
    }

    @Test
    fun `offline vision interpreter recognizes objects reads text understands context and routes camera command`() {
        val analysis = com.example.vision.OfflineVisionInterpreter.interpret(
            rawLabels = listOf("Laptop" to 0.92f, "Book" to 0.81f),
            recognizedText = "MRP ₹499 Study Guide",
            rawBarcodes = listOf("upi://pay?pa=shop@upi&pn=BookStore"),
            frameWidth = 1080,
            frameHeight = 1920
        )
        assertEquals(2, analysis.labels.size)
        assertEquals("लैपटॉप", analysis.labels[0].hindiName)
        assertTrue(analysis.summaryHindi.contains("लैपटॉप"))
        assertTrue(analysis.summaryHindi.contains("UPI"))
        assertTrue(analysis.contextualInsightHindi.contains("प्राइस टैग"))
        val spoken = analysis.buildSpokenSummary("राहुल")
        assertTrue(spoken.contains("राहुल बॉस"))

        val visionRoute = LocalCommandRouter.tryFastPath(
            rawPrompt = "कैमरा से देखकर चीज पहचानो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = DeviceTelemetry(batteryPercent = 85),
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.OPEN_OFFLINE_VISION, visionRoute?.actions?.firstOrNull()?.type)
    }

    @Test
    fun `hud eye ai button opens offline vision screen and navigates back cleanly`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_memory").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_offline_vision_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("vision_screen_title").assertIsDisplayed()
        composeRule.onNodeWithTag("vision_speak_button").assertIsDisplayed()
        composeRule.onNodeWithTag("vision_back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("memory_bottom_control_bar").assertIsDisplayed()
    }

    @Test
    fun `voice calling works offline and while locked with hindi transliteration and memory contact lookup`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val telemetry = DeviceTelemetry(batteryPercent = 82)

        val hindiCall = LocalCommandRouter.tryFastPath(
            rawPrompt = "मम्मी को कॉल लगाओ",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = true
        )
        assertEquals(ActionType.MAKE_CALL, hindiCall?.actions?.firstOrNull()?.type)
        assertEquals("मम्मी", hindiCall?.actions?.firstOrNull()?.target)
        assertFalse(hindiCall!!.actions.first().requiresConfirmation)

        val numberCall = LocalCommandRouter.tryFastPath(
            rawPrompt = "9876543210 पर कॉल करो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = true
        )
        assertEquals(ActionType.MAKE_CALL, numberCall?.actions?.firstOrNull()?.type)
        assertEquals("9876543210", numberCall?.actions?.firstOrNull()?.target)

        val englishCall = LocalCommandRouter.tryFastPath(
            rawPrompt = "Call Rahul",
            defaultLanguage = AssistantLanguage.ENGLISH,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = true
        )
        assertEquals(ActionType.MAKE_CALL, englishCall?.actions?.firstOrNull()?.type)
        assertEquals("Rahul", englishCall?.actions?.firstOrNull()?.target)

        assertTrue(
            LockScreenPolicy.evaluate(
                action = DeviceAction(ActionType.MAKE_CALL, target = "मम्मी"),
                isDeviceLocked = true,
                allowLockScreenCalls = true
            ).allowed
        )
        assertFalse(
            LockScreenPolicy.evaluate(
                action = DeviceAction(ActionType.MAKE_CALL, target = "मम्मी"),
                isDeviceLocked = true,
                allowLockScreenCalls = false
            ).allowed
        )
        assertFalse(
            LockScreenPolicy.evaluate(
                action = DeviceAction(ActionType.SEND_WHATSAPP, target = "मम्मी", payload = "hi"),
                isDeviceLocked = true,
                allowLockScreenCalls = true
            ).allowed
        )

        val executor = com.example.automation.LeonActionExecutor(context)
        assertEquals("rahul", executor.transliterateDevanagari("राहुल"))
        assertEquals("9876543210", executor.resolvePhoneNumber("९८७६५४३२१०"))

        val contactMemories = listOf(
            MemoryItem(
                id = 10L,
                memoryKey = "Mom number",
                memoryValue = "Mom ka number 9123456789 hai",
                category = MemoryCategory.CONTACT.wireValue,
                isPermanent = true
            )
        )
        assertEquals("9123456789", executor.resolvePhoneNumber("मम्मी", contactMemories))

        // Without CALL_PHONE permission in background, returns clear Hindi guidance instead of crashing
        val outcome = executor.makeCall("9123456789", allowBackgroundDirectOnly = true)
        assertFalse(outcome.success)
        assertTrue(outcome.logMessage.contains("Direct Calling"))
    }

    @Test
    fun `social auto-poster routes hindi commands manages multi-app queue and stays lock-safe`() {
        val telemetry = DeviceTelemetry()

        val allStory = LocalCommandRouter.tryFastPath(
            rawPrompt = "इंस्टाग्राम फेसबुक व्हाट्सएप पर स्टोरी डालो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList()
        )
        assertEquals(ActionType.SOCIAL_AUTO_POST, allStory?.actions?.firstOrNull()?.type)
        val (storyPlatforms, storyType, _) = SocialMediaEngine.parseSocialSpec(
            allStory?.actions?.firstOrNull()?.target.orEmpty(),
            allStory?.actions?.firstOrNull()?.payload.orEmpty()
        )
        assertEquals(
            listOf(SocialPlatform.INSTAGRAM, SocialPlatform.FACEBOOK, SocialPlatform.WHATSAPP),
            storyPlatforms
        )
        assertEquals(SocialPostType.STORY, storyType)

        val reelCmd = LocalCommandRouter.tryFastPath(
            rawPrompt = "Instagram aur Facebook par video post karo",
            defaultLanguage = AssistantLanguage.HINGLISH,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList()
        )
        assertEquals(ActionType.SOCIAL_AUTO_POST, reelCmd?.actions?.firstOrNull()?.type)
        val (reelPlatforms, reelType, _) = SocialMediaEngine.parseSocialSpec(
            reelCmd?.actions?.firstOrNull()?.target.orEmpty(),
            reelCmd?.actions?.firstOrNull()?.payload.orEmpty()
        )
        assertEquals(listOf(SocialPlatform.INSTAGRAM, SocialPlatform.FACEBOOK), reelPlatforms)
        assertEquals(SocialPostType.VIDEO_POST, reelType)

        // Lock-screen policy blocks social posting when phone is locked
        val lockDecision = LockScreenPolicy.evaluate(
            action = DeviceAction(ActionType.SOCIAL_AUTO_POST),
            isDeviceLocked = true
        )
        assertFalse(lockDecision.allowed)
        assertTrue(lockDecision.reasonHindi.contains("अनलॉक"))

        // Queue bridge progression: Instagram -> Facebook -> Done
        SocialAutoPosterBridge.clearJob()
        val dummyMedia = StagedSocialMedia(
            uri = android.net.Uri.parse("content://com.example.fileprovider/social_media/demo.mp4"),
            mimeType = "video/mp4",
            displayName = "demo.mp4",
            isVideo = true,
            sizeBytes = 2048L
        )
        val job = SocialPostJob(
            id = "job-1",
            platforms = listOf(SocialPlatform.INSTAGRAM, SocialPlatform.FACEBOOK),
            postType = SocialPostType.STORY,
            caption = "Boss update",
            autoTapEnabled = true,
            media = dummyMedia
        )
        SocialAutoPosterBridge.armJob(job)
        assertNotNull(SocialAutoPosterBridge.isStepArmedForPackage("com.instagram.android"))
        assertNull(SocialAutoPosterBridge.isStepArmedForPackage("com.facebook.katana"))

        SocialAutoPosterBridge.markCurrentStepAutoPublished(SocialPlatform.INSTAGRAM, "Shared Story")
        assertEquals(SocialPlatform.FACEBOOK, SocialAutoPosterBridge.activeJob.value?.currentPlatform)
        assertNotNull(SocialAutoPosterBridge.isStepArmedForPackage("com.facebook.katana"))

        SocialAutoPosterBridge.markCurrentStepAutoPublished(SocialPlatform.FACEBOOK, "Shared FB Story")
        assertNull(SocialAutoPosterBridge.activeJob.value)
        SocialAutoPosterBridge.clearJob()
    }

    @Test
    fun `hud social button opens social auto-poster studio generates caption and navigates back`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_memory").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_social_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("social_screen_title").assertIsDisplayed()
        composeRule.onNodeWithTag("social_platform_instagram").assertIsDisplayed()
        composeRule.onNodeWithTag("social_platform_facebook").assertIsDisplayed()
        composeRule.onNodeWithTag("social_platform_whatsapp").assertIsDisplayed()

        // Toggle Video / Reel Post mode
        composeRule.onNodeWithTag("social_type_video_post").performClick()
        composeRule.waitForIdle()

        // Scroll to Pick Video button (item 3) and AI Caption card (item 4)
        composeRule.onNodeWithTag("social_list").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("social_pick_video_button").assertIsDisplayed()

        composeRule.onNodeWithTag("social_list").performScrollToIndex(4)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("social_ai_caption_button").assertIsDisplayed()
        composeRule.onNodeWithTag("social_caption_input").performTextInput("Morning ride")
        composeRule.waitForIdle()

        // Scroll back up to header and navigate back to Memory
        composeRule.onNodeWithTag("social_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("social_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("memory_bottom_control_bar").assertIsDisplayed()
    }

    @Test
    fun `human wisdom engine thinks proactively and parses reflection metadata accurately`() {
        val telemetry = DeviceTelemetry(batteryPercent = 82)
        val pendingTasks = listOf(
            DailyTask(id = 1L, title = "Finish project report", priority = "high", completed = false),
            DailyTask(id = 2L, title = "Review notes", priority = "medium", completed = false)
        )

        // Late-night well-being guidance
        val nightGuidance = HumanWisdomEngine.buildProactiveGuidance(
            ownerName = "अली",
            tasks = pendingTasks,
            memories = emptyList(),
            notifications = emptyList(),
            telemetry = telemetry,
            hourOfDay = 23
        )
        assertEquals("Care & Rest", nightGuidance.toneBadge)
        assertTrue(nightGuidance.headline.contains("अली बॉस"))
        assertTrue(nightGuidance.rightPathNudge.contains("नींद"))

        // High-priority task focus guidance during daytime
        val dayFocusGuidance = HumanWisdomEngine.buildProactiveGuidance(
            ownerName = "अली",
            tasks = pendingTasks,
            memories = emptyList(),
            notifications = emptyList(),
            telemetry = telemetry,
            hourOfDay = 14
        )
        assertEquals("Deep Focus", dayFocusGuidance.toneBadge)
        assertTrue(dayFocusGuidance.rightPathNudge.contains("Finish project report"))

        // Low-battery mindful pause guidance
        val lowBattGuidance = HumanWisdomEngine.buildProactiveGuidance(
            ownerName = "अली",
            tasks = emptyList(),
            memories = emptyList(),
            notifications = emptyList(),
            telemetry = DeviceTelemetry(batteryPercent = 12, charging = false),
            hourOfDay = 15
        )
        assertEquals("Mindful Pause", lowBattGuidance.toneBadge)

        // Dilemma analysis for anger/impulse
        val angerAnalysis = HumanWisdomEngine.analyzeUserSituationOffline(
            query = "मुझे बहुत गुस्सा आ रहा है क्या करूँ",
            ownerName = "अली",
            tasks = pendingTasks,
            memories = emptyList(),
            language = AssistantLanguage.HINDI
        )
        assertTrue(angerAnalysis.rightPathDecision.contains("सही राह"))
        assertEquals(3, angerAnalysis.actionableSteps.size)
        assertFalse(angerAnalysis.fromCloudAi)

        // AliAiBrain structured parser extracts human reflection fields
        val brain = AliAiBrain()
        val parsedWithReflection = brain.parseStructuredResult(
            """
            {
              "replyText": "बॉस, अभी शांत होकर सोचना सही रहेगा।",
              "spokenLanguage": "hi",
              "emotionalTone": "Empathetic Mentor",
              "innerThought": "मैं आपकी थकान और उलझन समझ रहा हूँ।",
              "rightPathAdvice": "सही राह: आज रात आराम करें और कल सुबह तय करें।",
              "actions": [{"type": "SPEAK_ONLY", "target": "", "payload": "", "requiresConfirmation": false}]
            }
            """.trimIndent(),
            AssistantLanguage.HINDI
        )
        assertEquals("Empathetic Mentor", parsedWithReflection.emotionalTone)
        assertTrue(parsedWithReflection.innerThought.contains("उलझन"))
        assertTrue(parsedWithReflection.rightPathAdvice.contains("सही राह"))

        // LocalCommandRouter routes Sahi Raah & Human Thinking requests cleanly
        val compassRoute = LocalCommandRouter.tryFastPath(
            rawPrompt = "इंसान के जैसे सोचो और सही राह बताओ",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = pendingTasks,
            isDeviceLocked = false
        )
        assertEquals(ActionType.OPEN_LIFE_COMPASS, compassRoute?.actions?.firstOrNull()?.type)

        // LockScreenPolicy requires unlock before opening full Life Compass UI
        assertFalse(
            LockScreenPolicy.evaluate(
                DeviceAction(ActionType.OPEN_LIFE_COMPASS),
                isDeviceLocked = true
            ).allowed
        )
        assertTrue(
            LockScreenPolicy.evaluate(
                DeviceAction(ActionType.OPEN_LIFE_COMPASS),
                isDeviceLocked = false
            ).allowed
        )
    }

    @Test
    fun `hud compass button opens life compass analyzes dilemma adds task step and returns`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_memory").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_compass_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("compass_screen_title").assertIsDisplayed()
        composeRule.onNodeWithTag("compass_proactive_card").assertIsDisplayed()

        // Scroll to dilemma input card (Item 2), enter a dilemma, and trigger deliberation
        composeRule.onNodeWithTag("compass_list").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("compass_input").performTextInput("मुझे अभी बहुत गुस्सा आ रहा है, क्या करूँ?")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("compass_analyze_button").performClick()

        composeRule.waitUntil(timeoutMillis = 25_000) {
            composeRule.onAllNodesWithText("सही राह (THE RIGHT PATH)")
                .fetchSemanticsNodes()
                .isNotEmpty() ||
                composeRule.onAllNodesWithText("Right Path", substring = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
        }

        // Scroll to result card (Item 3) and add the first actionable step to Daily Tasks
        composeRule.onNodeWithTag("compass_list").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("compass_result_card").assertIsDisplayed()
        composeRule.onNodeWithTag("compass_add_task_0").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Scroll back to header (Item 0) and return to Memory
        composeRule.onNodeWithTag("compass_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("compass_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("memory_bottom_control_bar").assertIsDisplayed()
    }

    @Test
    fun `call receptionist engine handles multi-turn hindi urgent otp refusal and routes commands`() {
        val config = CallReceptionistConfig(
            enabled = true,
            autoAnswerDelaySeconds = 10,
            availabilityMode = BossAvailabilityMode.MEETING
        )
        val greeting = CallReceptionistEngine.buildInitialGreeting(
            ownerName = "अली",
            callerDisplay = "राहुल",
            config = config,
            language = AssistantLanguage.HINDI
        )
        assertTrue(greeting.contains("ALI AI"))
        assertTrue(greeting.contains("अली"))
        assertTrue(greeting.contains("मीटिंग"))

        val turn1 = CallReceptionistEngine.generateOfflineTurn(
            callerDisplay = "अज्ञात कॉलर",
            callerUtterance = "मैं राहुल बोल रहा हूँ, कल सुबह 10 बजे मीटिंग के लिए कॉल किया है",
            priorTurns = listOf(CallTranscriptTurn("ALI AI", greeting)),
            ownerName = "अली",
            config = config,
            language = AssistantLanguage.HINDI
        )
        assertEquals("राहुल", turn1.capturedCallerName)
        assertTrue(turn1.capturedPurpose.contains("मीटिंग"))
        assertEquals("MEDIUM", turn1.urgency)
        assertFalse(turn1.shouldEscalateToBoss)

        val urgentTurn = CallReceptionistEngine.generateOfflineTurn(
            callerDisplay = "अज्ञात कॉलर",
            callerUtterance = "यह बहुत अर्जेंट है, अस्पताल के बाहर हूँ तुरंत बात करनी है",
            priorTurns = emptyList(),
            ownerName = "अली",
            config = config,
            language = AssistantLanguage.HINDI
        )
        assertEquals("HIGH", urgentTurn.urgency)
        assertTrue(urgentTurn.shouldEscalateToBoss)

        val otpTurn = CallReceptionistEngine.generateOfflineTurn(
            callerDisplay = "Unknown",
            callerUtterance = "अपना OTP कोड बताइए वेरिफिकेशन के लिए",
            priorTurns = emptyList(),
            ownerName = "अली",
            config = config,
            language = AssistantLanguage.HINDI
        )
        assertTrue(otpTurn.shouldEndCall)
        assertFalse(otpTurn.shouldEscalateToBoss)

        // Voice / text command routing
        val routed = LocalCommandRouter.tryFastPath(
            rawPrompt = "जैसे कोई कॉल आता है और मैं रिसीव नहीं कर पा रहा हूं तो ai उससे बात करे",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = DeviceTelemetry(),
            notifications = emptyList(),
            tasks = emptyList()
        )
        assertEquals(ActionType.OPEN_CALL_ASSISTANT, routed?.actions?.firstOrNull()?.type)

        // Bridge state lifecycle: countdown cancelled when Boss picks up
        CallReceptionistBridge.beginRingingCountdown("राहुल", "+919999999999", 10)
        assertEquals("RINGING_COUNTDOWN", CallReceptionistBridge.state.value.activeCallState)
        CallReceptionistBridge.cancelCountdownBossAnswered()
        assertEquals("IDLE", CallReceptionistBridge.state.value.activeCallState)
    }

    @Test
    fun `hud call assistant button opens call receptionist simulates unanswered call and saves report`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_memory").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_call_assistant_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("call_screen_title").assertIsDisplayed()
        composeRule.onNodeWithTag("call_enabled_switch").performClick()
        composeRule.waitForIdle()

        // Scroll to Live Test & Simulator card (Item 4)
        composeRule.onNodeWithTag("call_assistant_list").performScrollToIndex(4)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_simulate_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("call_sim_input").performTextInput("मैं राहुल बोल रहा हूँ, कल मीटिंग है")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_sim_send_button").performClick()

        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithText("राहुल", substring = true)
                .fetchSemanticsNodes().size >= 2 ||
                CallReceptionistBridge.state.value.activeTurns.size >= 3
        }

        composeRule.onNodeWithTag("call_sim_end_button").performClick()
        composeRule.waitForIdle()

        // Scroll to saved record (Item 6) and add callback task
        composeRule.onNodeWithTag("call_assistant_list").performScrollToIndex(6)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_record_0").assertIsDisplayed()
        composeRule.onNodeWithTag("call_save_task_0").performClick()
        composeRule.waitForIdle()

        // Scroll back to header (Item 0) and navigate back to Memory
        composeRule.onNodeWithTag("call_assistant_list").performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("call_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("memory_bottom_control_bar").assertIsDisplayed()
    }

    @Test
    fun `voice offline routes and firebase error classification avoid false internet errors`() {
        val appCtx = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(com.example.core.hasBundledGoogleServicesConfig(appCtx))
        assertTrue(com.example.core.ensureFirebaseAndAppCheckInitialized(appCtx))

        val firebaseMissing = IllegalStateException("Default FirebaseApp is not initialized in this process com.aistudio.leonjarvis.xkmqzp")
        assertTrue(AliAiBrain.isConfigOrPermissionIssue(firebaseMissing))
        val describedMissing = AliAiBrain.describeError(firebaseMissing)
        assertTrue(describedMissing.contains("google-services.json"))
        assertFalse(describedMissing.contains("Internet / DNS unavailable"))

        val genericNotInitErr = IllegalStateException("Session token not initialized yet")
        assertFalse(AliAiBrain.isConfigOrPermissionIssue(genericNotInitErr))
        val describedGenericInit = AliAiBrain.describeError(genericNotInitErr)
        assertFalse(describedGenericInit.contains("google-services.json"))
        assertTrue(describedGenericInit.contains("Session token not initialized yet"))

        val offlineHostErr = java.net.UnknownHostException("Unable to resolve host generativelanguage.googleapis.com")
        assertFalse(AliAiBrain.isConfigOrPermissionIssue(offlineHostErr))
        assertTrue(AliAiBrain.describeError(offlineHostErr).contains("Internet / DNS unavailable"))

        val connectedTelemetry = DeviceTelemetry(internetConnected = true, wifiConnected = true)
        val timeRes = LocalCommandRouter.tryFastPath(
            rawPrompt = "टाइम बताओ",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = connectedTelemetry,
            notifications = emptyList(),
            tasks = emptyList()
        )
        assertTrue(timeRes?.replyText?.contains("समय") == true)

        val netCheckRes = LocalCommandRouter.tryFastPath(
            rawPrompt = "इंटरनेट चल रहा है क्या",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = connectedTelemetry,
            notifications = emptyList(),
            tasks = emptyList()
        )
        assertTrue(netCheckRes?.replyText?.contains("Wi-Fi इंटरनेट चालू है") == true)

        val casualGreet = LocalCommandRouter.tryFallback(
            rawPrompt = "आवाज़ आ रही है क्या",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = connectedTelemetry,
            notifications = emptyList(),
            tasks = emptyList()
        )
        assertTrue(casualGreet?.replyText?.contains("साफ़ आ रही है") == true)

        val capabilityFeminine = LocalCommandRouter.tryFastPath(
            rawPrompt = "तुम क्या-क्या कर सकती हो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = connectedTelemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            ownerName = "अली"
        )
        assertTrue(capabilityFeminine?.replyText?.contains("ALI AI") == true)
        assertTrue(capabilityFeminine?.replyText?.contains("अली") == true)

        assertEquals(
            "ताजमहल",
            com.example.ai.PublicKnowledgeFallback.extractSearchTopic("ताजमहल कहाँ है बताओ?")
        )
        val parsedWiki = com.example.ai.PublicKnowledgeFallback.parseWikipediaExtractJson(
            """{"query":{"pages":{"123":{"title":"ताजमहल","extract":"ताजमहल भारत के आगरा शहर में स्थित एक विश्व धरोहर मक़बरा है।"}}}}"""
        )
        assertTrue(parsedWiki?.contains("आगरा") == true)
    }

    @Test
    fun continuousVoiceConversationStaysActiveUntilStopped() {
        com.example.service.VoiceServiceBridge.setRunning(false)
        com.example.service.VoiceServiceBridge.setForegroundMicActive(false)
        com.example.service.VoiceServiceBridge.setOrbState(com.example.service.VoiceOrbState.ACTIVE_LISTENING)
        com.example.service.VoiceServiceBridge.setContinuousConversationActive(true)
        assertTrue(com.example.service.VoiceServiceBridge.continuousConversationActive.value)
        assertEquals(
            com.example.service.VoiceOrbState.ACTIVE_LISTENING,
            com.example.service.VoiceServiceBridge.orbState.value
        )

        // Submitting Hindi stop command turns off continuous conversation and resets Orb state
        composeRule.onNodeWithTag("command_input").performTextInput("स्टॉप")
        composeRule.onNodeWithTag("send_command_button").performClick()
        composeRule.waitForIdle()

        assertFalse(com.example.service.VoiceServiceBridge.continuousConversationActive.value)
        assertEquals(
            com.example.service.VoiceOrbState.IDLE,
            com.example.service.VoiceServiceBridge.orbState.value
        )
    }

    @Test
    fun oneTimePermissionsAndPersistentServiceSurviveSwipeUntilStopped() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // One-time batch permission list covers all runtime features in one ask
        val corePerms = com.example.core.LeonRuntimePrefs.coreRuntimePermissions()
        assertTrue(corePerms.contains(android.Manifest.permission.RECORD_AUDIO))
        assertTrue(corePerms.contains(android.Manifest.permission.CALL_PHONE))
        assertTrue(corePerms.contains(android.Manifest.permission.READ_CONTACTS))
        assertTrue(corePerms.contains(android.Manifest.permission.CAMERA))

        com.example.core.LeonRuntimePrefs.setOneTimePermissionsAsked(context, true)
        assertTrue(com.example.core.LeonRuntimePrefs.isOneTimePermissionsAsked(context))

        // Persist active Always-Ready + Continuous state for task swipe / null-intent START_STICKY recovery
        com.example.core.LeonRuntimePrefs.setAlwaysReadyActive(context, true)
        com.example.core.LeonRuntimePrefs.setContinuousModeActive(context, true)
        assertTrue(com.example.core.LeonRuntimePrefs.isAlwaysReadyActive(context))
        assertTrue(com.example.core.LeonRuntimePrefs.isContinuousModeActive(context))

        // Direct voice call executes without asking Confirm/Cancel popup repeatedly even when unlocked
        val unlockedCall = LocalCommandRouter.tryFastPath(
            rawPrompt = "पापा को कॉल लगाओ",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = DeviceTelemetry(batteryPercent = 85),
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals(ActionType.MAKE_CALL, unlockedCall?.actions?.firstOrNull()?.type)
        assertFalse(unlockedCall!!.actions.first().requiresConfirmation)

        // Explicit stopVoiceOnly clears persistent recovery flags
        com.example.service.LeonVoiceService.stopVoiceOnly(context)
        assertFalse(com.example.core.LeonRuntimePrefs.isAlwaysReadyActive(context))
        assertFalse(com.example.core.LeonRuntimePrefs.isContinuousModeActive(context))
    }

    @Test
    fun `companion small talk responds warmly to kaisi ho and kya kar rahi ho`() {
        val telemetry = DeviceTelemetry(batteryPercent = 82)

        val howAreYou = LocalCommandRouter.tryFastPath(
            rawPrompt = "ही लिया कैसी हो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertNotNull(howAreYou)
        assertTrue(howAreYou!!.replyText.contains("मैं ठीक हूँ"))
        assertTrue(howAreYou.replyText.contains("बस आप बताइए"))

        val whatDoing = LocalCommandRouter.tryFastPath(
            rawPrompt = "तुम क्या कर रही हो",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertNotNull(whatDoing)
        assertTrue(whatDoing!!.replyText.contains("मैं आपका इंतज़ार कर रही थी"))

        val userFine = LocalCommandRouter.tryFastPath(
            rawPrompt = "मैं भी ठीक हूँ",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertNotNull(userFine)
        assertTrue(userFine!!.replyText.contains("अच्छा लगा"))
    }

    @Test
    fun `sweet fresh girl voice prefers female hindi and english voices and tunes pitch`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val hiIn = java.util.Locale.forLanguageTag("hi-IN")
        val enIn = java.util.Locale.forLanguageTag("en-IN")

        val hiMaleFirst = com.example.audio.LeonSpeaker.VoiceDescriptor(
            name = "hi-in-x-hid-local",
            locale = hiIn,
            isNetworkRequired = false,
            quality = android.speech.tts.Voice.QUALITY_VERY_HIGH
        )
        val hiFemaleSecond = com.example.audio.LeonSpeaker.VoiceDescriptor(
            name = "hi-in-x-hia-local",
            locale = hiIn,
            isNetworkRequired = false,
            quality = android.speech.tts.Voice.QUALITY_HIGH
        )
        val chosenHindi = com.example.audio.LeonSpeaker.selectBestFemaleVoiceDescriptor(
            listOf(hiMaleFirst, hiFemaleSecond),
            hiIn
        )
        assertEquals("hi-in-x-hia-local", chosenHindi?.name)
        assertTrue(
            com.example.audio.LeonSpeaker.isConfirmedFemaleVoice(
                chosenHindi!!.name,
                chosenHindi.features
            )
        )

        val enMale = com.example.audio.LeonSpeaker.VoiceDescriptor(
            name = "en-in-x-end-local",
            locale = enIn,
            isNetworkRequired = false,
            quality = android.speech.tts.Voice.QUALITY_VERY_HIGH
        )
        val enFemale = com.example.audio.LeonSpeaker.VoiceDescriptor(
            name = "en-in-x-ena-local",
            locale = enIn,
            isNetworkRequired = false,
            quality = android.speech.tts.Voice.QUALITY_HIGH
        )
        val chosenEn = com.example.audio.LeonSpeaker.selectBestFemaleVoiceDescriptor(
            listOf(enMale, enFemale),
            enIn
        )
        assertEquals("en-in-x-ena-local", chosenEn?.name)

        // Natural un-shifted pitch (1.0f) and smooth conversational pacing (0.96x) prevent robotic timbre
        val defaultPitch = com.example.core.LeonRuntimePrefs.getVoicePitch(context)
        assertEquals(1.0f, defaultPitch, 0.01f)
        assertEquals(
            1.0f,
            com.example.audio.LeonSpeaker.resolveEffectivePitch(defaultPitch, confirmedFemaleVoice = true),
            0.01f
        )
        assertEquals(
            1.0f,
            com.example.audio.LeonSpeaker.resolveEffectivePitch(defaultPitch, confirmedFemaleVoice = false),
            0.01f
        )
        assertEquals(
            0.96f,
            com.example.audio.LeonSpeaker.resolveEffectiveSpeechRate(1.0f),
            0.01f
        )
    }

    @Test
    fun `mlkit acceleration storage pre-init creates directory and analytics file idempotently`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val accelDir = java.io.File(context.filesDir, "com.google.mlkit.acceleration")
        val storageFile = java.io.File(
            accelDir,
            "com.google.perception.acceleration_analytics_storage_v2."
        )
        accelDir.deleteRecursively()

        com.example.vision.OfflineCameraVisionAnalyzer.ensureMlKitAccelerationStorageReady(context)
        assertTrue(accelDir.isDirectory)
        assertTrue(storageFile.exists())

        // Calling again must preserve existing file contents without overwriting
        storageFile.writeBytes(byteArrayOf(0x08, 0x01))
        com.example.vision.OfflineCameraVisionAnalyzer.ensureMlKitAccelerationStorageReady(context)
        assertEquals(2, storageFile.readBytes().size)
    }

    @Test
    fun `silent speech audio gate suppresses mic chimes and restores cleanly before speech`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.audio.SilentSpeechAudioGate.resetForTest()
        assertFalse(com.example.audio.SilentSpeechAudioGate.isCurrentlyMuting())

        com.example.audio.SilentSpeechAudioGate.suppressMicStartBeep(context)
        assertTrue(com.example.audio.SilentSpeechAudioGate.isCurrentlyMuting())
        val epochAfterStart = com.example.audio.SilentSpeechAudioGate.currentEpoch()
        assertTrue(epochAfterStart >= 1L)

        com.example.audio.SilentSpeechAudioGate.onRecognizerReady(context)
        assertTrue(com.example.audio.SilentSpeechAudioGate.isCurrentlyMuting())
        com.example.audio.SilentSpeechAudioGate.onRecognizerSpeechStarted(context)
        assertTrue(com.example.audio.SilentSpeechAudioGate.isCurrentlyMuting())

        com.example.audio.SilentSpeechAudioGate.suppressMicStopBeep(context)
        assertTrue(com.example.audio.SilentSpeechAudioGate.isCurrentlyMuting())
        assertTrue(com.example.audio.SilentSpeechAudioGate.currentEpoch() > epochAfterStart)

        com.example.audio.SilentSpeechAudioGate.forceUnmuteBeforeSpeech(context)
        assertFalse(com.example.audio.SilentSpeechAudioGate.isCurrentlyMuting())
    }

    @Test
    fun `silent voice capture engine encodes valid wav headers and cleans silence markers`() {
        val pcm = byteArrayOf(0x01, 0x00, 0x02, 0x00, 0x03, 0x00, 0x04, 0x00)
        val wav = com.example.audio.SilentVoiceCaptureEngine.encodePcm16MonoToWav(pcm, 16_000)
        assertEquals(44 + pcm.size, wav.size)
        assertEquals('R'.code.toByte(), wav[0])
        assertEquals('I'.code.toByte(), wav[1])
        assertEquals('F'.code.toByte(), wav[2])
        assertEquals('F'.code.toByte(), wav[3])
        assertEquals('W'.code.toByte(), wav[8])
        assertEquals('A'.code.toByte(), wav[9])
        assertEquals('V'.code.toByte(), wav[10])
        assertEquals('E'.code.toByte(), wav[11])

        assertEquals("", com.example.audio.SilentVoiceCaptureEngine.cleanTranscriptOutput("[silence]"))
        assertEquals("", com.example.audio.SilentVoiceCaptureEngine.cleanTranscriptOutput("(inaudible)"))
        assertEquals("नमस्ते अली", com.example.audio.SilentVoiceCaptureEngine.cleanTranscriptOutput("  \"नमस्ते अली\"  "))
    }

    @Test
    fun `human neural voice preferences and audio payload decoder work accurately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        assertTrue(com.example.core.LeonRuntimePrefs.isHumanNeuralVoiceEnabled(context))
        assertEquals("Zephyr", com.example.core.LeonRuntimePrefs.getHumanVoicePersona(context))
        assertEquals(listOf("Zephyr", "Aoede", "Leda", "Kore", "Puck"), com.example.core.LeonRuntimePrefs.SUPPORTED_HUMAN_VOICE_PERSONAS)

        com.example.core.LeonRuntimePrefs.setHumanVoicePersona(context, "Kore")
        assertEquals("Kore", com.example.core.LeonRuntimePrefs.getHumanVoicePersona(context))
        com.example.core.LeonRuntimePrefs.setHumanVoicePersona(context, "Puck")
        assertEquals("Puck", com.example.core.LeonRuntimePrefs.getHumanVoicePersona(context))
        com.example.core.LeonRuntimePrefs.setHumanVoicePersona(context, "UnknownPersona")
        assertEquals("Zephyr", com.example.core.LeonRuntimePrefs.getHumanVoicePersona(context))

        com.example.core.LeonRuntimePrefs.setHumanNeuralVoiceEnabled(context, false)
        assertFalse(com.example.core.LeonRuntimePrefs.isHumanNeuralVoiceEnabled(context))
        com.example.core.LeonRuntimePrefs.setHumanNeuralVoiceEnabled(context, true)
        assertTrue(com.example.core.LeonRuntimePrefs.isHumanNeuralVoiceEnabled(context))

        assertEquals(
            24_000,
            com.example.audio.HumanNeuralVoiceEngine.parseSampleRateFromMimeType("audio/pcm;rate=24000")
        )
        assertEquals(
            16_000,
            com.example.audio.HumanNeuralVoiceEngine.parseSampleRateFromMimeType("audio/L16;codec=pcm;rate=16000")
        )
        assertEquals(
            24_000,
            com.example.audio.HumanNeuralVoiceEngine.parseSampleRateFromMimeType("")
        )

        val rawPcm = byteArrayOf(0x01, 0x02, 0x03, 0x04)
        val decodedRaw = com.example.audio.HumanNeuralVoiceEngine.decodeAudioPayload(
            rawPcm,
            "audio/pcm;rate=24000"
        )
        assertEquals(24_000, decodedRaw.sampleRateHz)
        assertEquals(4, decodedRaw.pcmBytes.size)

        // Minimal 44-byte RIFF/WAVE header + 4 bytes of PCM data at 22050 Hz
        val wavHeader = ByteArray(48)
        wavHeader[0] = 'R'.code.toByte()
        wavHeader[1] = 'I'.code.toByte()
        wavHeader[2] = 'F'.code.toByte()
        wavHeader[3] = 'F'.code.toByte()
        // Sample rate 22050 = 0x00005622 little-endian at offset 24..27
        wavHeader[24] = 0x22
        wavHeader[25] = 0x56
        wavHeader[26] = 0x00
        wavHeader[27] = 0x00
        // "data" subchunk id at offset 36..39 with size 4
        wavHeader[36] = 'd'.code.toByte()
        wavHeader[37] = 'a'.code.toByte()
        wavHeader[38] = 't'.code.toByte()
        wavHeader[39] = 'a'.code.toByte()
        wavHeader[40] = 0x04
        wavHeader[44] = 0x11
        wavHeader[45] = 0x22
        wavHeader[46] = 0x33
        wavHeader[47] = 0x44
        val decodedWav = com.example.audio.HumanNeuralVoiceEngine.decodeAudioPayload(
            wavHeader,
            "audio/wav"
        )
        assertEquals(22_050, decodedWav.sampleRateHz)
        assertEquals(4, decodedWav.pcmBytes.size)
        assertEquals(0x11.toByte(), decodedWav.pcmBytes[0])
    }

    @Test
    fun `open ended Hindi and English questions are never hijacked by local command router`() {
        val telemetry = DeviceTelemetry(batteryPercent = 85, internetConnected = true)

        val hijackedPreviously = listOf(
            "ताजमहल किसने बनाया?",
            "मोबाइल की बैटरी जल्दी क्यों खराब होती है?",
            "इंटरनेट किसने बनाया?",
            "इंसान की आवाज़ कैसे बनती है?",
            "यह खबर सच है या झूठ?",
            "What do you call a baby lion?",
            "How does Wi-Fi work?",
            "What is a pomodoro timer?",
            "Is Nice a city in France?",
            "What is the story behind Taj Mahal?",
            "यह क्या है — भारत का राष्ट्रीय पक्षी कौन है?"
        )

        hijackedPreviously.forEach { question ->
            assertNull(
                "Fast-path should NOT hijack question: $question",
                LocalCommandRouter.tryFastPath(
                    rawPrompt = question,
                    defaultLanguage = AssistantLanguage.HINDI,
                    telemetry = telemetry,
                    notifications = emptyList(),
                    tasks = emptyList(),
                    isDeviceLocked = false,
                    ownerName = "राहुल"
                )
            )
            assertNull(
                "Fallback should NOT hijack question: $question",
                LocalCommandRouter.tryFallback(
                    rawPrompt = question,
                    defaultLanguage = AssistantLanguage.HINDI,
                    telemetry = telemetry,
                    notifications = emptyList(),
                    tasks = emptyList(),
                    isDeviceLocked = false,
                    ownerName = "राहुल"
                )
            )
        }
    }

    @Test
    fun `language detection, unclear clarification, and wikipedia fallback gating work accurately`() {
        assertEquals(
            AssistantLanguage.ENGLISH,
            AssistantLanguage.detectFromInput("What is photosynthesis in plants?", AssistantLanguage.HINDI)
        )
        assertEquals(
            AssistantLanguage.HINDI,
            AssistantLanguage.detectFromInput("प्रकाश संश्लेषण क्या होता है?", AssistantLanguage.ENGLISH)
        )
        assertEquals(
            AssistantLanguage.HINDI,
            AssistantLanguage.detectFromInput("Mera naam kya hai", AssistantLanguage.ENGLISH)
        )

        assertTrue(LocalCommandRouter.isUnclearOrFragmentPrompt("..."))
        assertTrue(LocalCommandRouter.isUnclearOrFragmentPrompt("hmm"))
        assertTrue(LocalCommandRouter.isUnclearOrFragmentPrompt("अं"))
        assertFalse(LocalCommandRouter.isUnclearOrFragmentPrompt("भारत की राजधानी क्या है?"))
        assertFalse(LocalCommandRouter.isUnclearOrFragmentPrompt("time"))

        val clarifyEn = LocalCommandRouter.buildClarificationResult(AssistantLanguage.ENGLISH)
        assertEquals(AssistantLanguage.ENGLISH, clarifyEn.spokenLanguage)
        assertTrue(clarifyEn.replyText.contains("clarify", ignoreCase = true))

        val clarifyHi = LocalCommandRouter.buildClarificationResult(AssistantLanguage.HINDI)
        assertEquals(AssistantLanguage.HINDI, clarifyHi.spokenLanguage)
        assertTrue(clarifyHi.replyText.contains("दोबारा"))

        // PublicKnowledgeFallback must ignore personal/conversational queries and reject unrelated Wikipedia results
        assertFalse(com.example.ai.PublicKnowledgeFallback.isEncyclopedicFactualQuery("मेरा पिछला सवाल क्या था?"))
        assertFalse(com.example.ai.PublicKnowledgeFallback.isEncyclopedicFactualQuery("मैं कल क्या करूँ?"))
        assertTrue(com.example.ai.PublicKnowledgeFallback.isEncyclopedicFactualQuery("Who is Albert Einstein?"))
        assertTrue(com.example.ai.PublicKnowledgeFallback.isEncyclopedicFactualQuery("ताजमहल किसने बनवाया?"))

        val unrelatedWikiJson = """
            {"query":{"pages":{"1":{"title":"Random Film","extract":"Random Film is an unrelated 1999 drama movie with zero match."}}}}
        """.trimIndent()
        assertNull(
            com.example.ai.PublicKnowledgeFallback.parseWikipediaExtractJson(
                unrelatedWikiJson,
                listOf("photosynthesis")
            )
        )
    }

    @Test
    fun `local sample ai repository responds without permission errors and shows firebase notice`() = runBlocking {
        val repo: com.example.ai.AiRepository = com.example.ai.LocalSampleAiRepository()
        assertFalse(repo.isLiveCloudEnabled)

        val result = repo.processCommand(
            userPrompt = "मुझे एक कविता लिखकर सुनाओ",
            defaultLanguage = AssistantLanguage.HINDI,
            memoryConsentGranted = false,
            memories = emptyList(),
            tasks = emptyList(),
            routines = emptyList(),
            history = emptyList(),
            telemetry = DeviceTelemetry(internetConnected = false),
            recentNotifications = emptyList(),
            ownerName = "अली"
        )
        assertTrue(result.isSuccess)
        val reply = result.getOrThrow().replyText
        assertFalse(reply.contains("अनुमति सेट नहीं है"))
        assertTrue(reply.contains("सैंपल मोड"))
        assertTrue(reply.contains("Firebase"))
    }

    @Test
    fun `fresh 5-language detection, 5-persona cache keys, and Urdu Bengali routing work accurately`() {
        assertEquals(5, AssistantLanguage.entries.size)
        assertEquals(
            AssistantLanguage.URDU,
            AssistantLanguage.detectFromInput("آج موسم کیسا ہے؟", AssistantLanguage.HINDI)
        )
        assertEquals(
            AssistantLanguage.BENGALI,
            AssistantLanguage.detectFromInput("আজ আবহাওয়া কেমন আছে?", AssistantLanguage.HINDI)
        )

        AssistantLanguage.entries.forEach { lang ->
            assertTrue(lang.sampleGreeting.isNotBlank())
        }

        val cacheUr = com.example.audio.HumanNeuralVoiceEngine.buildCacheKey("Zephyr", "ur", "السلام علیکم")
        val cacheBn = com.example.audio.HumanNeuralVoiceEngine.buildCacheKey("Zephyr", "bn", "নমস্কার")
        val cacheHi = com.example.audio.HumanNeuralVoiceEngine.buildCacheKey("Aoede", "hi", "नमस्ते")
        assertTrue(cacheUr.startsWith("zephyr|ur|"))
        assertTrue(cacheBn.startsWith("zephyr|bn|"))
        assertTrue(cacheHi.startsWith("aoede|hi|"))

        val clarifyUr = LocalCommandRouter.buildClarificationResult(AssistantLanguage.URDU)
        assertEquals(AssistantLanguage.URDU, clarifyUr.spokenLanguage)
        assertTrue(clarifyUr.replyText.contains("دوبارہ"))

        val clarifyBn = LocalCommandRouter.buildClarificationResult(AssistantLanguage.BENGALI)
        assertEquals(AssistantLanguage.BENGALI, clarifyBn.spokenLanguage)
        assertTrue(clarifyBn.replyText.contains("পরিষ্কার"))

        val telemetry = DeviceTelemetry(batteryPercent = 80, internetConnected = true)
        val greetUr = LocalCommandRouter.tryFastPath(
            rawPrompt = "السلام علیکم",
            defaultLanguage = AssistantLanguage.URDU,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertNotNull(greetUr)
        assertEquals(AssistantLanguage.URDU, greetUr?.spokenLanguage)

        val greetBn = LocalCommandRouter.tryFastPath(
            rawPrompt = "নমস্কার",
            defaultLanguage = AssistantLanguage.BENGALI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertNotNull(greetBn)
        assertEquals(AssistantLanguage.BENGALI, greetBn?.spokenLanguage)

        val urLocale = java.util.Locale.forLanguageTag("ur-PK")
        val urMale = com.example.audio.LeonSpeaker.VoiceDescriptor(
            name = "ur-pk-x-urm-local",
            locale = urLocale,
            isNetworkRequired = false,
            quality = 400
        )
        val urFemale = com.example.audio.LeonSpeaker.VoiceDescriptor(
            name = "ur-pk-x-urf-female",
            locale = urLocale,
            isNetworkRequired = false,
            quality = 400,
            features = setOf("gender=female")
        )
        val chosenUrdu = com.example.audio.LeonSpeaker.selectBestFemaleVoiceDescriptor(
            listOf(urMale, urFemale),
            urLocale
        )
        assertEquals("ur-pk-x-urf-female", chosenUrdu?.name)

        val bnLocale = java.util.Locale.forLanguageTag("bn-IN")
        val bnMale = com.example.audio.LeonSpeaker.VoiceDescriptor(
            name = "bn-in-x-bnm-local",
            locale = bnLocale,
            isNetworkRequired = false,
            quality = 400
        )
        val bnFemale = com.example.audio.LeonSpeaker.VoiceDescriptor(
            name = "bn-in-x-bnf-female",
            locale = bnLocale,
            isNetworkRequired = false,
            quality = 400,
            features = setOf("gender=female")
        )
        val chosenBengali = com.example.audio.LeonSpeaker.selectBestFemaleVoiceDescriptor(
            listOf(bnMale, bnFemale),
            bnLocale
        )
        assertEquals("bn-in-x-bnf-female", chosenBengali?.name)
    }

    @Test
    fun `ali brain routes open-ended ChatGPT conversation to fast streaming chat and device commands to structured actions`() {
        val brain = AliAiBrain()

        // Open-ended Q&A, science, coding, emotional talk, conceptual tech questions -> fastChatModel
        val openEndedPrompts = listOf(
            "आसमान नीला क्यों दिखाई देता है?",
            "Why does Wi-Fi slow down through thick walls?",
            "Python में list और tuple में क्या फर्क है?",
            "मेरा मन थोड़ा उदास है, कुछ अच्छी बात बताओ",
            "मुझे एक छोटी मोटिवेशनल कहानी सुनाओ",
            "Explain quantum computing in simple words"
        )
        openEndedPrompts.forEach { prompt ->
            assertFalse(
                "Expected fastChatModel (false) for open-ended prompt: $prompt",
                brain.isLikelyDeviceActionPrompt(prompt)
            )
        }

        // Device automation, calling, messaging, memory, news, alarms -> structuredModel
        val deviceActionPrompts = listOf(
            "टॉर्च चालू करो",
            "राहुल को WhatsApp पर हैलो भेजो",
            "5 मिनट का टाइमर लगाओ",
            "मेरा नाम हमेशा याद रखो कि मेरा बर्थडे 12 मई है",
            "ताज़ा न्यूज़ सुनाओ",
            "Wi-Fi settings खोलो",
            "गाना बजाओ",
            "मम्मी को कॉल लगाओ"
        )
        deviceActionPrompts.forEach { prompt ->
            assertTrue(
                "Expected structuredModel (true) for device/memory command: $prompt",
                brain.isLikelyDeviceActionPrompt(prompt)
            )
        }
    }

    @Test
    fun `silent voice capture adaptive thresholds detect soft first speech reliably`() {
        val (quietTrigger, quietSustain) =
            com.example.audio.SilentVoiceCaptureEngine.computeAdaptiveThresholds(90.0)
        // Normal conversational speech at arm's length (~300-500 RMS) must trigger on the first speak
        assertTrue(quietTrigger <= 300.0)
        assertTrue(quietSustain <= 220.0)
        assertTrue(320.0 > quietTrigger)

        val (noisyTrigger, noisySustain) =
            com.example.audio.SilentVoiceCaptureEngine.computeAdaptiveThresholds(500.0)
        // Scales proportionally in noisy rooms without dropping sustain margin
        assertTrue(noisyTrigger > noisySustain)
        assertEquals(925.0, noisyTrigger, 1.0)
        assertEquals(725.0, noisySustain, 1.0)
    }

    @Test
    fun `polite conversational starters, feedback, and language matching respond naturally`() {
        val telemetry = DeviceTelemetry(batteryPercent = 85, internetConnected = true)
        val brain = AliAiBrain()

        fun ask(prompt: String, defaultLang: AssistantLanguage = AssistantLanguage.HINDI) =
            LocalCommandRouter.tryFastPath(
                rawPrompt = prompt,
                defaultLanguage = defaultLang,
                telemetry = telemetry,
                notifications = emptyList(),
                tasks = emptyList(),
                isDeviceLocked = false,
                ownerName = "राहुल"
            )

        assertEquals("जी नमस्ते! बताइए, मैं आपकी क्या मदद कर सकता हूँ?", ask("हेलो")?.replyText)
        assertEquals("जी बिल्कुल, बताइए, मैं आपकी क्या मदद कर सकता हूँ?", ask("नमस्ते")?.replyText)
        assertEquals("जी बिल्कुल, बताइए, मैं आपकी क्या मदद कर सकता हूँ?", ask("सुनिए")?.replyText)
        assertEquals("जी, बस बोलिए, मैं आपकी क्या मदद कर सकता हूँ?", ask("अली")?.replyText)
        assertEquals("जी बिल्कुल, पूछिए।", ask("मुझे एक बात पूछनी है")?.replyText)
        assertEquals("मैं बिल्कुल ठीक हूँ। आप बताइए, मैं आपकी क्या मदद कर सकता हूँ?", ask("आप कैसे हैं?")?.replyText)
        assertEquals("आपका स्वागत है! कोई और मदद चाहिए तो बताइए।", ask("धन्यवाद")?.replyText)
        assertEquals("ठीक है, बताइए इसमें क्या बदलाव करना है?", ask("मुझे यह पसंद नहीं आया")?.replyText)
        assertEquals("जी ठीक है!", ask("अच्छा ठीक है")?.replyText)

        // Single-word polite Hindi phrases are never rejected as unclear speech fragments
        listOf("सुनिए", "अली", "हेलो", "नमस्ते", "धन्यवाद", "अच्छा", "ठीक").forEach { token ->
            assertFalse("Token '$token' should be valid", LocalCommandRouter.isUnclearOrFragmentPrompt(token))
        }

        // Hinglish & English responses match user's language and style
        val hinglishThanks = ask("dhanyawad", defaultLang = AssistantLanguage.HINGLISH)
        assertEquals(AssistantLanguage.HINGLISH, hinglishThanks?.spokenLanguage)
        assertTrue(hinglishThanks!!.replyText.contains("Aapka swagat hai"))

        val englishThanks = ask("thank you", defaultLang = AssistantLanguage.HINDI)
        assertEquals(AssistantLanguage.ENGLISH, englishThanks?.spokenLanguage)
        assertTrue(englishThanks!!.replyText.contains("welcome", ignoreCase = true))

        // Open-ended stories, jokes, meanings, and "didn't understand" stay un-hijacked on fastPath
        // so Cloud AI can use conversation history; offline fallback handles them politely too
        assertNull(ask("कोई मजेदार कहानी सुनाओ"))
        assertNull(ask("लोकतंत्र का मतलब उदाहरण के साथ बताओ"))
        assertNull(ask("मुझे समझ नहीं आया"))
        assertFalse(brain.isLikelyDeviceActionPrompt("कोई मजेदार कहानी सुनाओ"))
        assertFalse(brain.isLikelyDeviceActionPrompt("लोकतंत्र का मतलब उदाहरण के साथ बताओ"))
        assertFalse(brain.isLikelyDeviceActionPrompt("मुझे समझ नहीं आया"))

        val offlineClarify = LocalCommandRouter.tryFallback(
            rawPrompt = "मैं समझ नहीं पाया",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertTrue(offlineClarify!!.replyText.startsWith("कोई बात नहीं, मैं आपको आसान भाषा में समझाता हूँ।"))
    }

    @Test
    fun `natural studio voice formatting and crisp video-style responses work accurately`() {
        val telemetry = DeviceTelemetry(batteryPercent = 85, internetConnected = true)

        val achha = LocalCommandRouter.tryFastPath(
            rawPrompt = "अच्छा",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals("जी, बताइए।", achha?.replyText)

        val abhiKya = LocalCommandRouter.tryFastPath(
            rawPrompt = "अभी तुम क्या कर रही हो?",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals("मैं आपके सवालों के जवाब देने के लिए तैयार हूँ।", abhiKya?.replyText)

        val capabilities = LocalCommandRouter.tryFastPath(
            rawPrompt = "तुम मेरे लिए क्या-क्या कर सकती हो?",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertNotNull(capabilities)
        assertTrue(capabilities!!.replyText.contains("मैं आपके लिए कई काम कर सकती हूँ"))
        assertFalse(capabilities.replyText.contains("/"))

        val aurKuch = LocalCommandRouter.tryFastPath(
            rawPrompt = "और कुछ",
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false
        )
        assertEquals("कुछ और पूछना हो तो बता सकते हैं।", aurKuch?.replyText)

        // Neural TTS delivery formatter replaces slashes between words with natural pauses while keeping URLs intact
        val formatted = com.example.audio.HumanNeuralVoiceEngine.formatForNaturalDelivery(
            "टॉर्च/ब्राइटनेस और https://example.com/a/b",
            AssistantLanguage.HINDI
        )
        assertTrue(formatted.contains("टॉर्च, ब्राइटनेस"))
        assertTrue(formatted.contains("https://example.com/a/b"))
    }

    @Test
    fun `chatgpt upgrade routes live internet search manages chat sessions and renders camera history new chat controls`() {
        runBlocking {
        val brain = AliAiBrain()

        // Live web search detection
        assertTrue(brain.needsLiveWebSearch("आज दिल्ली का मौसम कैसा है?"))
        assertTrue(brain.needsLiveWebSearch("What is the live IPL cricket score right now?"))
        assertTrue(brain.needsLiveWebSearch("आज सोने का भाव क्या है?"))
        assertFalse(brain.needsLiveWebSearch("हेलो, कैसे हो?"))
        assertFalse(brain.needsLiveWebSearch("What is photosynthesis?"))

        // Multi-session Chat History & auto-title persistence in Room
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LeonDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = LeonRepository(db, null)
            repo.ensureDefaultPreferences()

            val sessionA = repo.createChatSession(title = "New Chat", sessionId = "session-a")
            repo.addConversationMessage("user", "पाइथन में फंक्शन कैसे बनाएं?", AssistantLanguage.HINDI, sessionId = sessionA.id)
            repo.addConversationMessage("model", "def keyword से फंक्शन बनता है।", AssistantLanguage.HINDI, sessionId = sessionA.id)

            val sessionB = repo.createChatSession(title = "New Chat", sessionId = "session-b")
            repo.addConversationMessage("user", "[फ़ोटो] इस बिल में टोटल कितना है?", AssistantLanguage.HINDI, sessionId = sessionB.id)

            val sessions = repo.getChatSessionsOnce()
            assertEquals(2, sessions.size)
            assertTrue(sessions.any { it.id == "session-a" && it.title.contains("पाइथन") })
            assertTrue(sessions.any { it.id == "session-b" && it.title.contains("इस बिल") })

            val msgsA = repo.getRecentConversationsForSessionOnce("session-a")
            assertEquals(2, msgsA.size)
            assertEquals(1, repo.getRecentConversationsForSessionOnce("session-b").size)

            repo.deleteChatSession("session-a")
            assertTrue(repo.getRecentConversationsForSessionOnce("session-a").isEmpty())
            assertEquals(1, repo.getChatSessionsOnce().size)
        } finally {
            db.close()
        }

        // Home camera button & Chat Camera + History + New Chat UI controls
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_camera_button").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_analyze_button").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_chat").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_camera_button").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_photo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_history_button").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_new_chat_button").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_tts_toggle_button").assertIsDisplayed()

        composeRule.onNodeWithTag("chat_history_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sheet_new_chat_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_input_field").assertIsDisplayed()
        }
    }

    @Test
    fun `advanced ai citations routing bargein thresholds and speech cleanup work reliably`() {
        val brain = AliAiBrain()

        // Grounding source label formatting filters Vertex AI proxy domains & strips www
        assertNull(
            brain.formatSourceLabel(
                title = "vertexaisearch.cloud.google.com",
                domain = "vertexaisearch.cloud.google.com",
                uri = "https://vertexaisearch.cloud.google.com/grounding-api-redirect/xyz"
            )
        )
        assertEquals(
            "IMD Weather",
            brain.formatSourceLabel(
                title = "IMD Weather",
                domain = "vertexaisearch.cloud.google.com",
                uri = "https://vertexaisearch.cloud.google.com/grounding-api-redirect/xyz"
            )
        )
        assertEquals(
            "imd.gov.in",
            brain.formatSourceLabel("IMD Weather", "www.imd.gov.in", "https://www.imd.gov.in/forecast")
        )
        assertEquals(
            "bbc.com",
            brain.formatSourceLabel(null, null, "https://www.bbc.com/news/world-123")
        )

        // Localized source footer deduplicates and caps at 3 sources without duplicating existing footers
        val hindiWithSources = brain.appendWebSourcesFooter(
            answerText = "आज दिल्ली में मौसम साफ रहेगा।",
            sourceLabels = listOf("imd.gov.in", "ndtv.in", "imd.gov.in", "bbc.com", "reuters.com"),
            language = AssistantLanguage.HINDI
        )
        assertTrue(hindiWithSources.contains("स्रोत: imd.gov.in, ndtv.in, bbc.com"))
        assertFalse(hindiWithSources.contains("reuters.com"))
        assertEquals(
            hindiWithSources,
            brain.appendWebSourcesFooter(hindiWithSources, listOf("other.org"), AssistantLanguage.HINDI)
        )

        val englishWithSources = brain.appendWebSourcesFooter(
            answerText = "Cloudy skies expected today.",
            sourceLabels = listOf("weather.com"),
            language = AssistantLanguage.ENGLISH
        )
        assertTrue(englishWithSources.endsWith("Sources: weather.com"))

        // Math, Coding, Email/Application, and Story/Script prompts route to AI Brain instead of device actions
        assertFalse(brain.isLikelyDeviceActionPrompt("गणित का सवाल हल करो: 2x + 5 = 15"))
        assertFalse(brain.isLikelyDeviceActionPrompt("Python में bubble sort का कोड लिखो"))
        assertFalse(brain.isLikelyDeviceActionPrompt("छुट्टी के लिए एप्लिकेशन लिखो"))
        assertFalse(brain.isLikelyDeviceActionPrompt("Write a professional email for leave"))
        assertFalse(brain.isLikelyDeviceActionPrompt("YouTube वीडियो के लिए एक स्क्रिप्ट लिखो"))
        assertTrue(brain.isLikelyDeviceActionPrompt("WhatsApp पर राहुल को मैसेज भेजो"))
        assertTrue(brain.isLikelyDeviceActionPrompt("Instagram पर मेरी स्टोरी लगाओ"))

        // Voice barge-in thresholds stay safely above speaker baseline and scale on louder playback
        val (quietTrigger, quietFrames) = com.example.audio.SilentVoiceCaptureEngine.computeBargeInThresholds(150.0)
        val (loudTrigger, loudFrames) = com.example.audio.SilentVoiceCaptureEngine.computeBargeInThresholds(900.0)
        assertTrue(quietTrigger >= 880.0)
        assertTrue(loudTrigger > quietTrigger)
        assertTrue(quietFrames >= 3 && loudFrames >= 3)

        // Speech cleaner hides bare URLs & long code blocks from voice playback while keeping text readable
        val spokenUrlCleaned = com.example.audio.LeonSpeaker.cleanForSpeech(
            "खबर [NDTV India](https://www.ndtv.com/india) और https://example.com/news पर देखें।"
        )
        assertTrue(spokenUrlCleaned.contains("NDTV India"))
        assertFalse(spokenUrlCleaned.contains("https://"))

        val spokenCodeCleaned = com.example.audio.LeonSpeaker.cleanForSpeech(
            "यहाँ Python कोड है:\n```python\ndef add_numbers(a, b):\n    total = a + b\n    return total\nprint(add_numbers(3, 4))\n```\nसमझ आ गया?"
        )
        assertTrue(spokenCodeCleaned.contains("कोड स्क्रीन पर दिया गया है"))
        assertFalse(spokenCodeCleaned.contains("add_numbers"))
    }

    @Test
    fun `male and female voice options persist switch personas and select matching tts voices`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Default is Female (Zephyr)
        com.example.core.LeonRuntimePrefs.setHumanVoicePersona(context, "Zephyr")
        assertEquals(com.example.core.VoiceGender.FEMALE, com.example.core.LeonRuntimePrefs.getVoiceGender(context))
        assertEquals("Zephyr", com.example.core.LeonRuntimePrefs.getHumanVoicePersona(context))

        // Switch to Male Voice -> defaults to Charon
        com.example.core.LeonRuntimePrefs.setVoiceGender(context, com.example.core.VoiceGender.MALE)
        assertEquals(com.example.core.VoiceGender.MALE, com.example.core.LeonRuntimePrefs.getVoiceGender(context))
        assertEquals("Charon", com.example.core.LeonRuntimePrefs.getHumanVoicePersona(context))

        // Pick Orus -> remembers Orus for Male even after toggling Female -> Male
        com.example.core.LeonRuntimePrefs.setHumanVoicePersona(context, "Orus")
        assertEquals(com.example.core.VoiceGender.MALE, com.example.core.LeonRuntimePrefs.getVoiceGender(context))
        com.example.core.LeonRuntimePrefs.setVoiceGender(context, com.example.core.VoiceGender.FEMALE)
        assertEquals("Zephyr", com.example.core.LeonRuntimePrefs.getHumanVoicePersona(context))
        com.example.core.LeonRuntimePrefs.setVoiceGender(context, com.example.core.VoiceGender.MALE)
        assertEquals("Orus", com.example.core.LeonRuntimePrefs.getHumanVoicePersona(context))

        // Studio personas list separates Male and Female choices
        assertTrue("Charon" in com.example.core.LeonRuntimePrefs.personasForGender(com.example.core.VoiceGender.MALE))
        assertTrue("Fenrir" in com.example.core.LeonRuntimePrefs.personasForGender(com.example.core.VoiceGender.MALE))
        assertTrue("Aoede" in com.example.core.LeonRuntimePrefs.personasForGender(com.example.core.VoiceGender.FEMALE))

        // Offline TTS descriptor selection respects Male vs Female for both Hindi and English
        val hiIn = java.util.Locale.forLanguageTag("hi-IN")
        val enIn = java.util.Locale.forLanguageTag("en-IN")
        val hiVoices = listOf(
            com.example.audio.LeonSpeaker.VoiceDescriptor(
                name = "hi-in-x-hia-local",
                locale = hiIn,
                isNetworkRequired = false,
                quality = android.speech.tts.Voice.QUALITY_VERY_HIGH
            ),
            com.example.audio.LeonSpeaker.VoiceDescriptor(
                name = "hi-in-x-hid-local",
                locale = hiIn,
                isNetworkRequired = false,
                quality = android.speech.tts.Voice.QUALITY_HIGH
            )
        )
        val enVoices = listOf(
            com.example.audio.LeonSpeaker.VoiceDescriptor(
                name = "en-in-x-ena-local",
                locale = enIn,
                isNetworkRequired = false,
                quality = android.speech.tts.Voice.QUALITY_VERY_HIGH
            ),
            com.example.audio.LeonSpeaker.VoiceDescriptor(
                name = "en-in-x-end-local",
                locale = enIn,
                isNetworkRequired = false,
                quality = android.speech.tts.Voice.QUALITY_HIGH
            )
        )
        assertEquals(
            "hi-in-x-hid-local",
            com.example.audio.LeonSpeaker.selectBestVoiceDescriptor(
                hiVoices,
                hiIn,
                com.example.core.VoiceGender.MALE
            )?.name
        )
        assertEquals(
            "en-in-x-end-local",
            com.example.audio.LeonSpeaker.selectBestVoiceDescriptor(
                enVoices,
                enIn,
                com.example.core.VoiceGender.MALE
            )?.name
        )
        assertEquals(
            "hi-in-x-hia-local",
            com.example.audio.LeonSpeaker.selectBestVoiceDescriptor(
                hiVoices,
                hiIn,
                com.example.core.VoiceGender.FEMALE
            )?.name
        )
        assertEquals(
            "en-in-x-ena-local",
            com.example.audio.LeonSpeaker.selectBestVoiceDescriptor(
                enVoices,
                enIn,
                com.example.core.VoiceGender.FEMALE
            )?.name
        )

        // Male pitch stays deep and natural while Female stays warm and clear
        val maleConfirmedPitch = com.example.audio.LeonSpeaker.resolveEffectivePitchForGender(
            basePitch = 1.0f,
            gender = com.example.core.VoiceGender.MALE,
            confirmedGenderMatch = true
        )
        val maleFallbackPitch = com.example.audio.LeonSpeaker.resolveEffectivePitchForGender(
            basePitch = 1.0f,
            gender = com.example.core.VoiceGender.MALE,
            confirmedGenderMatch = false
        )
        assertEquals(1.0f, maleConfirmedPitch, 0.01f)
        assertTrue(maleFallbackPitch < 1.0f)

        // Neural cache keys separate Male vs Female & Hindi vs English
        val hiMaleKey = com.example.audio.HumanNeuralVoiceEngine.buildCacheKey("Charon", "hi", "नमस्ते")
        val hiFemaleKey = com.example.audio.HumanNeuralVoiceEngine.buildCacheKey("Zephyr", "hi", "नमस्ते")
        val enMaleKey = com.example.audio.HumanNeuralVoiceEngine.buildCacheKey("Charon", "en", "Hello")
        assertTrue(hiMaleKey != hiFemaleKey)
        assertTrue(hiMaleKey != enMaleKey)

        // Reset clean state
        com.example.core.LeonRuntimePrefs.setHumanVoicePersona(context, "Zephyr")
    }

    @Test
    fun `voice settings ui displays male and female options and switches immediately across screens`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.core.LeonRuntimePrefs.setHumanVoicePersona(context, "Zephyr")

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_security").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("voice_settings_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("voice_gender_male_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("voice_gender_female_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("test_voice_hindi_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("test_voice_english_button").performScrollTo().assertIsDisplayed()

        // Switch to Male Voice in Settings -> applies immediately & persists to prefs
        composeRule.onNodeWithTag("voice_gender_male_button").performClick()
        composeRule.waitForIdle()
        assertEquals(com.example.core.VoiceGender.MALE, com.example.core.LeonRuntimePrefs.getVoiceGender(context))
        assertEquals("Charon", com.example.core.LeonRuntimePrefs.getHumanVoicePersona(context))
        composeRule.onNodeWithTag("voice_persona_orus").performScrollTo().assertIsDisplayed()

        // Navigate to Chat -> quick Voice Settings badge shows Male Voice & opens sheet to switch back
        composeRule.onNodeWithTag("nav_chat").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_voice_settings_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_gender_female_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(com.example.core.VoiceGender.FEMALE, com.example.core.LeonRuntimePrefs.getVoiceGender(context))
        assertEquals("Zephyr", com.example.core.LeonRuntimePrefs.getHumanVoicePersona(context))
    }

    @Test
    fun `fast voice capture prioritizes user voice waits patiently and accepts clear short hindi commands on first try`() {
        // Patient dynamic trailing silence: gives speakers breathing room on short/mid phrases and adds margin in continuous mode
        val shortTapLimit = com.example.audio.SilentVoiceCaptureEngine.computeTrailingSilenceLimitMs(
            speechActiveMs = 900L,
            continuousWait = false
        )
        val mediumTapLimit = com.example.audio.SilentVoiceCaptureEngine.computeTrailingSilenceLimitMs(
            speechActiveMs = 2_500L,
            continuousWait = false
        )
        val longTapLimit = com.example.audio.SilentVoiceCaptureEngine.computeTrailingSilenceLimitMs(
            speechActiveMs = 6_000L,
            continuousWait = false
        )
        val continuousShortLimit = com.example.audio.SilentVoiceCaptureEngine.computeTrailingSilenceLimitMs(
            speechActiveMs = 900L,
            continuousWait = true
        )
        assertTrue(shortTapLimit >= 900L)
        assertTrue(mediumTapLimit >= 800L)
        assertTrue(shortTapLimit > longTapLimit)
        assertTrue(continuousShortLimit > shortTapLimit)

        // Trailing dead-silence trimming retains active speech + cushion and keeps 16-bit PCM even byte alignment
        val fullPcm = ByteArray(16_000) { 1 }
        val trimmed = com.example.audio.SilentVoiceCaptureEngine.trimTrailingSilenceTail(
            pcmBytes = fullPcm,
            lastActiveByteEnd = 5_001,
            tailCushionBytes = 2_000
        )
        assertTrue(trimmed.size in 6_900..7_002)
        assertEquals(0, trimmed.size % 2)
        // If voice continued near end, retains full buffer
        val untrimmed = com.example.audio.SilentVoiceCaptureEngine.trimTrailingSilenceTail(
            pcmBytes = fullPcm,
            lastActiveByteEnd = 15_500,
            tailCushionBytes = 2_000
        )
        assertEquals(fullPcm.size, untrimmed.size)

        // STT prompt explicitly prioritizes primary close speaker voice over background noise on the first pass
        val sttPrompt = com.example.audio.SilentVoiceCaptureEngine.buildTranscriptionPrompt("hi-IN")
        assertTrue(sttPrompt.contains("Prioritize the main close speaker's voice", ignoreCase = true))
        assertTrue(sttPrompt.contains("first pass", ignoreCase = true))

        // Valid short Hindi/Hinglish/English words with matras & punctuation are never rejected as unclear fragments
        listOf(
            "हाँ", "हाँ?", "जी", "नहीं", "क्या", "क्या?", "क्यों",
            "खोलो", "बता", "बताओ", "चलो", "रोको", "yes", "no", "open", "play"
        ).forEach { validWord ->
            assertFalse(
                "Expected clear short input '$validWord' to execute on first try",
                LocalCommandRouter.isUnclearOrFragmentPrompt(validWord)
            )
        }
        // Real non-speech fillers stay blocked
        listOf("...", "hmm", "अं", "अं?").forEach { filler ->
            assertTrue(
                "Expected non-speech filler '$filler' to be flagged",
                LocalCommandRouter.isUnclearOrFragmentPrompt(filler)
            )
        }
    }

    @Test
    fun `instant speech onset sensitivity and voice login routing work accurately`() {
        val (quietTrigger, quietSustain) =
            com.example.audio.SilentVoiceCaptureEngine.computeAdaptiveThresholds(80.0)
        // Ultra-sensitive floor lets first-millisecond speech trigger immediately
        assertEquals(175.0, quietTrigger, 1.0)
        assertEquals(135.0, quietSustain, 1.0)

        val telemetry = DeviceTelemetry(batteryPercent = 90, internetConnected = true)
        fun route(cmd: String) = LocalCommandRouter.tryFastPath(
            rawPrompt = cmd,
            defaultLanguage = AssistantLanguage.HINDI,
            telemetry = telemetry,
            notifications = emptyList(),
            tasks = emptyList(),
            isDeviceLocked = false,
            ownerName = "राहुल"
        )

        val hindiLogin = route("लॉगिन करो")
        assertNotNull(hindiLogin)
        assertEquals(ActionType.OPEN_LOGIN, hindiLogin!!.actions.first().type)

        val accountOpen = route("अकाउंट खोलो")
        assertNotNull(accountOpen)
        assertEquals(ActionType.OPEN_LOGIN, accountOpen!!.actions.first().type)

        val englishLogin = route("open google login")
        assertNotNull(englishLogin)
        assertEquals(ActionType.OPEN_LOGIN, englishLogin!!.actions.first().type)

        // Explanatory or bank queries should not open ALI account login
        assertNull(route("login kya hota hai?"))
        assertNull(route("my bank account balance"))
    }

    @Test
    fun `phone auth helper normalizes indian and international numbers and validates 6 digit otp`() {
        assertEquals("+919876543210", com.example.auth.PhoneAuthHelper.normalizePhoneNumber("9876543210"))
        assertEquals("+919876543210", com.example.auth.PhoneAuthHelper.normalizePhoneNumber("09876543210"))
        assertEquals("+919876543210", com.example.auth.PhoneAuthHelper.normalizePhoneNumber("+91 98765-43210"))
        assertEquals("+14155552671", com.example.auth.PhoneAuthHelper.normalizePhoneNumber("+1 415 555 2671"))
        assertNull(com.example.auth.PhoneAuthHelper.normalizePhoneNumber("12345"))
        assertNull(com.example.auth.PhoneAuthHelper.normalizePhoneNumber("   "))

        assertTrue(com.example.auth.PhoneAuthHelper.isValidOtp("123456"))
        assertFalse(com.example.auth.PhoneAuthHelper.isValidOtp("12345"))
        assertFalse(com.example.auth.PhoneAuthHelper.isValidOtp("12a456"))
    }

    @Test
    fun `unauthenticated user is strictly locked at login screen with google and mobile otp options`() {
        composeRule.waitForIdle()
        composeRule.runOnUiThread {
            com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
        }
        composeRule.waitForIdle()

        // Entire app is strictly gated behind Login — both Google & Mobile OTP are visible, NO guest bypass or Home access
        composeRule.onNodeWithTag("account_login_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("account_google_signin_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("phone_number_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("send_otp_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_continue_guest_button").assertDoesNotExist()
        composeRule.onNodeWithTag("voice_orb_button").assertDoesNotExist()
        composeRule.onNodeWithTag("nav_hud").assertDoesNotExist()
        composeRule.onNodeWithTag("command_input").assertDoesNotExist()
    }

    @Test
    fun `authenticated account button opens profile, settings shows account card, and sign out locks app`() {
        composeRule.waitForIdle()

        // Home top bar has Account / Verified badge button
        composeRule.onNodeWithTag("hud_login_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("account_login_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("account_profile_card").assertIsDisplayed()
        composeRule.onNodeWithTag("login_back_button").performClick()
        composeRule.waitForIdle()

        // Menu drawer also opens Account screen
        composeRule.onNodeWithTag("voice_orb_button").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_login_item").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_profile_card").assertIsDisplayed()
        composeRule.onNodeWithTag("login_back_button").performClick()
        composeRule.waitForIdle()

        // Settings screen displays connected Account card with Sign Out
        composeRule.onNodeWithTag("nav_security").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("permissions_list").performScrollToIndex(4)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_settings_card").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_signout_button").assertIsDisplayed().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Login Required", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.waitForIdle()

        // Signing out immediately locks the entire app back to Login Gate (Google + Mobile OTP)
        composeRule.onNodeWithTag("account_login_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("account_google_signin_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("phone_number_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("voice_orb_button").assertDoesNotExist()
    }

    @Test
    fun `simple gmail and mobile login work seamlessly without configuration errors and sign out re-locks app`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        composeRule.waitForIdle()
        composeRule.runOnUiThread {
            com.example.auth.LocalAuthSession.clear(context)
            com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
        }
        composeRule.waitForIdle()

        // Valid email & phone checks
        assertTrue(com.example.auth.LocalAuthSession.isValidEmail("user@gmail.com"))
        assertFalse(com.example.auth.LocalAuthSession.isValidEmail("invalid"))

        // Sign in via simple mobile session -> unlocks app cleanly
        composeRule.runOnUiThread {
            com.example.auth.LocalAuthSession.signInWithPhone(context, "राहुल", "+919876543210")
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("ALI AI")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_orb_button").assertIsDisplayed()

        // Sign out via Settings -> locks app back to Login Gate
        composeRule.onNodeWithTag("nav_security").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("permissions_list").performScrollToIndex(4)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_signout_button").assertIsDisplayed().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Login Required", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_login_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_orb_button").assertDoesNotExist()
    }
}
