package com.zaraai.assistant.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.TextUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zaraai.assistant.BuildConfig
import com.zaraai.assistant.automation.ZaraAccessibilityService
import com.zaraai.assistant.data.remote.ZaraServerClient
import com.zaraai.assistant.domain.model.ConnectionTestState
import com.zaraai.assistant.domain.model.ZaraVoiceOption
import com.zaraai.assistant.ui.components.FuturisticBackdrop
import com.zaraai.assistant.ui.components.GlassCard
import com.zaraai.assistant.ui.components.HudSectionLabel
import com.zaraai.assistant.ui.components.ZaraLogo
import com.zaraai.assistant.ui.theme.ElectricBlue
import com.zaraai.assistant.ui.theme.GlassBorder
import com.zaraai.assistant.ui.theme.GlassSurfaceStrong
import com.zaraai.assistant.ui.theme.ObsidianDeep
import com.zaraai.assistant.ui.theme.StatusOffline
import com.zaraai.assistant.ui.theme.StatusOnline
import com.zaraai.assistant.ui.theme.TextMuted
import com.zaraai.assistant.ui.theme.TextPrimary
import com.zaraai.assistant.ui.theme.TextSecondary
import com.zaraai.assistant.ui.theme.ZaraCyan
import com.zaraai.assistant.ui.theme.ZaraCyanSoft
import com.zaraai.assistant.ui.viewmodel.MainViewModel
import com.zaraai.assistant.ui.viewmodel.ZaraHudViewModel

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    hudViewModel: ZaraHudViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs by hudViewModel.preferences.collectAsState()
    val connectionState by hudViewModel.connectionState.collectAsState()

    var serverUrlInput by remember { mutableStateOf(prefs.serverUrl) }
    var urlSavedNotice by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var historyClearedNotice by remember { mutableStateOf(false) }
    var accessibilityEnabled by remember { mutableStateOf(isAccessibilityEnabled(context)) }

    LaunchedEffect(prefs.serverUrl) {
        serverUrlInput = prefs.serverUrl
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = isAccessibilityEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    FuturisticBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Neural core and voice configuration",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                ZaraLogo(size = 34.dp)
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Card 1: Zara Server URL + Test Connection
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = ZaraCyan.copy(alpha = 0.48f)
            ) {
                CardHeader(icon = Icons.Rounded.Dns, title = "Zara Server URL")
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = serverUrlInput,
                    onValueChange = {
                        serverUrlInput = it
                        urlSavedNotice = false
                    },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = ZaraServerClient.DEFAULT_SERVER_URL,
                            color = TextMuted,
                            fontSize = 13.sp
                        )
                    },
                    supportingText = {
                        Text(
                            text = "Trailing slash is removed automatically.",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZaraCyan,
                        unfocusedBorderColor = GlassBorder,
                        focusedContainerColor = GlassSurfaceStrong,
                        unfocusedContainerColor = GlassSurfaceStrong,
                        cursorColor = ZaraCyan,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val clean = hudViewModel.saveServerUrl(serverUrlInput)
                            serverUrlInput = clean
                            urlSavedNotice = true
                            hudViewModel.checkServerHealth(clean)
                        },
                        enabled = connectionState !is ConnectionTestState.Testing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZaraCyan,
                            contentColor = ObsidianDeep
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (connectionState is ConnectionTestState.Testing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = ObsidianDeep
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test Connection", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            val clean = hudViewModel.saveServerUrl(serverUrlInput)
                            serverUrlInput = clean
                            urlSavedNotice = true
                        },
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            tint = ZaraCyanSoft,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Save", color = TextPrimary, fontSize = 13.sp)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                when (val state = connectionState) {
                    is ConnectionTestState.Connected -> {
                        StatusRow(
                            icon = Icons.Rounded.CheckCircle,
                            color = StatusOnline,
                            text = "Connected - server is online"
                        )
                    }
                    is ConnectionTestState.Failed -> {
                        StatusRow(
                            icon = Icons.Rounded.ErrorOutline,
                            color = StatusOffline,
                            text = state.message
                        )
                    }
                    ConnectionTestState.Testing -> {
                        StatusRow(
                            icon = Icons.Rounded.Refresh,
                            color = ZaraCyanSoft,
                            text = "Checking server health..."
                        )
                    }
                    ConnectionTestState.Idle -> {
                        if (urlSavedNotice) {
                            StatusRow(
                                icon = Icons.Rounded.CheckCircle,
                                color = StatusOnline,
                                text = "Server URL saved."
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Card 2: Voice Selector
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                CardHeader(icon = Icons.Rounded.RecordVoiceOver, title = "Voice Selector")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Choose Zara's neural speaking voice.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                ZaraVoiceOption.entries.forEach { voice ->
                    val selected = prefs.selectedVoice == voice
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { hudViewModel.selectVoice(voice) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) ZaraCyan.copy(alpha = 0.14f) else GlassSurfaceStrong,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) ZaraCyan.copy(alpha = 0.75f) else GlassBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { hudViewModel.selectVoice(voice) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = ZaraCyan,
                                    unselectedColor = TextMuted
                                )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = voice.label,
                                    color = if (selected) TextPrimary else TextSecondary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = voice.voiceId,
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Card 3: Voice Playback & Automation
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                CardHeader(icon = Icons.Rounded.VolumeUp, title = "Voice Playback")
                Spacer(modifier = Modifier.height(8.dp))

                ToggleSettingRow(
                    title = "Auto-Play Voice",
                    subtitle = "Automatically speak replies when Zara responds",
                    checked = prefs.autoSpeakReplies,
                    onCheckedChange = { hudViewModel.setAutoPlayVoice(it) }
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = GlassBorder.copy(alpha = 0.45f)
                )

                ToggleSettingRow(
                    title = "Device Automation",
                    subtitle = "Handle local open-app, navigation, and screen-read commands",
                    checked = prefs.automationEnabled,
                    onCheckedChange = { hudViewModel.setAutomationEnabled(it) }
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = GlassBorder.copy(alpha = 0.45f)
                )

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
                            imageVector = Icons.Rounded.AccessibilityNew,
                            contentDescription = null,
                            tint = if (accessibilityEnabled) StatusOnline else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Accessibility Service",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (accessibilityEnabled) "Active" else "Disabled",
                                color = if (accessibilityEnabled) StatusOnline else TextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    ) {
                        Text("Open", color = ZaraCyan)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Card 4: Clear Chat History
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                CardHeader(icon = Icons.Rounded.Delete, title = "Conversation Data")
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Permanently remove all saved chat threads and messages on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = { showClearDialog = true },
                    border = BorderStroke(1.dp, StatusOffline.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = null,
                        tint = StatusOffline,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Clear Chat History",
                        color = StatusOffline,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (historyClearedNotice) {
                    Spacer(modifier = Modifier.height(8.dp))
                    StatusRow(
                        icon = Icons.Rounded.CheckCircle,
                        color = StatusOnline,
                        text = "Chat history cleared."
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Card 5: System Info
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                CardHeader(icon = Icons.Rounded.Info, title = "System Info")
                Spacer(modifier = Modifier.height(8.dp))
                InfoRow("Application", "Zara AI")
                InfoRow("Version", BuildConfig.VERSION_NAME)
                InfoRow("Package", BuildConfig.APPLICATION_ID)
                InfoRow("Voice Engine", "Self-Hosted Neural Server")
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = GlassSurfaceStrong,
            title = { Text("Clear Chat History", color = TextPrimary) },
            text = {
                Text(
                    "This will delete all saved conversations on your device. This action cannot be undone.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        hudViewModel.clearAllHistory()
                        showClearDialog = false
                        historyClearedNotice = true
                    }
                ) {
                    Text("Clear", color = StatusOffline, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun CardHeader(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ZaraCyan,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        HudSectionLabel(text = title, color = TextPrimary)
    }
}

@Composable
private fun StatusRow(icon: ImageVector, color: androidx.compose.ui.graphics.Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = text, color = color, fontSize = 12.sp)
    }
}

@Composable
private fun ToggleSettingRow(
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
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianDeep,
                checkedTrackColor = ZaraCyan,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = GlassSurfaceStrong
            )
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = TextSecondary, fontSize = 12.sp)
        Text(text = value, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

private fun isAccessibilityEnabled(context: Context): Boolean {
    val expected = "${context.packageName}/${ZaraAccessibilityService::class.java.canonicalName}"
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    val splitter = TextUtils.SimpleStringSplitter(':')
    splitter.setString(enabledServices)
    while (splitter.hasNext()) {
        val service = splitter.next()
        if (service.equals(expected, ignoreCase = true)) {
            return true
        }
    }
    return false
}
