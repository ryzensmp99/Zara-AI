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
import com.zaraai.assistant.ui.theme.StatusOffline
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
                .verticalScroll(rememberScrollState())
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
                CodeLanguage.entries.forEach { language ->
                    val isSelected = language == selectedLanguage
                    Surface(
                        modifier = Modifier.clickable { viewModel.updateCodeLanguage(language) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) ZaraCyan.copy(alpha = 0.2f) else GlassSurface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) ZaraCyan else GlassBorder
                        )
                    ) {
                        Text(
                            text = language.label,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) ZaraCyan else TextPrimary,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { viewModel.updateCodePrompt(it) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Describe what to build", color = TextSecondary) },
                    placeholder = { Text("Example: responsive login page with glass card", color = TextMuted) },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZaraCyan,
                        unfocusedBorderColor = GlassBorder,
                        focusedContainerColor = GlassSurface,
                        unfocusedContainerColor = GlassSurface,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { viewModel.generateCode() },
                    enabled = !isGenerating && prompt.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZaraCyan,
                        contentColor = ObsidianBg
                    )
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = ObsidianBg,
                            strokeWidth = 2.dp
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
                        Text("Generate ${selectedLanguage.label} Code", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                val isError = statusMessage!!.startsWith("Error", ignoreCase = true) ||
                    statusMessage!!.startsWith("Failed", ignoreCase = true)
                Text(
                    text = statusMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) StatusOffline else StatusOnline,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            if (generatedCode.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedLanguage.label} Output",
                            style = MaterialTheme.typography.titleMedium,
                            color = ZaraCyan
                        )
                        Row {
                            IconButton(onClick = {
                                val copied = PhoneAutomationManager.copyToClipboard(
                                    context,
                                    "Zara Code",
                                    generatedCode
                                )
                                viewModel.setCodeStatus(
                                    if (copied) "Copied code to clipboard." else "Failed to copy code."
                                )
                            }) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = {
                                val result = PhoneAutomationManager.saveCodeToDownloads(
                                    context,
                                    selectedLanguage,
                                    generatedCode
                                )
                                result.onSuccess { path ->
                                    viewModel.setCodeStatus("Saved to $path")
                                }.onFailure { err ->
                                    viewModel.setCodeStatus("Failed to save: ${err.localizedMessage}")
                                }
                            }) {
                                Icon(
                                    imageVector = Icons.Rounded.Save,
                                    contentDescription = "Save",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = {
                                val result = PhoneAutomationManager.openInAcode(
                                    context,
                                    selectedLanguage,
                                    generatedCode
                                )
                                result.onSuccess { msg ->
                                    viewModel.setCodeStatus(msg)
                                }.onFailure { err ->
                                    viewModel.setCodeStatus("Failed to open editor: ${err.localizedMessage}")
                                }
                            }) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInNew,
                                    contentDescription = "Open in Acode",
                                    tint = ZaraCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        Text(
                            text = generatedCode,
                            modifier = Modifier
                                .padding(12.dp)
                                .horizontalScroll(rememberScrollState()),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = TextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
