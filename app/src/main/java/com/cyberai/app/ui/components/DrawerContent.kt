package com.cyberai.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cyberai.app.R
import com.cyberai.app.data.LearningCurriculum
import com.cyberai.app.model.Conversation
import com.cyberai.app.model.ConversationListState
import com.cyberai.app.model.WorkspaceSection
import com.cyberai.app.ui.theme.LocalCyberColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun CyberDrawerSheet(
    userEmail: String?,
    activeSection: WorkspaceSection,
    completedLessonsCount: Int,
    conversationsState: ConversationListState,
    filteredConversations: List<Conversation>,
    activeConversationId: String?,
    pinnedConversationIds: Set<String> = emptySet(),
    showSectionSwitcher: Boolean = true,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectSection: (WorkspaceSection) -> Unit,
    onNewChat: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onTogglePinConversation: (Conversation) -> Unit = {},
    onRenameConversation: (Conversation) -> Unit,
    onDeleteConversation: (Conversation) -> Unit,
    onRetryLoadConversations: () -> Unit,
    onOpenAccountSettings: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cyberColors = LocalCyberColors.current
    val totalLessons = remember { LearningCurriculum.tracks.sumOf { it.lessons.size } }

    ModalDrawerSheet(
        modifier = modifier.width(304.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerContentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            // Brand header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = CircleShape,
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
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = userEmail.orEmpty().ifBlank { "Authenticated" },
                        style = MaterialTheme.typography.labelSmall,
                        color = cyberColors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // On tablets / wide screens where bottom NavigationBar is hidden,
            // show spacious full-width NavigationDrawerItems instead of cramped pills.
            if (showSectionSwitcher) {
                Text(
                    text = stringResource(R.string.workspace_menu_heading),
                    style = MaterialTheme.typography.labelSmall,
                    color = cyberColors.textMuted,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
                val navItemColors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    unselectedContainerColor = MaterialTheme.colorScheme.surface,
                    unselectedIconColor = cyberColors.textMuted,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurface
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_chat), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Outlined.Shield, contentDescription = null) },
                    selected = activeSection == WorkspaceSection.CHAT,
                    onClick = { onSelectSection(WorkspaceSection.CHAT) },
                    colors = navItemColors,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("nav_chat_tab")
                )
                Spacer(Modifier.height(4.dp))
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_learning_lab), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    badge = {
                        Text(
                            text = "$completedLessonsCount/$totalLessons",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    icon = { Icon(Icons.Outlined.School, contentDescription = null) },
                    selected = activeSection == WorkspaceSection.LEARNING_LAB,
                    onClick = { onSelectSection(WorkspaceSection.LEARNING_LAB) },
                    colors = navItemColors,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("nav_learning_lab_tab")
                )
                Spacer(Modifier.height(4.dp))
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_tools), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Outlined.Construction, contentDescription = null) },
                    selected = activeSection == WorkspaceSection.SECURITY_TOOLS,
                    onClick = { onSelectSection(WorkspaceSection.SECURITY_TOOLS) },
                    colors = navItemColors,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("nav_tools_tab")
                )
                Spacer(Modifier.height(10.dp))
            }

            // New Chat button
            Button(
                onClick = onNewChat,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("new_chat_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Outlined.AddComment,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.new_chat),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(Modifier.height(10.dp))

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_conversations_input"),
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_conversations),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cyberColors.textMuted
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = cyberColors.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                                tint = cyberColors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = cyberColors.surfaceElevated,
                    unfocusedContainerColor = cyberColors.surfaceElevated,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = cyberColors.borderSubtle,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                )
            )

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = cyberColors.borderSubtle)
            Spacer(Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.chat_history_heading),
                style = MaterialTheme.typography.labelSmall,
                color = cyberColors.textMuted,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Spacer(Modifier.height(4.dp))

            // Conversations list
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (conversationsState) {
                    is ConversationListState.Loading -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.5.dp
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.loading_conversations),
                                style = MaterialTheme.typography.bodySmall,
                                color = cyberColors.textMuted
                            )
                        }
                    }

                    is ConversationListState.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = conversationsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onRetryLoadConversations,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }

                    is ConversationListState.Ready -> {
                        if (filteredConversations.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = cyberColors.textMuted,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (searchQuery.isBlank()) {
                                        stringResource(R.string.empty_conversations)
                                    } else {
                                        "\"$searchQuery\""
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cyberColors.textMuted
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("conversations_list"),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(
                                    items = filteredConversations,
                                    key = { it.id }
                                ) { conversation ->
                                    ConversationDrawerItem(
                                        conversation = conversation,
                                        selected = conversation.id == activeConversationId &&
                                            activeSection == WorkspaceSection.CHAT,
                                        isPinned = conversation.id in pinnedConversationIds,
                                        onClick = { onSelectConversation(conversation.id) },
                                        onTogglePin = { onTogglePinConversation(conversation) },
                                        onRename = { onRenameConversation(conversation) },
                                        onDelete = { onDeleteConversation(conversation) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = cyberColors.borderSubtle)
            Spacer(Modifier.height(6.dp))

            // Footer: Account & Learning Settings + Sign Out
            TextButton(
                onClick = onOpenAccountSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("account_settings_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ManageAccounts,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.account_settings),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            TextButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.sign_out),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationDrawerItem(
    conversation: Conversation,
    selected: Boolean,
    isPinned: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val cyberColors = LocalCyberColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("conversation_item_${conversation.id}"),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) cyberColors.surfaceHighlight else cyberColors.surfaceElevated.copy(alpha = 0.6f),
        border = if (selected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPinned) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = stringResource(R.string.pin_conversation),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        text = conversation.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = formatTimestamp(conversation.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = cyberColors.textMuted,
                    maxLines = 1
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("conversation_menu_${conversation.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.cd_conversation_options),
                        tint = cyberColors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(cyberColors.surfaceElevated)
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isPinned) {
                                    stringResource(R.string.unpin_conversation)
                                } else {
                                    stringResource(R.string.pin_conversation)
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.PushPin,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onTogglePin()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.rename_conversation)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.delete_conversation),
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

private val drawerDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, HH:mm").withZone(ZoneId.systemDefault())

private fun formatTimestamp(isoTimestamp: String): String {
    return runCatching {
        drawerDateFormatter.format(Instant.parse(isoTimestamp))
    }.getOrElse {
        isoTimestamp.take(16).replace('T', ' ')
    }
}
