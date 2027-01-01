package com.zaraai.assistant.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.zaraai.assistant.domain.model.ChatMessageUi
import com.zaraai.assistant.domain.model.ConnectionTestState
import com.zaraai.assistant.domain.model.VoiceState
import com.zaraai.assistant.ui.components.AudioWaveformVisualizer
import com.zaraai.assistant.ui.components.FuturisticBackdrop
import com.zaraai.assistant.ui.components.GlassPillButton
import com.zaraai.assistant.ui.components.OnlineStatusPill
import com.zaraai.assistant.ui.components.ThinkingIndicatorBubble
import com.zaraai.assistant.ui.components.VoiceOrb
import com.zaraai.assistant.ui.components.ZaraLogo
import com.zaraai.assistant.ui.theme.ElectricBlue
import com.zaraai.assistant.ui.theme.GlassBorder
import com.zaraai.assistant.ui.theme.GlassBorderViolet
import com.zaraai.assistant.ui.theme.GlassSurfaceStrong
import com.zaraai.assistant.ui.theme.ObsidianDeep
import com.zaraai.assistant.ui.theme.StatusOffline
import com.zaraai.assistant.ui.theme.StatusOnline
import com.zaraai.assistant.ui.theme.StatusWarning
import com.zaraai.assistant.ui.theme.TextMuted
import com.zaraai.assistant.ui.theme.TextPrimary
import com.zaraai.assistant.ui.theme.TextSecondary
import com.zaraai.assistant.ui.theme.ZaraCyan
import com.zaraai.assistant.ui.theme.ZaraCyanSoft
import com.zaraai.assistant.ui.theme.ZaraViolet
import com.zaraai.assistant.ui.theme.ZaraVioletSoft
import com.zaraai.assistant.ui.viewmodel.MainViewModel
import com.zaraai.assistant.ui.viewmodel.ZaraHudViewModel

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    hudViewModel: ZaraHudViewModel,
    onOpenCode: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val messages by hudViewModel.messages.collectAsState()
    val voiceState by hudViewModel.voiceState.collectAsState()
    val audioLevel by hudViewModel.audioLevel.collectAsState()
    val isMuted by hudViewModel.isMuted.collectAsState()
    val isThinking by hudViewModel.isThinking.collectAsState()
    val isSpeaking by hudViewModel.isSpeaking.collectAsState()
    val playingMessageId by hudViewModel.playingMessageId.collectAsState()
    val connectionState by hudViewModel.connectionState.collectAsState()
    val prefs by hudViewModel.preferences.collectAsState()
    val statusBanner by hudViewModel.statusBanner.collectAsState()
    val openCodeSignal by hudViewModel.openCodeSignal.collectAsState()

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(openCodeSignal) {
        if (openCodeSignal) {
            hudViewModel.consumeOpenCodeSignal()
            onOpenCode()
        }
    }

    LaunchedEffect(messages.size, isThinking) {
        val target = messages.size + (if (isThinking) 1 else 0) - 1
        if (target >= 0) {
            listState.animateScrollToItem(target)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            hudViewModel.toggleVoiceListening()
        }
    }

    fun requestMicOrListen() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            hudViewModel.toggleVoiceListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val orbSize by animateDpAsState(
        targetValue = if (messages.isEmpty()) 200.dp else 108.dp,
        animationSpec = tween(durationMillis = 360),
        label = "orb_size"
    )

    val (statusLabel, statusColor, statusPulsing) = when (connectionState) {
        is ConnectionTestState.Connected -> Triple("ONLINE", StatusOnline, true)
        is ConnectionTestState.Testing -> Triple("SYNCING", StatusWarning, true)
        is ConnectionTestState.Failed -> Triple("OFFLINE", StatusOffline, false)
        ConnectionTestState.Idle -> Triple("ONLINE", StatusOnline, true)
    }

    val stateReadout = when {
        isMuted -> "MIC MUTED"
        voiceState == VoiceState.LISTENING -> "LISTENING"
        voiceState == VoiceState.THINKING || isThinking -> "THINKING"
        voiceState == VoiceState.SPEAKING || isSpeaking -> "SPEAKING"
        voiceState == VoiceState.ERROR -> "STANDBY"
        else -> "CORE READY"
    }

    FuturisticBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp)
        ) {
            // Top HUD Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ZaraLogo(size = 38.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "ZARA AI",
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.4.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        OnlineStatusPill(
                            label = statusLabel,
                            dotColor = statusColor,
                            isPulsing = statusPulsing,
                            onClick = { hudViewModel.checkServerHealth() }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HudIconButton(icon = Icons.Rounded.Add, description = "New Chat") {
                        hudViewModel.startNewChat()
                    }
                    HudIconButton(icon = Icons.Rounded.History, description = "History") {
                        onOpenHistory()
                    }
                    HudIconButton(icon = Icons.Rounded.Code, description = "Code Mode") {
                        onOpenCode()
                    }
                    HudIconButton(icon = Icons.Rounded.Settings, description = "Settings") {
                        onOpenSettings()
                    }
                }
            }

            // Holographic Energy Core + Live Waveform Equalizer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (messages.isEmpty()) 14.dp else 4.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                VoiceOrb(
                    voiceState = if (isThinking) VoiceState.THINKING else voiceState,
                    audioLevel = audioLevel,
                    isMuted = isMuted,
                    onClick = { requestMicOrListen() },
                    size = orbSize
                )

                AudioWaveformVisualizer(
                    voiceState = if (isThinking) VoiceState.THINKING else if (isSpeaking) VoiceState.SPEAKING else voiceState,
                    audioLevel = audioLevel,
                    modifier = Modifier
                        .padding(horizontal = if (messages.isEmpty()) 26.dp else 48.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stateReadout,
                        color = when {
                            voiceState == VoiceState.LISTENING -> ZaraCyan
                            voiceState == VoiceState.SPEAKING || isSpeaking -> ZaraCyanSoft
                            voiceState == VoiceState.THINKING || isThinking -> ElectricBlue
                            else -> TextSecondary
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.0.sp
                    )
                    Text(
                        text = prefs.selectedVoice.shortLabel.uppercase(),
                        color = TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.4.sp
                    )
                    if (isSpeaking) {
                        GlassPillButton(
                            text = "Stop",
                            icon = Icons.Rounded.Stop,
                            onClick = { hudViewModel.stopPlayback() },
                            accentColor = StatusOffline
                        )
                    }
                }
            }

            AnimatedVisibility(visible = !statusBanner.isNullOrBlank(), enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable { hudViewModel.dismissBanner() },
                    shape = RoundedCornerShape(12.dp),
                    color = GlassSurfaceStrong,
                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = statusBanner.orEmpty(),
                        color = StatusWarning,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Main Chat Stage
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (messages.isEmpty() && !isThinking) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Tap the core or enter a command",
                            color = TextSecondary,
                            fontSize = 14.sp,
                            letterSpacing = 0.4.sp
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            listOf(
                                "Hello Zara",
                                "What can you do",
                                "Open YouTube",
                                "Write Python code"
                            ).forEach { prompt ->
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { hudViewModel.sendMessage(prompt) },
                                    shape = RoundedCornerShape(50),
                                    color = GlassSurfaceStrong,
                                    border = BorderStroke(1.dp, GlassBorder)
                                ) {
                                    Text(
                                        text = prompt,
                                        color = TextPrimary,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(items = messages, key = { it.id }) { msg ->
                            val isUser = msg.role.equals(ZaraHudViewModel.ROLE_USER, ignoreCase = true)
                            if (isUser) {
                                UserGlassBubble(message = msg)
                            } else {
                                ZaraGlassBubble(
                                    message = msg,
                                    isPlaying = playingMessageId == msg.id && isSpeaking,
                                    onReplay = { url -> hudViewModel.playAudio(msg.id, url) },
                                    onStop = { hudViewModel.stopPlayback() }
                                )
                            }
                        }
                        if (isThinking) {
                            item(key = "thinking_indicator") {
                                ThinkingIndicatorBubble()
                            }
                        }
                    }
                }
            }

            // Floating Neon-Bordered Glass Input Pill
            FloatingInputPill(
                text = inputText,
                onTextChange = { inputText = it },
                isListening = voiceState == VoiceState.LISTENING,
                isMuted = isMuted,
                isThinking = isThinking,
                onMicClick = { requestMicOrListen() },
                onSendClick = {
                    val toSend = inputText.trim()
                    if (toSend.isNotEmpty() && !isThinking) {
                        inputText = ""
                        hudViewModel.sendMessage(toSend)
                    }
                },
                modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
            )
        }
    }
}

@Composable
private fun HudIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = GlassSurfaceStrong.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = ZaraCyanSoft,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun ZaraGlassBubble(
    message: ChatMessageUi,
    isPlaying: Boolean,
    onReplay: (String) -> Unit,
    onStop: () -> Unit
) {
    val audioUrl = message.audioUrl
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
            color = GlassSurfaceStrong,
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(ZaraCyan.copy(alpha = 0.72f), ElectricBlue.copy(alpha = 0.36f))
                )
            )
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = ZaraCyan,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "ZARA",
                            color = ZaraCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                    }
                    if (!audioUrl.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    if (isPlaying) onStop() else onReplay(audioUrl)
                                },
                            shape = RoundedCornerShape(50),
                            color = if (isPlaying) StatusOffline.copy(alpha = 0.16f) else ZaraCyan.copy(alpha = 0.14f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isPlaying) StatusOffline.copy(alpha = 0.6f) else ZaraCyan.copy(alpha = 0.45f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Stop" else "Replay",
                                    tint = if (isPlaying) StatusOffline else ZaraCyanSoft,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = if (isPlaying) "Stop" else "Replay",
                                    color = if (isPlaying) StatusOffline else ZaraCyanSoft,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message.content,
                    color = TextPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

@Composable
private fun UserGlassBubble(
    message: ChatMessageUi
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 290.dp),
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
            color = Color(0xCC130F2D),
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(ZaraViolet.copy(alpha = 0.78f), ZaraVioletSoft.copy(alpha = 0.36f))
                )
            )
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    text = "YOU",
                    color = ZaraVioletSoft,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message.content,
                    color = TextPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

@Composable
private fun FloatingInputPill(
    text: String,
    onTextChange: (String) -> Unit,
    isListening: Boolean,
    isMuted: Boolean,
    isThinking: Boolean,
    onMicClick: () -> Unit,
    onSendClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    colors = if (isListening) {
                        listOf(ZaraCyan, ElectricBlue, ZaraCyanSoft)
                    } else {
                        listOf(ZaraCyan.copy(alpha = 0.65f), ElectricBlue.copy(alpha = 0.45f), GlassBorderViolet)
                    }
                ),
                shape = RoundedCornerShape(30.dp)
            ),
        shape = RoundedCornerShape(30.dp),
        color = GlassSurfaceStrong.copy(alpha = 0.94f),
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (text.isEmpty()) {
                    Text(
                        text = if (isListening) "Listening..." else "Command Zara...",
                        color = if (isListening) ZaraCyanSoft else TextMuted,
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = onTextChange,
                    singleLine = false,
                    maxLines = 3,
                    textStyle = TextStyle(
                        color = TextPrimary,
                        fontSize = 14.sp,
                        lineHeight = 19.sp
                    ),
                    cursorBrush = SolidColor(ZaraCyan),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSendClick() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Glowing Mic Button
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        brush = if (isListening) {
                            Brush.linearGradient(colors = listOf(ZaraCyan, ElectricBlue))
                        } else {
                            Brush.linearGradient(colors = listOf(Color(0xFF0D233D), Color(0xFF09172B)))
                        }
                    )
                    .border(
                        width = 1.dp,
                        color = if (isListening) ZaraCyanSoft else ZaraCyan.copy(alpha = 0.45f),
                        shape = CircleShape
                    )
                    .clickable(onClick = onMicClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = "Voice Input",
                    tint = if (isListening) ObsidianDeep else ZaraCyan,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Glowing Send Button
            val sendEnabled = text.isNotBlank() && !isThinking
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        brush = if (sendEnabled) {
                            Brush.linearGradient(colors = listOf(ZaraCyan, ElectricBlue))
                        } else {
                            Brush.linearGradient(colors = listOf(Color(0xFF0F2038), Color(0xFF0B1628)))
                        }
                    )
                    .border(
                        width = 1.dp,
                        color = if (sendEnabled) ZaraCyanSoft else GlassBorder,
                        shape = CircleShape
                    )
                    .clickable(enabled = sendEnabled, onClick = onSendClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send",
                    tint = if (sendEnabled) ObsidianDeep else TextMuted,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
