package com.zaraai.assistant.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwapHoriz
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zaraai.assistant.BuildConfig
import com.zaraai.assistant.automation.ZaraAccessibilityService
import com.zaraai.assistant.domain.model.ConnectionTestState
import com.zaraai.assistant.domain.model.FetchModelsState
import com.zaraai.assistant.domain.model.GeminiModelOption
import com.zaraai.assistant.domain.model.LanguageOption
import com.zaraai.assistant.domain.model.PersonalityMode
import com.zaraai.assistant.domain.model.VoiceEngineMode
import com.zaraai.assistant.ui.components.FuturisticBackdrop
import com.zaraai.assistant.ui.components.GlassCard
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
fun SettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val prefs by viewModel.preferences.collectAsState()
    val apiKeyInput by viewModel.apiKeyInput.collectAsState()
    val hasApiKey by viewModel.hasApiKey.collectAsState()
    val maskedApiKey by viewModel.maskedApiKey.collectAsState()
    val fetchedModels by viewModel.fetchedModels.collectAsState()
    val fetchModelsState by viewModel.fetchModelsState.collectAsState()
    val connectionTestState by viewModel.connectionTestState.collectAsState()
    val memoryNotes by viewModel.memoryNotes.collectAsState()

    var keyVisible by remember { mutableStateOf(false) }
    var modelFilterQuery by remember { mutableStateOf("") }
    var memoryKeyInput by remember { mutableStateOf("") }
    var memoryValueInput by remember { mutableStateOf("") }

    var micGranted by remember { mutableStateOf(hasMicPermission(context)) }
    var accessibilityGranted by remember { mutableStateOf(isAccessibilityServiceEnabled(context)) }
    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        micGranted = granted
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                micGranted = hasMicPermission(context)
                accessibilityGranted = isAccessibilityServiceEnabled(context)
                overlayGranted = Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val filteredFetchedModels = remember(fetchedModels, modelFilterQuery) {
        val q = modelFilterQuery.trim().lowercase()
        if (q.isEmpty()) {
            fetchedModels
        } else {
            fetchedModels.filter {
                it.modelId.lowercase().contains(q) || it.displayName.lowercase().contains(q)
            }
        }
    }

    FuturisticBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            // Top bar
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
                Column {
                    Text("Settings", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text(
                        "Gemini models, voice engine, persona & permissions",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Gemini API & Model
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.Key, "Gemini API & Model")
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { viewModel.updateApiKeyInput(it) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Gemini API Key") },
                        placeholder = { Text("Paste your Google AI Studio key") },
                        singleLine = true,
                        visualTransformation = if (keyVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { keyVisible = !keyVisible }) {
                                Icon(
                                    imageVector = if (keyVisible) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    contentDescription = "Toggle visibility",
                                    tint = TextSecondary
                                )
                            }
                        },
                        colors = zaraFieldColors(),
                        shape = RoundedCornerShape(14.dp)
                    )

                    if (hasApiKey && maskedApiKey.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Stored securely: $maskedApiKey",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusOnline
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.saveApiKey() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ZaraCyan,
                                contentColor = ObsidianBg
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save Key", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { viewModel.clearApiKey() },
                            enabled = hasApiKey || apiKeyInput.isNotBlank(),
                            border = BorderStroke(1.dp, GlassBorder),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Clear", color = StatusOffline)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = GlassBorder)
                    Spacer(modifier = Modifier.height(14.dp))

                    // Active model summary
                    Text(
                        text = "Select Gemini Model",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Active: ${prefs.selectedModelName} (${prefs.selectedModelId})",
                        style = MaterialTheme.typography.labelSmall,
                        color = ZaraCyan
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // 2-column grid of the 6 preset Gemini models
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GeminiModelOption.PRESET_CHAT_MODELS.chunked(2).forEach { rowModels ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowModels.forEach { option ->
                                    val isSelected = prefs.selectedModelId.equals(
                                        option.modelId,
                                        ignoreCase = true
                                    )
                                    ModelSelectCard(
                                        displayName = option.displayName,
                                        modelId = option.modelId,
                                        selected = isSelected,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            viewModel.selectModel(option.modelId, option.displayName)
                                        }
                                    )
                                }
                                if (rowModels.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Dynamic Fetch Available Models button
                    OutlinedButton(
                        onClick = { viewModel.fetchAvailableModels() },
                        enabled = fetchModelsState !is FetchModelsState.Loading,
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, ZaraCyan.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (fetchModelsState is FetchModelsState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = ZaraCyan
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Fetching Models...", color = ZaraCyan)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = ZaraCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Fetch Available Models", color = ZaraCyan, fontWeight = FontWeight.Medium)
                        }
                    }

                    // Fetch models result status
                    when (val state = fetchModelsState) {
                        is FetchModelsState.Success -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            StatusBanner(
                                message = state.message,
                                color = StatusOnline,
                                icon = Icons.Rounded.CheckCircle
                            )
                        }
                        is FetchModelsState.Error -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            StatusBanner(
                                message = state.message,
                                color = StatusOffline,
                                icon = Icons.Rounded.ErrorOutline
                            )
                        }
                        else -> Unit
                    }

                    // Fetched dynamic models list
                    if (fetchedModels.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Available for Your API Key (${fetchedModels.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        if (fetchedModels.size > 8) {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = modelFilterQuery,
                                onValueChange = { modelFilterQuery = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Filter fetched models...") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = TextSecondary
                                    )
                                },
                                singleLine = true,
                                colors = zaraFieldColors(),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            filteredFetchedModels.forEach { fetched ->
                                val isSelected = prefs.selectedModelId.equals(
                                    fetched.modelId,
                                    ignoreCase = true
                                )
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.selectModel(fetched.modelId, fetched.displayName)
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) ZaraCyan.copy(alpha = 0.16f) else GlassSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) ZaraCyan else GlassBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = fetched.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isSelected) ZaraCyan else TextPrimary,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = fetched.modelId,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = ZaraCyan,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = GlassBorder)
                    Spacer(modifier = Modifier.height(12.dp))

                    // 2. Auto-Fallback Toggle (Default: ON)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                tint = ZaraCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Auto-Fallback (Switch model automatically on error)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Retries fetched models or default order (2.5 Flash → 2.0 Flash → 2.0 Flash-Lite → 1.5 Flash) on HTTP 404, 403, 400, or 429.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = prefs.autoFallbackEnabled,
                            onCheckedChange = { viewModel.setAutoFallbackEnabled(it) },
                            colors = zaraSwitchColors()
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = GlassBorder)
                    Spacer(modifier = Modifier.height(12.dp))

                    // 3. Test Connection (exact same v1beta generateContent endpoint as Home Screen)
                    Text(
                        text = "Endpoint: v1beta/models/${prefs.selectedModelId}:generateContent",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.testConnection() },
                        enabled = connectionTestState !is ConnectionTestState.Testing,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZaraViolet,
                            contentColor = TextPrimary
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (connectionTestState is ConnectionTestState.Testing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Testing Connection...")
                        } else {
                            Text("Test Connection", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    when (val state = connectionTestState) {
                        is ConnectionTestState.Success -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            StatusBanner(
                                message = state.message,
                                color = if (state.fallbackUsed) StatusWarning else StatusOnline,
                                icon = Icons.Rounded.CheckCircle
                            )
                        }
                        is ConnectionTestState.Error -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            StatusBanner(
                                message = state.message,
                                color = StatusOffline,
                                icon = Icons.Rounded.ErrorOutline
                            )
                        }
                        else -> Unit
                    }
                }

                // Voice Engine
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.VolumeUp, "Voice Engine")
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VoiceEngineMode.entries.forEach { mode ->
                            SelectablePill(
                                label = mode.label,
                                selected = prefs.voiceEngine == mode,
                                modifier = Modifier.weight(1f),
                                onClick = { viewModel.updateVoiceEngine(mode) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("TTS Pitch: ${String.format("%.2f", prefs.ttsPitch)}", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = prefs.ttsPitch,
                        onValueChange = { viewModel.updateTtsPitch(it) },
                        valueRange = 0.6f..1.5f,
                        colors = zaraSliderColors()
                    )
                    Text("TTS Speed: ${String.format("%.2f", prefs.ttsSpeed)}", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = prefs.ttsSpeed,
                        onValueChange = { viewModel.updateTtsSpeed(it) },
                        valueRange = 0.6f..1.6f,
                        colors = zaraSliderColors()
                    )
                    ToggleRow(
                        title = "Auto-speak replies",
                        checked = prefs.autoSpeakReplies,
                        onCheckedChange = { viewModel.setAutoSpeakReplies(it) }
                    )
                }

                // Persona & Language
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.Psychology, "Persona & Language")
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PersonalityMode.entries.forEach { mode ->
                            SelectablePill(
                                label = mode.label,
                                selected = prefs.personality == mode,
                                onClick = { viewModel.updatePersonality(mode) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SectionHeader(Icons.Rounded.Language, "Language")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LanguageOption.entries.forEach { lang ->
                            SelectablePill(
                                label = lang.label,
                                selected = prefs.language == lang,
                                onClick = { viewModel.updateLanguage(lang) }
                            )
                        }
                    }
                }

                // Automation & Permissions
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.Security, "Automation & Permissions")
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleRow(
                        title = "Phone automation commands",
                        checked = prefs.automationEnabled,
                        onCheckedChange = { viewModel.setAutomationEnabled(it) }
                    )
                    ToggleRow(
                        title = "Auto-summarize read screen",
                        checked = prefs.screenReadAutoSummary,
                        onCheckedChange = { viewModel.setScreenReadAutoSummary(it) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = GlassBorder)
                    Spacer(modifier = Modifier.height(8.dp))
                    PermissionRow(
                        title = "Microphone",
                        granted = micGranted,
                        actionLabel = "Grant",
                        onAction = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                    )
                    PermissionRow(
                        title = "Accessibility Service",
                        granted = accessibilityGranted,
                        actionLabel = "Open",
                        onAction = {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    )
                    PermissionRow(
                        title = "Overlay Window",
                        granted = overlayGranted,
                        actionLabel = "Allow",
                        onAction = {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        }
                    )
                }

                // Personalization & Memory
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.Memory, "Personalization & Memory")
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = prefs.userName,
                        onValueChange = { viewModel.updateUserName(it) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Your Name") },
                        singleLine = true,
                        colors = zaraFieldColors(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = prefs.customWakeInstructions,
                        onValueChange = { viewModel.updateCustomWakeInstructions(it) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Custom Assistant Instructions") },
                        minLines = 2,
                        maxLines = 4,
                        colors = zaraFieldColors(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = memoryKeyInput,
                            onValueChange = { memoryKeyInput = it },
                            modifier = Modifier.weight(0.4f),
                            placeholder = { Text("Key") },
                            singleLine = true,
                            colors = zaraFieldColors(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = memoryValueInput,
                            onValueChange = { memoryValueInput = it },
                            modifier = Modifier.weight(0.6f),
                            placeholder = { Text("Remember fact") },
                            singleLine = true,
                            colors = zaraFieldColors(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = {
                            if (memoryKeyInput.isNotBlank() && memoryValueInput.isNotBlank()) {
                                viewModel.addMemoryNote(memoryKeyInput, memoryValueInput)
                                memoryKeyInput = ""
                                memoryValueInput = ""
                            }
                        }
                    ) {
                        Text("+ Add Memory Note", color = ZaraCyan)
                    }
                    memoryNotes.forEach { note ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${note.noteKey}: ${note.noteValue}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.deleteMemoryNote(note.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete memory",
                                    tint = StatusOffline,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // About
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(Icons.Rounded.Info, "About Zara AI")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} • Created by Musarof Hussain",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "Package: com.zaraai.assistant",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun SectionHeader(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = ZaraCyan, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ModelSelectCard(
    displayName: String,
    modelId: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) ZaraCyan.copy(alpha = 0.16f) else GlassSurfaceStrong,
        border = BorderStroke(1.dp, if (selected) ZaraCyan else GlassBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) ZaraCyan else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (selected) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = ZaraCyan,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = modelId,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) ZaraCyan.copy(alpha = 0.18f) else GlassSurface,
        border = BorderStroke(1.dp, if (selected) ZaraCyan else GlassBorder)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) ZaraCyan else TextSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun StatusBanner(message: String, color: Color, icon: ImageVector) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = message, style = MaterialTheme.typography.bodySmall, color = color)
        }
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = zaraSwitchColors())
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.AccessibilityNew,
                contentDescription = null,
                tint = if (granted) StatusOnline else StatusWarning,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Text(
                    if (granted) "Granted" else "Action needed",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) StatusOnline else StatusWarning
                )
            }
        }
        if (!granted) {
            TextButton(onClick = onAction) {
                Text(actionLabel, color = ZaraCyan)
            }
        }
    }
}

@Composable
private fun zaraFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ZaraCyan,
    unfocusedBorderColor = GlassBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = ZaraCyan,
    focusedContainerColor = GlassSurface,
    unfocusedContainerColor = GlassSurface,
    focusedLabelColor = ZaraCyan,
    unfocusedLabelColor = TextSecondary,
    focusedPlaceholderColor = TextMuted,
    unfocusedPlaceholderColor = TextMuted
)

@Composable
private fun zaraSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = ObsidianBg,
    checkedTrackColor = ZaraCyan,
    uncheckedThumbColor = TextSecondary,
    uncheckedTrackColor = GlassSurfaceStrong
)

@Composable
private fun zaraSliderColors() = SliderDefaults.colors(
    thumbColor = ZaraCyan,
    activeTrackColor = ZaraCyan,
    inactiveTrackColor = GlassBorder
)

private fun hasMicPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED
}

private fun isAccessibilityServiceEnabled(context: Context): Boolean {
    if (ZaraAccessibilityService.instance != null) return true
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabledServices.contains(context.packageName, ignoreCase = true) &&
        enabledServices.contains(ZaraAccessibilityService::class.java.simpleName, ignoreCase = true)
}
