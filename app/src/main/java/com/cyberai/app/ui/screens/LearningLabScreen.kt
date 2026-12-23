package com.cyberai.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cyberai.app.R
import com.cyberai.app.data.LearningCurriculum
import com.cyberai.app.model.LearnerPreferences
import com.cyberai.app.model.LearningLesson
import com.cyberai.app.model.LearningTrack
import com.cyberai.app.ui.components.CodeBlockCard
import com.cyberai.app.ui.theme.LocalCyberColors

@Composable
fun LearningLabScreen(
    preferences: LearnerPreferences,
    isArabic: Boolean,
    showMenuButton: Boolean,
    hasBottomBar: Boolean = false,
    onOpenDrawer: () -> Unit,
    onCompleteLessonQuiz: (lessonId: String, scorePercent: Int) -> Unit,
    onAskAiTutor: (prompt: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cyberColors = LocalCyberColors.current
    var activeLesson by remember { mutableStateOf<LearningLesson?>(null) }

    BackHandler(enabled = activeLesson != null) {
        activeLesson = null
    }

    val totalLessons = remember { LearningCurriculum.tracks.sumOf { it.lessons.size } }
    val completedCount = preferences.completedLessonIds.size

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(cyberColors.backgroundDeep)
            .statusBarsPadding()
            .let { if (hasBottomBar) it else it.navigationBarsPadding() }
    ) {
        // Top Bar
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeLesson != null) {
                    IconButton(
                        onClick = { activeLesson = null },
                        modifier = Modifier.testTag("back_to_tracks_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_to_tracks),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else if (showMenuButton) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("open_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.cd_open_drawer),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Spacer(Modifier.width(12.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeLesson?.title(isArabic) ?: stringResource(R.string.learning_lab_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.learning_progress_summary, completedCount, totalLessons),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        HorizontalDivider(color = cyberColors.borderSubtle)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            val currentLesson = activeLesson
            if (currentLesson == null) {
                TracksOverviewList(
                    tracks = LearningCurriculum.tracks,
                    preferences = preferences,
                    isArabic = isArabic,
                    completedCount = completedCount,
                    totalLessons = totalLessons,
                    onOpenLesson = { activeLesson = it },
                    onAskAiTutor = onAskAiTutor,
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxSize()
                )
            } else {
                LessonDetailView(
                    lesson = currentLesson,
                    isArabic = isArabic,
                    bestScore = preferences.quizBestScores[currentLesson.id],
                    onSubmitQuiz = { scorePercent ->
                        onCompleteLessonQuiz(currentLesson.id, scorePercent)
                    },
                    onAskAiTutor = {
                        onAskAiTutor(currentLesson.tutorPrompt(isArabic))
                    },
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun TracksOverviewList(
    tracks: List<LearningTrack>,
    preferences: LearnerPreferences,
    isArabic: Boolean,
    completedCount: Int,
    totalLessons: Int,
    onOpenLesson: (LearningLesson) -> Unit,
    onAskAiTutor: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cyberColors = LocalCyberColors.current
    val progress = if (totalLessons > 0) completedCount.toFloat() / totalLessons.toFloat() else 0f

    LazyColumn(
        modifier = modifier.testTag("learning_tracks_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cyberColors.surfaceElevated,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.learning_lab_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.learning_lab_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cyberColors.textMuted
                    )
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = cyberColors.backgroundDeep
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.learning_progress_summary, completedCount, totalLessons),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val levelName = preferences.skillLevel.label(isArabic)
                            val prompt = if (isArabic) {
                                "أعطني تمريناً عملياً تفاعلياً جديداً (تحدي اكتشاف وإصلاح ثغرة برمجية أو تحليل سجل حوادث) بمستوى ($levelName). لا تكشف الحل الآن — انتظر إجابتي أولاً ثم قيّمها."
                            } else {
                                "Give me a brand-new interactive defensive security drill (a vulnerable snippet review or log triage challenge) tailored to $levelName level. Do not reveal the solution yet — wait for my answer first, then grade and explain it."
                            }
                            onAskAiTutor(prompt)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_ai_drill_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.generate_ai_drill))
                    }
                }
            }
        }

        items(tracks, key = { it.id }) { track ->
            TrackCard(
                track = track,
                preferences = preferences,
                isArabic = isArabic,
                onOpenLesson = onOpenLesson
            )
        }
    }
}

@Composable
private fun TrackCard(
    track: LearningTrack,
    preferences: LearnerPreferences,
    isArabic: Boolean,
    onOpenLesson: (LearningLesson) -> Unit
) {
    val cyberColors = LocalCyberColors.current

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, cyberColors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val trackDone = track.lessons.count { it.id in preferences.completedLessonIds }
                Text(
                    text = track.title(isArabic),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${track.level.label(isArabic)} • $trackDone/${track.lessons.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = track.subtitle(isArabic),
                style = MaterialTheme.typography.bodySmall,
                color = cyberColors.textMuted
            )

            Spacer(Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                track.lessons.forEach { lesson ->
                    val completed = lesson.id in preferences.completedLessonIds
                    val bestScore = preferences.quizBestScores[lesson.id]

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lesson_card_${lesson.id}"),
                        shape = RoundedCornerShape(12.dp),
                        color = cyberColors.surfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (completed) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else cyberColors.borderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenLesson(lesson) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (completed) Icons.Filled.CheckCircle else Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = if (completed) MaterialTheme.colorScheme.primary else cyberColors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lesson.title(isArabic),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (bestScore != null) {
                                    Text(
                                        text = stringResource(R.string.lesson_best_score, bestScore),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (completed) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.lesson_completed_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonDetailView(
    lesson: LearningLesson,
    isArabic: Boolean,
    bestScore: Int?,
    onSubmitQuiz: (Int) -> Unit,
    onAskAiTutor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cyberColors = LocalCyberColors.current
    val selectedAnswers = remember(lesson.id) { mutableStateMapOf<String, Int>() }
    var submitted by remember(lesson.id) { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.testTag("lesson_detail_${lesson.id}"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cyberColors.surfaceElevated,
                border = BorderStroke(1.dp, cyberColors.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = lesson.title(isArabic),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = lesson.summary(isArabic),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onAskAiTutor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ask_ai_tutor_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.ask_ai_tutor))
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cyberColors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.key_takeaways),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    lesson.takeaways(isArabic).forEach { point ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text(
                                text = point,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.vulnerable_pattern),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error
                )
                CodeBlockCard(language = lesson.codeLanguage, code = lesson.vulnerableCode)

                Spacer(Modifier.height(4.dp))

                Text(
                    text = stringResource(R.string.secure_pattern),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                CodeBlockCard(language = lesson.codeLanguage, code = lesson.secureCode)
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cyberColors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Quiz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.interactive_quiz),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (bestScore != null) {
                            Text(
                                text = stringResource(R.string.lesson_best_score, bestScore),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    lesson.quiz.forEachIndexed { qIndex, question ->
                        val chosen = selectedAnswers[question.id]
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "${qIndex + 1}. ${question.prompt(isArabic)}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            question.options(isArabic).forEachIndexed { optIdx, optionText ->
                                val isSelected = chosen == optIdx
                                val isCorrectOption = optIdx == question.correctIndex
                                val optionBorder = when {
                                    submitted && isCorrectOption -> MaterialTheme.colorScheme.primary
                                    submitted && isSelected && !isCorrectOption -> MaterialTheme.colorScheme.error
                                    isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                    else -> cyberColors.borderSubtle
                                }

                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("quiz_option_${question.id}_$optIdx"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = cyberColors.surfaceElevated,
                                    border = BorderStroke(1.dp, optionBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !submitted) {
                                                selectedAnswers[question.id] = optIdx
                                            }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = if (!submitted) {
                                                { selectedAnswers[question.id] = optIdx }
                                            } else null,
                                            colors = RadioButtonDefaults.colors(
                                                selectedColor = MaterialTheme.colorScheme.primary
                                            )
                                        )
                                        Text(
                                            text = optionText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            if (submitted) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (chosen == question.correctIndex) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    } else {
                                        cyberColors.dangerContainer
                                    }
                                ) {
                                    Text(
                                        text = question.explanation(isArabic),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }

                    val correctTotal = lesson.quiz.count { selectedAnswers[it.id] == it.correctIndex }
                    val scorePercent = if (lesson.quiz.isNotEmpty()) {
                        (correctTotal * 100) / lesson.quiz.size
                    } else 100

                    if (submitted) {
                        Text(
                            text = stringResource(
                                R.string.quiz_score_result,
                                correctTotal,
                                lesson.quiz.size,
                                scorePercent
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("quiz_score_text")
                        )
                        OutlinedButton(
                            onClick = {
                                selectedAnswers.clear()
                                submitted = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(stringResource(R.string.retry))
                        }
                    } else {
                        Button(
                            onClick = {
                                submitted = true
                                onSubmitQuiz(scorePercent)
                            },
                            enabled = selectedAnswers.size == lesson.quiz.size,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("submit_quiz_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(stringResource(R.string.submit_quiz))
                        }
                    }
                }
            }
        }
    }
}
