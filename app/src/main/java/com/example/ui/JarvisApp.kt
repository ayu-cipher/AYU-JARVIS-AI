package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ApiConnectionState
import com.example.core.AppScreen
import com.example.ui.components.ActionConfirmationDialog
import com.example.ui.components.HudGridBackground
import com.example.ui.screens.ApiSetupScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StartupSplashScreen
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisDeepSpace
import com.example.ui.theme.JarvisMidnight
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisTextSecondary
import com.example.viewmodel.JarvisViewModel

private data class NavTab(
    val screen: AppScreen,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val MAIN_TABS = listOf(
    NavTab(AppScreen.DASHBOARD, "Core", Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "nav_core"),
    NavTab(AppScreen.CHAT, "Chat", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_chat"),
    NavTab(AppScreen.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
fun JarvisApp(viewModel: JarvisViewModel) {
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val initProgress by viewModel.initProgress.collectAsStateWithLifecycle()
    val apiState by viewModel.apiState.collectAsStateWithLifecycle()
    val assistantState by viewModel.assistantState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val amplitude by viewModel.audioAmplitude.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
    val isBackgroundRunning by viewModel.isBackgroundRunning.collectAsStateWithLifecycle()
    val liveTranscript by viewModel.liveTranscript.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()
    val isSendingChat by viewModel.isSendingChat.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.refreshPermissions()
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.refreshPermissions()
    }

    val requestMic: () -> Unit = {
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
    val requestNotif: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.refreshPermissions()
        }
    }

    when (currentScreen) {
        AppScreen.SPLASH -> StartupSplashScreen(progress = initProgress)
        AppScreen.API_SETUP -> ApiSetupScreen(
            apiState = apiState,
            settings = settings,
            maskedKeyHint = viewModel.getMaskedKeyHint(),
            canGoBack = apiState is ApiConnectionState.Connected,
            onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) },
            onConnect = { key -> viewModel.connectAndSaveApiKey(key) },
            onTestConnection = { viewModel.testSavedConnection() },
            onRemoveKey = { viewModel.removeApiKey() },
            onSelectChatModel = { modelId -> viewModel.updateSettings { it.copy(chatModel = modelId) } },
            onSelectLiveModel = { modelId -> viewModel.updateSettings { it.copy(liveModel = modelId) } }
        )
        AppScreen.DASHBOARD, AppScreen.CHAT, AppScreen.SETTINGS -> {
            HudGridBackground(showHeroArt = currentScreen == AppScreen.DASHBOARD) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    if (useRail) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                        ) {
                            NavigationRail(
                                containerColor = JarvisDeepSpace.copy(alpha = 0.92f),
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                MAIN_TABS.forEach { tab ->
                                    val selected = currentScreen == tab.screen
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.navigateTo(tab.screen) },
                                        modifier = Modifier.testTag(tab.testTag),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = JarvisObsidian,
                                            selectedTextColor = JarvisCyan,
                                            indicatorColor = JarvisCyan,
                                            unselectedIconColor = JarvisTextSecondary,
                                            unselectedTextColor = JarvisTextSecondary
                                        )
                                    )
                                }
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                MainTabContent(
                                    screen = currentScreen,
                                    apiState = apiState,
                                    assistantState = assistantState,
                                    settings = settings,
                                    permissions = permissions,
                                    amplitude = amplitude,
                                    isMuted = isMuted,
                                    isBackgroundRunning = isBackgroundRunning,
                                    liveTranscript = liveTranscript,
                                    statusBanner = statusBanner,
                                    errorBanner = errorBanner,
                                    messages = messages,
                                    isSendingChat = isSendingChat,
                                    viewModel = viewModel,
                                    onRequestMic = requestMic,
                                    onRequestNotif = requestNotif
                                )
                            }
                        }
                    } else {
                        Scaffold(
                            containerColor = Color.Transparent,
                            contentWindowInsets = WindowInsets.safeDrawing,
                            bottomBar = {
                                NavigationBar(
                                    containerColor = JarvisDeepSpace.copy(alpha = 0.94f),
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    MAIN_TABS.forEach { tab ->
                                        val selected = currentScreen == tab.screen
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.navigateTo(tab.screen) },
                                            modifier = Modifier.testTag(tab.testTag),
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = JarvisObsidian,
                                                selectedTextColor = JarvisCyan,
                                                indicatorColor = JarvisCyan,
                                                unselectedIconColor = JarvisTextSecondary,
                                                unselectedTextColor = JarvisTextSecondary
                                            )
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                MainTabContent(
                                    screen = currentScreen,
                                    apiState = apiState,
                                    assistantState = assistantState,
                                    settings = settings,
                                    permissions = permissions,
                                    amplitude = amplitude,
                                    isMuted = isMuted,
                                    isBackgroundRunning = isBackgroundRunning,
                                    liveTranscript = liveTranscript,
                                    statusBanner = statusBanner,
                                    errorBanner = errorBanner,
                                    messages = messages,
                                    isSendingChat = isSendingChat,
                                    viewModel = viewModel,
                                    onRequestMic = requestMic,
                                    onRequestNotif = requestNotif
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingConfirmation?.let { pending ->
        ActionConfirmationDialog(
            pending = pending,
            onConfirm = { viewModel.confirmPendingAction() },
            onCancel = { viewModel.cancelPendingAction() }
        )
    }
}

@Composable
private fun MainTabContent(
    screen: AppScreen,
    apiState: ApiConnectionState,
    assistantState: com.example.core.AssistantState,
    settings: com.example.core.JarvisSettings,
    permissions: com.example.permissions.PermissionStatusSnapshot,
    amplitude: Float,
    isMuted: Boolean,
    isBackgroundRunning: Boolean,
    liveTranscript: String,
    statusBanner: String?,
    errorBanner: String?,
    messages: List<com.example.core.ChatMessage>,
    isSendingChat: Boolean,
    viewModel: JarvisViewModel,
    onRequestMic: () -> Unit,
    onRequestNotif: () -> Unit
) {
    AnimatedContent(
        targetState = screen,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "main_tab_transition"
    ) { target ->
        when (target) {
            AppScreen.DASHBOARD -> DashboardScreen(
                apiState = apiState,
                assistantState = assistantState,
                settings = settings,
                permissions = permissions,
                amplitude = amplitude,
                isMuted = isMuted,
                isBackgroundRunning = isBackgroundRunning,
                liveTranscript = liveTranscript,
                statusBanner = statusBanner,
                errorBanner = errorBanner,
                onToggleAssistant = { viewModel.togglePrimaryAssistant() },
                onToggleMute = { viewModel.toggleMute() },
                onPauseResume = { viewModel.pauseOrResumeAssistant() },
                onStop = { viewModel.stopAssistant() },
                onInterrupt = { viewModel.interruptSpeaking() },
                onToggleBackgroundWake = { viewModel.toggleBackgroundWakeListening(it) },
                onRequestMicPermission = onRequestMic,
                onOpenChat = { viewModel.navigateTo(AppScreen.CHAT) },
                onOpenApiSetup = { viewModel.navigateTo(AppScreen.API_SETUP) },
                onQuickAction = { name, args -> viewModel.executeQuickAction(name, args) },
                onDismissError = { viewModel.dismissError() },
                onDismissStatus = { viewModel.dismissStatus() }
            )
            AppScreen.CHAT -> ChatScreen(
                messages = messages,
                settings = settings,
                isSending = isSendingChat,
                errorBanner = errorBanner,
                onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) },
                onSendMessage = { viewModel.sendTextMessage(it) },
                onToggleTts = { viewModel.updateSettings { it.copy(ttsEnabled = !it.ttsEnabled) } },
                onClearHistory = { viewModel.clearConversationHistory() },
                onOpenVoiceLive = {
                    viewModel.navigateTo(AppScreen.DASHBOARD)
                    if (permissions.microphoneGranted) {
                        viewModel.startLiveVoiceSession()
                    } else {
                        onRequestMic()
                    }
                }
            )
            AppScreen.SETTINGS -> SettingsScreen(
                apiState = apiState,
                settings = settings,
                permissions = permissions,
                isBackgroundRunning = isBackgroundRunning,
                onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) },
                onOpenApiSetup = { viewModel.navigateTo(AppScreen.API_SETUP) },
                onUpdateSettings = { viewModel.updateSettings(it) },
                onToggleBackgroundWake = { enable ->
                    if (enable && !permissions.microphoneGranted) {
                        onRequestMic()
                    } else {
                        viewModel.toggleBackgroundWakeListening(enable)
                    }
                },
                onRequestMicPermission = onRequestMic,
                onRequestNotificationPermission = onRequestNotif,
                onClearHistory = { viewModel.clearConversationHistory() }
            )
            else -> Unit
        }
    }
}
