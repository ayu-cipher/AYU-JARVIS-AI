package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Hearing
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.ApiConnectionState
import com.example.core.AppConfig
import com.example.core.JarvisSettings
import com.example.permissions.PermissionHelper
import com.example.permissions.PermissionStatusSnapshot
import com.example.ui.components.GlassCard
import com.example.ui.theme.JarvisBorderActive
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisError
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisPurple
import com.example.ui.theme.JarvisSuccess
import com.example.ui.theme.JarvisSurfaceElevated
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisWarning
import java.util.Locale

@Composable
fun SettingsScreen(
    apiState: ApiConnectionState,
    settings: JarvisSettings,
    permissions: PermissionStatusSnapshot,
    isBackgroundRunning: Boolean,
    onBack: () -> Unit,
    onOpenApiSetup: () -> Unit,
    onUpdateSettings: ((JarvisSettings) -> JarvisSettings) -> Unit,
    onToggleBackgroundWake: (Boolean) -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onClearHistory: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var wakeDraft by remember(settings.wakeWordPhrase) { mutableStateOf(settings.wakeWordPhrase) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = "CONFIGURATION",
                    style = MaterialTheme.typography.titleSmall,
                    color = JarvisCyan
                )
                Text(
                    text = "Settings & System",
                    style = MaterialTheme.typography.displaySmall,
                    color = JarvisTextPrimary
                )
            }

            // Gemini API Configuration Entry
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenApiSetup)
                    .testTag("settings_api_config_card"),
                borderColor = JarvisBorderActive
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Key, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Gemini API Configuration", style = MaterialTheme.typography.titleMedium, color = JarvisTextPrimary)
                        val desc = when (apiState) {
                            is ApiConnectionState.Connected -> "Connected • ${apiState.maskedKey} • ${settings.chatModel}"
                            is ApiConnectionState.Validating -> "Validating key..."
                            is ApiConnectionState.Error -> "Error: ${apiState.message}"
                            is ApiConnectionState.NotConfigured -> "Tap to configure your Gemini API key"
                        }
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary)
                    }
                    Icon(Icons.Outlined.ChevronRight, contentDescription = "Open API settings", tint = JarvisCyan)
                }
            }

            // Wake Word Configuration
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Hearing, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Wake-Word & Background Listening", style = MaterialTheme.typography.titleMedium, color = JarvisTextPrimary)
                    }

                    OutlinedTextField(
                        value = wakeDraft,
                        onValueChange = { wakeDraft = it },
                        label = { Text("Activation Phrase") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wake_word_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = JarvisCyan,
                            unfocusedBorderColor = JarvisBorderSubtle,
                            focusedTextColor = JarvisTextPrimary,
                            unfocusedTextColor = JarvisTextPrimary,
                            cursorColor = JarvisCyan
                        )
                    )

                    Button(
                        onClick = {
                            val clean = wakeDraft.trim().ifBlank { AppConfig.DEFAULT_WAKE_WORD }
                            wakeDraft = clean
                            onUpdateSettings { it.copy(wakeWordPhrase = clean) }
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("save_wake_word_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JarvisCyan,
                            contentColor = JarvisObsidian
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save Phrase")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Background Listening Service", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                            Text(
                                "User-initiated foreground service with persistent notification. Does not auto-start after reboot.",
                                style = MaterialTheme.typography.bodySmall,
                                color = JarvisTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = settings.wakeWordEnabled && isBackgroundRunning,
                            onCheckedChange = onToggleBackgroundWake,
                            colors = SwitchDefaults.colors(checkedThumbColor = JarvisObsidian, checkedTrackColor = JarvisCyan)
                        )
                    }
                }
            }

            // Voice & Speech Speed
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.RecordVoiceOver, contentDescription = null, tint = JarvisPurple, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Voice & Speech Speed", style = MaterialTheme.typography.titleMedium, color = JarvisTextPrimary)
                    }

                    AppConfig.AVAILABLE_VOICES.forEach { voice ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onUpdateSettings { it.copy(selectedVoice = voice.id) } }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.selectedVoice == voice.id,
                                onClick = { onUpdateSettings { it.copy(selectedVoice = voice.id) } },
                                colors = RadioButtonDefaults.colors(selectedColor = JarvisCyan, unselectedColor = JarvisTextMuted)
                            )
                            Column {
                                Text(voice.label, style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                                Text(voice.style, style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary)
                            }
                        }
                    }

                    Text(
                        text = "TTS Speed: ${String.format(Locale.US, "%.1fx", settings.speechSpeed)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = JarvisCyan
                    )
                    Slider(
                        value = settings.speechSpeed,
                        onValueChange = { speed -> onUpdateSettings { it.copy(speechSpeed = speed) } },
                        valueRange = 0.6f..1.6f,
                        colors = SliderDefaults.colors(thumbColor = JarvisCyan, activeTrackColor = JarvisCyan)
                    )
                }
            }

            // Language
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Language, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Assistant Language", style = MaterialTheme.typography.titleMedium, color = JarvisTextPrimary)
                    }
                    AppConfig.AVAILABLE_LANGUAGES.forEach { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onUpdateSettings { it.copy(languageCode = lang.code) } },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.languageCode == lang.code,
                                onClick = { onUpdateSettings { it.copy(languageCode = lang.code) } },
                                colors = RadioButtonDefaults.colors(selectedColor = JarvisCyan, unselectedColor = JarvisTextMuted)
                            )
                            Text(lang.label, style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                        }
                    }
                }
            }

            // Permissions Status
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Permissions & Accessibility", style = MaterialTheme.typography.titleMedium, color = JarvisTextPrimary)
                    }

                    PermissionRow(
                        icon = Icons.Outlined.Mic,
                        title = "Microphone",
                        subtitle = if (permissions.microphoneGranted) "Granted for voice & wake word" else "Required for voice conversations",
                        granted = permissions.microphoneGranted,
                        actionLabel = "Grant",
                        onAction = onRequestMicPermission
                    )
                    PermissionRow(
                        icon = Icons.Outlined.NotificationsActive,
                        title = "Notifications",
                        subtitle = if (permissions.notificationGranted) "Active for foreground service banner" else "Recommended for listening controls",
                        granted = permissions.notificationGranted,
                        actionLabel = "Allow",
                        onAction = onRequestNotificationPermission
                    )
                    PermissionRow(
                        icon = Icons.Outlined.AccessibilityNew,
                        title = "Accessibility Helper (Optional)",
                        subtitle = if (permissions.accessibilityEnabled) {
                            "Enabled for Back & Recent Apps navigation only"
                        } else {
                            "Optional for Back & Recent Apps commands. Never reads passwords or app content."
                        },
                        granted = permissions.accessibilityEnabled,
                        actionLabel = "Open",
                        onAction = { PermissionHelper.openAccessibilitySettings(context) }
                    )
                }
            }

            // Privacy & History
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Privacy & Local History", style = MaterialTheme.typography.titleMedium, color = JarvisTextPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Save Conversation History Locally", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                            Text("Stored only on this device via Room SQLite.", style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.saveHistory,
                            onCheckedChange = { enabled -> onUpdateSettings { it.copy(saveHistory = enabled) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = JarvisObsidian, checkedTrackColor = JarvisCyan)
                        )
                    }
                    OutlinedButton(
                        onClick = onClearHistory,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_clear_history_button"),
                        border = BorderStroke(1.dp, JarvisError.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = JarvisError, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear All Conversation History", color = JarvisError)
                    }
                    Text(
                        text = "• No hidden microphone recording or monitoring.\n• No arbitrary shell commands executed.\n• API keys stay encrypted in Android Keystore and are never logged.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextMuted
                    )
                }
            }

            // About & Developer Info (AYU CIPHER)
            GlassCard(borderColor = JarvisPurple.copy(alpha = 0.45f)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = JarvisPurple, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ABOUT & DEVELOPER", style = MaterialTheme.typography.titleSmall, color = JarvisPurple)
                    }
                    Text("Developer: ${AppConfig.DEVELOPER_NAME}", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                    Text("Brand: ${AppConfig.BRAND_LABEL}", style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                    Text("AI Engine: ${AppConfig.AI_ENGINE_LABEL}", style = MaterialTheme.typography.bodyMedium, color = JarvisTextSecondary)

                    Spacer(modifier = Modifier.height(4.dp))

                    SocialLinkRow(
                        label = if (AppConfig.YOUTUBE_IS_PLACEHOLDER) "YouTube (Configure in AppConfig.kt)" else "YouTube Channel",
                        url = AppConfig.YOUTUBE_CHANNEL_URL,
                        onClick = { PermissionHelper.openExternalUrl(context, AppConfig.YOUTUBE_CHANNEL_URL) }
                    )
                    SocialLinkRow(
                        label = if (AppConfig.INSTAGRAM_IS_PLACEHOLDER) "Instagram (Configure in AppConfig.kt)" else "Instagram Profile",
                        url = AppConfig.INSTAGRAM_PROFILE_URL,
                        onClick = { PermissionHelper.openExternalUrl(context, AppConfig.INSTAGRAM_PROFILE_URL) }
                    )
                    SocialLinkRow(
                        label = "Telegram Community",
                        url = AppConfig.TELEGRAM_COMMUNITY_URL,
                        onClick = { PermissionHelper.openExternalUrl(context, AppConfig.TELEGRAM_COMMUNITY_URL) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) JarvisSuccess else JarvisWarning,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary)
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (granted) {
            Text("ON", style = MaterialTheme.typography.labelMedium, color = JarvisSuccess)
        } else {
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier.height(48.dp),
                border = BorderStroke(1.dp, JarvisBorderActive),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(actionLabel, color = JarvisCyan)
            }
        }
    }
}

@Composable
private fun SocialLinkRow(
    label: String,
    url: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = JarvisSurfaceElevated,
        border = BorderStroke(1.dp, JarvisBorderSubtle),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = JarvisTextPrimary)
                Text(url, style = MaterialTheme.typography.labelSmall, color = JarvisCyan)
            }
            Icon(Icons.Outlined.OpenInNew, contentDescription = "Open $label", tint = JarvisCyan, modifier = Modifier.size(18.dp))
        }
    }
}
