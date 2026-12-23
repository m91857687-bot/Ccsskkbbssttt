package com.cyberai.app.data

import com.cyberai.app.model.ChatMessage
import com.cyberai.app.model.Conversation
import com.cyberai.app.model.ConversationEntity
import com.cyberai.app.model.ConversationTitleUpdate
import com.cyberai.app.model.ConversationTouchUpdate
import com.cyberai.app.model.MessageContentUpdate
import com.cyberai.app.model.MessageConversationIdProjection
import com.cyberai.app.model.MessageEntity
import com.cyberai.app.model.MessageRole
import com.cyberai.app.model.NewConversationInsert
import com.cyberai.app.model.NewMessageInsert
import com.cyberai.app.model.SessionExpiredException
import com.cyberai.app.model.UnauthorizedDataAccessException
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant

data class CachedLoadResult<T>(
    val data: T,
    val fromOfflineCache: Boolean
)

interface ConversationRemoteDataSource {
    suspend fun listConversations(userId: String): List<Conversation>
    suspend fun insertConversation(userId: String, title: String): Conversation
    suspend fun renameConversation(userId: String, conversationId: String, newTitle: String): Conversation?
    suspend fun touchConversation(userId: String, conversationId: String, updatedAtIso: String)
    suspend fun deleteConversation(userId: String, conversationId: String)
    suspend fun listMessages(userId: String, conversationId: String): List<ChatMessage>
    suspend fun insertMessage(
        userId: String,
        conversationId: String,
        role: MessageRole,
        content: String
    ): ChatMessage
    suspend fun updateMessage(userId: String, messageId: String, content: String): ChatMessage?
    suspend fun deleteMessage(userId: String, messageId: String)
    suspend fun searchMessagesByContent(userId: String, query: String): Set<String> = emptySet()
}

class SupabaseConversationRemoteDataSource : ConversationRemoteDataSource {
    private val postgrest get() = SupabaseProvider.client.postgrest

    override suspend fun listConversations(userId: String): List<Conversation> {
        return postgrest.from(TABLE_CONVERSATIONS)
            .select {
                filter {
                    eq("user_id", userId)
                }
                order(column = "updated_at", order = Order.DESCENDING)
            }
            .decodeList<ConversationEntity>()
            .map { it.toDomain() }
    }

    override suspend fun insertConversation(userId: String, title: String): Conversation {
        return postgrest.from(TABLE_CONVERSATIONS)
            .insert(NewConversationInsert(userId = userId, title = title)) {
                select()
            }
            .decodeSingle<ConversationEntity>()
            .toDomain()
    }

    override suspend fun renameConversation(
        userId: String,
        conversationId: String,
        newTitle: String
    ): Conversation? {
        return postgrest.from(TABLE_CONVERSATIONS)
            .update(
                ConversationTitleUpdate(
                    title = newTitle,
                    updatedAt = Instant.now().toString()
                )
            ) {
                filter {
                    eq("id", conversationId)
                    eq("user_id", userId)
                }
                select()
            }
            .decodeSingleOrNull<ConversationEntity>()
            ?.toDomain()
    }

    override suspend fun touchConversation(
        userId: String,
        conversationId: String,
        updatedAtIso: String
    ) {
        postgrest.from(TABLE_CONVERSATIONS)
            .update(ConversationTouchUpdate(updatedAt = updatedAtIso)) {
                filter {
                    eq("id", conversationId)
                    eq("user_id", userId)
                }
            }
    }

    override suspend fun deleteConversation(userId: String, conversationId: String) {
        postgrest.from(TABLE_CONVERSATIONS)
            .delete {
                filter {
                    eq("id", conversationId)
                    eq("user_id", userId)
                }
            }
    }

    override suspend fun listMessages(userId: String, conversationId: String): List<ChatMessage> {
        return postgrest.from(TABLE_MESSAGES)
            .select {
                filter {
                    eq("conversation_id", conversationId)
                    eq("user_id", userId)
                }
                order(column = "created_at", order = Order.ASCENDING)
            }
            .decodeList<MessageEntity>()
            .map { it.toDomain() }
    }

    override suspend fun insertMessage(
        userId: String,
        conversationId: String,
        role: MessageRole,
        content: String
    ): ChatMessage {
        return postgrest.from(TABLE_MESSAGES)
            .insert(
                NewMessageInsert(
                    conversationId = conversationId,
                    userId = userId,
                    role = role.wireValue,
                    content = content
                )
            ) {
                select()
            }
            .decodeSingle<MessageEntity>()
            .toDomain()
    }

    override suspend fun updateMessage(userId: String, messageId: String, content: String): ChatMessage? {
        return postgrest.from(TABLE_MESSAGES)
            .update(MessageContentUpdate(content = content)) {
                filter {
                    eq("id", messageId)
                    eq("user_id", userId)
                }
                select()
            }
            .decodeSingleOrNull<MessageEntity>()
            ?.toDomain()
    }

    override suspend fun deleteMessage(userId: String, messageId: String) {
        postgrest.from(TABLE_MESSAGES)
            .delete {
                filter {
                    eq("id", messageId)
                    eq("user_id", userId)
                }
            }
    }

    override suspend fun searchMessagesByContent(userId: String, query: String): Set<String> {
        val clean = query.trim()
        if (clean.length < 2) return emptySet()
        val escaped = clean
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        return postgrest.from(TABLE_MESSAGES)
            .select(columns = Columns.list("conversation_id")) {
                filter {
                    eq("user_id", userId)
                    ilike("content", "%$escaped%")
                }
                limit(count = 50)
            }
            .decodeList<MessageConversationIdProjection>()
            .map { it.conversationId }
            .toSet()
    }

    private companion object {
        const val TABLE_CONVERSATIONS = "conversations"
        const val TABLE_MESSAGES = "messages"
    }
}

interface ConversationStore {
    suspend fun loadConversations(): List<Conversation>
    suspend fun loadConversationsWithCacheFallback(): CachedLoadResult<List<Conversation>>
    suspend fun createConversation(title: String): Conversation
    suspend fun renameConversation(conversationId: String, newTitle: String): Conversation
    suspend fun deleteConversation(conversationId: String)
    suspend fun loadMessages(conversationId: String): List<ChatMessage>
    suspend fun loadMessagesWithCacheFallback(conversationId: String): CachedLoadResult<List<ChatMessage>>
    suspend fun saveMessage(conversationId: String, role: MessageRole, content: String): ChatMessage
    suspend fun updateMessage(messageId: String, content: String): ChatMessage
    suspend fun deleteMessage(messageId: String)
    suspend fun clearOfflineCacheForUser(userId: String)
    suspend fun searchCachedConversationIdsByContent(query: String): Set<String>
    suspend fun purgeAllUserData()
}

class ConversationRepository(
    private val authGateway: AuthGateway,
    private val remote: ConversationRemoteDataSource = SupabaseConversationRemoteDataSource(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val localCache: ConversationLocalCache = InMemoryConversationCache()
) : ConversationStore {

    override suspend fun loadConversations(): List<Conversation> = withContext(ioDispatcher) {
        val user = authGateway.requireAuthenticatedUser()
        val items = remote.listConversations(user.id)
            .filter { it.userId == user.id }
            .sortedByDescending { it.updatedAt }
        localCache.replaceConversations(user.id, items)
        items
    }

    override suspend fun loadConversationsWithCacheFallback(): CachedLoadResult<List<Conversation>> =
        withContext(ioDispatcher) {
            val user = authGateway.requireAuthenticatedUser()
            try {
                val items = remote.listConversations(user.id)
                    .filter { it.userId == user.id }
                    .sortedByDescending { it.updatedAt }
                localCache.replaceConversations(user.id, items)
                CachedLoadResult(data = items, fromOfflineCache = false)
            } catch (expired: SessionExpiredException) {
                throw expired
            } catch (e: Exception) {
                val cached = localCache.getCachedConversations(user.id)
                if (cached.isNotEmpty()) {
                    CachedLoadResult(data = cached, fromOfflineCache = true)
                } else {
                    throw e
                }
            }
        }

    override suspend fun createConversation(title: String): Conversation = withContext(ioDispatcher) {
        val user = authGateway.requireAuthenticatedUser()
        val normalized = normalizeTitle(title)
        val created = remote.insertConversation(userId = user.id, title = normalized)
        if (created.userId != user.id) {
            throw UnauthorizedDataAccessException("Created conversation ownership mismatch.")
        }
        localCache.upsertConversation(created)
        created
    }

    override suspend fun renameConversation(conversationId: String, newTitle: String): Conversation =
        withContext(ioDispatcher) {
            val user = authGateway.requireAuthenticatedUser()
            val normalized = normalizeTitle(newTitle)
            val updated = remote.renameConversation(
                userId = user.id,
                conversationId = conversationId,
                newTitle = normalized
            ) ?: throw UnauthorizedDataAccessException("Conversation not found or you do not have permission to edit it.")
            if (updated.userId != user.id) {
                throw UnauthorizedDataAccessException("Conversation ownership mismatch.")
            }
            localCache.upsertConversation(updated)
            updated
        }

    override suspend fun deleteConversation(conversationId: String) = withContext(ioDispatcher) {
        val user = authGateway.requireAuthenticatedUser()
        remote.deleteConversation(userId = user.id, conversationId = conversationId)
        localCache.removeConversation(user.id, conversationId)
    }

    override suspend fun loadMessages(conversationId: String): List<ChatMessage> =
        withContext(ioDispatcher) {
            val user = authGateway.requireAuthenticatedUser()
            val ownConversations = remote.listConversations(user.id)
            if (ownConversations.none { it.id == conversationId && it.userId == user.id }) {
                throw UnauthorizedDataAccessException("Conversation does not belong to the signed-in user.")
            }
            val loaded = remote.listMessages(userId = user.id, conversationId = conversationId)
                .filter { it.userId == user.id && it.conversationId == conversationId }
            localCache.replaceMessages(user.id, conversationId, loaded)
            loaded
        }

    override suspend fun loadMessagesWithCacheFallback(conversationId: String): CachedLoadResult<List<ChatMessage>> =
        withContext(ioDispatcher) {
            val user = authGateway.requireAuthenticatedUser()
            try {
                val ownConversations = remote.listConversations(user.id)
                if (ownConversations.none { it.id == conversationId && it.userId == user.id }) {
                    throw UnauthorizedDataAccessException("Conversation does not belong to the signed-in user.")
                }
                val loaded = remote.listMessages(userId = user.id, conversationId = conversationId)
                    .filter { it.userId == user.id && it.conversationId == conversationId }
                localCache.replaceMessages(user.id, conversationId, loaded)
                CachedLoadResult(data = loaded, fromOfflineCache = false)
            } catch (expired: SessionExpiredException) {
                throw expired
            } catch (unauthorized: UnauthorizedDataAccessException) {
                throw unauthorized
            } catch (e: Exception) {
                val cachedConvs = localCache.getCachedConversations(user.id)
                if (cachedConvs.any { it.id == conversationId }) {
                    val cachedMsgs = localCache.getCachedMessages(user.id, conversationId)
                    CachedLoadResult(data = cachedMsgs, fromOfflineCache = true)
                } else {
                    throw e
                }
            }
        }

    override suspend fun saveMessage(
        conversationId: String,
        role: MessageRole,
        content: String
    ): ChatMessage = withContext(ioDispatcher) {
        val user = authGateway.requireAuthenticatedUser()
        val cleanContent = content.trim()
        require(cleanContent.isNotEmpty()) { "Message content cannot be empty." }

        val saved = remote.insertMessage(
            userId = user.id,
            conversationId = conversationId,
            role = role,
            content = cleanContent
        )
        if (saved.userId != user.id || saved.conversationId != conversationId) {
            throw UnauthorizedDataAccessException("Saved message ownership mismatch.")
        }
        localCache.upsertMessage(saved)
        runCatching {
            remote.touchConversation(
                userId = user.id,
                conversationId = conversationId,
                updatedAtIso = saved.createdAt.ifBlank { Instant.now().toString() }
            )
        }
        saved
    }

    override suspend fun updateMessage(messageId: String, content: String): ChatMessage =
        withContext(ioDispatcher) {
            val user = authGateway.requireAuthenticatedUser()
            val cleanContent = content.trim()
            require(cleanContent.isNotEmpty()) { "Message content cannot be empty." }
            val updated = remote.updateMessage(
                userId = user.id,
                messageId = messageId,
                content = cleanContent
            ) ?: throw UnauthorizedDataAccessException("Message not found or you do not have permission to edit it.")
            if (updated.userId != user.id) {
                throw UnauthorizedDataAccessException("Message ownership mismatch.")
            }
            localCache.upsertMessage(updated)
            updated
        }

    override suspend fun deleteMessage(messageId: String) = withContext(ioDispatcher) {
        val user = authGateway.requireAuthenticatedUser()
        remote.deleteMessage(userId = user.id, messageId = messageId)
        localCache.removeMessage(user.id, messageId)
    }

    override suspend fun clearOfflineCacheForUser(userId: String) = withContext(ioDispatcher) {
        localCache.clearUserCache(userId)
    }

    override suspend fun searchCachedConversationIdsByContent(query: String): Set<String> =
        withContext(ioDispatcher) {
            val user = authGateway.currentSessionUser() ?: return@withContext emptySet()
            val localMatches = localCache.searchConversationIdsByContent(user.id, query)
            val remoteMatches = runCatching {
                remote.searchMessagesByContent(user.id, query)
            }.getOrDefault(emptySet())
            localMatches + remoteMatches
        }

    override suspend fun purgeAllUserData() = withContext(ioDispatcher) {
        val user = authGateway.requireAuthenticatedUser()
        val existing = remote.listConversations(user.id).filter { it.userId == user.id }
        existing.forEach { conv ->
            remote.deleteConversation(userId = user.id, conversationId = conv.id)
        }
        localCache.clearUserCache(user.id)
    }

    companion object {
        private const val MAX_TITLE_LENGTH = 60

        fun deriveTitleFromPrompt(prompt: String): String {
            val singleLine = prompt.trim()
                .replace(Regex("\\s+"), " ")
            if (singleLine.isEmpty()) return "New Security Chat"
            return if (singleLine.length <= MAX_TITLE_LENGTH) {
                singleLine
            } else {
                singleLine.take(MAX_TITLE_LENGTH - 1).trimEnd() + "…"
            }
        }

        fun normalizeTitle(rawTitle: String): String {
            val cleaned = rawTitle.trim().replace(Regex("\\s+"), " ")
            require(cleaned.isNotEmpty()) { "Conversation title cannot be empty." }
            return cleaned.take(200)
        }
    }
}
