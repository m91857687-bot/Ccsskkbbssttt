package com.cyberai.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cyberai.app.data.AiChatGateway
import com.cyberai.app.data.AuthGateway
import com.cyberai.app.data.CloudflareChatRepository
import com.cyberai.app.data.ConversationRepository
import com.cyberai.app.data.ConversationStore
import com.cyberai.app.data.InMemoryConversationCache
import com.cyberai.app.data.InMemoryPreferencesStore
import com.cyberai.app.data.LearningProgressGateway
import com.cyberai.app.data.NoOpLearningProgressGateway
import com.cyberai.app.data.PreferencesStore
import com.cyberai.app.data.RedactionResult
import com.cyberai.app.data.SecretRedactor
import com.cyberai.app.data.SharedPreferencesStore
import com.cyberai.app.data.SqliteConversationCache
import com.cyberai.app.data.SupabaseAuthRepository
import com.cyberai.app.data.SupabaseLearningProgressRepository
import com.cyberai.app.model.AppLanguage
import com.cyberai.app.model.AppThemeMode
import com.cyberai.app.model.AttachedCodeFile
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
import com.cyberai.app.model.WorkspaceSection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class CyberUiState(
    val checkingSession: Boolean = true,
    val authBusy: Boolean = false,
    val user: AuthenticatedUser? = null,
    val authError: String? = null,
    val activeSection: WorkspaceSection = WorkspaceSection.CHAT,
    val isOfflineMode: Boolean = false,
    val conversationsState: ConversationListState = ConversationListState.Loading,
    val searchQuery: String = "",
    val contentMatchedConversationIds: Set<String> = emptySet(),
    val activeConversationId: String? = null,
    val messagesState: MessagesState = MessagesState.NewChat,
    val showBookmarkedOnly: Boolean = false,
    val inputText: String = "",
    val attachedFile: AttachedCodeFile? = null,
    val selectedMode: ResponseMode = ResponseMode.AUTO,
    val isGenerating: Boolean = false,
    val streamingAnswer: String = "",
    val isSavingMessage: Boolean = false,
    val chatError: String? = null,
    val statusNotice: String? = null,
    val showAccountDialog: Boolean = false,
    val showPurgeDataDialog: Boolean = false,
    val renameTarget: Conversation? = null,
    val deleteTarget: Conversation? = null,
    val editMessageTarget: ChatMessage? = null,
    val deleteMessageTarget: ChatMessage? = null,
    val learnerPreferences: LearnerPreferences = LearnerPreferences()
) {
    val activeConversation: Conversation?
        get() {
            val id = activeConversationId ?: return null
            val ready = conversationsState as? ConversationListState.Ready ?: return null
            return ready.items.firstOrNull { it.id == id }
        }

    val filteredConversations: List<Conversation>
        get() {
            val items = (conversationsState as? ConversationListState.Ready)?.items.orEmpty()
            val query = searchQuery.trim()
            val matched = if (query.isEmpty()) {
                items
            } else {
                items.filter {
                    it.title.contains(query, ignoreCase = true) ||
                        it.id in contentMatchedConversationIds
                }
            }
            val pinned = learnerPreferences.pinnedConversationIds
            return matched.sortedWith(
                compareByDescending<Conversation> { it.id in pinned }
                    .thenByDescending { it.updatedAt }
            )
        }
}

class CyberViewModel(
    private val authGateway: AuthGateway = SupabaseAuthRepository(),
    private val conversationStore: ConversationStore = ConversationRepository(authGateway),
    private val chatGateway: AiChatGateway = CloudflareChatRepository(),
    private val preferencesStore: PreferencesStore = InMemoryPreferencesStore(),
    private val learningProgressGateway: LearningProgressGateway = NoOpLearningProgressGateway()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CyberUiState(
            selectedMode = preferencesStore.preferences.value.defaultMode,
            learnerPreferences = preferencesStore.preferences.value
        )
    )
    val uiState: StateFlow<CyberUiState> = _uiState.asStateFlow()

    private var generationJob: Job? = null

    init {
        viewModelScope.launch {
            preferencesStore.preferences.collect { prefs ->
                _uiState.update { it.copy(learnerPreferences = prefs) }
            }
        }
        refreshSession()
    }

    fun refreshSession() {
        viewModelScope.launch {
            val hadUser = _uiState.value.user != null
            if (!hadUser) {
                _uiState.update { it.copy(checkingSession = true) }
            }
            try {
                val sessionUser = authGateway.currentSessionUser()
                val previousUserId = _uiState.value.user?.id
                _uiState.update {
                    it.copy(
                        checkingSession = false,
                        user = sessionUser,
                        authError = null
                    )
                }
                if (sessionUser != null && (previousUserId != sessionUser.id ||
                        _uiState.value.conversationsState !is ConversationListState.Ready)
                ) {
                    loadConversations()
                    syncLearningProgressOnLogin()
                } else if (sessionUser == null && previousUserId != null) {
                    resetToSignedOutState()
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        checkingSession = false,
                        authError = localizeError(
                            e,
                            fallbackEn = "Could not verify the saved session.",
                            fallbackAr = "تعذر التحقق من الجلسة المحفوظة."
                        )
                    )
                }
            }
        }
    }

    private fun syncLearningProgressOnLogin() {
        viewModelScope.launch {
            runCatching {
                val merged = learningProgressGateway.pullAndMerge(preferencesStore.preferences.value)
                preferencesStore.replaceFromSync(merged)
                _uiState.update {
                    it.copy(
                        selectedMode = merged.defaultMode,
                        learnerPreferences = merged
                    )
                }
            }
        }
    }

    private fun pushLearningProgress() {
        val snapshot = preferencesStore.preferences.value
        viewModelScope.launch {
            runCatching {
                learningProgressGateway.push(snapshot)
            }
        }
    }

    fun googleLogin() = startOAuth { authGateway.signInWithGoogle() }

    fun githubLogin() = startOAuth { authGateway.signInWithGitHub() }

    private fun startOAuth(action: suspend () -> Unit) {
        if (_uiState.value.authBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null) }
            try {
                action()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        authError = localizeError(
                            e,
                            fallbackEn = "Sign-in failed. Check your configuration and try again.",
                            fallbackAr = "فشل تسجيل الدخول. تحقق من الإعدادات ثم أعد المحاولة."
                        )
                    )
                }
            } finally {
                _uiState.update { it.copy(authBusy = false) }
            }
        }
    }

    fun signOut() {
        generationJob?.cancel()
        generationJob = null
        val userId = _uiState.value.user?.id
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, showAccountDialog = false) }
            try {
                authGateway.signOut()
                if (!userId.isNullOrBlank()) {
                    runCatching { conversationStore.clearOfflineCacheForUser(userId) }
                }
                resetToSignedOutState()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        authBusy = false,
                        chatError = localizeError(
                            e,
                            fallbackEn = "Could not sign out.",
                            fallbackAr = "تعذر تسجيل الخروج."
                        )
                    )
                }
            }
        }
    }

    private fun resetToSignedOutState() {
        val prefs = preferencesStore.preferences.value
        _uiState.value = CyberUiState(
            checkingSession = false,
            authBusy = false,
            user = null,
            selectedMode = prefs.defaultMode,
            learnerPreferences = prefs,
            conversationsState = ConversationListState.Loading,
            messagesState = MessagesState.NewChat
        )
    }

    fun switchSection(section: WorkspaceSection) {
        _uiState.update { it.copy(activeSection = section) }
    }

    fun loadConversations() {
        viewModelScope.launch {
            _uiState.update { it.copy(conversationsState = ConversationListState.Loading) }
            try {
                val result = conversationStore.loadConversationsWithCacheFallback()
                _uiState.update { state ->
                    val stillExists = state.activeConversationId == null ||
                        result.data.any { it.id == state.activeConversationId }
                    state.copy(
                        isOfflineMode = result.fromOfflineCache,
                        conversationsState = ConversationListState.Ready(result.data),
                        activeConversationId = if (stillExists) state.activeConversationId else null,
                        messagesState = if (stillExists) state.messagesState else MessagesState.NewChat
                    )
                }
            } catch (e: SessionExpiredException) {
                handleSessionExpired(e.message)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        conversationsState = ConversationListState.Error(
                            localizeError(
                                e,
                                fallbackEn = "Failed to load conversations.",
                                fallbackAr = "تعذر تحميل المحادثات."
                            )
                        )
                    )
                }
            }
        }
    }

    fun selectConversation(conversationId: String) {
        _uiState.update { it.copy(activeSection = WorkspaceSection.CHAT) }
        if (_uiState.value.activeConversationId == conversationId &&
            _uiState.value.messagesState is MessagesState.Ready
        ) {
            return
        }
        generationJob?.cancel()
        generationJob = null
        _uiState.update {
            it.copy(
                activeConversationId = conversationId,
                messagesState = MessagesState.Loading,
                showBookmarkedOnly = false,
                isGenerating = false,
                streamingAnswer = "",
                isSavingMessage = false,
                chatError = null,
                statusNotice = null
            )
        }
        viewModelScope.launch {
            try {
                val result = conversationStore.loadMessagesWithCacheFallback(conversationId)
                if (_uiState.value.activeConversationId == conversationId) {
                    _uiState.update {
                        it.copy(
                            isOfflineMode = result.fromOfflineCache,
                            messagesState = MessagesState.Ready(result.data)
                        )
                    }
                }
            } catch (e: SessionExpiredException) {
                handleSessionExpired(e.message)
            } catch (e: Exception) {
                if (_uiState.value.activeConversationId == conversationId) {
                    _uiState.update {
                        it.copy(
                            messagesState = MessagesState.Error(
                                localizeError(
                                    e,
                                    fallbackEn = "Could not load conversation messages.",
                                    fallbackAr = "تعذر تحميل رسائل المحادثة."
                                )
                            )
                        )
                    }
                }
            }
        }
    }

    fun startNewChat() {
        generationJob?.cancel()
        generationJob = null
        _uiState.update {
            it.copy(
                activeSection = WorkspaceSection.CHAT,
                activeConversationId = null,
                messagesState = MessagesState.NewChat,
                showBookmarkedOnly = false,
                isGenerating = false,
                streamingAnswer = "",
                isSavingMessage = false,
                chatError = null,
                statusNotice = null
            )
        }
    }

    fun updateSearchQuery(query: String) {
        val trimmed = query.trim()
        val activeConvId = _uiState.value.activeConversationId
        val activeMatches = if (trimmed.isNotEmpty() && activeConvId != null) {
            val loaded = (_uiState.value.messagesState as? MessagesState.Ready)?.messages.orEmpty()
            if (loaded.any { it.content.contains(trimmed, ignoreCase = true) }) setOf(activeConvId) else emptySet()
        } else {
            emptySet()
        }
        _uiState.update {
            it.copy(
                searchQuery = query,
                contentMatchedConversationIds = activeMatches
            )
        }
        if (trimmed.isNotEmpty()) {
            viewModelScope.launch {
                val cachedMatches = runCatching {
                    conversationStore.searchCachedConversationIdsByContent(trimmed)
                }.getOrDefault(emptySet())
                _uiState.update { state ->
                    if (state.searchQuery.trim() == trimmed) {
                        state.copy(contentMatchedConversationIds = activeMatches + cachedMatches)
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun updateInputText(value: String) {
        _uiState.update { it.copy(inputText = value) }
    }

    fun selectResponseMode(mode: ResponseMode) {
        _uiState.update { it.copy(selectedMode = mode) }
    }

    fun updateSkillLevel(level: SkillLevel) {
        preferencesStore.setSkillLevel(level)
        _uiState.update { it.copy(learnerPreferences = preferencesStore.preferences.value) }
        pushLearningProgress()
    }

    fun updateDefaultMode(mode: ResponseMode) {
        preferencesStore.setDefaultMode(mode)
        _uiState.update {
            it.copy(
                selectedMode = mode,
                learnerPreferences = preferencesStore.preferences.value
            )
        }
        pushLearningProgress()
    }

    fun updateAutoRedactSecrets(enabled: Boolean) {
        preferencesStore.setAutoRedactSecrets(enabled)
        _uiState.update { it.copy(learnerPreferences = preferencesStore.preferences.value) }
    }

    fun updateAppLanguage(language: AppLanguage) {
        preferencesStore.setAppLanguage(language)
        _uiState.update { it.copy(learnerPreferences = preferencesStore.preferences.value) }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        preferencesStore.setThemeMode(mode)
        _uiState.update { it.copy(learnerPreferences = preferencesStore.preferences.value) }
    }

    fun updateBiometricLock(enabled: Boolean) {
        preferencesStore.setBiometricLockEnabled(enabled)
        _uiState.update { it.copy(learnerPreferences = preferencesStore.preferences.value) }
    }

    fun updateScreenshotProtection(enabled: Boolean) {
        preferencesStore.setScreenshotProtectionEnabled(enabled)
        _uiState.update { it.copy(learnerPreferences = preferencesStore.preferences.value) }
    }

    fun togglePinConversation(conversationId: String) {
        preferencesStore.togglePinnedConversation(conversationId)
        _uiState.update { it.copy(learnerPreferences = preferencesStore.preferences.value) }
        pushLearningProgress()
    }

    fun toggleBookmarkMessage(messageId: String) {
        preferencesStore.toggleBookmarkedMessage(messageId)
        _uiState.update { it.copy(learnerPreferences = preferencesStore.preferences.value) }
        pushLearningProgress()
    }

    fun toggleBookmarkedFilter() {
        _uiState.update { it.copy(showBookmarkedOnly = !it.showBookmarkedOnly) }
    }

    fun clearLocalOfflineCache() {
        val userId = _uiState.value.user?.id ?: return
        viewModelScope.launch {
            runCatching { conversationStore.clearOfflineCacheForUser(userId) }
            _uiState.update {
                it.copy(
                    statusNotice = msg(
                        en = "Local offline cache cleared.",
                        ar = "تم مسح التخزين المحلي المشفّر."
                    )
                )
            }
        }
    }

    fun requestPurgeDataDialog() {
        _uiState.update { it.copy(showPurgeDataDialog = true) }
    }

    fun dismissPurgeDataDialog() {
        _uiState.update { it.copy(showPurgeDataDialog = false) }
    }

    fun confirmPurgeAllData() {
        _uiState.update { it.copy(showPurgeDataDialog = false, showAccountDialog = false, chatError = null) }
        viewModelScope.launch {
            try {
                generationJob?.cancel()
                generationJob = null
                conversationStore.purgeAllUserData()
                preferencesStore.clearUserScopedData()
                pushLearningProgress()
                _uiState.update {
                    it.copy(
                        conversationsState = ConversationListState.Ready(emptyList()),
                        activeConversationId = null,
                        messagesState = MessagesState.NewChat,
                        showBookmarkedOnly = false,
                        searchQuery = "",
                        contentMatchedConversationIds = emptySet(),
                        isGenerating = false,
                        streamingAnswer = "",
                        learnerPreferences = preferencesStore.preferences.value,
                        statusNotice = msg(
                            en = "All cloud conversations and local data purged.",
                            ar = "تم حذف جميع المحادثات السحابية والبيانات المحلية."
                        )
                    )
                }
            } catch (e: SessionExpiredException) {
                handleSessionExpired(e.message)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        chatError = localizeError(
                            e,
                            fallbackEn = "Failed to purge user data.",
                            fallbackAr = "تعذر حذف بيانات المستخدم."
                        )
                    )
                }
            }
        }
    }

    fun recordLessonQuizCompletion(lessonId: String, scorePercent: Int) {
        preferencesStore.recordLessonCompleted(lessonId, scorePercent)
        _uiState.update { it.copy(learnerPreferences = preferencesStore.preferences.value) }
        pushLearningProgress()
    }

    fun launchTutorFromLesson(prompt: String) {
        startNewChat()
        _uiState.update {
            it.copy(
                selectedMode = ResponseMode.LEARN,
                inputText = prompt
            )
        }
        sendMessage()
    }

    fun askAiWithCustomPrompt(prompt: String, mode: ResponseMode = ResponseMode.CODE_REVIEW) {
        startNewChat()
        _uiState.update {
            it.copy(
                selectedMode = mode,
                inputText = prompt
            )
        }
        sendMessage()
    }

    fun attachCodeFile(fileName: String, rawContent: String) {
        val cleanName = fileName.trim().ifBlank { "snippet.txt" }
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(
                    chatError = msg(
                        en = "The selected file is empty.",
                        ar = "الملف المحدد فارغ."
                    )
                )
            }
            return
        }
        val clipped = trimmed.take(MAX_ATTACHED_CHARS)
        val ext = cleanName.substringAfterLast('.', "txt").lowercase()
        val shouldRedact = _uiState.value.learnerPreferences.autoRedactSecrets
        val redaction = if (shouldRedact) {
            SecretRedactor.redact(clipped)
        } else {
            RedactionResult(clipped, 0)
        }
        _uiState.update {
            it.copy(
                attachedFile = AttachedCodeFile(
                    name = cleanName,
                    extension = ext,
                    content = redaction.sanitizedText,
                    redactionCount = redaction.redactedCount
                ),
                selectedMode = if (it.selectedMode == ResponseMode.AUTO) ResponseMode.CODE_REVIEW else it.selectedMode,
                chatError = null,
                statusNotice = if (redaction.redactedCount > 0) {
                    msg(
                        en = "${redaction.redactedCount} secret(s) masked in $cleanName.",
                        ar = "تم إخفاء ${redaction.redactedCount} من الأسرار داخل $cleanName."
                    )
                } else {
                    null
                }
            )
        }
    }

    fun removeAttachment() {
        _uiState.update { it.copy(attachedFile = null) }
    }

    fun dismissChatError() {
        _uiState.update { it.copy(chatError = null) }
    }

    fun dismissStatusNotice() {
        _uiState.update { it.copy(statusNotice = null) }
    }

    fun openAccountDialog() {
        _uiState.update { it.copy(showAccountDialog = true) }
    }

    fun closeAccountDialog() {
        _uiState.update { it.copy(showAccountDialog = false) }
    }

    fun requestRename(conversation: Conversation) {
        _uiState.update { it.copy(renameTarget = conversation) }
    }

    fun dismissRenameDialog() {
        _uiState.update { it.copy(renameTarget = null) }
    }

    fun confirmRename(newTitle: String) {
        val target = _uiState.value.renameTarget ?: return
        _uiState.update { it.copy(renameTarget = null, chatError = null) }
        viewModelScope.launch {
            try {
                val updated = conversationStore.renameConversation(target.id, newTitle)
                upsertConversationInList(updated)
                _uiState.update {
                    it.copy(
                        statusNotice = msg(
                            en = "Conversation renamed.",
                            ar = "تمت إعادة تسمية المحادثة."
                        )
                    )
                }
            } catch (e: SessionExpiredException) {
                handleSessionExpired(e.message)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        chatError = localizeError(
                            e,
                            fallbackEn = "Failed to rename conversation.",
                            fallbackAr = "تعذر إعادة تسمية المحادثة."
                        )
                    )
                }
            }
        }
    }

    fun requestDelete(conversation: Conversation) {
        _uiState.update { it.copy(deleteTarget = conversation) }
    }

    fun dismissDeleteDialog() {
        _uiState.update { it.copy(deleteTarget = null) }
    }

    fun confirmDelete() {
        val target = _uiState.value.deleteTarget ?: return
        _uiState.update { it.copy(deleteTarget = null, chatError = null) }
        viewModelScope.launch {
            try {
                conversationStore.deleteConversation(target.id)
                _uiState.update { state ->
                    val currentList = (state.conversationsState as? ConversationListState.Ready)
                        ?.items
                        .orEmpty()
                        .filterNot { it.id == target.id }
                    val deletingActive = state.activeConversationId == target.id
                    if (deletingActive) {
                        generationJob?.cancel()
                        generationJob = null
                    }
                    state.copy(
                        conversationsState = ConversationListState.Ready(currentList),
                        activeConversationId = if (deletingActive) null else state.activeConversationId,
                        messagesState = if (deletingActive) MessagesState.NewChat else state.messagesState,
                        isGenerating = if (deletingActive) false else state.isGenerating,
                        streamingAnswer = if (deletingActive) "" else state.streamingAnswer,
                        statusNotice = msg(
                            en = "Conversation deleted.",
                            ar = "تم حذف المحادثة."
                        )
                    )
                }
            } catch (e: SessionExpiredException) {
                handleSessionExpired(e.message)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        chatError = localizeError(
                            e,
                            fallbackEn = "Failed to delete conversation.",
                            fallbackAr = "تعذر حذف المحادثة."
                        )
                    )
                }
            }
        }
    }

    fun requestEditMessage(message: ChatMessage) {
        if (message.role != MessageRole.USER || _uiState.value.isGenerating) return
        _uiState.update { it.copy(editMessageTarget = message) }
    }

    fun dismissEditMessageDialog() {
        _uiState.update { it.copy(editMessageTarget = null) }
    }

    fun confirmEditAndResend(newText: String) {
        val target = _uiState.value.editMessageTarget ?: return
        val conversationId = _uiState.value.activeConversationId ?: return
        val shouldRedact = _uiState.value.learnerPreferences.autoRedactSecrets
        val redaction = if (shouldRedact) SecretRedactor.redact(newText.trim()) else RedactionResult(newText.trim(), 0)
        if (redaction.sanitizedText.isEmpty()) return

        _uiState.update { it.copy(editMessageTarget = null, isSavingMessage = true, chatError = null) }
        generationJob = viewModelScope.launch {
            try {
                val updatedUserMsg = conversationStore.updateMessage(target.id, redaction.sanitizedText)
                val existing = (_uiState.value.messagesState as? MessagesState.Ready)?.messages.orEmpty()
                val targetIndex = existing.indexOfFirst { it.id == target.id }
                val prefix = if (targetIndex >= 0) {
                    existing.subList(0, targetIndex) + updatedUserMsg
                } else {
                    existing + updatedUserMsg
                }
                if (targetIndex >= 0 && targetIndex + 1 < existing.size) {
                    existing.subList(targetIndex + 1, existing.size).forEach { trailing ->
                        runCatching { conversationStore.deleteMessage(trailing.id) }
                    }
                }
                _uiState.update {
                    it.copy(
                        messagesState = MessagesState.Ready(prefix),
                        isSavingMessage = false,
                        statusNotice = if (redaction.redactedCount > 0) {
                            msg(
                                en = "${redaction.redactedCount} secret(s) masked before sending.",
                                ar = "تم إخفاء ${redaction.redactedCount} من الأسرار قبل الإرسال."
                            )
                        } else null
                    )
                }
                executeAiTurn(conversationId = conversationId, contextMessages = prefix, baseMessagesForUi = prefix)
            } catch (cancelled: CancellationException) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingAnswer = "",
                        isSavingMessage = false,
                        statusNotice = msg(en = "Generation stopped.", ar = "تم إيقاف التوليد.")
                    )
                }
                throw cancelled
            } catch (expired: SessionExpiredException) {
                handleSessionExpired(expired.message)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingAnswer = "",
                        isSavingMessage = false,
                        chatError = localizeError(
                            e,
                            fallbackEn = "Could not edit and resend message.",
                            fallbackAr = "تعذر تعديل الرسالة وإعادة إرسالها."
                        )
                    )
                }
            } finally {
                generationJob = null
            }
        }
    }

    fun requestDeleteMessage(message: ChatMessage) {
        if (_uiState.value.isGenerating) return
        _uiState.update { it.copy(deleteMessageTarget = message) }
    }

    fun dismissDeleteMessageDialog() {
        _uiState.update { it.copy(deleteMessageTarget = null) }
    }

    fun confirmDeleteMessage() {
        val target = _uiState.value.deleteMessageTarget ?: return
        _uiState.update { it.copy(deleteMessageTarget = null, chatError = null) }
        viewModelScope.launch {
            try {
                conversationStore.deleteMessage(target.id)
                _uiState.update { state ->
                    val currentMsgs = (state.messagesState as? MessagesState.Ready)?.messages.orEmpty()
                    val filtered = currentMsgs.filterNot { it.id == target.id }
                    state.copy(
                        messagesState = MessagesState.Ready(filtered),
                        statusNotice = msg(
                            en = "Message deleted.",
                            ar = "تم حذف الرسالة."
                        )
                    )
                }
            } catch (e: SessionExpiredException) {
                handleSessionExpired(e.message)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        chatError = localizeError(
                            e,
                            fallbackEn = "Failed to delete message.",
                            fallbackAr = "تعذر حذف الرسالة."
                        )
                    )
                }
            }
        }
    }

    fun useStarterPrompt(prompt: String) {
        _uiState.update { it.copy(inputText = prompt) }
        sendMessage()
    }

    fun stopGenerating() {
        generationJob?.cancel()
        generationJob = null
        _uiState.update {
            it.copy(
                isGenerating = false,
                streamingAnswer = "",
                statusNotice = msg(en = "Generation stopped.", ar = "تم إيقاف التوليد.")
            )
        }
    }

    fun regenerateLastResponse() {
        val current = _uiState.value
        if (current.isGenerating || current.isSavingMessage) return
        val conversationId = current.activeConversationId ?: return
        val messages = (current.messagesState as? MessagesState.Ready)?.messages.orEmpty()
        val lastUserIndex = messages.indexOfLast { it.role == MessageRole.USER }
        if (lastUserIndex < 0) return

        val contextMessages = messages.subList(0, lastUserIndex + 1)
        generationJob = viewModelScope.launch {
            try {
                executeAiTurn(
                    conversationId = conversationId,
                    contextMessages = contextMessages,
                    baseMessagesForUi = messages
                )
            } catch (cancelled: CancellationException) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingAnswer = "",
                        isSavingMessage = false,
                        statusNotice = msg(en = "Generation stopped.", ar = "تم إيقاف التوليد.")
                    )
                }
                throw cancelled
            } catch (expired: SessionExpiredException) {
                handleSessionExpired(expired.message)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingAnswer = "",
                        isSavingMessage = false,
                        chatError = localizeError(
                            e,
                            fallbackEn = "Could not regenerate response.",
                            fallbackAr = "تعذر إعادة توليد الرد."
                        )
                    )
                }
            } finally {
                generationJob = null
            }
        }
    }

    fun exportActiveConversationMarkdown(): String? {
        val current = _uiState.value
        val messages = (current.messagesState as? MessagesState.Ready)?.messages.orEmpty()
        if (messages.isEmpty()) return null
        val title = current.activeConversation?.title ?: "Cyber AI Session"
        return buildString {
            appendLine("# $title")
            appendLine()
            messages.forEach { msg ->
                val author = if (msg.role == MessageRole.USER) "User" else "Cyber AI"
                appendLine("## $author")
                appendLine()
                appendLine(msg.content)
                appendLine()
            }
        }.trim()
    }

    fun sendMessage() {
        val current = _uiState.value
        val rawQuestion = current.inputText.trim()
        val attachment = current.attachedFile
        if ((rawQuestion.isEmpty() && attachment == null) || current.isGenerating || current.isSavingMessage) return

        val combinedRaw = buildString {
            if (rawQuestion.isNotEmpty()) {
                append(rawQuestion)
            } else if (attachment != null) {
                append("Review this attached file for security issues and hardening opportunities:")
            }
            if (attachment != null) {
                append("\n\n**Attached file:** `${attachment.name}`\n```${attachment.extension}\n")
                append(attachment.content)
                append("\n```")
            }
        }

        val shouldRedact = current.learnerPreferences.autoRedactSecrets
        val redaction = if (shouldRedact) {
            SecretRedactor.redact(combinedRaw)
        } else {
            RedactionResult(combinedRaw, 0)
        }
        val question = redaction.sanitizedText
        val totalRedacted = redaction.redactedCount + (attachment?.redactionCount ?: 0)
        val titleSource = rawQuestion.ifEmpty { "Review: ${attachment?.name ?: "Code"}" }

        generationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSavingMessage = true,
                    streamingAnswer = "",
                    chatError = null,
                    statusNotice = if (totalRedacted > 0) {
                        msg(
                            en = "$totalRedacted secret(s) automatically masked before sending.",
                            ar = "تم إخفاء $totalRedacted من الأسرار تلقائياً قبل الإرسال."
                        )
                    } else null
                )
            }

            try {
                authGateway.requireAuthenticatedUser()

                val conversationId = current.activeConversationId ?: run {
                    val created = conversationStore.createConversation(
                        ConversationRepository.deriveTitleFromPrompt(titleSource)
                    )
                    upsertConversationInList(created)
                    _uiState.update { it.copy(activeConversationId = created.id) }
                    created.id
                }

                val savedUserMsg = conversationStore.saveMessage(
                    conversationId = conversationId,
                    role = MessageRole.USER,
                    content = question
                )

                val existingMessages = (_uiState.value.messagesState as? MessagesState.Ready)
                    ?.messages
                    .orEmpty()
                val updatedMessages = existingMessages + savedUserMsg

                _uiState.update {
                    it.copy(
                        inputText = "",
                        attachedFile = null,
                        isOfflineMode = false,
                        messagesState = MessagesState.Ready(updatedMessages),
                        isSavingMessage = false
                    )
                }
                bumpConversationActivity(conversationId, savedUserMsg.createdAt)

                executeAiTurn(
                    conversationId = conversationId,
                    contextMessages = updatedMessages,
                    baseMessagesForUi = updatedMessages
                )
            } catch (cancelled: CancellationException) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingAnswer = "",
                        isSavingMessage = false,
                        statusNotice = msg(en = "Generation stopped.", ar = "تم إيقاف التوليد.")
                    )
                }
                throw cancelled
            } catch (expired: SessionExpiredException) {
                handleSessionExpired(expired.message)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingAnswer = "",
                        isSavingMessage = false,
                        chatError = localizeError(
                            e,
                            fallbackEn = "Could not complete your request. Check your connection and try again.",
                            fallbackAr = "تعذر إتمام الطلب. تحقق من اتصالك بالإنترنت ثم أعد المحاولة."
                        )
                    )
                }
            } finally {
                generationJob = null
            }
        }
    }

    private suspend fun executeAiTurn(
        conversationId: String,
        contextMessages: List<ChatMessage>,
        baseMessagesForUi: List<ChatMessage>
    ) {
        var verifiedUser = authGateway.requireAuthenticatedUser()
        val skillLevel = _uiState.value.learnerPreferences.skillLevel

        _uiState.update {
            it.copy(
                isGenerating = true,
                streamingAnswer = "",
                isOfflineMode = false
            )
        }

        val answer = try {
            chatGateway.ask(
                messages = contextMessages,
                accessToken = verifiedUser.accessToken,
                mode = _uiState.value.selectedMode,
                skillLevel = skillLevel,
                onPartialToken = { partial ->
                    _uiState.update { it.copy(streamingAnswer = partial) }
                }
            )
        } catch (expired: SessionExpiredException) {
            verifiedUser = authGateway.refreshSession()
            chatGateway.ask(
                messages = contextMessages,
                accessToken = verifiedUser.accessToken,
                mode = _uiState.value.selectedMode,
                skillLevel = skillLevel,
                onPartialToken = { partial ->
                    _uiState.update { it.copy(streamingAnswer = partial) }
                }
            )
        }

        _uiState.update { it.copy(isGenerating = false, streamingAnswer = "", isSavingMessage = true) }
        val savedAssistantMsg = try {
            conversationStore.saveMessage(
                conversationId = conversationId,
                role = MessageRole.ASSISTANT,
                content = answer
            )
        } catch (saveError: Exception) {
            _uiState.update {
                it.copy(
                    isSavingMessage = false,
                    chatError = msg(
                        en = "Cyber AI replied, but saving the response to Supabase failed: " +
                            "${saveError.message ?: "unknown database error"}. The assistant reply was not saved.",
                        ar = "رد المساعد، لكن تعذر حفظ الإجابة في السحابة: " +
                            "${saveError.message ?: "خطأ في قاعدة البيانات"}. لم يتم حفظ رد المساعد."
                    )
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                messagesState = MessagesState.Ready(baseMessagesForUi + savedAssistantMsg),
                isSavingMessage = false
            )
        }
        bumpConversationActivity(conversationId, savedAssistantMsg.createdAt)
    }

    private fun upsertConversationInList(conversation: Conversation) {
        _uiState.update { state ->
            val currentList = (state.conversationsState as? ConversationListState.Ready)
                ?.items
                .orEmpty()
                .filterNot { it.id == conversation.id }
            val updatedList = (listOf(conversation) + currentList)
                .sortedByDescending { it.updatedAt }
            state.copy(conversationsState = ConversationListState.Ready(updatedList))
        }
    }

    private fun bumpConversationActivity(conversationId: String, timestamp: String) {
        _uiState.update { state ->
            val currentList = (state.conversationsState as? ConversationListState.Ready)
                ?.items
                .orEmpty()
            val target = currentList.firstOrNull { it.id == conversationId } ?: return@update state
            val updatedTarget = target.copy(updatedAt = timestamp.ifBlank { target.updatedAt })
            val reordered = (listOf(updatedTarget) + currentList.filterNot { it.id == conversationId })
                .sortedByDescending { it.updatedAt }
            state.copy(conversationsState = ConversationListState.Ready(reordered))
        }
    }

    private fun handleSessionExpired(message: String?) {
        generationJob?.cancel()
        generationJob = null
        val prefs = preferencesStore.preferences.value
        val localizedMessage = when {
            message.isNullOrBlank() -> msg(
                en = "Your session expired. Please sign in again.",
                ar = "انتهت صلاحية الجلسة. يرجى تسجيل الدخول مرة أخرى."
            )
            isArabicLocale() && message.contains("Session expired", ignoreCase = true) ->
                "انتهت صلاحية الجلسة. يرجى تسجيل الدخول مرة أخرى."
            else -> message
        }
        _uiState.value = CyberUiState(
            checkingSession = false,
            user = null,
            authError = localizedMessage,
            selectedMode = prefs.defaultMode,
            learnerPreferences = prefs,
            conversationsState = ConversationListState.Loading,
            messagesState = MessagesState.NewChat
        )
    }

    private fun isArabicLocale(): Boolean {
        return when (_uiState.value.learnerPreferences.appLanguage) {
            AppLanguage.ARABIC -> true
            AppLanguage.ENGLISH -> false
            AppLanguage.SYSTEM -> Locale.getDefault().language == "ar"
        }
    }

    private fun msg(en: String, ar: String): String = if (isArabicLocale()) ar else en

    private fun localizeError(e: Throwable, fallbackEn: String, fallbackAr: String): String {
        val arabic = isArabicLocale()
        if (e is RateLimitException) {
            val seconds = e.retryAfterSeconds
            return if (arabic) {
                if (seconds != null) {
                    "تم تجاوز حد الطلبات مؤقتاً (429). انتظر $seconds ثانية ثم أعد المحاولة."
                } else {
                    "تم تجاوز حد الطلبات مؤقتاً (429). يرجى الانتظار قليلاً ثم إعادة المحاولة."
                }
            } else {
                if (seconds != null) {
                    "Rate limit reached (429). Wait ${seconds}s and retry."
                } else {
                    "Rate limit reached (429). Please wait a moment and retry."
                }
            }
        }
        if (e is SessionExpiredException) {
            return if (arabic) {
                "انتهت صلاحية الجلسة. يرجى تسجيل الدخول مرة أخرى."
            } else {
                e.message ?: "Your session expired. Please sign in again."
            }
        }
        val raw = e.message?.trim().orEmpty()
        if (raw.isEmpty()) return if (arabic) fallbackAr else fallbackEn
        if (!arabic) return raw

        return when {
            raw.contains("Network error", ignoreCase = true) ||
                raw.contains("connection failed", ignoreCase = true) ->
                "تعذر الاتصال بخادم Cyber AI. تحقق من اتصال الإنترنت ثم أعد المحاولة."
            raw.contains("empty stream", ignoreCase = true) ||
                raw.contains("empty answer", ignoreCase = true) ||
                raw.contains("Empty streaming response", ignoreCase = true) ->
                "أرجع الخادم رداً فارغاً. يرجى المحاولة مرة أخرى."
            raw.contains("Stream interrupted", ignoreCase = true) ->
                "انقطع البث أثناء استلام الرد. يرجى المحاولة مرة أخرى."
            raw.contains("Rate limit reached", ignoreCase = true) ->
                "تم تجاوز حد الطلبات مؤقتاً (429). يرجى الانتظار قليلاً ثم إعادة المحاولة."
            raw.contains("Missing user session", ignoreCase = true) ->
                "الجلسة غير مكتملة. يرجى تسجيل الدخول مجدداً."
            else -> raw
        }
    }

    companion object {
        private const val MAX_ATTACHED_CHARS = 16000

        fun factory(context: Context? = null): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val auth = SupabaseAuthRepository()
                val cache = if (context != null) SqliteConversationCache(context) else InMemoryConversationCache()
                val convRepo = ConversationRepository(authGateway = auth, localCache = cache)
                val prefs = if (context != null) SharedPreferencesStore(context) else InMemoryPreferencesStore()
                val progressGateway = SupabaseLearningProgressRepository(auth)
                return CyberViewModel(
                    authGateway = auth,
                    conversationStore = convRepo,
                    chatGateway = CloudflareChatRepository(),
                    preferencesStore = prefs,
                    learningProgressGateway = progressGateway
                ) as T
            }
        }
    }
}
