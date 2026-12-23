package com.cyberai.app

import com.cyberai.app.data.AiChatGateway
import com.cyberai.app.data.AuthGateway
import com.cyberai.app.data.ConversationRemoteDataSource
import com.cyberai.app.data.ConversationRepository
import com.cyberai.app.data.CryptoAndCodecTools
import com.cyberai.app.data.CspPolicyBuilder
import com.cyberai.app.data.CvssAttackComplexity
import com.cyberai.app.data.CvssAttackVector
import com.cyberai.app.data.CvssCalculator
import com.cyberai.app.data.CvssImpact
import com.cyberai.app.data.CvssPrivilegesRequired
import com.cyberai.app.data.CvssScope
import com.cyberai.app.data.CvssSeverity
import com.cyberai.app.data.CvssUserInteraction
import com.cyberai.app.data.HeaderAndEntropyAnalyzer
import com.cyberai.app.data.InMemoryConversationCache
import com.cyberai.app.data.InMemoryPreferencesStore
import com.cyberai.app.data.JwtInspector
import com.cyberai.app.data.LearningCurriculum
import com.cyberai.app.data.LearningProgressGateway
import com.cyberai.app.data.NoOpLearningProgressGateway
import com.cyberai.app.data.SecretRedactor
import com.cyberai.app.model.AppLanguage
import com.cyberai.app.model.AppThemeMode
import com.cyberai.app.model.AuthenticatedUser
import com.cyberai.app.model.ChatMessage
import com.cyberai.app.model.Conversation
import com.cyberai.app.model.ConversationListState
import com.cyberai.app.model.LearnerPreferences
import com.cyberai.app.model.MessageRole
import com.cyberai.app.model.MessagesState
import com.cyberai.app.model.RateLimitException
import com.cyberai.app.model.ResponseMode
import com.cyberai.app.model.SessionExpiredException
import com.cyberai.app.model.SkillLevel
import com.cyberai.app.model.UnauthorizedDataAccessException
import com.cyberai.app.model.WorkspaceSection
import com.cyberai.app.ui.CyberViewModel
import com.cyberai.app.ui.components.MarkdownBlock
import com.cyberai.app.ui.components.MarkdownParser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.Base64

private class FakeAuthGateway(
    var currentUser: AuthenticatedUser? = AuthenticatedUser(
        id = "user-alpha-111",
        email = "alpha@cyberai.test",
        provider = "google",
        accessToken = "jwt-alpha-token"
    )
) : AuthGateway {
    override suspend fun signInWithGoogle() = Unit
    override suspend fun signInWithGitHub() = Unit
    override suspend fun currentSessionUser(): AuthenticatedUser? = currentUser
    override suspend fun requireAuthenticatedUser(): AuthenticatedUser =
        currentUser ?: throw SessionExpiredException()

    override suspend fun refreshSession(): AuthenticatedUser =
        currentUser ?: throw SessionExpiredException()

    override suspend fun signOut() {
        currentUser = null
    }
}

private class InMemoryRlsRemoteDataSource : ConversationRemoteDataSource {
    private val conversations = linkedMapOf<String, Conversation>()
    private val messages = mutableListOf<ChatMessage>()
    private var idCounter = 1
    private var clock = 10

    var failNextMessageInsert: Boolean = false
    var failSecondMessageInsert: Boolean = false
    var failReads: Boolean = false
    private var insertMessageCalls = 0

    override suspend fun listConversations(userId: String): List<Conversation> {
        if (failReads) throw IOException("Network offline")
        return conversations.values
            .filter { it.userId == userId }
            .sortedByDescending { it.updatedAt }
    }

    override suspend fun insertConversation(userId: String, title: String): Conversation {
        val ts = "2026-12-23T10:%02d:00Z".format(clock++)
        val conv = Conversation(
            id = "conv-${idCounter++}",
            userId = userId,
            title = title,
            createdAt = ts,
            updatedAt = ts
        )
        conversations[conv.id] = conv
        return conv
    }

    override suspend fun renameConversation(
        userId: String,
        conversationId: String,
        newTitle: String
    ): Conversation? {
        val existing = conversations[conversationId] ?: return null
        if (existing.userId != userId) return null
        val updated = existing.copy(
            title = newTitle,
            updatedAt = "2026-12-23T10:%02d:00Z".format(clock++)
        )
        conversations[conversationId] = updated
        return updated
    }

    override suspend fun touchConversation(
        userId: String,
        conversationId: String,
        updatedAtIso: String
    ) {
        val existing = conversations[conversationId] ?: return
        if (existing.userId == userId) {
            conversations[conversationId] = existing.copy(updatedAt = updatedAtIso)
        }
    }

    override suspend fun deleteConversation(userId: String, conversationId: String) {
        val existing = conversations[conversationId] ?: return
        if (existing.userId == userId) {
            conversations.remove(conversationId)
            messages.removeAll { it.conversationId == conversationId }
        }
    }

    override suspend fun listMessages(userId: String, conversationId: String): List<ChatMessage> {
        if (failReads) throw IOException("Network offline")
        return messages.filter { it.userId == userId && it.conversationId == conversationId }
    }

    override suspend fun searchMessagesByContent(userId: String, query: String): Set<String> {
        if (failReads) return emptySet()
        return messages
            .filter { it.userId == userId && it.content.contains(query, ignoreCase = true) }
            .mapTo(mutableSetOf()) { it.conversationId }
    }

    override suspend fun insertMessage(
        userId: String,
        conversationId: String,
        role: MessageRole,
        content: String
    ): ChatMessage {
        insertMessageCalls++
        if (failNextMessageInsert || (failSecondMessageInsert && insertMessageCalls == 2)) {
            throw IllegalStateException("Simulated Supabase RLS/DB write failure")
        }
        val owner = conversations[conversationId]
            ?: throw IllegalStateException("Conversation does not exist")
        if (owner.userId != userId) {
            throw UnauthorizedDataAccessException("RLS blocked cross-user message insert")
        }
        val msg = ChatMessage(
            id = "msg-${idCounter++}",
            conversationId = conversationId,
            userId = userId,
            role = role,
            content = content,
            createdAt = "2026-12-23T10:%02d:00Z".format(clock++)
        )
        messages += msg
        return msg
    }

    override suspend fun updateMessage(userId: String, messageId: String, content: String): ChatMessage? {
        val idx = messages.indexOfFirst { it.id == messageId && it.userId == userId }
        if (idx < 0) return null
        val updated = messages[idx].copy(content = content)
        messages[idx] = updated
        return updated
    }

    override suspend fun deleteMessage(userId: String, messageId: String) {
        messages.removeAll { it.id == messageId && it.userId == userId }
    }
}

private class FakeAiChatGateway(
    private val handler: suspend (List<ChatMessage>, String, ResponseMode, SkillLevel, (String) -> Unit) -> String =
        { _, _, _, _, onToken ->
            onToken("## Defense")
            "## Defense\nUse parameterized queries.\n```kotlin\nval q = \"SELECT * FROM users WHERE id = ?\"\n```"
        }
) : AiChatGateway {
    var lastTokenUsed: String? = null
    var lastSkillUsed: SkillLevel? = null
    var lastModeUsed: ResponseMode? = null
    var callCount: Int = 0

    override suspend fun ask(
        messages: List<ChatMessage>,
        accessToken: String,
        mode: ResponseMode,
        skillLevel: SkillLevel,
        onPartialToken: (String) -> Unit
    ): String {
        callCount++
        lastTokenUsed = accessToken
        lastModeUsed = mode
        lastSkillUsed = skillLevel
        return handler(messages, accessToken, mode, skillLevel, onPartialToken)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ConversationAndViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `repository creates conversation, saves messages, and enforces user isolation`() = runTest(dispatcher) {
        val auth = FakeAuthGateway()
        val remote = InMemoryRlsRemoteDataSource()
        val repo = ConversationRepository(auth, remote, dispatcher)

        val conv = repo.createConversation("OWASP SSRF Review")
        repo.saveMessage(conv.id, MessageRole.USER, "How do I stop SSRF?")
        repo.saveMessage(conv.id, MessageRole.ASSISTANT, "Validate URLs and block private IP ranges.")

        assertEquals(1, repo.loadConversations().size)
        assertEquals(2, repo.loadMessages(conv.id).size)

        auth.currentUser = AuthenticatedUser(
            id = "user-beta-222",
            email = "beta@cyberai.test",
            provider = "github",
            accessToken = "jwt-beta-token"
        )
        assertTrue(repo.loadConversations().isEmpty())

        var accessBlocked = false
        try {
            repo.loadMessages(conv.id)
        } catch (_: UnauthorizedDataAccessException) {
            accessBlocked = true
        }
        assertTrue("Cross-user message read must be blocked", accessBlocked)

        var renameBlocked = false
        try {
            repo.renameConversation(conv.id, "Hijacked Title")
        } catch (_: UnauthorizedDataAccessException) {
            renameBlocked = true
        }
        assertTrue("Cross-user rename must be blocked", renameBlocked)
    }

    @Test
    fun `viewmodel sendMessage creates conversation, persists both turns, and updates order`() = runTest(dispatcher) {
        val auth = FakeAuthGateway()
        val remote = InMemoryRlsRemoteDataSource()
        val repo = ConversationRepository(auth, remote, dispatcher)
        val chat = FakeAiChatGateway()
        val vm = CyberViewModel(auth, repo, chat, InMemoryPreferencesStore())
        advanceUntilIdle()

        vm.updateSkillLevel(SkillLevel.BEGINNER)
        vm.updateInputText("How to harden SSH on Ubuntu?")
        vm.sendMessage()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNotNull(state.activeConversationId)
        assertEquals("jwt-alpha-token", chat.lastTokenUsed)
        assertEquals(SkillLevel.BEGINNER, chat.lastSkillUsed)
        assertEquals(1, chat.callCount)
        assertNull(state.chatError)

        val readyConversations = state.conversationsState as ConversationListState.Ready
        assertEquals(1, readyConversations.items.size)

        val readyMessages = state.messagesState as MessagesState.Ready
        assertEquals(2, readyMessages.messages.size)
        assertEquals(MessageRole.USER, readyMessages.messages[0].role)
        assertEquals(MessageRole.ASSISTANT, readyMessages.messages[1].role)

        val exported = vm.exportActiveConversationMarkdown()
        assertNotNull(exported)
        assertTrue(exported!!.contains("## User") && exported.contains("## Cyber AI"))
    }

    @Test
    fun `viewmodel attachCodeFile redacts secrets and switches mode to code review`() = runTest(dispatcher) {
        val auth = FakeAuthGateway()
        val remote = InMemoryRlsRemoteDataSource()
        val repo = ConversationRepository(auth, remote, dispatcher)
        val chat = FakeAiChatGateway()
        val vm = CyberViewModel(auth, repo, chat, InMemoryPreferencesStore())
        advanceUntilIdle()

        vm.attachCodeFile(
            "config.env",
            "AWS_KEY=AKIAIOSFODNN7EXAMPLE\napi_key=\"sk-1234567890abcdefghij1234\""
        )

        val attached = vm.uiState.value.attachedFile
        assertNotNull(attached)
        assertEquals(ResponseMode.CODE_REVIEW, vm.uiState.value.selectedMode)
        assertFalse(attached!!.content.contains("AKIAIOSFODNN7EXAMPLE"))
        assertTrue(attached.redactionCount >= 2)

        vm.sendMessage()
        advanceUntilIdle()

        val readyMessages = vm.uiState.value.messagesState as MessagesState.Ready
        assertTrue(readyMessages.messages[0].content.contains("config.env"))
        assertNull(vm.uiState.value.attachedFile)
    }

    @Test
    fun `viewmodel regenerate and learning tutor integration work properly`() = runTest(dispatcher) {
        val auth = FakeAuthGateway()
        val remote = InMemoryRlsRemoteDataSource()
        val repo = ConversationRepository(auth, remote, dispatcher)
        val chat = FakeAiChatGateway()
        val vm = CyberViewModel(auth, repo, chat, InMemoryPreferencesStore())
        advanceUntilIdle()

        vm.recordLessonQuizCompletion("sqli-prevention", 100)
        assertTrue("sqli-prevention" in vm.uiState.value.learnerPreferences.completedLessonIds)
        assertEquals(100, vm.uiState.value.learnerPreferences.quizBestScores["sqli-prevention"])

        vm.switchSection(WorkspaceSection.LEARNING_LAB)
        assertEquals(WorkspaceSection.LEARNING_LAB, vm.uiState.value.activeSection)

        vm.launchTutorFromLesson("Explain SQL injection edge cases")
        advanceUntilIdle()

        assertEquals(WorkspaceSection.CHAT, vm.uiState.value.activeSection)
        assertEquals(ResponseMode.LEARN, chat.lastModeUsed)
        assertEquals(1, chat.callCount)

        vm.regenerateLastResponse()
        advanceUntilIdle()
        assertEquals(2, chat.callCount)
        val msgs = (vm.uiState.value.messagesState as MessagesState.Ready).messages
        assertEquals(3, msgs.size)
    }

    @Test
    fun `viewmodel shows error and avoids AI call if saving user message fails`() = runTest(dispatcher) {
        val auth = FakeAuthGateway()
        val remote = InMemoryRlsRemoteDataSource().apply {
            failNextMessageInsert = true
        }
        val repo = ConversationRepository(auth, remote, dispatcher)
        val chat = FakeAiChatGateway()
        val vm = CyberViewModel(auth, repo, chat, InMemoryPreferencesStore())
        advanceUntilIdle()

        vm.updateInputText("Test SQLi prevention")
        vm.sendMessage()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(0, chat.callCount)
        assertNotNull(state.chatError)
        assertEquals("Test SQLi prevention", state.inputText)
    }

    @Test
    fun `viewmodel shows clear error if saving assistant reply fails`() = runTest(dispatcher) {
        val auth = FakeAuthGateway()
        val remote = InMemoryRlsRemoteDataSource().apply {
            failSecondMessageInsert = true
        }
        val repo = ConversationRepository(auth, remote, dispatcher)
        val chat = FakeAiChatGateway()
        val vm = CyberViewModel(auth, repo, chat, InMemoryPreferencesStore())
        advanceUntilIdle()

        vm.updateInputText("Explain CORS")
        vm.sendMessage()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.chatError.orEmpty().contains("not saved", ignoreCase = true))
        val readyMessages = state.messagesState as MessagesState.Ready
        assertEquals(1, readyMessages.messages.size)
        assertEquals(MessageRole.USER, readyMessages.messages[0].role)
    }

    @Test
    fun `viewmodel stopGenerating cancels in-flight AI request cleanly`() = runTest(dispatcher) {
        val auth = FakeAuthGateway()
        val remote = InMemoryRlsRemoteDataSource()
        val repo = ConversationRepository(auth, remote, dispatcher)
        val gate = CompletableDeferred<String>()
        val chat = FakeAiChatGateway { _, _, _, _, _ -> gate.await() }
        val vm = CyberViewModel(auth, repo, chat, InMemoryPreferencesStore())
        advanceUntilIdle()

        vm.updateInputText("Analyze firewall rules")
        vm.sendMessage()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isGenerating)
        vm.stopGenerating()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(false, state.isGenerating)
        assertEquals("Generation stopped.", state.statusNotice)
        val readyMessages = state.messagesState as MessagesState.Ready
        assertEquals(1, readyMessages.messages.size)
    }

    @Test
    fun `viewmodel search, rename, delete, and signOut work cleanly`() = runTest(dispatcher) {
        val auth = FakeAuthGateway()
        val remote = InMemoryRlsRemoteDataSource()
        val repo = ConversationRepository(auth, remote, dispatcher)
        val c1 = repo.createConversation("Firewall Audit")
        val c2 = repo.createConversation("JWT Security")
        val vm = CyberViewModel(auth, repo, FakeAiChatGateway(), InMemoryPreferencesStore())
        advanceUntilIdle()

        vm.updateSearchQuery("JWT")
        assertEquals(listOf(c2), vm.uiState.value.filteredConversations)

        vm.updateSearchQuery("")
        vm.requestRename(c1)
        vm.confirmRename("UFW Firewall Hardening")
        advanceUntilIdle()
        val renamed = (vm.uiState.value.conversationsState as ConversationListState.Ready)
            .items.first { it.id == c1.id }
        assertEquals("UFW Firewall Hardening", renamed.title)

        vm.selectConversation(c2.id)
        advanceUntilIdle()
        vm.requestDelete(c2)
        vm.confirmDelete()
        advanceUntilIdle()
        assertNull(vm.uiState.value.activeConversationId)
        assertTrue(vm.uiState.value.messagesState is MessagesState.NewChat)

        vm.signOut()
        advanceUntilIdle()
        assertNull(vm.uiState.value.user)
    }

    @Test
    fun `secret redactor masks common credentials and preserves code context`() {
        val raw = """
            val github = "ghp_1234567890abcdef1234567890abcdef"
            password=SuperSecretPassword123!
            Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.abc123def456
        """.trimIndent()

        val result = SecretRedactor.redact(raw)
        assertTrue(result.redactedCount >= 3)
        assertFalse(result.sanitizedText.contains("ghp_123456"))
        assertFalse(result.sanitizedText.contains("SuperSecretPassword123!"))
        assertTrue(result.sanitizedText.contains("[REDACTED_"))
    }

    @Test
    fun `markdown parser extracts headings, bullets, code blocks, and tables`() {
        val md = """
            ## Hardening Steps
            - Disable root SSH login
            1. Enable `ufw`
            | Control | Risk |
            | --- | --- |
            | SSH Root | High |
            ```bash
            sudo ufw enable
            ```
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertTrue(blocks[0] is MarkdownBlock.Heading)
        assertTrue(blocks[1] is MarkdownBlock.BulletItem)
        assertTrue(blocks[2] is MarkdownBlock.NumberedItem)
        val table = blocks[3] as MarkdownBlock.Table
        assertEquals(listOf("Control", "Risk"), table.headers)
        assertEquals(listOf(listOf("SSH Root", "High")), table.rows)
        val code = blocks[4] as MarkdownBlock.CodeBlock
        assertEquals("bash", code.language)
        assertEquals("sudo ufw enable", code.code)
    }

    @Test
    fun `offline cache fallback serves cached conversations and messages and clears on signOut`() = runTest(dispatcher) {
        val auth = FakeAuthGateway()
        val remote = InMemoryRlsRemoteDataSource()
        val cache = InMemoryConversationCache()
        val repo = ConversationRepository(auth, remote, dispatcher, cache)

        val conv = repo.createConversation("Cached Incident Log")
        repo.saveMessage(conv.id, MessageRole.USER, "Analyze auth.log")
        repo.saveMessage(conv.id, MessageRole.ASSISTANT, "Check failed SSH attempts.")

        // Warm cache while online
        assertFalse(repo.loadConversationsWithCacheFallback().fromOfflineCache)
        assertFalse(repo.loadMessagesWithCacheFallback(conv.id).fromOfflineCache)

        // Simulate offline
        remote.failReads = true
        val offlineConvs = repo.loadConversationsWithCacheFallback()
        assertTrue(offlineConvs.fromOfflineCache)
        assertEquals(1, offlineConvs.data.size)

        val offlineMsgs = repo.loadMessagesWithCacheFallback(conv.id)
        assertTrue(offlineMsgs.fromOfflineCache)
        assertEquals(2, offlineMsgs.data.size)

        val vm = CyberViewModel(
            authGateway = auth,
            conversationStore = repo,
            chatGateway = FakeAiChatGateway(),
            preferencesStore = InMemoryPreferencesStore(),
            learningProgressGateway = NoOpLearningProgressGateway()
        )
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isOfflineMode)

        vm.signOut()
        advanceUntilIdle()
        assertTrue(cache.getCachedConversations("user-alpha-111").isEmpty())
    }

    @Test
    fun `viewmodel edit and resend updates user message prunes trailing messages and generates new reply`() = runTest(dispatcher) {
        val auth = FakeAuthGateway()
        val remote = InMemoryRlsRemoteDataSource()
        val repo = ConversationRepository(auth, remote, dispatcher, InMemoryConversationCache())
        val chat = FakeAiChatGateway()
        val vm = CyberViewModel(auth, repo, chat, InMemoryPreferencesStore())
        advanceUntilIdle()

        vm.updateInputText("Explain XSS")
        vm.sendMessage()
        advanceUntilIdle()

        val initialMsgs = (vm.uiState.value.messagesState as MessagesState.Ready).messages
        assertEquals(2, initialMsgs.size)

        vm.requestEditMessage(initialMsgs[0])
        assertNotNull(vm.uiState.value.editMessageTarget)
        vm.confirmEditAndResend("Explain Stored XSS with CSP defense")
        advanceUntilIdle()

        val updatedMsgs = (vm.uiState.value.messagesState as MessagesState.Ready).messages
        assertEquals(2, updatedMsgs.size)
        assertEquals("Explain Stored XSS with CSP defense", updatedMsgs[0].content)
        assertEquals(MessageRole.ASSISTANT, updatedMsgs[1].role)
        assertEquals(2, chat.callCount)
    }

    @Test
    fun `viewmodel deleteMessage removes individual message cleanly`() = runTest(dispatcher) {
        val auth = FakeAuthGateway()
        val remote = InMemoryRlsRemoteDataSource()
        val repo = ConversationRepository(auth, remote, dispatcher, InMemoryConversationCache())
        val vm = CyberViewModel(auth, repo, FakeAiChatGateway(), InMemoryPreferencesStore())
        advanceUntilIdle()

        vm.updateInputText("Explain CSRF tokens")
        vm.sendMessage()
        advanceUntilIdle()

        val msgs = (vm.uiState.value.messagesState as MessagesState.Ready).messages
        assertEquals(2, msgs.size)

        vm.requestDeleteMessage(msgs[1])
        vm.confirmDeleteMessage()
        advanceUntilIdle()

        val remaining = (vm.uiState.value.messagesState as MessagesState.Ready).messages
        assertEquals(1, remaining.size)
        assertEquals(MessageRole.USER, remaining[0].role)
    }

    @Test
    fun `cvss calculator computes standard CVSS 3_1 scores and severities accurately`() {
        val critical = CvssCalculator.calculate(
            av = CvssAttackVector.NETWORK,
            ac = CvssAttackComplexity.LOW,
            pr = CvssPrivilegesRequired.NONE,
            ui = CvssUserInteraction.NONE,
            scope = CvssScope.UNCHANGED,
            c = CvssImpact.HIGH,
            i = CvssImpact.HIGH,
            a = CvssImpact.HIGH
        )
        assertEquals(9.8, critical.score, 0.01)
        assertEquals(CvssSeverity.CRITICAL, critical.severity)
        assertEquals("CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H", critical.vector)

        val defaultCalc = CvssCalculator.calculate(
            av = CvssAttackVector.NETWORK,
            ac = CvssAttackComplexity.LOW,
            pr = CvssPrivilegesRequired.NONE,
            ui = CvssUserInteraction.NONE,
            scope = CvssScope.UNCHANGED,
            c = CvssImpact.HIGH,
            i = CvssImpact.HIGH,
            a = CvssImpact.NONE
        )
        assertEquals(9.1, defaultCalc.score, 0.01)
    }

    @Test
    fun `header and entropy analyzer flags missing headers and estimates password bits`() {
        val findings = HeaderAndEntropyAnalyzer.analyzeHeaders(
            """
            Strict-Transport-Security: max-age=31536000
            Access-Control-Allow-Origin: *
            X-Powered-By: Express
            """.trimIndent()
        )
        assertTrue(findings.any { it.header == "Strict-Transport-Security" && it.isPass })
        assertTrue(findings.any { it.header == "Content-Security-Policy" && !it.isPass })
        assertTrue(findings.any { it.header == "Access-Control-Allow-Origin" && !it.isPass })
        assertTrue(findings.any { it.header == "X-Powered-By" && !it.isPass })

        val (weakBits, _) = HeaderAndEntropyAnalyzer.estimatePasswordEntropyBits("abc123")
        val (strongBits, _) = HeaderAndEntropyAnalyzer.estimatePasswordEntropyBits("Cyb3r!Def#2026$99")
        assertTrue(weakBits < 40.0)
        assertTrue(strongBits >= 80.0)
    }

    @Test
    fun `viewmodel pinning sorts pinned first and deep search matches message content`() = runTest(dispatcher) {
        val auth = FakeAuthGateway()
        val remote = InMemoryRlsRemoteDataSource()
        val cache = InMemoryConversationCache()
        val repo = ConversationRepository(auth, remote, dispatcher, cache)

        val c1 = repo.createConversation("Firewall Notes")
        repo.saveMessage(c1.id, MessageRole.USER, "Check nftables masquerade rule")
        val c2 = repo.createConversation("Docker Review")
        repo.saveMessage(c2.id, MessageRole.USER, "Drop CAP_NET_RAW on containers")

        val vm = CyberViewModel(auth, repo, FakeAiChatGateway(), InMemoryPreferencesStore())
        advanceUntilIdle()

        // By updatedAt descending, c2 is first; pinning c1 moves it to index 0
        assertEquals(listOf(c2.id, c1.id), vm.uiState.value.filteredConversations.map { it.id })
        vm.togglePinConversation(c1.id)
        assertEquals(listOf(c1.id, c2.id), vm.uiState.value.filteredConversations.map { it.id })

        // Deep search finds c1 by cached message content even though title doesn't mention nftables
        vm.updateSearchQuery("nftables")
        advanceUntilIdle()
        assertEquals(listOf(c1.id), vm.uiState.value.filteredConversations.map { it.id })
    }

    @Test
    fun `viewmodel bookmarking and confirmPurgeAllData wipe conversations and user-scoped prefs`() = runTest(dispatcher) {
        val auth = FakeAuthGateway()
        val remote = InMemoryRlsRemoteDataSource()
        val cache = InMemoryConversationCache()
        val repo = ConversationRepository(auth, remote, dispatcher, cache)
        val prefs = InMemoryPreferencesStore()
        val vm = CyberViewModel(auth, repo, FakeAiChatGateway(), prefs)
        advanceUntilIdle()

        vm.updateInputText("Analyze OAuth PKCE flow")
        vm.sendMessage()
        advanceUntilIdle()

        val convId = vm.uiState.value.activeConversationId!!
        val msgs = (vm.uiState.value.messagesState as MessagesState.Ready).messages
        vm.togglePinConversation(convId)
        vm.toggleBookmarkMessage(msgs[1].id)
        vm.toggleBookmarkedFilter()

        assertTrue(convId in vm.uiState.value.learnerPreferences.pinnedConversationIds)
        assertTrue(msgs[1].id in vm.uiState.value.learnerPreferences.bookmarkedMessageIds)
        assertTrue(vm.uiState.value.showBookmarkedOnly)

        // Switching to a new chat resets showBookmarkedOnly so new chats aren't stuck filtered
        vm.startNewChat()
        assertFalse(vm.uiState.value.showBookmarkedOnly)

        vm.selectConversation(convId)
        advanceUntilIdle()
        vm.toggleBookmarkedFilter()
        assertTrue(vm.uiState.value.showBookmarkedOnly)

        vm.requestPurgeDataDialog()
        assertTrue(vm.uiState.value.showPurgeDataDialog)
        vm.confirmPurgeAllData()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.showPurgeDataDialog)
        assertNull(vm.uiState.value.activeConversationId)
        assertTrue(vm.uiState.value.messagesState is MessagesState.NewChat)
        assertTrue((vm.uiState.value.conversationsState as ConversationListState.Ready).items.isEmpty())
        assertTrue(cache.getCachedConversations("user-alpha-111").isEmpty())
        assertTrue(vm.uiState.value.learnerPreferences.pinnedConversationIds.isEmpty())
        assertTrue(vm.uiState.value.learnerPreferences.bookmarkedMessageIds.isEmpty())
    }

    @Test
    fun `codec hash hmac csp builder and expanded curriculum work properly`() {
        val sample = "CyberAI:PKCE?ok=1&lang=ar"
        val b64 = CryptoAndCodecTools.encodeBase64(sample)
        assertEquals(sample, CryptoAndCodecTools.decodeBase64(b64).getOrNull())

        val b64Url = CryptoAndCodecTools.encodeBase64(sample, urlSafe = true)
        assertEquals(sample, CryptoAndCodecTools.decodeBase64(b64Url).getOrNull())

        val urlEncoded = CryptoAndCodecTools.encodeUrl(sample)
        assertEquals(sample, CryptoAndCodecTools.decodeUrl(urlEncoded).getOrNull())

        val hex = CryptoAndCodecTools.encodeHex("abc")
        assertEquals("616263", hex)
        assertEquals("abc", CryptoAndCodecTools.decodeHex(hex).getOrNull())

        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            CryptoAndCodecTools.sha256Hex("abc")
        )
        assertEquals(128, CryptoAndCodecTools.sha512Hex("abc").length)
        assertEquals(64, CryptoAndCodecTools.hmacSha256Hex("payload", "secret-key").length)

        val strictCsp = CspPolicyBuilder.build(
            blockInlineScripts = true,
            blockObjectEmbed = true,
            blockFraming = true,
            upgradeInsecureRequests = true
        )
        assertTrue(strictCsp.contains("script-src 'self'"))
        assertFalse(strictCsp.contains("unsafe-inline"))
        assertTrue(strictCsp.contains("frame-ancestors 'none'"))
        assertTrue(strictCsp.contains("object-src 'none'"))
        assertTrue(strictCsp.contains("upgrade-insecure-requests"))

        assertEquals(8, LearningCurriculum.tracks.size)
        assertTrue(LearningCurriculum.tracks.any { it.id == "mobile-masvs" })
        assertTrue(LearningCurriculum.tracks.any { it.id == "containers-k8s" })
        assertTrue(LearningCurriculum.tracks.any { it.id == "applied-crypto" })
        assertTrue(LearningCurriculum.tracks.any { it.id == "cloud-cicd" })
    }

    @Test
    fun `viewmodel supports themeMode and Arabic localized status notices and rate limit errors`() = runTest(dispatcher) {
        val auth = FakeAuthGateway()
        val remote = InMemoryRlsRemoteDataSource()
        val repo = ConversationRepository(auth, remote, dispatcher)
        val chat = FakeAiChatGateway { _, _, _, _, _ ->
            throw RateLimitException(retryAfterSeconds = 12, message = "Rate limit reached (429). Wait 12s and retry.")
        }
        val vm = CyberViewModel(auth, repo, chat, InMemoryPreferencesStore())
        advanceUntilIdle()

        vm.updateThemeMode(AppThemeMode.LIGHT)
        assertEquals(AppThemeMode.LIGHT, vm.uiState.value.learnerPreferences.themeMode)

        vm.updateAppLanguage(AppLanguage.ARABIC)
        vm.clearLocalOfflineCache()
        advanceUntilIdle()
        assertEquals("تم مسح التخزين المحلي المشفّر.", vm.uiState.value.statusNotice)

        vm.updateInputText("اختبار حد الطلبات")
        vm.sendMessage()
        advanceUntilIdle()
        val err = vm.uiState.value.chatError.orEmpty()
        assertTrue(err.contains("429"))
        assertTrue(err.contains("12"))
        assertTrue(err.contains("انتظر"))

        vm.stopGenerating()
        assertEquals("تم إيقاف التوليد.", vm.uiState.value.statusNotice)
    }

    @Test
    fun `viewmodel deep search merges cloud message matches even when local cache is empty`() = runTest(dispatcher) {
        val auth = FakeAuthGateway()
        val remote = InMemoryRlsRemoteDataSource()
        val cache = InMemoryConversationCache()
        val repo = ConversationRepository(auth, remote, dispatcher, cache)

        val c1 = remote.insertConversation("user-alpha-111", "Active Directory Audit")
        remote.insertMessage("user-alpha-111", c1.id, MessageRole.USER, "Check Kerberoasting SPN exposure")
        val c2 = remote.insertConversation("user-alpha-111", "General Notes")
        remote.insertMessage("user-alpha-111", c2.id, MessageRole.USER, "Nothing special")

        val vm = CyberViewModel(auth, repo, FakeAiChatGateway(), InMemoryPreferencesStore())
        advanceUntilIdle()

        // Local cache has no messages for c1, so cloud searchMessagesByContent must find c1
        assertTrue(cache.getCachedMessages("user-alpha-111", c1.id).isEmpty())
        vm.updateSearchQuery("kerberoasting")
        advanceUntilIdle()
        assertEquals(listOf(c1.id), vm.uiState.value.filteredConversations.map { it.id })
    }
}
