package com.zaraai.assistant.ui.screens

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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zaraai.assistant.automation.PhoneAutomationManager
import com.zaraai.assistant.domain.model.CodeLanguage
import com.zaraai.assistant.ui.components.FuturisticBackdrop
import com.zaraai.assistant.ui.components.GlassCard
import com.zaraai.assistant.ui.theme.GlassBorder
import com.zaraai.assistant.ui.theme.GlassSurface
import com.zaraai.assistant.ui.theme.ObsidianBg
import com.zaraai.assistant.ui.theme.StatusOnline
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CodeLanguage.entries.forEach { lang ->
                    val selected = lang == selectedLanguage
                    Surface(
                        modifier = Modifier.clickable { viewModel.selectCodeLanguage(lang) },
                        shape = RoundedCornerShape(50),
                        color = if (selected) ZaraCyan.copy(alpha = 0.18f) else GlassSurface,
                        border = BorderStroke(1.dp, if (selected) ZaraCyan else GlassBorder)
                    ) {
                        Text(
                            text = lang.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) ZaraCyan else TextSecondary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = prompt,
                onValueChange = { viewModel.updateCodePrompt(it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Describe what to build") },
                placeholder = { Text("e.g., Responsive dark glass portfolio page") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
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
            )

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = { viewModel.generateCode() },
                enabled = !isGenerating,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = ZaraCyan, contentColor = ObsidianBg),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = ObsidianBg
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generating...")
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generate ${selectedLanguage.label} Code", fontWeight = FontWeight.SemiBold)
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = statusMessage.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusOnline
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = generatedCode.ifBlank { "// Generated ${selectedLanguage.label} code will appear here" },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = if (generatedCode.isBlank()) TextMuted else TextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = generatedCode.isNotBlank()) {
                            PhoneAutomationManager.copyToClipboard(context, "Zara Code", generatedCode)
                            viewModel.setCodeStatusMessage("Copied to clipboard.")
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = GlassSurface,
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ContentCopy, null, tint = ZaraCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = generatedCode.isNotBlank()) {
                            val result = PhoneAutomationManager.saveCodeToDownloads(
                                context,
                                selectedLanguage,
                                generatedCode
                            )
                            viewModel.setCodeStatusMessage(
                                result.fold(
                                    onSuccess = { "Saved to Downloads/ZaraAI." },
                                    onFailure = { it.localizedMessage ?: "Save failed." }
                                )
                            )
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = GlassSurface,
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Save, null, tint = ZaraCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = generatedCode.isNotBlank()) {
                            val result = PhoneAutomationManager.openInAcode(
                                context,
                                selectedLanguage,
                                generatedCode
                            )
                            viewModel.setCodeStatusMessage(
                                result.fold(
                                    onSuccess = { it },
                                    onFailure = { it.localizedMessage ?: "Could not open Acode." }
                                )
                            )
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = GlassSurface,
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.OpenInNew, null, tint = ZaraCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Acode", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }
                }
            }
        }
    }
}
