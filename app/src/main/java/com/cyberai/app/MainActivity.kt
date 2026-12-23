package com.cyberai.app

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cyberai.app.data.AppConfig
import com.cyberai.app.data.BiometricLockHelper
import com.cyberai.app.data.LearningCurriculum
import com.cyberai.app.data.SupabaseProvider
import com.cyberai.app.model.AppLanguage
import com.cyberai.app.model.ResponseMode
import com.cyberai.app.model.WorkspaceSection
import com.cyberai.app.ui.CyberUiState
import com.cyberai.app.ui.CyberViewModel
import com.cyberai.app.ui.components.AccountSettingsDialog
import com.cyberai.app.ui.components.CyberDrawerSheet
import com.cyberai.app.ui.components.DeleteConversationDialog
import com.cyberai.app.ui.components.DeleteMessageDialog
import com.cyberai.app.ui.components.EditMessageDialog
import com.cyberai.app.ui.components.PurgeAllDataDialog
import com.cyberai.app.ui.components.RenameConversationDialog
import com.cyberai.app.ui.screens.ChatScreen
import com.cyberai.app.ui.screens.LearningLabScreen
import com.cyberai.app.ui.screens.LoginScreen
import com.cyberai.app.ui.screens.SecurityToolsScreen
import com.cyberai.app.ui.theme.CyberAiTheme
import com.cyberai.app.ui.theme.LocalCyberColors
import io.github.jan.supabase.auth.handleDeeplinks
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleAuthIntent(intent)
        setContent {
            CyberAiTheme {
                CyberAiRoot(activity = this)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthIntent(intent)
    }

    private fun handleAuthIntent(intent: Intent?) {
        try {
            if (intent != null && AppConfig.isSupabaseConfigured()) {
                SupabaseProvider.client.handleDeeplinks(intent)
            }
        } catch (_: Exception) {
            // Session refresh on resume handles completion cleanly.
        }
    }
}

@Composable
fun CyberAiRoot(activity: FragmentActivity? = null) {
    val baseContext = LocalContext.current
    val vm: CyberViewModel = viewModel(factory = CyberViewModel.factory(baseContext))
    val state by vm.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    val lockRequired = state.learnerPreferences.biometricLockEnabled &&
        BiometricLockHelper.canAuthenticate(baseContext)
    var isUnlocked by remember { mutableStateOf(!state.learnerPreferences.biometricLockEnabled) }
    var lockError by remember { mutableStateOf<String?>(null) }
    var promptInFlight by remember { mutableStateOf(false) }

    LaunchedEffect(state.learnerPreferences.screenshotProtectionEnabled) {
        val window = activity?.window ?: return@LaunchedEffect
        if (state.learnerPreferences.screenshotProtectionEnabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    DisposableEffect(lifecycleOwner, lockRequired, state.authBusy) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> vm.refreshSession()
                Lifecycle.Event.ON_STOP -> {
                    if (lockRequired && isUnlocked && !state.authBusy && !promptInFlight) {
                        isUnlocked = false
                        lockError = null
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val appLanguage = state.learnerPreferences.appLanguage
    val isArabic = when (appLanguage) {
        AppLanguage.ARABIC -> true
        AppLanguage.ENGLISH -> false
        AppLanguage.SYSTEM -> Locale.getDefault().language == "ar"
    }
    val localizedContext = remember(baseContext, appLanguage) {
        createLocalizedContext(baseContext, appLanguage)
    }
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    CyberAiTheme(themeMode = state.learnerPreferences.themeMode) {
        CompositionLocalProvider(
            LocalContext provides localizedContext,
            LocalLayoutDirection provides layoutDirection
        ) {
            when {
                lockRequired && !isUnlocked && activity != null -> {
                    val lockTitle = stringResource(R.string.lock_screen_title)
                    val lockSubtitle = stringResource(R.string.lock_screen_subtitle)
                    LaunchedEffect(Unit) {
                        promptInFlight = true
                        BiometricLockHelper.promptUnlock(
                            activity = activity,
                            title = lockTitle,
                            subtitle = lockSubtitle,
                            onSuccess = {
                                promptInFlight = false
                                lockError = null
                                isUnlocked = true
                            },
                            onError = { msg ->
                                promptInFlight = false
                                lockError = msg
                            }
                        )
                    }
                    BiometricLockScreen(
                        error = lockError,
                        onUnlockClick = {
                            promptInFlight = true
                            BiometricLockHelper.promptUnlock(
                                activity = activity,
                                title = lockTitle,
                                subtitle = lockSubtitle,
                                onSuccess = {
                                    promptInFlight = false
                                    lockError = null
                                    isUnlocked = true
                                },
                                onError = { msg ->
                                    promptInFlight = false
                                    lockError = msg
                                }
                            )
                        }
                    )
                }

                state.checkingSession -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                state.user == null -> {
                    LoginScreen(
                        busy = state.authBusy,
                        error = state.authError,
                        onGoogleLogin = vm::googleLogin,
                        onGitHubLogin = vm::githubLogin
                    )
                }

                else -> {
                    val canUseBiometrics = BiometricLockHelper.canAuthenticate(baseContext)
                    AuthenticatedWorkspace(
                        state = state,
                        isArabic = isArabic,
                        canUseBiometrics = canUseBiometrics,
                        onLockNow = if (canUseBiometrics && state.learnerPreferences.biometricLockEnabled) {
                            {
                                vm.closeAccountDialog()
                                lockError = null
                                isUnlocked = false
                            }
                        } else null,
                        vm = vm
                    )
                }
            }
        }
    }
}

@Composable
private fun BiometricLockScreen(
    error: String?,
    onUnlockClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.lock_screen_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.lock_screen_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (!error.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onUnlockClick,
            modifier = Modifier
                .height(48.dp)
                .testTag("lock_screen_unlock_button")
        ) {
            Text(stringResource(R.string.lock_screen_unlock))
        }
    }
}

private fun createLocalizedContext(base: Context, language: AppLanguage): Context {
    if (language == AppLanguage.SYSTEM) return base
    val locale = Locale.forLanguageTag(language.code)
    val config = Configuration(base.resources.configuration)
    config.setLocale(locale)
    config.setLayoutDirection(locale)
    return base.createConfigurationContext(config)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthenticatedWorkspace(
    state: CyberUiState,
    isArabic: Boolean,
    canUseBiometrics: Boolean,
    onLockNow: (() -> Unit)? = null,
    vm: CyberViewModel
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val cyberColors = LocalCyberColors.current
    val totalLessons = remember { LearningCurriculum.tracks.sumOf { it.lessons.size } }
    val completedCount = state.learnerPreferences.completedLessonIds.size
    val imeVisible = WindowInsets.isImeVisible

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val usePermanentDrawer = maxWidth >= 840.dp
        val showBottomBar = !usePermanentDrawer &&
            !(state.activeSection == WorkspaceSection.CHAT && imeVisible)

        if (!usePermanentDrawer) {
            BackHandler(enabled = drawerState.isOpen) {
                scope.launch { drawerState.close() }
            }
        }

        if (state.activeSection != WorkspaceSection.CHAT && (!drawerState.isOpen || usePermanentDrawer)) {
            BackHandler {
                vm.switchSection(WorkspaceSection.CHAT)
            }
        }

        val drawerContent: @Composable () -> Unit = {
            CyberDrawerSheet(
                userEmail = state.user?.email,
                activeSection = state.activeSection,
                completedLessonsCount = completedCount,
                conversationsState = state.conversationsState,
                filteredConversations = state.filteredConversations,
                activeConversationId = state.activeConversationId,
                pinnedConversationIds = state.learnerPreferences.pinnedConversationIds,
                showSectionSwitcher = usePermanentDrawer,
                searchQuery = state.searchQuery,
                onSearchQueryChange = vm::updateSearchQuery,
                onSelectSection = { section ->
                    vm.switchSection(section)
                    if (!usePermanentDrawer) scope.launch { drawerState.close() }
                },
                onNewChat = {
                    vm.startNewChat()
                    if (!usePermanentDrawer) scope.launch { drawerState.close() }
                },
                onSelectConversation = { conversationId ->
                    vm.selectConversation(conversationId)
                    if (!usePermanentDrawer) scope.launch { drawerState.close() }
                },
                onTogglePinConversation = { conv -> vm.togglePinConversation(conv.id) },
                onRenameConversation = vm::requestRename,
                onDeleteConversation = vm::requestDelete,
                onRetryLoadConversations = vm::loadConversations,
                onOpenAccountSettings = {
                    if (!usePermanentDrawer) scope.launch { drawerState.close() }
                    vm.openAccountDialog()
                },
                onSignOut = {
                    if (!usePermanentDrawer) scope.launch { drawerState.close() }
                    vm.signOut()
                }
            )
        }

        val screenContent: @Composable () -> Unit = {
            Scaffold(
                containerColor = cyberColors.backgroundDeep,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showBottomBar) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            modifier = Modifier.testTag("bottom_navigation_bar")
                        ) {
                            val navColors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = cyberColors.textMuted,
                                unselectedTextColor = cyberColors.textMuted
                            )
                            NavigationBarItem(
                                selected = state.activeSection == WorkspaceSection.CHAT,
                                onClick = { vm.switchSection(WorkspaceSection.CHAT) },
                                icon = {
                                    Icon(
                                        imageVector = if (state.activeSection == WorkspaceSection.CHAT) {
                                            Icons.Filled.Shield
                                        } else {
                                            Icons.Outlined.Shield
                                        },
                                        contentDescription = stringResource(R.string.nav_chat)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(R.string.nav_chat_short),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = navColors,
                                modifier = Modifier.testTag("bottom_nav_chat")
                            )
                            NavigationBarItem(
                                selected = state.activeSection == WorkspaceSection.LEARNING_LAB,
                                onClick = { vm.switchSection(WorkspaceSection.LEARNING_LAB) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (completedCount > 0) {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                ) {
                                                    Text("$completedCount")
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (state.activeSection == WorkspaceSection.LEARNING_LAB) {
                                                Icons.Filled.School
                                            } else {
                                                Icons.Outlined.School
                                            },
                                            contentDescription = stringResource(R.string.nav_learning_lab)
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(R.string.nav_learning_short),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = navColors,
                                modifier = Modifier.testTag("bottom_nav_learning")
                            )
                            NavigationBarItem(
                                selected = state.activeSection == WorkspaceSection.SECURITY_TOOLS,
                                onClick = { vm.switchSection(WorkspaceSection.SECURITY_TOOLS) },
                                icon = {
                                    Icon(
                                        imageVector = if (state.activeSection == WorkspaceSection.SECURITY_TOOLS) {
                                            Icons.Filled.Construction
                                        } else {
                                            Icons.Outlined.Construction
                                        },
                                        contentDescription = stringResource(R.string.nav_tools)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(R.string.nav_tools),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = navColors,
                                modifier = Modifier.testTag("bottom_nav_tools")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                val contentModifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())

                when (state.activeSection) {
                    WorkspaceSection.CHAT -> {
                        ChatScreen(
                            state = state,
                            isArabic = isArabic,
                            showMenuButton = !usePermanentDrawer,
                            hasBottomBar = showBottomBar,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onOpenLearningLab = { vm.switchSection(WorkspaceSection.LEARNING_LAB) },
                            onOpenSecurityTools = { vm.switchSection(WorkspaceSection.SECURITY_TOOLS) },
                            onNewChat = vm::startNewChat,
                            onInputChanged = vm::updateInputText,
                            onAttachFile = vm::attachCodeFile,
                            onRemoveAttachment = vm::removeAttachment,
                            onSend = vm::sendMessage,
                            onStopGenerating = vm::stopGenerating,
                            onRegenerateLast = vm::regenerateLastResponse,
                            onEditMessage = vm::requestEditMessage,
                            onDeleteMessage = vm::requestDeleteMessage,
                            onToggleBookmarkMessage = vm::toggleBookmarkMessage,
                            onToggleBookmarkedFilter = vm::toggleBookmarkedFilter,
                            onExportMarkdown = vm::exportActiveConversationMarkdown,
                            onSelectMode = vm::selectResponseMode,
                            onStarterClick = vm::useStarterPrompt,
                            onRetryLoadMessages = {
                                state.activeConversationId?.let(vm::selectConversation)
                            },
                            onDismissError = vm::dismissChatError,
                            onDismissNotice = vm::dismissStatusNotice,
                            modifier = contentModifier
                        )
                    }

                    WorkspaceSection.LEARNING_LAB -> {
                        LearningLabScreen(
                            preferences = state.learnerPreferences,
                            isArabic = isArabic,
                            showMenuButton = !usePermanentDrawer,
                            hasBottomBar = showBottomBar,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onCompleteLessonQuiz = vm::recordLessonQuizCompletion,
                            onAskAiTutor = vm::launchTutorFromLesson,
                            modifier = contentModifier
                        )
                    }

                    WorkspaceSection.SECURITY_TOOLS -> {
                        SecurityToolsScreen(
                            isArabic = isArabic,
                            showMenuButton = !usePermanentDrawer,
                            hasBottomBar = showBottomBar,
                            onOpenDrawer = { scope.launch { drawerState.open() } },
                            onAskAiWithPrompt = { prompt ->
                                vm.askAiWithCustomPrompt(prompt, ResponseMode.RESEARCH)
                            },
                            modifier = contentModifier
                        )
                    }
                }
            }
        }

        if (usePermanentDrawer) {
            PermanentNavigationDrawer(
                drawerContent = drawerContent,
                content = screenContent
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = drawerContent,
                content = screenContent
            )
        }
    }

    state.renameTarget?.let { target ->
        RenameConversationDialog(
            conversation = target,
            onDismiss = vm::dismissRenameDialog,
            onConfirm = vm::confirmRename
        )
    }

    state.deleteTarget?.let { target ->
        DeleteConversationDialog(
            conversation = target,
            onDismiss = vm::dismissDeleteDialog,
            onConfirm = vm::confirmDelete
        )
    }

    state.editMessageTarget?.let { target ->
        EditMessageDialog(
            message = target,
            onDismiss = vm::dismissEditMessageDialog,
            onConfirm = vm::confirmEditAndResend
        )
    }

    if (state.deleteMessageTarget != null) {
        DeleteMessageDialog(
            onDismiss = vm::dismissDeleteMessageDialog,
            onConfirm = vm::confirmDeleteMessage
        )
    }

    if (state.showAccountDialog && state.user != null) {
        AccountSettingsDialog(
            user = state.user,
            preferences = state.learnerPreferences,
            isArabic = isArabic,
            canUseBiometrics = canUseBiometrics,
            onUpdateSkillLevel = vm::updateSkillLevel,
            onUpdateDefaultMode = vm::updateDefaultMode,
            onUpdateAutoRedact = vm::updateAutoRedactSecrets,
            onUpdateLanguage = vm::updateAppLanguage,
            onUpdateThemeMode = vm::updateThemeMode,
            onUpdateBiometricLock = vm::updateBiometricLock,
            onUpdateScreenshotProtection = vm::updateScreenshotProtection,
            onLockNow = onLockNow,
            onClearOfflineCache = vm::clearLocalOfflineCache,
            onRequestPurgeAllData = vm::requestPurgeDataDialog,
            onDismiss = vm::closeAccountDialog,
            onRefreshSession = vm::refreshSession,
            onSignOut = vm::signOut
        )
    }

    if (state.showPurgeDataDialog) {
        PurgeAllDataDialog(
            onDismiss = vm::dismissPurgeDataDialog,
            onConfirm = vm::confirmPurgeAllData
        )
    }
}
