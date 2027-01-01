package com.zaraai.assistant.ui.screens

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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zaraai.assistant.automation.PhoneAutomationManager
import com.zaraai.assistant.domain.model.CodeLanguage
import com.zaraai.assistant.ui.components.FuturisticBackdrop
import com.zaraai.assistant.ui.components.GlassCard
import com.zaraai.assistant.ui.components.GlassPillButton
import com.zaraai.assistant.ui.theme.GlassBorder
import com.zaraai.assistant.ui.theme.GlassSurface
import com.zaraai.assistant.ui.theme.GlassSurfaceStrong
import com.zaraai.assistant.ui.theme.ObsidianBg
import com.zaraai.assistant.ui.theme.TextMuted
import com.zaraai.assistant.ui.theme.TextPrimary
import com.zaraai.assistant.ui.theme.TextSecondary
import com.zaraai.assistant.ui.theme.ZaraCyan
import com.zaraai.assistant.ui.viewmodel.MainViewModel

@Composable
fun CodeModeScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val selectedLanguage by viewModel.codeLanguage.collectAsState()
    val prompt by viewModel.codePrompt.collectAsState()
    val generatedCode by viewModel.generatedCode.collectAsState()
    val isGenerating by viewModel.isGeneratingCode.collectAsState()
    val statusMessage by viewModel.codeStatusMessage.collectAsState()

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
                Column {
                    Text("Code Mode", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text(
                        "Generate, copy, save to Downloads/ZaraAI, or open in Acode",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            // Language chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CodeLanguage.entries.forEach { lang ->
                    GlassPillButton(
                        label = lang.label,
                        icon = Icons.Rounded.Code,
                        active = selectedLanguage == lang,
                        onClick = { viewModel.setCodeLanguage(lang) }
                    )
                }
            }

            // Prompt input
            OutlinedTextField(
                value = prompt,
                onValueChange = { viewModel.setCodePrompt(it) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
                placeholder = {
                    Text(
                        "Describe the ${selectedLanguage.label} snippet you need...",
                        color = TextMuted
                    )
                },
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ZaraCyan,
                    unfocusedBorderColor = GlassBorder,
                    focusedContainerColor = GlassSurface,
                    unfocusedContainerColor = GlassSurface,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = { viewModel.generateCodeSnippet() },
                enabled = !isGenerating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ZaraCyan,
                    contentColor = ObsidianBg
                )
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        color = ObsidianBg,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generating...")
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generate ${selectedLanguage.label} Code")
                }
            }

            statusMessage?.let { msg ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall,
                    color = ZaraCyan
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Generated code viewer
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                backgroundColor = GlassSurfaceStrong,
                contentPadding = 14.dp
            ) {
                if (generatedCode.isBlank()) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Your generated snippet will appear here",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    }
                } else {
                    val vScroll = rememberScrollState()
                    val hScroll = rememberScrollState()
                    Text(
                        text = generatedCode,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = TextPrimary,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(vScroll)
                            .horizontalScroll(hScroll)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassPillButton(
                    label = "Copy",
                    icon = Icons.Rounded.ContentCopy,
                    onClick = {
                        if (generatedCode.isNotBlank()) {
                            PhoneAutomationManager.copyToClipboard(context, "Zara AI Code", generatedCode)
                            viewModel.setCodeStatus("Code copied to clipboard.")
                        }
                    }
                )
                GlassPillButton(
                    label = "Save File",
                    icon = Icons.Rounded.Save,
                    onClick = {
                        if (generatedCode.isNotBlank()) {
                            val name = "zara_${System.currentTimeMillis() / 1000}"
                            val result = PhoneAutomationManager.saveCodeToStorage(
                                context,
                                name,
                                generatedCode,
                                selectedLanguage
                            )
                            result.onSuccess {
                                viewModel.setCodeStatus("Saved to Downloads/ZaraAI/")
                            }.onFailure { err ->
                                viewModel.setCodeStatus(err.localizedMessage ?: "Save failed.")
                            }
                        }
                    }
                )
                GlassPillButton(
                    label = "Open in Acode",
                    icon = Icons.Rounded.OpenInNew,
                    active = generatedCode.isNotBlank(),
                    onClick = {
                        if (generatedCode.isNotBlank()) {
                            val result = PhoneAutomationManager.openInAcode(
                                context,
                                generatedCode,
                                selectedLanguage
                            )
                            result.onSuccess { msg ->
                                viewModel.setCodeStatus(msg)
                            }.onFailure { err ->
                                viewModel.setCodeStatus(err.localizedMessage ?: "Could not open editor.")
                            }
                        }
                    }
                )
            }
        }
    }
}
