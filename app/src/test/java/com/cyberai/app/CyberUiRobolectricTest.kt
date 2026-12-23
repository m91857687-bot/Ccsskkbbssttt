package com.cyberai.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import com.cyberai.app.model.AppThemeMode
import com.cyberai.app.model.AuthenticatedUser
import com.cyberai.app.model.ChatMessage
import com.cyberai.app.model.Conversation
import com.cyberai.app.model.ConversationListState
import com.cyberai.app.model.LearnerPreferences
import com.cyberai.app.model.MessageRole
import com.cyberai.app.model.MessagesState
import com.cyberai.app.ui.CyberUiState
import com.cyberai.app.ui.components.AccountSettingsDialog
import com.cyberai.app.ui.components.CyberDrawerSheet
import com.cyberai.app.ui.screens.ChatScreen
import com.cyberai.app.ui.screens.LearningLabScreen
import com.cyberai.app.ui.screens.LoginScreen
import com.cyberai.app.ui.screens.SecurityToolsScreen
import com.cyberai.app.ui.theme.CyberAiTheme
import androidx.test.core.app.ApplicationProvider
import com.cyberai.app.data.JwtInspector
import com.cyberai.app.data.SqliteConversationCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CyberUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loginScreen_displaysGoogleAndGitHubButtons() {
        composeRule.setContent {
            CyberAiTheme {
                LoginScreen(
                    busy = false,
                    error = null,
                    onGoogleLogin = {},
                    onGitHubLogin = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_login_button").assertIsDisplayed()
        composeRule.onNodeWithTag("github_login_button").assertIsDisplayed()
    }

    @Test
    fun chatScreen_rendersMarkdownCodeBlockTableAndStopButtonWhileGenerating() {
        val conv = Conversation(
            id = "c1",
            userId = "u1",
            title = "SQLi Defense",
            createdAt = "2026-12-23T10:00:00Z",
            updatedAt = "2026-12-23T10:01:00Z"
        )
        val messages = listOf(
            ChatMessage("m1", "c1", "u1", MessageRole.USER, "Show safe SQL", "2026-12-23T10:00:00Z"),
            ChatMessage(
                "m2",
                "c1",
                "u1",
                MessageRole.ASSISTANT,
                """
                Use prepared statements:
                | Pattern | Safety |
                | --- | --- |
                | Bind params | Safe |
                ```sql
                SELECT id FROM users WHERE email = $1;
                ```
                """.trimIndent(),
                "2026-12-23T10:01:00Z"
            )
        )
        val state = CyberUiState(
            checkingSession = false,
            user = AuthenticatedUser("u1", "sec@cyberai.test", "google", "token"),
            conversationsState = ConversationListState.Ready(listOf(conv)),
            activeConversationId = "c1",
            messagesState = MessagesState.Ready(messages),
            isGenerating = true
        )

        composeRule.setContent {
            CyberAiTheme {
                ChatScreen(
                    state = state,
                    isArabic = false,
                    showMenuButton = true,
                    onOpenDrawer = {},
                    onOpenLearningLab = {},
                    onOpenSecurityTools = {},
                    onNewChat = {},
                    onInputChanged = {},
                    onAttachFile = { _, _ -> },
                    onRemoveAttachment = {},
                    onSend = {},
                    onStopGenerating = {},
                    onRegenerateLast = {},
                    onEditMessage = {},
                    onDeleteMessage = {},
                    onExportMarkdown = { null },
                    onSelectMode = {},
                    onStarterClick = {},
                    onRetryLoadMessages = {},
                    onDismissError = {},
                    onDismissNotice = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("stop_button").assertIsDisplayed()
        composeRule.onNodeWithTag("attach_file_button").assertIsDisplayed()
        composeRule.onNodeWithText("SQLi Defense").assertIsDisplayed()

        composeRule.onNodeWithTag("messages_list").performScrollToIndex(1)
        composeRule.onNodeWithTag("markdown_table").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_code_button").assertIsDisplayed()
    }

    @Test
    fun learningLabScreen_opensLessonAndGradesQuiz() {
        var recordedLesson: String? = null
        var recordedScore: Int? = null

        composeRule.setContent {
            CyberAiTheme {
                LearningLabScreen(
                    preferences = LearnerPreferences(),
                    isArabic = false,
                    showMenuButton = true,
                    onOpenDrawer = {},
                    onCompleteLessonQuiz = { lessonId, score ->
                        recordedLesson = lessonId
                        recordedScore = score
                    },
                    onAskAiTutor = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("lesson_card_sqli-prevention").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ask_ai_tutor_button").assertIsDisplayed()
        composeRule.onNodeWithTag("lesson_detail_sqli-prevention")
            .performScrollToNode(hasTestTag("quiz_option_sqli-q1_1"))
        composeRule.onNodeWithTag("quiz_option_sqli-q1_1").performClick()

        composeRule.onNodeWithTag("lesson_detail_sqli-prevention")
            .performScrollToNode(hasTestTag("quiz_option_sqli-q2_0"))
        composeRule.onNodeWithTag("quiz_option_sqli-q2_0").performClick()

        composeRule.onNodeWithTag("lesson_detail_sqli-prevention")
            .performScrollToNode(hasTestTag("submit_quiz_button"))
        composeRule.onNodeWithTag("submit_quiz_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("lesson_detail_sqli-prevention")
            .performScrollToNode(hasTestTag("quiz_score_text"))
        composeRule.onNodeWithTag("quiz_score_text").assertIsDisplayed()
        assertEquals("sqli-prevention", recordedLesson)
        assertEquals(100, recordedScore)
    }

    @Test
    fun securityToolsScreen_inspectsJwtAndCalculatesCvss() {
        composeRule.setContent {
            CyberAiTheme {
                SecurityToolsScreen(
                    isArabic = false,
                    showMenuButton = true,
                    onOpenDrawer = {},
                    onAskAiWithPrompt = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("jwt_input").assertIsDisplayed()
        composeRule.onNodeWithText("Load Sample Insecure JWT").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("jwt_inspection_results").assertIsDisplayed()

        composeRule.onNodeWithTag("tool_tab_cvss").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cvss_score_value").assertIsDisplayed()
        composeRule.onNodeWithText("9.1").assertIsDisplayed()
    }

    @Test
    fun sqliteConversationCache_persistsAndClearsPerUser() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val cache = SqliteConversationCache(context)
        cache.clearUserCache("u-alpha")
        cache.clearUserCache("u-beta")

        val convA = Conversation("c-a", "u-alpha", "Alpha Audit", "2026-12-23T10:00:00Z", "2026-12-23T10:02:00Z")
        val convB = Conversation("c-b", "u-beta", "Beta Audit", "2026-12-23T10:00:00Z", "2026-12-23T10:01:00Z")
        cache.replaceConversations("u-alpha", listOf(convA))
        cache.replaceConversations("u-beta", listOf(convB))

        val msgA = ChatMessage("m-a", "c-a", "u-alpha", MessageRole.USER, "Check nginx config", "2026-12-23T10:00:00Z")
        cache.replaceMessages("u-alpha", "c-a", listOf(msgA))

        assertEquals(listOf(convA), cache.getCachedConversations("u-alpha"))
        assertEquals(listOf(msgA), cache.getCachedMessages("u-alpha", "c-a"))
        assertEquals(listOf(convB), cache.getCachedConversations("u-beta"))

        cache.clearUserCache("u-alpha")
        assertTrue(cache.getCachedConversations("u-alpha").isEmpty())
        assertTrue(cache.getCachedMessages("u-alpha", "c-a").isEmpty())
        assertEquals(listOf(convB), cache.getCachedConversations("u-beta"))
    }

    @Test
    fun jwtInspector_flagsAlgNoneMissingExpAndSensitiveClaims() {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val header = encoder.encodeToString("""{"alg":"none","typ":"JWT"}""".toByteArray())
        val payload = encoder.encodeToString("""{"sub":"42","password":"oops"}""".toByteArray())
        val token = "$header.$payload."

        val result = JwtInspector.inspect(token, nowEpochSec = 1_700_000_000L)
        assertTrue(result.validStructure)
        assertEquals("none", result.algorithm)
        assertTrue(result.warnings.any { it.contains("CRITICAL", ignoreCase = true) && it.contains("none") })
        assertTrue(result.warnings.any { it.contains("Missing 'exp'") })
        assertTrue(result.warnings.any { it.contains("password") })

        val bad = JwtInspector.inspect("not-a-jwt")
        assertFalse(bad.validStructure)
    }

    @Test
    fun securityToolsScreen_switchesToCodecAndCspTabs() {
        composeRule.setContent {
            CyberAiTheme {
                SecurityToolsScreen(
                    isArabic = false,
                    showMenuButton = true,
                    onOpenDrawer = {},
                    onAskAiWithPrompt = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tool_tab_codec").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("codec_input").assertIsDisplayed()

        composeRule.onNodeWithTag("tool_tab_csp").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("csp_scanner_list")
            .performScrollToNode(hasTestTag("secret_scanner_input"))
        composeRule.onNodeWithTag("secret_scanner_input").assertIsDisplayed()
    }

    @Test
    fun learningLabScreen_displaysInteractiveDrillButton() {
        var requestedPrompt: String? = null
        composeRule.setContent {
            CyberAiTheme {
                LearningLabScreen(
                    preferences = LearnerPreferences(),
                    isArabic = false,
                    showMenuButton = true,
                    onOpenDrawer = {},
                    onCompleteLessonQuiz = { _, _ -> },
                    onAskAiTutor = { requestedPrompt = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("generate_ai_drill_button").assertIsDisplayed().performClick()
        assertTrue(requestedPrompt.orEmpty().contains("drill", ignoreCase = true))
    }

    @Test
    fun accountSettingsDialog_displaysGroupedSecurityAndDataActions() {
        composeRule.setContent {
            CyberAiTheme {
                AccountSettingsDialog(
                    user = AuthenticatedUser("uid-1234567890", "sec@cyberai.test", "google", "tok"),
                    preferences = LearnerPreferences(),
                    isArabic = false,
                    canUseBiometrics = true,
                    onUpdateSkillLevel = {},
                    onUpdateDefaultMode = {},
                    onUpdateAutoRedact = {},
                    onUpdateLanguage = {},
                    onDismiss = {},
                    onRefreshSession = {},
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auto_redact_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("biometric_lock_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("screenshot_guard_switch").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun drawerSheet_rendersCleanSearchAndConversationList() {
        val conv = Conversation("c1", "u1", "OWASP API Top 10", "2026-12-23T10:00:00Z", "2026-12-23T10:05:00Z")
        composeRule.setContent {
            CyberAiTheme {
                CyberDrawerSheet(
                    userEmail = "sec@cyberai.test",
                    activeSection = com.cyberai.app.model.WorkspaceSection.CHAT,
                    completedLessonsCount = 2,
                    conversationsState = ConversationListState.Ready(listOf(conv)),
                    filteredConversations = listOf(conv),
                    activeConversationId = "c1",
                    showSectionSwitcher = false,
                    searchQuery = "",
                    onSearchQueryChange = {},
                    onSelectSection = {},
                    onNewChat = {},
                    onSelectConversation = {},
                    onRenameConversation = {},
                    onDeleteConversation = {},
                    onRetryLoadConversations = {},
                    onOpenAccountSettings = {},
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("new_chat_button").assertIsDisplayed()
        composeRule.onNodeWithTag("search_conversations_input").assertIsDisplayed()
        composeRule.onNodeWithTag("conversation_item_c1").assertIsDisplayed()
        composeRule.onNodeWithTag("account_settings_button").assertIsDisplayed()
    }

    @Test
    fun accountSettingsDialog_switchesThemeAndDisplaysLockNowButton() {
        var selectedTheme: AppThemeMode? = null
        var lockTriggered = false

        composeRule.setContent {
            CyberAiTheme {
                AccountSettingsDialog(
                    user = AuthenticatedUser("uid-1234567890", "sec@cyberai.test", "google", "tok"),
                    preferences = LearnerPreferences(biometricLockEnabled = true),
                    isArabic = false,
                    canUseBiometrics = true,
                    onUpdateSkillLevel = {},
                    onUpdateDefaultMode = {},
                    onUpdateAutoRedact = {},
                    onUpdateLanguage = {},
                    onUpdateThemeMode = { selectedTheme = it },
                    onLockNow = { lockTriggered = true },
                    onDismiss = {},
                    onRefreshSession = {},
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auto_redact_switch").performScrollTo()
        composeRule.onNodeWithTag("theme_chip_light").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppThemeMode.LIGHT, selectedTheme)

        composeRule.onNodeWithTag("lock_app_now_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(lockTriggered)
    }

    @Test
    fun chatScreen_rendersInLightThemeWithFormattedTimestamps() {
        val conv = Conversation(
            id = "c1",
            userId = "u1",
            title = "Light Theme Check",
            createdAt = "2026-12-23T14:35:00Z",
            updatedAt = "2026-12-23T14:35:00Z"
        )
        val messages = listOf(
            ChatMessage("m1", "c1", "u1", MessageRole.USER, "Check TLS config", "2026-12-23T14:35:00Z")
        )
        val state = CyberUiState(
            checkingSession = false,
            user = AuthenticatedUser("u1", "sec@cyberai.test", "google", "token"),
            conversationsState = ConversationListState.Ready(listOf(conv)),
            activeConversationId = "c1",
            messagesState = MessagesState.Ready(messages),
            learnerPreferences = LearnerPreferences(themeMode = AppThemeMode.LIGHT)
        )

        composeRule.setContent {
            CyberAiTheme(themeMode = AppThemeMode.LIGHT) {
                ChatScreen(
                    state = state,
                    isArabic = false,
                    showMenuButton = true,
                    onOpenDrawer = {},
                    onOpenLearningLab = {},
                    onOpenSecurityTools = {},
                    onNewChat = {},
                    onInputChanged = {},
                    onAttachFile = { _, _ -> },
                    onRemoveAttachment = {},
                    onSend = {},
                    onStopGenerating = {},
                    onRegenerateLast = {},
                    onEditMessage = {},
                    onDeleteMessage = {},
                    onExportMarkdown = { null },
                    onSelectMode = {},
                    onStarterClick = {},
                    onRetryLoadMessages = {},
                    onDismissError = {},
                    onDismissNotice = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Light Theme Check").assertIsDisplayed()
        composeRule.onNodeWithText("Check TLS config").assertIsDisplayed()
    }
}
