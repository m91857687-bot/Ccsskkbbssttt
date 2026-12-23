package com.cyberai.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cyberai.app.R
import com.cyberai.app.model.ChatMessage
import com.cyberai.app.model.MessageRole
import com.cyberai.app.model.MessagesState
import com.cyberai.app.model.ResponseMode
import com.cyberai.app.ui.CyberUiState
import com.cyberai.app.ui.components.MarkdownMessageContent
import com.cyberai.app.ui.theme.LocalCyberColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val StarterPromptsEn = listOf(
    "Explain SSRF (Server-Side Request Forgery) and how to defend against it in modern APIs.",
    "Review this pattern for SQL injection risks and show parameterized remediation.",
    "Walk through a Linux server hardening checklist for SSH and systemd services.",
    "How should I design JWT validation and RLS policies for multi-tenant isolation?"
)

private val StarterPromptsAr = listOf(
    "اشرح ثغرة SSRF وكيفية الحماية منها في واجهات API الحديثة.",
    "راجع هذا النمط البرمجي لمخاطر حقن SQL واشرح الإصلاح بالاستعلامات المُعامَلة.",
    "أعطني قائمة فحص لتصليب خادم Linux تشمل SSH وخدمات systemd وجدار الحماية.",
    "كيف أصمم التحقق من JWT وسياسات RLS لعزل بيانات المستخدمين بدقة؟"
)

@Composable
fun ChatScreen(
    state: CyberUiState,
    isArabic: Boolean,
    showMenuButton: Boolean,
    hasBottomBar: Boolean = false,
    onOpenDrawer: () -> Unit,
    onOpenLearningLab: () -> Unit,
    onOpenSecurityTools: () -> Unit,
    onNewChat: () -> Unit,
    onInputChanged: (String) -> Unit,
    onAttachFile: (fileName: String, content: String) -> Unit,
    onRemoveAttachment: () -> Unit,
    onSend: () -> Unit,
    onStopGenerating: () -> Unit,
    onRegenerateLast: () -> Unit,
    onEditMessage: (ChatMessage) -> Unit,
    onDeleteMessage: (ChatMessage) -> Unit,
    onToggleBookmarkMessage: (String) -> Unit = {},
    onToggleBookmarkedFilter: () -> Unit = {},
    onExportMarkdown: () -> String?,
    onSelectMode: (ResponseMode) -> Unit,
    onStarterClick: (String) -> Unit,
    onRetryLoadMessages: () -> Unit,
    onDismissError: () -> Unit,
    onDismissNotice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cyberColors = LocalCyberColors.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showScrollToBottom by remember {
        derivedStateOf { listState.canScrollForward }
    }
    val messages = (state.messagesState as? MessagesState.Ready)?.messages.orEmpty()
    val hasMessages = messages.isNotEmpty()

    // Non-image text/code/log document picker only (no images per user requirement)
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val fileName = resolveFileName(context, uri)
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    .orEmpty()
                onAttachFile(fileName, text)
            }
        }
    }

    LaunchedEffect(
        messages.size,
        state.isGenerating,
        state.streamingAnswer.length,
        state.isSavingMessage,
        state.activeConversationId
    ) {
        val totalItems = messages.size + if (state.isGenerating || state.isSavingMessage) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(cyberColors.backgroundDeep)
            .statusBarsPadding()
            .imePadding()
    ) {
        ChatTopBar(
            title = state.activeConversation?.title ?: stringResource(R.string.new_chat),
            selectedMode = state.selectedMode,
            skillLabel = state.learnerPreferences.skillLevel.label(isArabic),
            showMenuButton = showMenuButton,
            canExport = hasMessages,
            showBookmarkedOnly = state.showBookmarkedOnly,
            onToggleBookmarkedFilter = onToggleBookmarkedFilter,
            onOpenDrawer = onOpenDrawer,
            onNewChat = onNewChat,
            onExport = {
                val md = onExportMarkdown() ?: return@ChatTopBar
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/markdown"
                    putExtra(Intent.EXTRA_SUBJECT, state.activeConversation?.title ?: "Cyber AI Report")
                    putExtra(Intent.EXTRA_TEXT, md)
                }
                context.startActivity(Intent.createChooser(sendIntent, context.getString(R.string.export_chat)))
            },
            onSelectMode = onSelectMode
        )

        HorizontalDivider(color = cyberColors.borderSubtle)

        AnimatedVisibility(visible = state.isOfflineMode) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("offline_cache_banner"),
                shape = RoundedCornerShape(10.dp),
                color = cyberColors.surfaceHighlight,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.offline_cache_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        AnimatedVisibility(visible = !state.chatError.isNullOrBlank()) {
            state.chatError?.let { errorMsg ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("chat_error_banner"),
                    shape = RoundedCornerShape(12.dp),
                    color = cyberColors.dangerContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissError) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.close),
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = !state.statusNotice.isNullOrBlank()) {
            state.statusNotice?.let { notice ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissNotice) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.close),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Main messages area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            when (val msgState = state.messagesState) {
                is MessagesState.NewChat -> {
                    NewChatEmptyState(
                        isArabic = isArabic,
                        onOpenLearningLab = onOpenLearningLab,
                        onOpenSecurityTools = onOpenSecurityTools,
                        onStarterClick = onStarterClick,
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxSize()
                    )
                }

                is MessagesState.Loading -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.loading_conversation),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cyberColors.textMuted
                        )
                    }
                }

                is MessagesState.Error -> {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = msgState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = onRetryLoadMessages) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.retry))
                        }
                    }
                }

                is MessagesState.Ready -> {
                    if (msgState.messages.isEmpty() && !state.isGenerating) {
                        NewChatEmptyState(
                            isArabic = isArabic,
                            onOpenLearningLab = onOpenLearningLab,
                            onOpenSecurityTools = onOpenSecurityTools,
                            onStarterClick = onStarterClick,
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxSize()
                        )
                    } else {
                        val bookmarkedIds = state.learnerPreferences.bookmarkedMessageIds
                        val displayedMessages = if (state.showBookmarkedOnly) {
                            msgState.messages.filter { it.id in bookmarkedIds }
                        } else {
                            msgState.messages
                        }
                        val lastAssistantId = msgState.messages.lastOrNull { it.role == MessageRole.ASSISTANT }?.id
                        if (state.showBookmarkedOnly && displayedMessages.isEmpty()) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BookmarkBorder,
                                    contentDescription = null,
                                    tint = cyberColors.textMuted,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.no_bookmarked_messages),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cyberColors.textMuted
                                )
                                Spacer(Modifier.height(10.dp))
                                TextButton(onClick = onToggleBookmarkedFilter) {
                                    Text(stringResource(R.string.show_all_messages))
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .widthIn(max = 820.dp)
                                        .fillMaxSize()
                                        .testTag("messages_list"),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    itemsIndexed(
                                        items = displayedMessages,
                                        key = { _, msg -> msg.id }
                                    ) { _, message ->
                                        MessageBubble(
                                            message = message,
                                            isArabic = isArabic,
                                            isBookmarked = message.id in bookmarkedIds,
                                            actionsEnabled = !state.isGenerating && !state.isSavingMessage,
                                            canRegenerate = message.id == lastAssistantId &&
                                                !state.isGenerating &&
                                                !state.isSavingMessage,
                                            onToggleBookmark = { onToggleBookmarkMessage(message.id) },
                                            onRegenerate = onRegenerateLast,
                                            onEdit = { onEditMessage(message) },
                                            onDelete = { onDeleteMessage(message) }
                                        )
                                    }

                                    if (state.isGenerating && state.streamingAnswer.isNotBlank()) {
                                        item(key = "streaming_bubble") {
                                            StreamingAssistantBubble(markdown = state.streamingAnswer)
                                        }
                                    } else if (state.isGenerating || state.isSavingMessage) {
                                        item(key = "generating_indicator") {
                                            GeneratingIndicatorBubble(
                                                label = if (state.isSavingMessage) {
                                                    stringResource(R.string.saving_supabase)
                                                } else {
                                                    stringResource(R.string.cyberai_analyzing)
                                                }
                                            )
                                        }
                                    }
                                }

                                androidx.compose.animation.AnimatedVisibility(
                                    visible = showScrollToBottom,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(16.dp)
                                ) {
                                    SmallFloatingActionButton(
                                        onClick = {
                                            val total = displayedMessages.size +
                                                if (state.isGenerating || state.isSavingMessage) 1 else 0
                                            if (total > 0) {
                                                coroutineScope.launch {
                                                    listState.animateScrollToItem(total - 1)
                                                }
                                            }
                                        },
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("scroll_to_bottom_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.KeyboardArrowDown,
                                            contentDescription = stringResource(R.string.cd_scroll_to_bottom)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Composer bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, cyberColors.borderSubtle),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .let { if (hasBottomBar) it else it.navigationBarsPadding() }
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (state.attachedFile != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("attached_file_chip"),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = state.attachedFile.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onRemoveAttachment,
                                modifier = Modifier.testTag("remove_attachment_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.remove_attachment),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cyberColors.surfaceElevated, RoundedCornerShape(18.dp))
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    IconButton(
                        onClick = {
                            filePickerLauncher.launch(
                                arrayOf(
                                    "text/*",
                                    "application/json",
                                    "application/xml",
                                    "application/x-yaml"
                                )
                            )
                        },
                        enabled = !state.isGenerating && !state.isSavingMessage,
                        modifier = Modifier.testTag("attach_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AttachFile,
                            contentDescription = stringResource(R.string.attach_file),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedTextField(
                        value = state.inputText,
                        onValueChange = onInputChanged,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("message_input"),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.ask_placeholder),
                                color = cyberColors.textMuted
                            )
                        },
                        maxLines = 5,
                        enabled = !state.isGenerating && !state.isSavingMessage,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            disabledBorderColor = Color.Transparent,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            cursorColor = MaterialTheme.colorScheme.primary
                        )
                    )

                    Spacer(Modifier.width(6.dp))

                    if (state.isGenerating) {
                        Button(
                            onClick = onStopGenerating,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("stop_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = stringResource(R.string.stop_generating),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.stop_generating))
                        }
                    } else {
                        Button(
                            onClick = onSend,
                            enabled = !state.isSavingMessage &&
                                (state.inputText.isNotBlank() || state.attachedFile != null),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("send_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.send),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.send))
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.defensive_footer),
                    style = MaterialTheme.typography.labelSmall,
                    color = cyberColors.textMuted
                )
            }
        }
    }
}

private fun resolveFileName(context: android.content.Context, uri: Uri): String {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (nameIndex >= 0 && cursor.moveToFirst()) {
            val resolved = cursor.getString(nameIndex)
            if (!resolved.isNullOrBlank()) return resolved
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "code_snippet.txt"
}

@Composable
private fun ChatTopBar(
    title: String,
    selectedMode: ResponseMode,
    skillLabel: String,
    showMenuButton: Boolean,
    canExport: Boolean,
    showBookmarkedOnly: Boolean,
    onToggleBookmarkedFilter: () -> Unit,
    onOpenDrawer: () -> Unit,
    onNewChat: () -> Unit,
    onExport: () -> Unit,
    onSelectMode: (ResponseMode) -> Unit
) {
    val cyberColors = LocalCyberColors.current
    var modeMenuExpanded by remember { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }

    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showMenuButton) {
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
                Spacer(Modifier.width(10.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Gemma 4 • ${selectedMode.label} • $skillLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = cyberColors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { modeMenuExpanded = true },
                    modifier = Modifier.testTag("mode_selector_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = stringResource(R.string.cd_select_mode),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                DropdownMenu(
                    expanded = modeMenuExpanded,
                    onDismissRequest = { modeMenuExpanded = false },
                    modifier = Modifier.background(cyberColors.surfaceElevated)
                ) {
                    ResponseMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = mode.label,
                                    fontWeight = if (mode == selectedMode) FontWeight.Bold else FontWeight.Normal,
                                    color = if (mode == selectedMode) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            },
                            onClick = {
                                modeMenuExpanded = false
                                onSelectMode(mode)
                            }
                        )
                    }
                }
            }

            IconButton(
                onClick = onNewChat,
                modifier = Modifier.testTag("topbar_new_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.AddComment,
                    contentDescription = stringResource(R.string.new_chat),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            if (canExport) {
                Box {
                    IconButton(
                        onClick = { moreMenuExpanded = true },
                        modifier = Modifier.testTag("topbar_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.cd_conversation_options),
                            tint = if (showBookmarkedOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    DropdownMenu(
                        expanded = moreMenuExpanded,
                        onDismissRequest = { moreMenuExpanded = false },
                        modifier = Modifier.background(cyberColors.surfaceElevated)
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.filter_bookmarked_messages)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (showBookmarkedOnly) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = null,
                                    tint = if (showBookmarkedOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                onToggleBookmarkedFilter()
                            },
                            modifier = Modifier.testTag("filter_bookmarked_button")
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.export_chat)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.IosShare,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                onExport()
                            },
                            modifier = Modifier.testTag("export_markdown_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewChatEmptyState(
    isArabic: Boolean,
    onOpenLearningLab: () -> Unit,
    onOpenSecurityTools: () -> Unit,
    onStarterClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cyberColors = LocalCyberColors.current
    val starters = if (isArabic) StarterPromptsAr else StarterPromptsEn

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Surface(
                modifier = Modifier.size(68.dp),
                shape = CircleShape,
                color = cyberColors.surfaceElevated,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_cyberai_logo),
                    contentDescription = stringResource(R.string.cd_cyber_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.workspace_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.workspace_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = cyberColors.textMuted
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenLearningLab,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("empty_state_learning_lab_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = Icons.Outlined.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.nav_learning_lab), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenSecurityTools,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("empty_state_tools_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Construction,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.nav_tools), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        items(starters) { prompt ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onStarterClick(prompt) },
                shape = RoundedCornerShape(14.dp),
                color = cyberColors.surfaceElevated,
                border = BorderStroke(1.dp, cyberColors.borderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isArabic: Boolean,
    isBookmarked: Boolean,
    actionsEnabled: Boolean,
    canRegenerate: Boolean,
    onToggleBookmark: () -> Unit,
    onRegenerate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val cyberColors = LocalCyberColors.current
    val clipboard = LocalClipboardManager.current
    var copied by remember(message.id) { mutableStateOf(false) }
    val isUser = message.role == MessageRole.USER
    val formattedTime = remember(message.createdAt, isArabic) {
        formatMessageTime(message.createdAt, isArabic)
    }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isUser) {
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.widthIn(max = 560.dp)
            ) {
                Surface(
                    color = cyberColors.userBubble,
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp),
                    border = BorderStroke(1.dp, cyberColors.userBubbleBorder)
                ) {
                    SelectionContainer {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
                if (actionsEnabled || !formattedTime.isNullOrBlank()) {
                    Row(
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!formattedTime.isNullOrBlank()) {
                            Text(
                                text = formattedTime,
                                style = MaterialTheme.typography.labelSmall,
                                color = cyberColors.textMuted,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                        if (actionsEnabled) {
                            IconButton(
                                onClick = onToggleBookmark,
                                modifier = Modifier.testTag("bookmark_message_button_${message.id}")
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = stringResource(R.string.bookmark_message),
                                    tint = if (isBookmarked) MaterialTheme.colorScheme.primary else cyberColors.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier.testTag("edit_message_button_${message.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = stringResource(R.string.edit_message),
                                    tint = cyberColors.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.testTag("delete_message_button_${message.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = stringResource(R.string.delete_message),
                                    tint = cyberColors.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Surface(
                color = cyberColors.assistantBubble,
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                border = BorderStroke(1.dp, cyberColors.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (!formattedTime.isNullOrBlank()) {
                            Text(
                                text = formattedTime,
                                style = MaterialTheme.typography.labelSmall,
                                color = cyberColors.textMuted
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    MarkdownMessageContent(markdown = message.content)
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = cyberColors.borderSubtle.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(message.content))
                                copied = true
                            },
                            modifier = Modifier.testTag("copy_message_button")
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.copy_message),
                                modifier = Modifier.size(16.dp),
                                tint = if (copied) MaterialTheme.colorScheme.primary else cyberColors.textMuted
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (copied) stringResource(R.string.copied) else stringResource(R.string.copy_message),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (copied) MaterialTheme.colorScheme.primary else cyberColors.textMuted
                            )
                        }
                        if (canRegenerate) {
                            TextButton(
                                onClick = onRegenerate,
                                modifier = Modifier.testTag("regenerate_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = stringResource(R.string.regenerate_answer),
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.regenerate_answer),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (actionsEnabled) {
                            IconButton(
                                onClick = onToggleBookmark,
                                modifier = Modifier.testTag("bookmark_message_button_${message.id}")
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = stringResource(R.string.bookmark_message),
                                    tint = if (isBookmarked) MaterialTheme.colorScheme.primary else cyberColors.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.testTag("delete_message_button_${message.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = stringResource(R.string.delete_message),
                                    tint = cyberColors.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingAssistantBubble(markdown: String) {
    val cyberColors = LocalCyberColors.current
    Surface(
        color = cyberColors.assistantBubble,
        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("streaming_assistant_bubble")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.cyberai_analyzing),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(8.dp))
            MarkdownMessageContent(markdown = markdown)
        }
    }
}

@Composable
private fun GeneratingIndicatorBubble(label: String) {
    val cyberColors = LocalCyberColors.current
    Surface(
        color = cyberColors.assistantBubble,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, cyberColors.borderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = cyberColors.textMuted
            )
        }
    }
}

private fun formatMessageTime(isoTimestamp: String, isArabic: Boolean): String? {
    val clean = isoTimestamp.trim()
    if (clean.isEmpty()) return null
    val instant = runCatching { OffsetDateTime.parse(clean).toInstant() }
        .recoverCatching { Instant.parse(clean) }
        .getOrNull() ?: return null
    val locale = if (isArabic) Locale("ar") else Locale.getDefault()
    val formatter = DateTimeFormatter.ofPattern("h:mm a", locale)
        .withZone(ZoneId.systemDefault())
    return formatter.format(instant)
}
