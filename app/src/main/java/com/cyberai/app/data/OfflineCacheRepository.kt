package com.cyberai.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.cyberai.app.model.ChatMessage
import com.cyberai.app.model.Conversation
import com.cyberai.app.model.MessageRole

interface ConversationLocalCache {
    fun getCachedConversations(userId: String): List<Conversation>
    fun replaceConversations(userId: String, conversations: List<Conversation>)
    fun upsertConversation(conversation: Conversation)
    fun removeConversation(userId: String, conversationId: String)
    fun getCachedMessages(userId: String, conversationId: String): List<ChatMessage>
    fun replaceMessages(userId: String, conversationId: String, messages: List<ChatMessage>)
    fun upsertMessage(message: ChatMessage)
    fun removeMessage(userId: String, messageId: String)
    fun clearUserCache(userId: String)
    fun searchConversationIdsByContent(userId: String, query: String): Set<String>
}

class InMemoryConversationCache : ConversationLocalCache {
    private val conversations = linkedMapOf<String, Conversation>()
    private val messages = linkedMapOf<String, ChatMessage>()

    override fun getCachedConversations(userId: String): List<Conversation> =
        conversations.values.filter { it.userId == userId }.sortedByDescending { it.updatedAt }

    override fun replaceConversations(userId: String, conversations: List<Conversation>) {
        this.conversations.entries.removeIf { it.value.userId == userId }
        conversations.filter { it.userId == userId }.forEach { this.conversations[it.id] = it }
    }

    override fun upsertConversation(conversation: Conversation) {
        conversations[conversation.id] = conversation
    }

    override fun removeConversation(userId: String, conversationId: String) {
        val existing = conversations[conversationId]
        if (existing?.userId == userId) {
            conversations.remove(conversationId)
            messages.entries.removeIf { it.value.conversationId == conversationId }
        }
    }

    override fun getCachedMessages(userId: String, conversationId: String): List<ChatMessage> =
        messages.values
            .filter { it.userId == userId && it.conversationId == conversationId }
            .sortedBy { it.createdAt }

    override fun replaceMessages(userId: String, conversationId: String, messages: List<ChatMessage>) {
        this.messages.entries.removeIf { it.value.userId == userId && it.value.conversationId == conversationId }
        messages.filter { it.userId == userId && it.conversationId == conversationId }
            .forEach { this.messages[it.id] = it }
    }

    override fun upsertMessage(message: ChatMessage) {
        messages[message.id] = message
    }

    override fun removeMessage(userId: String, messageId: String) {
        val existing = messages[messageId]
        if (existing?.userId == userId) {
            messages.remove(messageId)
        }
    }

    override fun clearUserCache(userId: String) {
        conversations.entries.removeIf { it.value.userId == userId }
        messages.entries.removeIf { it.value.userId == userId }
    }

    override fun searchConversationIdsByContent(userId: String, query: String): Set<String> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptySet()
        return messages.values
            .filter { it.userId == userId && it.content.contains(clean, ignoreCase = true) }
            .map { it.conversationId }
            .toSet()
    }
}

class SqliteConversationCache(
    context: Context,
    private val cipher: LocalTextCipher = AndroidKeystoreTextCipher()
) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION),
    ConversationLocalCache {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS cached_conversations (
                id TEXT PRIMARY KEY,
                user_id TEXT NOT NULL,
                title TEXT NOT NULL,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS cached_messages (
                id TEXT PRIMARY KEY,
                conversation_id TEXT NOT NULL,
                user_id TEXT NOT NULL,
                role TEXT NOT NULL,
                content TEXT NOT NULL,
                created_at TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_cache_conv_user ON cached_conversations (user_id, updated_at DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_cache_msg_conv ON cached_messages (user_id, conversation_id, created_at ASC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS cached_messages")
        db.execSQL("DROP TABLE IF EXISTS cached_conversations")
        onCreate(db)
    }

    @Synchronized
    override fun getCachedConversations(userId: String): List<Conversation> {
        val result = mutableListOf<Conversation>()
        readableDatabase.rawQuery(
            "SELECT id, user_id, title, created_at, updated_at FROM cached_conversations WHERE user_id = ? ORDER BY updated_at DESC",
            arrayOf(userId)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += Conversation(
                    id = cursor.getString(0),
                    userId = cursor.getString(1),
                    title = cipher.decrypt(cursor.getString(2)).ifBlank { "Conversation" },
                    createdAt = cursor.getString(3),
                    updatedAt = cursor.getString(4)
                )
            }
        }
        return result
    }

    @Synchronized
    override fun replaceConversations(userId: String, conversations: List<Conversation>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("cached_conversations", "user_id = ?", arrayOf(userId))
            conversations.filter { it.userId == userId }.forEach { conv ->
                db.insertWithOnConflict(
                    "cached_conversations",
                    null,
                    conv.toContentValues(),
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    override fun upsertConversation(conversation: Conversation) {
        writableDatabase.insertWithOnConflict(
            "cached_conversations",
            null,
            conversation.toContentValues(),
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    @Synchronized
    override fun removeConversation(userId: String, conversationId: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("cached_messages", "user_id = ? AND conversation_id = ?", arrayOf(userId, conversationId))
            db.delete("cached_conversations", "user_id = ? AND id = ?", arrayOf(userId, conversationId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    override fun getCachedMessages(userId: String, conversationId: String): List<ChatMessage> {
        val result = mutableListOf<ChatMessage>()
        readableDatabase.rawQuery(
            "SELECT id, conversation_id, user_id, role, content, created_at FROM cached_messages WHERE user_id = ? AND conversation_id = ? ORDER BY created_at ASC",
            arrayOf(userId, conversationId)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += ChatMessage(
                    id = cursor.getString(0),
                    conversationId = cursor.getString(1),
                    userId = cursor.getString(2),
                    role = MessageRole.fromWire(cursor.getString(3)),
                    content = cipher.decrypt(cursor.getString(4)),
                    createdAt = cursor.getString(5)
                )
            }
        }
        return result
    }

    @Synchronized
    override fun replaceMessages(userId: String, conversationId: String, messages: List<ChatMessage>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("cached_messages", "user_id = ? AND conversation_id = ?", arrayOf(userId, conversationId))
            messages.filter { it.userId == userId && it.conversationId == conversationId }.forEach { msg ->
                db.insertWithOnConflict(
                    "cached_messages",
                    null,
                    msg.toContentValues(),
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    override fun upsertMessage(message: ChatMessage) {
        writableDatabase.insertWithOnConflict(
            "cached_messages",
            null,
            message.toContentValues(),
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    @Synchronized
    override fun removeMessage(userId: String, messageId: String) {
        writableDatabase.delete("cached_messages", "user_id = ? AND id = ?", arrayOf(userId, messageId))
    }

    @Synchronized
    override fun clearUserCache(userId: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("cached_messages", "user_id = ?", arrayOf(userId))
            db.delete("cached_conversations", "user_id = ?", arrayOf(userId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    override fun searchConversationIdsByContent(userId: String, query: String): Set<String> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptySet()
        val matches = linkedSetOf<String>()
        readableDatabase.rawQuery(
            "SELECT conversation_id, content FROM cached_messages WHERE user_id = ?",
            arrayOf(userId)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val convId = cursor.getString(0)
                val decrypted = cipher.decrypt(cursor.getString(1))
                if (decrypted.contains(clean, ignoreCase = true)) {
                    matches += convId
                }
            }
        }
        return matches
    }

    private fun Conversation.toContentValues(): ContentValues = ContentValues().apply {
        put("id", id)
        put("user_id", userId)
        put("title", cipher.encrypt(title))
        put("created_at", createdAt)
        put("updated_at", updatedAt)
    }

    private fun ChatMessage.toContentValues(): ContentValues = ContentValues().apply {
        put("id", id)
        put("conversation_id", conversationId)
        put("user_id", userId)
        put("role", role.wireValue)
        put("content", cipher.encrypt(content))
        put("created_at", createdAt)
    }

    private companion object {
        const val DB_NAME = "cyberai_offline_cache.db"
        const val DB_VERSION = 1
    }
}
