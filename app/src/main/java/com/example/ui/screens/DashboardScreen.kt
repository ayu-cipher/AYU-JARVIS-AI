package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Hearing
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.JarvisToolDeclarations
import com.example.core.ApiConnectionState
import com.example.core.AppConfig
import com.example.core.AssistantState
import com.example.core.JarvisSettings
import com.example.permissions.PermissionStatusSnapshot
import com.example.ui.components.GlassCard
import com.example.ui.components.JarvisCoreCanvas
import com.example.ui.theme.JarvisBorderActive
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisElectricBlue
import com.example.ui.theme.JarvisError
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisPurple
import com.example.ui.theme.JarvisSuccess
import com.example.ui.theme.JarvisSurfaceElevated
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisWarning

@Composable
fun DashboardScreen(
    apiState: ApiConnectionState,
    assistantState: AssistantState,
    settings: JarvisSettings,
    permissions: PermissionStatusSnapshot,
    amplitude: Float,
    isMuted: Boolean,
    isBackgroundRunning: Boolean,
    liveTranscript: String,
    statusBanner: String?,
    errorBanner: String?,
    onToggleAssistant: () -> Unit,
    onToggleMute: () -> Unit,
    onPauseResume: () -> Unit,
    onStop: () -> Unit,
    onInterrupt: () -> Unit,
    onToggleBackgroundWake: (Boolean) -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenApiSetup: () -> Unit,
    onQuickAction: (String, Map<String, String>) -> Unit,
    onDismissError: () -> Unit,
    onDismissStatus: () -> Unit
) {
    val isActive = assistantState != AssistantState.IDLE && assistantState != AssistantState.ERROR
    val apiConnected = apiState is ApiConnectionState.Connected

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Branding Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = AppConfig.DEVELOPER_NAME,
                        style = MaterialTheme.typography.labelSmall,
                        color = JarvisCyan
                    )
                    Text(
                        text = AppConfig.APP_TITLE,
                        style = MaterialTheme.typography.displaySmall,
                        color = JarvisTextPrimary
                    )
                }

                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenApiSetup)
                        .testTag("api_status_chip"),
                    color = if (apiConnected) JarvisSuccess.copy(alpha = 0.14f) else JarvisWarning.copy(alpha = 0.14f),
                    border = BorderStroke(
                        1.dp,
                        if (apiConnected) JarvisSuccess.copy(alpha = 0.55f) else JarvisWarning.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (apiConnected) JarvisSuccess else JarvisWarning)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (apiConnected) "GEMINI OK" else "SETUP KEY",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (apiConnected) JarvisSuccess else JarvisWarning
                        )
                    }
                }
            }

            // Live Telemetry Status Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryChip(
                    icon = Icons.Outlined.Mic,
                    label = if (permissions.microphoneGranted) "Mic Ready" else "Mic Needed",
                    tint = if (permissions.microphoneGranted) JarvisCyan else JarvisWarning,
                    onClick = if (!permissions.microphoneGranted) onRequestMicPermission else null
                )
                TelemetryChip(
                    icon = Icons.Outlined.Hearing,
                    label = if (settings.wakeWordEnabled && isBackgroundRunning) "Wake ON" else "Wake OFF",
                    tint = if (settings.wakeWordEnabled && isBackgroundRunning) JarvisSuccess else JarvisTextSecondary
                )
                TelemetryChip(
                    icon = Icons.Outlined.GraphicEq,
                    label = settings.selectedVoice,
                    tint = JarvisPurple
                )
            }

            // Error / Status Banners
            AnimatedVisibility(visible = errorBanner != null) {
                errorBanner?.let { msg ->
                    GlassCard(borderColor = JarvisError.copy(alpha = 0.65f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = JarvisError,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissError) {
                                Icon(Icons.Outlined.Close, contentDescription = "Dismiss error", tint = JarvisError)
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = statusBanner != null && errorBanner == null) {
                statusBanner?.let { msg ->
                    GlassCard(borderColor = JarvisBorderActive) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = JarvisCyan,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(onClick = onDismissStatus) {
                                Icon(Icons.Outlined.Close, contentDescription = "Dismiss status", tint = JarvisCyan)
                            }
                        }
                    }
                }
            }

            // Central Animated JARVIS AI Core
            JarvisCoreCanvas(
                state = assistantState,
                amplitude = amplitude,
                modifier = Modifier
                    .widthIn(max = 264.dp)
                    .fillMaxWidth(0.76f)
                    .testTag("jarvis_core_button"),
                onTap = {
                    if (!permissions.microphoneGranted) {
                        onRequestMicPermission()
                    } else {
                        onToggleAssistant()
                    }
                }
            )

            // Live Transcript / Assistant Status Pill
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = JarvisBorderSubtle
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = liveTranscript.ifBlank {
                            when (assistantState) {
                                AssistantState.IDLE -> "Tap the Core or Talk to start Gemini Live"
                                AssistantState.WAKE_LISTENING -> "Say \"${settings.wakeWordPhrase}\""
                                AssistantState.PAUSED -> "Assistant paused — tap Resume to continue"
                                else -> "Ready"
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Wake phrase: \"${settings.wakeWordPhrase}\"",
                        style = MaterialTheme.typography.labelSmall,
                        color = JarvisTextMuted
                    )
                }
            }

            // Primary Voice & Text Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        if (!permissions.microphoneGranted) {
                            onRequestMicPermission()
                        } else {
                            onToggleAssistant()
                        }
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(52.dp)
                        .testTag("start_stop_assistant_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isActive) JarvisError else JarvisCyan,
                        contentColor = if (isActive) JarvisTextPrimary else JarvisObsidian
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Outlined.Stop else Icons.Outlined.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isActive) "Stop Voice" else "Voice Live")
                }

                OutlinedButton(
                    onClick = onOpenChat,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("open_chat_button"),
                    border = BorderStroke(1.dp, JarvisBorderActive),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = null,
                        tint = JarvisCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Text Chat", color = JarvisTextPrimary)
                }
            }

            // Secondary Live Session Controls (Mute / Pause / Interrupt)
            AnimatedVisibility(visible = isActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("mute_button"),
                        border = BorderStroke(1.dp, if (isMuted) JarvisWarning else JarvisBorderSubtle),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                            contentDescription = null,
                            tint = if (isMuted) JarvisWarning else JarvisCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isMuted) "Unmute" else "Mute", color = JarvisTextPrimary)
                    }

                    OutlinedButton(
                        onClick = onPauseResume,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pause_resume_button"),
                        border = BorderStroke(1.dp, JarvisBorderSubtle),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = if (assistantState == AssistantState.PAUSED) {
                                Icons.Outlined.PlayArrow
                            } else {
                                Icons.Outlined.Pause
                            },
                            contentDescription = null,
                            tint = JarvisCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            if (assistantState == AssistantState.PAUSED) "Resume" else "Pause",
                            color = JarvisTextPrimary
                        )
                    }

                    if (assistantState == AssistantState.SPEAKING) {
                        OutlinedButton(
                            onClick = onInterrupt,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("interrupt_button"),
                            border = BorderStroke(1.dp, JarvisPurple),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VolumeOff,
                                contentDescription = null,
                                tint = JarvisPurple,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Stop", color = JarvisTextPrimary)
                        }
                    }
                }
            }

            // Background Wake-Word Listening Card
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Background Wake Word",
                            style = MaterialTheme.typography.titleMedium,
                            color = JarvisTextPrimary
                        )
                        Text(
                            text = "Local detection with persistent notification. Never streams idle audio to Gemini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = settings.wakeWordEnabled && isBackgroundRunning,
                        onCheckedChange = { enable ->
                            if (enable && !permissions.microphoneGranted) {
                                onRequestMicPermission()
                            } else {
                                onToggleBackgroundWake(enable)
                            }
                        },
                        modifier = Modifier.testTag("wake_word_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = JarvisObsidian,
                            checkedTrackColor = JarvisCyan
                        )
                    )
                }
            }

            // Quick Device Control Deck
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "QUICK ANDROID CONTROLS",
                    style = MaterialTheme.typography.titleSmall,
                    color = JarvisCyan
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.BatteryChargingFull,
                        label = "Battery",
                        tint = JarvisSuccess,
                        testTag = "quick_battery",
                        onClick = { onQuickAction(JarvisToolDeclarations.ACTION_CHECK_BATTERY, emptyMap()) }
                    )
                    QuickActionTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.FlashlightOn,
                        label = "Torch",
                        tint = JarvisWarning,
                        testTag = "quick_torch",
                        onClick = { onQuickAction(JarvisToolDeclarations.ACTION_TOGGLE_FLASHLIGHT, emptyMap()) }
                    )
                    QuickActionTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.Schedule,
                        label = "Time",
                        tint = JarvisCyan,
                        testTag = "quick_time",
                        onClick = { onQuickAction(JarvisToolDeclarations.ACTION_GET_DATE_TIME, emptyMap()) }
                    )
                    QuickActionTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Outlined.SmartDisplay,
                        label = "YouTube",
                        tint = JarvisError,
                        testTag = "quick_youtube",
                        onClick = {
                            onQuickAction(
                                JarvisToolDeclarations.ACTION_YOUTUBE_SEARCH,
                                mapOf("query" to "Android development")
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun TelemetryChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: (() -> Unit)? = null
) {
    val base = Surface(
        shape = RoundedCornerShape(50),
        color = JarvisSurfaceElevated,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
        }
    }
    base
}

@Composable
private fun QuickActionTile(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(68.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = JarvisSurfaceElevated,
        border = BorderStroke(1.dp, JarvisBorderSubtle),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = JarvisTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
