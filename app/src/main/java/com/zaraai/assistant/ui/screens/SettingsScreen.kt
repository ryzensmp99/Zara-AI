package com.zaraai.assistant.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zaraai.assistant.BuildConfig
import com.zaraai.assistant.domain.model.ConnectionTestState
import com.zaraai.assistant.domain.model.GeminiModelOption
import com.zaraai.assistant.domain.model.LanguageOption
import com.zaraai.assistant.domain.model.PersonalityMode
import com.zaraai.assistant.domain.model.VoiceEngineMode
import com.zaraai.assistant.ui.components.FuturisticBackdrop
import com.zaraai.assistant.ui.components.GlassCard
import com.zaraai.assistant.ui.components.GlassPillButton
import com.zaraai.assistant.ui.theme.GlassBorder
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
import com.zaraai.assistant.util.PermissionHelper

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs by viewModel.preferences.collectAsState()
    val hasApiKey by viewModel.hasApiKey.collectAsState()
    val maskedKey by viewModel.maskedApiKey.collectAsState()
    val testState by viewModel.connectionTestState.collectAsState()
    val memoryNotes by viewModel.memoryNotes.collectAsState()

    var apiKeyInput by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var editingKey by remember { mutableStateOf(!hasApiKey) }

    var memKey by remember { mutableStateOf("") }
    var memVal by remember { mutableStateOf("") }

    var micGranted by remember { mutableStateOf(PermissionHelper.hasMicPermission(context)) }
    var accGranted by remember { mutableStateOf(PermissionHelper.hasAccessibilityPermission(context)) }
    var overlayGranted by remember { mutableStateOf(PermissionHelper.hasOverlayPermission(context)) }
    var storageGranted by remember { mutableStateOf(PermissionHelper.hasStoragePermission(context)) }

    fun refreshPermissions() {
        micGranted = PermissionHelper.hasMicPermission(context)
        accGranted = PermissionHelper.hasAccessibilityPermission(context)
        overlayGranted = PermissionHelper.hasOverlayPermission(context)
        storageGranted = PermissionHelper.hasStoragePermission(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { refreshPermissions() }

    val storageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { refreshPermissions() }

    FuturisticBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text("Settings", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live Permissions Checklist
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.Security, "Live Permissions")
                    Spacer(modifier = Modifier.height(8.dp))
                    PermissionRow(
                        title = "Microphone",
                        description = "Required for real-time voice commands",
                        granted = micGranted,
                        onFix = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                    )
                    HorizontalDivider(color = GlassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 8.dp))
                    PermissionRow(
                        title = "Accessibility Service",
                        description = "Screen reading, tap, scroll & Back/Home actions",
                        granted = accGranted,
                        onFix = { PermissionHelper.openAccessibilitySettings(context) }
                    )
                    HorizontalDivider(color = GlassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 8.dp))
                    PermissionRow(
                        title = "Display Over Other Apps",
                        description = "Allows future floating voice HUD overlay",
                        granted = overlayGranted,
                        onFix = { PermissionHelper.openOverlaySettings(context) }
                    )
                    HorizontalDivider(color = GlassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 8.dp))
                    PermissionRow(
                        title = "Storage",
                        description = "Save code snippets to Downloads/ZaraAI",
                        granted = storageGranted,
                        onFix = { storageLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) }
                    )
                }

                // Gemini API Key & Model
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.Key, "Gemini API & Model")
                    Spacer(modifier = Modifier.height(8.dp))

                    if (hasApiKey && !editingKey) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Stored Key (Encrypted)", style = MaterialTheme.typography.labelSmall, color = StatusOnline)
                                Text(maskedKey, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                            }
                            TextButton(onClick = { editingKey = true }) {
                                Text("Edit", color = ZaraCyan)
                            }
                            TextButton(onClick = { viewModel.clearApiKey(); editingKey = true }) {
                                Text("Clear", color = StatusOffline)
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = apiKeyInput,
                            onValueChange = { apiKeyInput = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Gemini API Key") },
                            placeholder = { Text("Paste your AI Studio key", color = TextMuted) },
                            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle visibility",
                                        tint = TextSecondary
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ZaraCyan,
                                unfocusedBorderColor = GlassBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (apiKeyInput.isNotBlank()) {
                                        viewModel.saveApiKey(apiKeyInput)
                                        apiKeyInput = ""
                                        editingKey = false
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ZaraCyan, contentColor = ObsidianBg)
                            ) {
                                Text("Save Key")
                            }
                            if (hasApiKey) {
                                OutlinedButton(onClick = { editingKey = false }) {
                                    Text("Cancel", color = TextSecondary)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                viewModel.testGeminiConnection(if (editingKey && apiKeyInput.isNotBlank()) apiKeyInput else null)
                            },
                            enabled = testState !is ConnectionTestState.Testing,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ZaraViolet, contentColor = TextPrimary)
                        ) {
                            if (testState is ConnectionTestState.Testing) {
                                CircularProgressIndicator(color = TextPrimary, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Testing...")
                            } else {
                                Text("Test Connection")
                            }
                        }
                    }

                    when (val state = testState) {
                        is ConnectionTestState.Success -> {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(state.message, style = MaterialTheme.typography.labelSmall, color = StatusOnline)
                        }
                        is ConnectionTestState.Failure -> {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(state.message, style = MaterialTheme.typography.labelSmall, color = StatusOffline)
                        }
                        else -> Unit
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Model Selector", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        GeminiModelOption.entries.forEach { option ->
                            GlassPillButton(
                                label = option.displayName,
                                icon = Icons.Rounded.Psychology,
                                active = prefs.model == option,
                                onClick = { viewModel.updatePreferences { it.copy(model = option) } },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Voice Pack
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.VolumeUp, "Voice Pack")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VoiceEngineMode.entries.forEach { engine ->
                            GlassPillButton(
                                label = engine.label,
                                icon = Icons.Rounded.VolumeUp,
                                active = prefs.voiceEngine == engine,
                                onClick = { viewModel.updatePreferences { it.copy(voiceEngine = engine) } }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Language", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LanguageOption.entries.forEach { lang ->
                            GlassPillButton(
                                label = lang.label,
                                icon = Icons.Rounded.Language,
                                active = prefs.language == lang,
                                onClick = { viewModel.updatePreferences { it.copy(language = lang) } }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("TTS Pitch: ${"%.2f".format(prefs.ttsPitch)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Slider(
                        value = prefs.ttsPitch,
                        onValueChange = { value -> viewModel.updatePreferences { it.copy(ttsPitch = value) } },
                        valueRange = 0.6f..1.5f,
                        colors = SliderDefaults.colors(thumbColor = ZaraCyan, activeTrackColor = ZaraCyan)
                    )
                    Text("TTS Speed: ${"%.2f".format(prefs.ttsSpeed)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Slider(
                        value = prefs.ttsSpeed,
                        onValueChange = { value -> viewModel.updatePreferences { it.copy(ttsSpeed = value) } },
                        valueRange = 0.6f..1.6f,
                        colors = SliderDefaults.colors(thumbColor = ZaraViolet, activeTrackColor = ZaraViolet)
                    )
                    OutlinedButton(onClick = { viewModel.testLocalVoice() }) {
                        Text("Preview Voice", color = ZaraCyan)
                    }
                }

                // Personality Mode
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.Psychology, "Personality Mode")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PersonalityMode.entries.forEach { mode ->
                            GlassPillButton(
                                label = mode.label,
                                icon = Icons.Rounded.Psychology,
                                active = prefs.personality == mode,
                                onClick = { viewModel.updatePreferences { it.copy(personality = mode) } }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(prefs.personality.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }

                // Automation toggles
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.AccessibilityNew, "Automation & Voice")
                    Spacer(modifier = Modifier.height(6.dp))
                    ToggleRow(
                        title = "Phone Automation",
                        subtitle = "App launcher, YouTube intents, tap & scroll",
                        checked = prefs.automationEnabled,
                        onCheckedChange = { enabled -> viewModel.updatePreferences { it.copy(automationEnabled = enabled) } }
                    )
                    ToggleRow(
                        title = "Auto Speak Replies",
                        subtitle = "Read Zara responses aloud automatically",
                        checked = prefs.autoSpeakReplies,
                        onCheckedChange = { enabled -> viewModel.updatePreferences { it.copy(autoSpeakReplies = enabled) } }
                    )
                    ToggleRow(
                        title = "Auto-Summarize Screen",
                        subtitle = "Use Gemini to summarize captured screen text",
                        checked = prefs.screenReadAutoSummary,
                        onCheckedChange = { enabled -> viewModel.updatePreferences { it.copy(screenReadAutoSummary = enabled) } }
                    )
                }

                // Personalization & Local Memory
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.Memory, "Personalization & Memory")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = prefs.userName,
                        onValueChange = { value -> viewModel.updatePreferences { it.copy(userName = value) } },
                        label = { Text("Your Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZaraCyan,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = prefs.customWakeInstructions,
                        onValueChange = { value -> viewModel.updatePreferences { it.copy(customWakeInstructions = value) } },
                        label = { Text("Custom Wake Instructions") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ZaraCyan,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Saved Memory Notes", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = memKey,
                            onValueChange = { memKey = it },
                            label = { Text("Key") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ZaraCyan,
                                unfocusedBorderColor = GlassBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )
                        OutlinedTextField(
                            value = memVal,
                            onValueChange = { memVal = it },
                            label = { Text("Value") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ZaraCyan,
                                unfocusedBorderColor = GlassBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = {
                            viewModel.addMemoryNote(memKey, memVal)
                            memKey = ""
                            memVal = ""
                        }
                    ) {
                        Text("Add Memory", color = ZaraCyan)
                    }
                    memoryNotes.forEach { note ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${note.noteKey}: ${note.noteValue}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.deleteMemoryNote(note.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete note", tint = StatusOffline, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // About
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.Info, "About")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Zara AI", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Created by Musarof Hussain", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun SectionHeader(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = ZaraCyan, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
    }
}

@Composable
private fun PermissionRow(
    title: String,
    description: String,
    granted: Boolean,
    onFix: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = if (granted) StatusOnline else StatusWarning
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }
        if (!granted) {
            TextButton(onClick = onClickWithFix(onFix)) {
                Text("Enable", color = ZaraCyan)
            }
        } else {
            Text("Granted", style = MaterialTheme.typography.labelSmall, color = StatusOnline)
        }
    }
}

private fun onClickWithFix(action: () -> Unit): () -> Unit = action

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = ZaraCyan,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = GlassBorder
            )
        )
    }
}
