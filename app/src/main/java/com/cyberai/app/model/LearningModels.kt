package com.cyberai.app.model

enum class SkillLevel(val wireValue: String, val labelEn: String, val labelAr: String) {
    BEGINNER("beginner", "Beginner", "مبتدئ"),
    INTERMEDIATE("intermediate", "Intermediate", "متوسط"),
    EXPERT("expert", "Expert", "متقدم");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromWire(value: String?): SkillLevel =
            entries.firstOrNull { it.wireValue == value } ?: INTERMEDIATE
    }
}

enum class AppLanguage(val code: String, val labelEn: String, val labelAr: String) {
    SYSTEM("system", "System Default", "لغة النظام"),
    ENGLISH("en", "English", "الإنجليزية"),
    ARABIC("ar", "العربية", "العربية");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

enum class AppThemeMode(val wireValue: String, val labelEn: String, val labelAr: String) {
    SYSTEM("system", "System", "تلقائي"),
    DARK("dark", "Dark", "داكن"),
    LIGHT("light", "Light", "فاتح");

    companion object {
        fun fromWire(value: String?): AppThemeMode =
            entries.firstOrNull { it.wireValue == value } ?: DARK
    }
}

enum class WorkspaceSection {
    CHAT,
    LEARNING_LAB,
    SECURITY_TOOLS
}

data class AttachedCodeFile(
    val name: String,
    val extension: String,
    val content: String,
    val redactionCount: Int = 0
)

data class QuizQuestion(
    val id: String,
    val promptEn: String,
    val promptAr: String,
    val optionsEn: List<String>,
    val optionsAr: List<String>,
    val correctIndex: Int,
    val explanationEn: String,
    val explanationAr: String
) {
    fun prompt(isArabic: Boolean): String = if (isArabic) promptAr else promptEn
    fun options(isArabic: Boolean): List<String> = if (isArabic) optionsAr else optionsEn
    fun explanation(isArabic: Boolean): String = if (isArabic) explanationAr else explanationEn
}

data class LearningLesson(
    val id: String,
    val trackId: String,
    val titleEn: String,
    val titleAr: String,
    val summaryEn: String,
    val summaryAr: String,
    val keyTakeawaysEn: List<String>,
    val keyTakeawaysAr: List<String>,
    val vulnerableCode: String,
    val secureCode: String,
    val codeLanguage: String,
    val quiz: List<QuizQuestion>,
    val aiTutorPromptEn: String,
    val aiTutorPromptAr: String
) {
    fun title(isArabic: Boolean): String = if (isArabic) titleAr else titleEn
    fun summary(isArabic: Boolean): String = if (isArabic) summaryAr else summaryEn
    fun takeaways(isArabic: Boolean): List<String> = if (isArabic) keyTakeawaysAr else keyTakeawaysEn
    fun tutorPrompt(isArabic: Boolean): String = if (isArabic) aiTutorPromptAr else aiTutorPromptEn
}

data class LearningTrack(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String,
    val level: SkillLevel,
    val lessons: List<LearningLesson>
) {
    fun title(isArabic: Boolean): String = if (isArabic) titleAr else titleEn
    fun subtitle(isArabic: Boolean): String = if (isArabic) subtitleAr else subtitleEn
}

data class LearnerPreferences(
    val skillLevel: SkillLevel = SkillLevel.INTERMEDIATE,
    val defaultMode: ResponseMode = ResponseMode.AUTO,
    val autoRedactSecrets: Boolean = true,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val completedLessonIds: Set<String> = emptySet(),
    val quizBestScores: Map<String, Int> = emptyMap(),
    val biometricLockEnabled: Boolean = false,
    val screenshotProtectionEnabled: Boolean = false,
    val pinnedConversationIds: Set<String> = emptySet(),
    val bookmarkedMessageIds: Set<String> = emptySet()
)
