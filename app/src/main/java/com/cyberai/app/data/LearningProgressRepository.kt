package com.cyberai.app.data

import com.cyberai.app.model.LearnerPreferences
import com.cyberai.app.model.LearningProgressEntity
import com.cyberai.app.model.LearningProgressUpsert
import com.cyberai.app.model.ResponseMode
import com.cyberai.app.model.SkillLevel
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface LearningProgressGateway {
    suspend fun pullAndMerge(local: LearnerPreferences): LearnerPreferences
    suspend fun push(preferences: LearnerPreferences)
}

class NoOpLearningProgressGateway : LearningProgressGateway {
    override suspend fun pullAndMerge(local: LearnerPreferences): LearnerPreferences = local
    override suspend fun push(preferences: LearnerPreferences) = Unit
}

class SupabaseLearningProgressRepository(
    private val authGateway: AuthGateway,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : LearningProgressGateway {
    private val postgrest get() = SupabaseProvider.client.postgrest

    override suspend fun pullAndMerge(local: LearnerPreferences): LearnerPreferences =
        withContext(ioDispatcher) {
            if (!AppConfig.isSupabaseConfigured()) return@withContext local
            val user = authGateway.currentSessionUser() ?: return@withContext local
            val remote = postgrest.from(TABLE_PROGRESS)
                .select {
                    filter {
                        eq("user_id", user.id)
                    }
                }
                .decodeSingleOrNull<LearningProgressEntity>()

            if (remote == null) {
                if (local.completedLessonIds.isNotEmpty() || local.quizBestScores.isNotEmpty()) {
                    push(local)
                }
                return@withContext local
            }

            val mergedCompleted = local.completedLessonIds + remote.completedLessonIds.toSet()
            val mergedPinned = local.pinnedConversationIds + remote.pinnedConversationIds.toSet()
            val mergedBookmarked = local.bookmarkedMessageIds + remote.bookmarkedMessageIds.toSet()
            val mergedScores = buildMap<String, Int> {
                putAll(local.quizBestScores)
                remote.quizBestScores.forEach { (lessonId, remoteScore) ->
                    val current = this[lessonId] ?: 0
                    put(lessonId, maxOf(current, remoteScore))
                }
            }
            val mergedSkill = SkillLevel.fromWire(remote.skillLevel)
            val mergedMode = ResponseMode.entries.firstOrNull { it.wireValue == remote.defaultMode }
                ?: local.defaultMode

            local.copy(
                skillLevel = mergedSkill,
                defaultMode = mergedMode,
                completedLessonIds = mergedCompleted,
                quizBestScores = mergedScores,
                pinnedConversationIds = mergedPinned,
                bookmarkedMessageIds = mergedBookmarked
            )
        }

    override suspend fun push(preferences: LearnerPreferences) = withContext(ioDispatcher) {
        if (!AppConfig.isSupabaseConfigured()) return@withContext
        val user = authGateway.currentSessionUser() ?: return@withContext
        postgrest.from(TABLE_PROGRESS)
            .upsert(
                LearningProgressUpsert(
                    userId = user.id,
                    skillLevel = preferences.skillLevel.wireValue,
                    defaultMode = preferences.defaultMode.wireValue,
                    completedLessonIds = preferences.completedLessonIds.toList(),
                    quizBestScores = preferences.quizBestScores,
                    pinnedConversationIds = preferences.pinnedConversationIds.toList(),
                    bookmarkedMessageIds = preferences.bookmarkedMessageIds.toList()
                )
            )
        Unit
    }

    private companion object {
        const val TABLE_PROGRESS = "user_learning_progress"
    }
}
