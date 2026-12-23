package com.cyberai.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class MessageRole(val wireValue: String) {
    USER("user"),
    ASSISTANT("assistant");

    companion object {
        fun fromWire(value: String): MessageRole =
            entries.firstOrNull { it.wireValue == value } ?: ASSISTANT
    }
}

enum class ResponseMode(val wireValue: String, val label: String) {
    AUTO("auto", "Auto"),
    LEARN("learn", "Learn"),
    RESEARCH("research", "Research"),
    CODE_REVIEW("code_review", "Code Review"),
    EXPERT("expert", "Expert")
}

data class AuthenticatedUser(
    val id: String,
    val email: String?,
    val provider: String?,
    val accessToken: String
)

data class Conversation(
    val id: String,
    val userId: String,
    val title: String,
    val createdAt: String,
    val updatedAt: String
)

data class ChatMessage(
    val id: String,
    val conversationId: String,
    val userId: String,
    val role: MessageRole,
    val content: String,
    val createdAt: String
)

@Serializable
data class ConversationEntity(
    val id: String,
    @SerialName("user_id") val userId: String,
    val title: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String
) {
    fun toDomain(): Conversation = Conversation(
        id = id,
        userId = userId,
        title = title,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

@Serializable
data class NewConversationInsert(
    @SerialName("user_id") val userId: String,
    val title: String
)

@Serializable
data class ConversationTitleUpdate(
    val title: String,
    @SerialName("updated_at") val updatedAt: String
)

@Serializable
data class ConversationTouchUpdate(
    @SerialName("updated_at") val updatedAt: String
)

@Serializable
data class MessageEntity(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("user_id") val userId: String,
    val role: String,
    val content: String,
    @SerialName("created_at") val createdAt: String
) {
    fun toDomain(): ChatMessage = ChatMessage(
        id = id,
        conversationId = conversationId,
        userId = userId,
        role = MessageRole.fromWire(role),
        content = content,
        createdAt = createdAt
    )
}

@Serializable
data class NewMessageInsert(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("user_id") val userId: String,
    val role: String,
    val content: String
)

@Serializable
data class MessageContentUpdate(
    val content: String
)

@Serializable
data class MessageConversationIdProjection(
    @SerialName("conversation_id") val conversationId: String
)

@Serializable
data class LearningProgressEntity(
    @SerialName("user_id") val userId: String,
    @SerialName("skill_level") val skillLevel: String = "intermediate",
    @SerialName("default_mode") val defaultMode: String = "auto",
    @SerialName("completed_lesson_ids") val completedLessonIds: List<String> = emptyList(),
    @SerialName("quiz_best_scores") val quizBestScores: Map<String, Int> = emptyMap(),
    @SerialName("pinned_conversation_ids") val pinnedConversationIds: List<String> = emptyList(),
    @SerialName("bookmarked_message_ids") val bookmarkedMessageIds: List<String> = emptyList(),
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class LearningProgressUpsert(
    @SerialName("user_id") val userId: String,
    @SerialName("skill_level") val skillLevel: String,
    @SerialName("default_mode") val defaultMode: String,
    @SerialName("completed_lesson_ids") val completedLessonIds: List<String>,
    @SerialName("quiz_best_scores") val quizBestScores: Map<String, Int>,
    @SerialName("pinned_conversation_ids") val pinnedConversationIds: List<String> = emptyList(),
    @SerialName("bookmarked_message_ids") val bookmarkedMessageIds: List<String> = emptyList()
)

sealed interface ConversationListState {
    data object Loading : ConversationListState
    data class Ready(val items: List<Conversation>) : ConversationListState
    data class Error(val message: String) : ConversationListState
}

sealed interface MessagesState {
    data object NewChat : MessagesState
    data object Loading : MessagesState
    data class Ready(val messages: List<ChatMessage>) : MessagesState
    data class Error(val message: String) : MessagesState
}

class SessionExpiredException(message: String = "Your session has expired. Please sign in again.") :
    IllegalStateException(message)

class RateLimitException(val retryAfterSeconds: Int?, message: String) :
    IllegalStateException(message)

class UnauthorizedDataAccessException(message: String = "Access denied for this resource.") :
    SecurityException(message)
