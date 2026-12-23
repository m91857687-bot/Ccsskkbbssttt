package com.cyberai.app.data

import android.content.Context
import android.content.SharedPreferences
import com.cyberai.app.model.AppLanguage
import com.cyberai.app.model.AppThemeMode
import com.cyberai.app.model.LearnerPreferences
import com.cyberai.app.model.ResponseMode
import com.cyberai.app.model.SkillLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject

interface PreferencesStore {
    val preferences: StateFlow<LearnerPreferences>
    fun setSkillLevel(level: SkillLevel)
    fun setDefaultMode(mode: ResponseMode)
    fun setAutoRedactSecrets(enabled: Boolean)
    fun setAppLanguage(language: AppLanguage)
    fun setThemeMode(mode: AppThemeMode)
    fun recordLessonCompleted(lessonId: String, quizPercentage: Int?)
    fun setBiometricLockEnabled(enabled: Boolean)
    fun setScreenshotProtectionEnabled(enabled: Boolean)
    fun togglePinnedConversation(conversationId: String)
    fun toggleBookmarkedMessage(messageId: String)
    fun clearUserScopedData()
    fun replaceFromSync(merged: LearnerPreferences)
}

class InMemoryPreferencesStore(
    initial: LearnerPreferences = LearnerPreferences()
) : PreferencesStore {
    private val _preferences = MutableStateFlow(initial)
    override val preferences: StateFlow<LearnerPreferences> = _preferences.asStateFlow()

    override fun setSkillLevel(level: SkillLevel) {
        _preferences.update { it.copy(skillLevel = level) }
    }

    override fun setDefaultMode(mode: ResponseMode) {
        _preferences.update { it.copy(defaultMode = mode) }
    }

    override fun setAutoRedactSecrets(enabled: Boolean) {
        _preferences.update { it.copy(autoRedactSecrets = enabled) }
    }

    override fun setAppLanguage(language: AppLanguage) {
        _preferences.update { it.copy(appLanguage = language) }
    }

    override fun setThemeMode(mode: AppThemeMode) {
        _preferences.update { it.copy(themeMode = mode) }
    }

    override fun recordLessonCompleted(lessonId: String, quizPercentage: Int?) {
        _preferences.update { current ->
            val updatedScores = if (quizPercentage != null) {
                val prev = current.quizBestScores[lessonId] ?: 0
                current.quizBestScores + (lessonId to maxOf(prev, quizPercentage))
            } else {
                current.quizBestScores
            }
            current.copy(
                completedLessonIds = current.completedLessonIds + lessonId,
                quizBestScores = updatedScores
            )
        }
    }

    override fun setBiometricLockEnabled(enabled: Boolean) {
        _preferences.update { it.copy(biometricLockEnabled = enabled) }
    }

    override fun setScreenshotProtectionEnabled(enabled: Boolean) {
        _preferences.update { it.copy(screenshotProtectionEnabled = enabled) }
    }

    override fun togglePinnedConversation(conversationId: String) {
        _preferences.update { current ->
            val next = if (conversationId in current.pinnedConversationIds) {
                current.pinnedConversationIds - conversationId
            } else {
                current.pinnedConversationIds + conversationId
            }
            current.copy(pinnedConversationIds = next)
        }
    }

    override fun toggleBookmarkedMessage(messageId: String) {
        _preferences.update { current ->
            val next = if (messageId in current.bookmarkedMessageIds) {
                current.bookmarkedMessageIds - messageId
            } else {
                current.bookmarkedMessageIds + messageId
            }
            current.copy(bookmarkedMessageIds = next)
        }
    }

    override fun clearUserScopedData() {
        _preferences.update {
            it.copy(
                completedLessonIds = emptySet(),
                quizBestScores = emptyMap(),
                pinnedConversationIds = emptySet(),
                bookmarkedMessageIds = emptySet()
            )
        }
    }

    override fun replaceFromSync(merged: LearnerPreferences) {
        _preferences.value = merged
    }
}

class SharedPreferencesStore(
    context: Context,
    private val cipher: LocalTextCipher = AndroidKeystoreTextCipher()
) : PreferencesStore {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(readFromDisk())
    override val preferences: StateFlow<LearnerPreferences> = _preferences.asStateFlow()

    private fun readFromDisk(): LearnerPreferences {
        val level = SkillLevel.fromWire(prefs.getString(KEY_SKILL_LEVEL, SkillLevel.INTERMEDIATE.wireValue))
        val modeWire = prefs.getString(KEY_DEFAULT_MODE, ResponseMode.AUTO.wireValue)
        val mode = ResponseMode.entries.firstOrNull { it.wireValue == modeWire } ?: ResponseMode.AUTO
        val redact = prefs.getBoolean(KEY_AUTO_REDACT, true)
        val lang = AppLanguage.fromCode(prefs.getString(KEY_APP_LANGUAGE, AppLanguage.SYSTEM.code))
        val theme = AppThemeMode.fromWire(prefs.getString(KEY_THEME_MODE, AppThemeMode.DARK.wireValue))
        val completed = prefs.getStringSet(KEY_COMPLETED_LESSONS, emptySet()).orEmpty().toSet()
        val rawScores = prefs.getString(KEY_QUIZ_SCORES, "{}") ?: "{}"
        val scoresJson = cipher.decrypt(rawScores).ifBlank { "{}" }
        val scores = runCatching {
            val obj = JSONObject(scoresJson)
            buildMap<String, Int> {
                obj.keys().forEach { key ->
                    put(key, obj.optInt(key, 0))
                }
            }
        }.getOrDefault(emptyMap())
        val biometric = prefs.getBoolean(KEY_BIOMETRIC_LOCK, false)
        val screenshotGuard = prefs.getBoolean(KEY_SCREENSHOT_GUARD, false)
        val pinned = prefs.getStringSet(KEY_PINNED_CONVERSATIONS, emptySet()).orEmpty().toSet()
        val bookmarked = prefs.getStringSet(KEY_BOOKMARKED_MESSAGES, emptySet()).orEmpty().toSet()

        return LearnerPreferences(
            skillLevel = level,
            defaultMode = mode,
            autoRedactSecrets = redact,
            appLanguage = lang,
            themeMode = theme,
            completedLessonIds = completed,
            quizBestScores = scores,
            biometricLockEnabled = biometric,
            screenshotProtectionEnabled = screenshotGuard,
            pinnedConversationIds = pinned,
            bookmarkedMessageIds = bookmarked
        )
    }

    override fun setSkillLevel(level: SkillLevel) {
        prefs.edit().putString(KEY_SKILL_LEVEL, level.wireValue).apply()
        _preferences.update { it.copy(skillLevel = level) }
    }

    override fun setDefaultMode(mode: ResponseMode) {
        prefs.edit().putString(KEY_DEFAULT_MODE, mode.wireValue).apply()
        _preferences.update { it.copy(defaultMode = mode) }
    }

    override fun setAutoRedactSecrets(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_REDACT, enabled).apply()
        _preferences.update { it.copy(autoRedactSecrets = enabled) }
    }

    override fun setAppLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_APP_LANGUAGE, language.code).apply()
        _preferences.update { it.copy(appLanguage = language) }
    }

    override fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.wireValue).apply()
        _preferences.update { it.copy(themeMode = mode) }
    }

    override fun recordLessonCompleted(lessonId: String, quizPercentage: Int?) {
        _preferences.update { current ->
            val updatedCompleted = current.completedLessonIds + lessonId
            val updatedScores = if (quizPercentage != null) {
                val prev = current.quizBestScores[lessonId] ?: 0
                current.quizBestScores + (lessonId to maxOf(prev, quizPercentage))
            } else {
                current.quizBestScores
            }
            val json = JSONObject().apply {
                updatedScores.forEach { (k, v) -> put(k, v) }
            }.toString()

            prefs.edit()
                .putStringSet(KEY_COMPLETED_LESSONS, updatedCompleted)
                .putString(KEY_QUIZ_SCORES, cipher.encrypt(json))
                .apply()

            current.copy(
                completedLessonIds = updatedCompleted,
                quizBestScores = updatedScores
            )
        }
    }

    override fun setBiometricLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_LOCK, enabled).apply()
        _preferences.update { it.copy(biometricLockEnabled = enabled) }
    }

    override fun setScreenshotProtectionEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SCREENSHOT_GUARD, enabled).apply()
        _preferences.update { it.copy(screenshotProtectionEnabled = enabled) }
    }

    override fun togglePinnedConversation(conversationId: String) {
        _preferences.update { current ->
            val next = if (conversationId in current.pinnedConversationIds) {
                current.pinnedConversationIds - conversationId
            } else {
                current.pinnedConversationIds + conversationId
            }
            prefs.edit().putStringSet(KEY_PINNED_CONVERSATIONS, next).apply()
            current.copy(pinnedConversationIds = next)
        }
    }

    override fun toggleBookmarkedMessage(messageId: String) {
        _preferences.update { current ->
            val next = if (messageId in current.bookmarkedMessageIds) {
                current.bookmarkedMessageIds - messageId
            } else {
                current.bookmarkedMessageIds + messageId
            }
            prefs.edit().putStringSet(KEY_BOOKMARKED_MESSAGES, next).apply()
            current.copy(bookmarkedMessageIds = next)
        }
    }

    override fun clearUserScopedData() {
        prefs.edit()
            .remove(KEY_COMPLETED_LESSONS)
            .remove(KEY_QUIZ_SCORES)
            .remove(KEY_PINNED_CONVERSATIONS)
            .remove(KEY_BOOKMARKED_MESSAGES)
            .apply()
        _preferences.update {
            it.copy(
                completedLessonIds = emptySet(),
                quizBestScores = emptyMap(),
                pinnedConversationIds = emptySet(),
                bookmarkedMessageIds = emptySet()
            )
        }
    }

    override fun replaceFromSync(merged: LearnerPreferences) {
        val json = JSONObject().apply {
            merged.quizBestScores.forEach { (k, v) -> put(k, v) }
        }.toString()

        prefs.edit()
            .putString(KEY_SKILL_LEVEL, merged.skillLevel.wireValue)
            .putString(KEY_DEFAULT_MODE, merged.defaultMode.wireValue)
            .putBoolean(KEY_AUTO_REDACT, merged.autoRedactSecrets)
            .putString(KEY_APP_LANGUAGE, merged.appLanguage.code)
            .putString(KEY_THEME_MODE, merged.themeMode.wireValue)
            .putStringSet(KEY_COMPLETED_LESSONS, merged.completedLessonIds)
            .putString(KEY_QUIZ_SCORES, cipher.encrypt(json))
            .putBoolean(KEY_BIOMETRIC_LOCK, merged.biometricLockEnabled)
            .putBoolean(KEY_SCREENSHOT_GUARD, merged.screenshotProtectionEnabled)
            .putStringSet(KEY_PINNED_CONVERSATIONS, merged.pinnedConversationIds)
            .putStringSet(KEY_BOOKMARKED_MESSAGES, merged.bookmarkedMessageIds)
            .apply()

        _preferences.value = merged
    }

    private companion object {
        const val PREFS_NAME = "cyberai_learner_prefs"
        const val KEY_SKILL_LEVEL = "skill_level"
        const val KEY_DEFAULT_MODE = "default_mode"
        const val KEY_AUTO_REDACT = "auto_redact_secrets"
        const val KEY_APP_LANGUAGE = "app_language"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_COMPLETED_LESSONS = "completed_lessons"
        const val KEY_QUIZ_SCORES = "quiz_scores"
        const val KEY_BIOMETRIC_LOCK = "biometric_lock_enabled"
        const val KEY_SCREENSHOT_GUARD = "screenshot_guard_enabled"
        const val KEY_PINNED_CONVERSATIONS = "pinned_conversations"
        const val KEY_BOOKMARKED_MESSAGES = "bookmarked_messages"
    }
}
