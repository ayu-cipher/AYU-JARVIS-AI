package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ApiConnectionState
import com.example.core.AppConfig
import com.example.core.JarvisSettings
import com.example.permissions.PermissionHelper
import com.example.ui.components.GlassCard
import com.example.ui.components.HudGridBackground
import com.example.ui.theme.JarvisBorderActive
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisError
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisSuccess
import com.example.ui.theme.JarvisSurfaceElevated
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisWarning

@Composable
fun ApiSetupScreen(
    apiState: ApiConnectionState,
    settings: JarvisSettings,
    maskedKeyHint: String?,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onConnect: (String) -> Unit,
    onTestConnection: () -> Unit,
    onRemoveKey: () -> Unit,
    onSelectChatModel: (String) -> Unit,
    onSelectLiveModel: (String) -> Unit
) {
    if (canGoBack) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    var apiKeyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    HudGridBackground(showHeroArt = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 580.dp)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canGoBack) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("api_setup_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = JarvisCyan
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Image(
                        painter = painterResource(id = R.drawable.ic_jarvis_emblem),
                        contentDescription = "JARVIS Emblem",
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "GEMINI API GATEWAY",
                            style = MaterialTheme.typography.titleSmall,
                            color = JarvisCyan
                        )
                        Text(
                            text = "${AppConfig.DEVELOPER_NAME} • BYOK Setup",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextSecondary
                        )
                    }
                }

                // Connection status card
                StatusBannerCard(apiState = apiState, maskedKeyHint = maskedKeyHint)

                // Key Entry Card
                GlassCard(borderColor = JarvisBorderActive) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Key,
                                contentDescription = null,
                                tint = JarvisCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (maskedKeyHint != null) "Update Google Gemini API Key" else "Enter Google Gemini API Key",
                                style = MaterialTheme.typography.titleMedium,
                                color = JarvisTextPrimary
                            )
                        }

                        OutlinedTextField(
                            value = apiKeyInput,
                            onValueChange = { apiKeyInput = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("api_key_input"),
                            placeholder = {
                                Text("AIzaSy...", color = JarvisTextMuted)
                            },
                            singleLine = true,
                            visualTransformation = if (showKey) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        imageVector = if (showKey) {
                                            Icons.Outlined.VisibilityOff
                                        } else {
                                            Icons.Outlined.Visibility
                                        },
                                        contentDescription = if (showKey) "Hide API key" else "Show API key",
                                        tint = JarvisTextSecondary
                                    )
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = JarvisCyan,
                                unfocusedBorderColor = JarvisBorderSubtle,
                                focusedTextColor = JarvisTextPrimary,
                                unfocusedTextColor = JarvisTextPrimary,
                                cursorColor = JarvisCyan
                            ),
                            shape = RoundedCornerShape(14.dp)
                        )

                        val isValidating = apiState is ApiConnectionState.Validating

                        Button(
                            onClick = { onConnect(apiKeyInput) },
                            enabled = !isValidating && apiKeyInput.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("connect_api_key_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = JarvisCyan,
                                contentColor = JarvisObsidian
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isValidating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = JarvisObsidian,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Validating with Gemini...")
                            } else {
                                Text("Connect & Verify Key")
                            }
                        }

                        if (maskedKeyHint != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onTestConnection,
                                    enabled = !isValidating,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("test_connection_button"),
                                    border = BorderStroke(1.dp, JarvisBorderActive),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        tint = JarvisCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Test Key", color = JarvisTextPrimary)
                                }
                                OutlinedButton(
                                    onClick = {
                                        apiKeyInput = ""
                                        onRemoveKey()
                                    },
                                    enabled = !isValidating,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("remove_api_key_button"),
                                    border = BorderStroke(1.dp, JarvisError.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        tint = JarvisError,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Remove", color = JarvisError)
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    PermissionHelper.openExternalUrl(
                                        context,
                                        "https://aistudio.google.com/apikey"
                                    )
                                },
                            color = JarvisSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, JarvisBorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Get a free/paid key from Google AI Studio",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = JarvisCyan
                                )
                                Icon(
                                    imageVector = Icons.Outlined.OpenInNew,
                                    contentDescription = "Open Google AI Studio",
                                    tint = JarvisCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Model Selector
                GlassCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "CHAT & TOOL MODEL",
                            style = MaterialTheme.typography.titleSmall,
                            color = JarvisCyan
                        )
                        AppConfig.AVAILABLE_CHAT_MODELS.forEach { model ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectChatModel(model.id) }
                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = settings.chatModel == model.id,
                                    onClick = { onSelectChatModel(model.id) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = JarvisCyan,
                                        unselectedColor = JarvisTextMuted
                                    )
                                )
                                Column {
                                    Text(
                                        text = model.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = JarvisTextPrimary
                                    )
                                    Text(
                                        text = model.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = JarvisTextSecondary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "GEMINI LIVE VOICE MODEL",
                            style = MaterialTheme.typography.titleSmall,
                            color = JarvisCyan
                        )
                        AppConfig.AVAILABLE_LIVE_MODELS.forEach { model ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectLiveModel(model.id) }
                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = settings.liveModel == model.id,
                                    onClick = { onSelectLiveModel(model.id) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = JarvisCyan,
                                        unselectedColor = JarvisTextMuted
                                    )
                                )
                                Column {
                                    Text(
                                        text = model.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = JarvisTextPrimary
                                    )
                                    Text(
                                        text = model.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = JarvisTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Security & Billing Notice
                GlassCard(borderColor = JarvisWarning.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = JarvisWarning,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(id = R.string.api_billing_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun StatusBannerCard(
    apiState: ApiConnectionState,
    maskedKeyHint: String?
) {
    val (tint, title, subtitle) = when (apiState) {
        is ApiConnectionState.NotConfigured -> Triple(
            JarvisWarning,
            "NOT CONFIGURED",
            "Connect your own Google Gemini API key to unlock AI chat, voice & phone control."
        )
        is ApiConnectionState.Validating -> Triple(
            JarvisCyan,
            "VALIDATING KEY...",
            "Sending a real verification request to Google Gemini."
        )
        is ApiConnectionState.Connected -> Triple(
            JarvisSuccess,
            "CONNECTED • ${apiState.latencyMs} ms",
            "Key ${apiState.maskedKey} • ${apiState.availableModelCount} models reachable"
        )
        is ApiConnectionState.Error -> Triple(
            JarvisError,
            "CONNECTION ERROR (${apiState.errorType.name})",
            apiState.message
        )
    }

    GlassCard(borderColor = tint.copy(alpha = 0.5f)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (apiState) {
                is ApiConnectionState.Validating -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = tint,
                        strokeWidth = 2.dp
                    )
                }
                is ApiConnectionState.Connected -> {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                }
                else -> {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = tint
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextSecondary
                )
                if (apiState !is ApiConnectionState.Connected && maskedKeyHint != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Stored key: $maskedKeyHint",
                        style = MaterialTheme.typography.labelSmall,
                        color = JarvisTextMuted
                    )
                }
            }
        }
    }
}
