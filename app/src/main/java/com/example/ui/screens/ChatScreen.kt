package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.ActionStatus
import com.example.core.ChatMessage
import com.example.core.JarvisSettings
import com.example.core.MessageSender
import com.example.ui.components.GlassCard
import com.example.ui.theme.JarvisBorderActive
import com.example.ui.theme.JarvisBorderSubtle
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisElectricBlue
import com.example.ui.theme.JarvisError
import com.example.ui.theme.JarvisObsidian
import com.example.ui.theme.JarvisPurple
import com.example.ui.theme.JarvisSuccess
import com.example.ui.theme.JarvisSurfaceCard
import com.example.ui.theme.JarvisSurfaceElevated
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatScreen(
    messages: List<ChatMessage>,
    settings: JarvisSettings,
    isSending: Boolean,
    errorBanner: String?,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onToggleTts: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenVoiceLive: () -> Unit
) {
    BackHandler(onBack = onBack)

    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val suggestedPrompts = listOf(
        "Open YouTube and search Python tutorials",
        "Battery kitni hai?",
        "Turn flashlight on",
        "Aaj ki date aur time batao",
        "Set alarm for 7 AM"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "CONVERSATION",
                    style = MaterialTheme.typography.titleSmall,
                    color = JarvisCyan
                )
                Text(
                    text = settings.chatModel,
                    style = MaterialTheme.typography.labelSmall,
                    color = JarvisTextSecondary
                )
            }
            Row {
                IconButton(
                    onClick = onToggleTts,
                    modifier = Modifier.testTag("chat_tts_toggle")
                ) {
                    Icon(
                        imageVector = if (settings.ttsEnabled) Icons.Outlined.VolumeUp else Icons.Outlined.VolumeOff,
                        contentDescription = if (settings.ttsEnabled) "Disable spoken replies" else "Enable spoken replies",
                        tint = if (settings.ttsEnabled) JarvisCyan else JarvisTextMuted
                    )
                }
                IconButton(
                    onClick = onClearHistory,
                    modifier = Modifier.testTag("chat_clear_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = "Clear conversation history",
                        tint = JarvisTextSecondary
                    )
                }
            }
        }

        if (errorBanner != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                color = JarvisError.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, JarvisError.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = errorBanner,
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisError,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Message list or empty state
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .padding(32.dp)
                        .align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = JarvisCyan,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "How can I assist you?",
                        style = MaterialTheme.typography.headlineMedium,
                        color = JarvisTextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Ask in English, Hindi, or Hinglish. JARVIS can chat or trigger validated Android actions.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextSecondary
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages, key = { "${it.id}_${it.timestampMillis}_${it.hashCode()}" }) { msg ->
                        ChatBubble(message = msg)
                    }
                    if (isSending) {
                        item {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = JarvisCyan,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "JARVIS is thinking...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = JarvisCyan
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Prompt Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            suggestedPrompts.forEach { prompt ->
                SuggestionChip(
                    onClick = { onSendMessage(prompt) },
                    label = {
                        Text(prompt, style = MaterialTheme.typography.labelSmall, color = JarvisTextPrimary)
                    },
                    border = BorderStroke(1.dp, JarvisBorderSubtle),
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = JarvisSurfaceCard
                    )
                )
            }
        }

        // Input Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = JarvisSurfaceElevated,
                border = BorderStroke(1.dp, JarvisBorderSubtle)
            ) {
                IconButton(
                    onClick = onOpenVoiceLive,
                    modifier = Modifier.testTag("chat_voice_shortcut")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = "Switch to Voice Live",
                        tint = JarvisCyan
                    )
                }
            }

            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input_field"),
                placeholder = { Text("Ask JARVIS in EN / HI / Hinglish...", color = JarvisTextMuted) },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JarvisCyan,
                    unfocusedBorderColor = JarvisBorderSubtle,
                    focusedTextColor = JarvisTextPrimary,
                    unfocusedTextColor = JarvisTextPrimary,
                    cursorColor = JarvisCyan
                )
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (draft.isNotBlank() && !isSending) JarvisCyan else JarvisSurfaceElevated,
                border = BorderStroke(1.dp, if (draft.isNotBlank()) JarvisCyan else JarvisBorderSubtle)
            ) {
                IconButton(
                    onClick = {
                        val toSend = draft
                        draft = ""
                        onSendMessage(toSend)
                    },
                    enabled = draft.isNotBlank() && !isSending,
                    modifier = Modifier.testTag("chat_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send message",
                        tint = if (draft.isNotBlank() && !isSending) JarvisObsidian else JarvisTextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    val timeText = remember(message.timestampMillis) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(message.timestampMillis))
    }

    when (message.sender) {
        MessageSender.USER -> {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                Surface(
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                    color = JarvisElectricBlue.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, JarvisElectricBlue.copy(alpha = 0.55f)),
                    modifier = Modifier.widthIn(max = 310.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisTextMuted,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            }
        }
        MessageSender.ASSISTANT -> {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                GlassCard(
                    modifier = Modifier.widthIn(max = 320.dp),
                    borderColor = JarvisBorderActive,
                    cornerRadius = 16.dp
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            text = "JARVIS",
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisCyan
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisTextMuted
                        )
                    }
                }
            }
        }
        MessageSender.SYSTEM_ACTION -> {
            val statusColor = when (message.actionStatus) {
                ActionStatus.SUCCESS -> JarvisSuccess
                ActionStatus.PERMISSION_REQUIRED, ActionStatus.NEEDS_CONFIRMATION -> JarvisWarning
                ActionStatus.UNSUPPORTED, ActionStatus.FAILED -> JarvisError
                null -> JarvisPurple
            }
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(0.95f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Bolt,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = (message.actionName ?: "ACTION").uppercase(Locale.ROOT) +
                                    " • " + (message.actionStatus?.name ?: "INFO"),
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor
                            )
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = JarvisTextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
