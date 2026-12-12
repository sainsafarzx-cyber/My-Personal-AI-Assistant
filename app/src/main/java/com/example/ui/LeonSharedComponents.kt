package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ConversationMessage
import com.example.data.DeviceTelemetry
import com.example.data.UiState
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.EmeraldTelemetry
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudSurface
import com.example.ui.theme.HudSurfaceElevated
import com.example.ui.theme.NeuralViolet

@Composable
fun TelemetryRibbon(
    telemetry: DeviceTelemetry,
    musicPlaying: Boolean,
    voiceRepliesEnabled: Boolean,
    isSpeaking: Boolean,
    onVoiceToggle: () -> Unit,
    onToggleInternet: () -> Unit,
    onOpenNews: () -> Unit,
    onOpenOfflineVision: () -> Unit,
    onOpenSocialPoster: () -> Unit,
    onOpenLifeCompass: () -> Unit,
    callReceptionistActive: Boolean,
    onOpenCallAssistant: () -> Unit,
    onMusicToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = HudSurface.copy(alpha = 0.72f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.40f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
            ) {
                TelemetryChip(
                    icon = Icons.Rounded.BatteryFull,
                    label = "${telemetry.batteryPercent}%",
                    active = true
                )
                Surface(
                    onClick = onToggleInternet,
                    color = if (telemetry.internetConnected) ArcCyan.copy(alpha = 0.14f) else HudSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (telemetry.internetConnected) ArcCyan.copy(alpha = 0.6f) else HudBorder
                    ),
                    modifier = Modifier.testTag("hud_internet_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = "Toggle Internet ON or OFF",
                            tint = if (telemetry.internetConnected) ArcCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (telemetry.internetConnected) "Net ON" else "Net OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (telemetry.internetConnected) ArcCyan else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    onClick = onOpenOfflineVision,
                    color = EmeraldTelemetry.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, EmeraldTelemetry.copy(alpha = 0.65f)),
                    modifier = Modifier.testTag("hud_offline_vision_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RemoveRedEye,
                            contentDescription = "Open Offline Camera Object Vision",
                            tint = EmeraldTelemetry,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Eye AI",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldTelemetry,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    onClick = onOpenSocialPoster,
                    color = NeuralViolet.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.65f)),
                    modifier = Modifier.testTag("hud_social_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Open Social Story & Video Auto-Poster",
                            tint = ArcCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Social",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    onClick = onOpenLifeCompass,
                    color = EmeraldTelemetry.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, EmeraldTelemetry.copy(alpha = 0.65f)),
                    modifier = Modifier.testTag("hud_compass_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = "Open Sahi Raah Life Compass",
                            tint = EmeraldTelemetry,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Sahi Raah",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldTelemetry,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    onClick = onOpenCallAssistant,
                    color = if (callReceptionistActive) EmeraldTelemetry.copy(alpha = 0.16f) else ArcCyan.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (callReceptionistActive) EmeraldTelemetry.copy(alpha = 0.75f) else ArcCyan.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier.testTag("hud_call_assistant_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneInTalk,
                            contentDescription = "Open AI Call Receptionist",
                            tint = if (callReceptionistActive) EmeraldTelemetry else ArcCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (callReceptionistActive) "Call AI ON" else "Call AI",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (callReceptionistActive) EmeraldTelemetry else ArcCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                TelemetryChip(
                    icon = Icons.Rounded.Bluetooth,
                    label = if (telemetry.bluetoothEnabled) "BT" else "Off",
                    active = telemetry.bluetoothEnabled
                )
                if (telemetry.flashlightOn) {
                    TelemetryChip(
                        icon = Icons.Rounded.FlashlightOn,
                        label = "Torch",
                        active = true
                    )
                }
                Surface(
                    onClick = onVoiceToggle,
                    color = if (voiceRepliesEnabled) ArcCyan.copy(alpha = 0.16f) else HudSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (voiceRepliesEnabled) ArcCyan else HudBorder),
                    modifier = Modifier.testTag("hud_voice_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (voiceRepliesEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = if (voiceRepliesEnabled) "Voice replies ON" else "Voice replies muted",
                            tint = if (voiceRepliesEnabled) ArcCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isSpeaking) "Speaking" else if (voiceRepliesEnabled) "Voice" else "Muted",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (voiceRepliesEnabled) ArcCyan else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    onClick = onOpenNews,
                    color = HudSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("hud_news_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Newspaper,
                            contentDescription = "Open Live News Hub",
                            tint = ArcCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "News",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcCyan
                        )
                    }
                }
                if (musicPlaying) {
                    Surface(
                        onClick = onMusicToggle,
                        color = EmeraldTelemetry.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EmeraldTelemetry),
                        modifier = Modifier.testTag("hud_music_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = "Music playing — tap to pause",
                                tint = EmeraldTelemetry,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Music",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldTelemetry
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryChip(
    icon: ImageVector,
    label: String,
    active: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) ArcCyan else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun CornerChatToggleButton(
    messageCount: Int,
    isOpen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = DeepObsidian.copy(alpha = 0.90f),
        border = BorderStroke(1.5.dp, NeuralViolet.copy(alpha = 0.78f)),
        modifier = modifier
            .size(48.dp)
            .testTag("hud_chat_corner_toggle")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = if (isOpen) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.Forum,
                contentDescription = if (isOpen) "Hide Chat" else "Show Chat History",
                tint = ArcCyan,
                modifier = Modifier.size(22.dp)
            )
            if (!isOpen && messageCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = EmeraldTelemetry,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    Text(
                        text = if (messageCount > 9) "9+" else "$messageCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = DeepObsidian,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ChatHistoryDrawerPanel(
    conversationsState: UiState<List<ConversationMessage>>,
    isThinking: Boolean,
    ownerName: String,
    onWakePhraseClick: () -> Unit,
    onSpeakClick: (String, String) -> Unit,
    onCancelThinking: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val messages = (conversationsState as? UiState.Success)?.data ?: emptyList()
    val lastMessageId = messages.lastOrNull()?.id
    val listState = rememberLazyListState()

    LaunchedEffect(lastMessageId, isThinking) {
        if (messages.isNotEmpty()) {
            val targetIdx = if (isThinking) messages.size else messages.lastIndex
            listState.animateScrollToItem(targetIdx)
        }
    }

    Surface(
        color = HudSurface.copy(alpha = 0.78f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.48f)),
        modifier = modifier
            .fillMaxSize()
            .testTag("chat_drawer_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forum,
                        contentDescription = null,
                        tint = ArcCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "ALI AI CHAT (${messages.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = ArcCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(onClick = onClose) {
                    Text("Close", color = ArcCyan)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (conversationsState) {
                    is UiState.Loading -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                                EmptyLeonWelcomeCard(
                                    ownerName = ownerName,
                                    onWakePhraseClick = onWakePhraseClick
                                )
                            }
                        }
                    }

                    is UiState.Error -> {
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = conversationsState.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    is UiState.Success -> {
                        if (messages.isEmpty() && !isThinking) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                                    EmptyLeonWelcomeCard(
                                        ownerName = ownerName,
                                        onWakePhraseClick = onWakePhraseClick
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(
                                    items = messages,
                                    key = { it.id },
                                    contentType = { "chat_msg" }
                                ) { msg ->
                                    ConversationBubble(
                                        message = msg,
                                        onSpeakClick = { onSpeakClick(msg.text, msg.language) }
                                    )
                                }
                                if (isThinking) {
                                    item(
                                        key = "ali_thinking_indicator",
                                        contentType = "thinking"
                                    ) {
                                        AliThinkingBubble(onCancelClick = onCancelThinking)
                                    }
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
fun EmptyLeonWelcomeCard(
    ownerName: String,
    onWakePhraseClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HudSurface.copy(alpha = 0.68f)),
        border = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.48f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (ownerName.isNotBlank()) {
                        "“जी $ownerName बॉस! बताइए, क्या मदद करूँ?”"
                    } else {
                        "“जी बॉस! बताइए, क्या मदद करूँ?”"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = ArcCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (ownerName.isNotBlank()) {
                    Text(
                        text = "Built by $ownerName",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldTelemetry,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "बोलें या लिखें — \"हमेशा याद रखो...\" बोलकर सेव करें।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                onClick = onWakePhraseClick,
                shape = CircleShape,
                color = DeepObsidian.copy(alpha = 0.90f),
                border = BorderStroke(
                    width = 2.dp,
                    brush = Brush.linearGradient(listOf(ArcCyan, NeuralViolet))
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("welcome_start_button")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Start ALI AI with Hey Ali",
                        tint = ArcCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "START",
                        style = MaterialTheme.typography.labelSmall,
                        color = ArcCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private val UserBubbleShape = RoundedCornerShape(
    topStart = 18.dp,
    topEnd = 18.dp,
    bottomStart = 18.dp,
    bottomEnd = 4.dp
)

private val ModelBubbleShape = RoundedCornerShape(
    topStart = 18.dp,
    topEnd = 18.dp,
    bottomStart = 4.dp,
    bottomEnd = 18.dp
)

private val UserBubbleBg = NeuralViolet.copy(alpha = 0.25f)
private val UserBubbleBorder = BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.55f))

@Composable
fun ConversationBubble(
    message: ConversationMessage,
    onSpeakClick: () -> Unit
) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (isUser) UserBubbleBg else HudSurface.copy(alpha = 0.78f),
            shape = if (isUser) UserBubbleShape else ModelBubbleShape,
            border = if (isUser) UserBubbleBorder else BorderStroke(1.dp, NeuralViolet.copy(alpha = 0.42f)),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Row(
                modifier = Modifier.padding(
                    start = 14.dp,
                    top = 10.dp,
                    bottom = 10.dp,
                    end = if (isUser) 14.dp else 4.dp
                ),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = if (isUser) "BOSS" else "ALI AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) MaterialTheme.colorScheme.onSecondaryContainer else ArcCyan
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (message.actionSummary.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "ACTION: ${message.actionSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldTelemetry
                        )
                    }
                }
                if (!isUser) {
                    IconButton(
                        onClick = onSpeakClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("bubble_speak_button_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Speak ALI AI reply aloud",
                            tint = ArcCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AliThinkingBubble(
    streamingText: String = "",
    onCancelClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            color = HudSurface.copy(alpha = 0.88f),
            shape = ModelBubbleShape,
            border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.45f)),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            if (streamingText.isNotBlank()) {
                Column(
                    modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CircularProgressIndicator(
                                color = ArcCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "ALI AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = ArcCyan
                            )
                        }
                        TextButton(
                            onClick = onCancelClick,
                            modifier = Modifier.testTag("cancel_thinking_button")
                        ) {
                            Text(
                                text = "Stop",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = streamingText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            } else {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        color = ArcCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "ALI AI सोच रही है...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ArcCyan
                    )
                    TextButton(
                        onClick = onCancelClick,
                        modifier = Modifier.testTag("cancel_thinking_button")
                    ) {
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
