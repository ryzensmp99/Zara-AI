package com.zaraai.assistant.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.zaraai.assistant.domain.model.VoiceState
import com.zaraai.assistant.ui.components.FuturisticBackdrop
import com.zaraai.assistant.ui.components.GlassCard
import com.zaraai.assistant.ui.components.VoiceOrb
import com.zaraai.assistant.ui.theme.GlassBorder
import com.zaraai.assistant.ui.theme.GlassSurface
import com.zaraai.assistant.ui.theme.GlassSurfaceStrong
import com.zaraai.assistant.ui.theme.ObsidianBg
import com.zaraai.assistant.ui.theme.StatusOffline
import com.zaraai.assistant.ui.theme.StatusOnline
import com.zaraai.assistant.ui.theme.StatusWarning
import com.zaraai.assistant.ui.theme.TextMuted
import com.zaraai.assistant.ui.theme.TextPrimary
import com.zaraai.assistant.ui.theme.TextSecondary
import com.zaraai.assistant.ui.theme.ZaraCyan
import com.zaraai.assistant.ui.theme.ZaraViolet
import com.zaraai.assistant.ui.viewmodel.MainViewModel

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onOpenCode: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val voiceState by viewModel.voiceState.collectAsState()
    val audioLevel by viewModel.audioLevel.collectAsState()
    val isMuted by viewModel.isMuted.collectAsState()
    val hasApiKey by viewModel.hasApiKey.collectAsState()
    val activeModelBadge by viewModel.activeModelBadge.collectAsState()
    val activeModelId by viewModel.activeModelId.collectAsState()
    val lastFallbackNote by viewModel.lastFallbackNote.collectAsState()
    val currentTranscript by viewModel.currentTranscript.collectAsState()
    val lastReply by viewModel.lastReply.collectAsState()
    val textInput by viewModel.textInput.collectAsState()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.toggleVoiceOrb()
        }
    }

    FuturisticBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            // Top bar with active model badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "ZARA AI",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    color = if (isOnline) StatusOnline else StatusOffline,
                                    shape = CircleShape
                                )
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    // Actually used model badge (updates dynamically on fallback or Test Connection)
                    Surface(
                        modifier = Modifier.clickable(onClick = onOpenSettings),
                        shape = RoundedCornerShape(50),
                        color = ZaraCyan.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ZaraCyan.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = ZaraCyan,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = activeModelBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = ZaraCyan,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (prefs.autoFallbackEnabled) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "Auto-Fallback enabled",
                                    tint = StatusOnline,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenHistory) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "Chat History",
                            tint = TextPrimary
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = TextPrimary
                        )
                    }
                }
            }

            // Subtle fallback notification chip when a model auto-switch occurred
            AnimatedVisibility(
                visible = lastFallbackNote != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = StatusWarning.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = StatusWarning,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = lastFallbackNote.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusWarning,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.clearFallbackNote() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                tint = StatusWarning,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Missing API key prompt
            if (!hasApiKey) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clickable(onClick = onOpenSettings),
                    shape = RoundedCornerShape(14.dp),
                    color = StatusOffline.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, StatusOffline.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "No Gemini API key set. Tap here to configure your key in Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusOffline,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Main scrollable center area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                VoiceOrb(
                    voiceState = voiceState,
                    audioLevel = audioLevel,
                    isMuted = isMuted,
                    size = 215.dp,
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            viewModel.toggleVoiceOrb()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = voiceState.statusLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (voiceState == VoiceState.ERROR) StatusOffline else ZaraCyan,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${prefs.personality.label} • ${prefs.language.label} • ${prefs.voiceEngine.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Response glass card
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    if (currentTranscript.isNotBlank()) {
                        Text(
                            text = "You: $currentTranscript",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZaraCyan
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    Text(
                        text = lastReply,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Model: $activeModelId",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quick action chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickChip(Icons.Rounded.Code, "Code Mode", onOpenCode)
                QuickChip(Icons.Rounded.DocumentScanner, "Read Screen") { viewModel.triggerReadScreen() }
                QuickChip(Icons.Rounded.Add, "New Chat") { viewModel.startNewThread() }
                QuickChip(
                    if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Stop,
                    if (isMuted) "Unmute" else "Stop"
                ) {
                    if (voiceState == VoiceState.SPEAKING || voiceState == VoiceState.LISTENING) {
                        viewModel.stopVoiceOrSpeech()
                    } else {
                        viewModel.toggleMute()
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Bottom input bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { viewModel.updateTextInput(it) },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Ask Zara anything...") },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZaraCyan,
                        unfocusedBorderColor = GlassBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = ZaraCyan,
                        focusedContainerColor = GlassSurface,
                        unfocusedContainerColor = GlassSurface,
                        focusedPlaceholderColor = TextMuted,
                        unfocusedPlaceholderColor = TextMuted
                    )
                )
                Surface(
                    modifier = Modifier
                        .size(50.dp)
                        .clickable { viewModel.sendTextMessage() },
                    shape = CircleShape,
                    color = if (textInput.isNotBlank()) ZaraCyan else GlassSurfaceStrong,
                    border = BorderStroke(1.dp, if (textInput.isNotBlank()) ZaraCyan else GlassBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send",
                            tint = if (textInput.isNotBlank()) ObsidianBg else TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickChip(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = GlassSurface,
        border = BorderStroke(1.dp, ZaraViolet.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = ZaraCyan, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
        }
    }
}
