package com.zaraai.assistant.automation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import com.zaraai.assistant.domain.model.AutomationOutcome
import com.zaraai.assistant.domain.model.CodeLanguage
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.Locale

object PhoneAutomationManager {

    private val knownPackages = mapOf(
        "youtube" to listOf("com.google.android.youtube"),
        "acode" to listOf("com.foxdebug.acodefree", "com.foxdebug.acode"),
        "whatsapp" to listOf("com.whatsapp"),
        "chrome" to listOf("com.android.chrome"),
        "telegram" to listOf("org.telegram.messenger"),
        "instagram" to listOf("com.instagram.android"),
        "gmail" to listOf("com.google.android.gm"),
        "maps" to listOf("com.google.android.apps.maps")
    )

    fun parseAndHandleCommand(context: Context, rawInput: String): AutomationOutcome {
        val input = rawInput.trim()
        val lower = input.lowercase(Locale.ROOT)

        // Screen read commands
        if (lower.contains("read screen") || lower.contains("what is on my screen") ||
            lower.contains("what's on my screen") || lower.contains("screen padho") ||
            lower.contains("summarize screen")
        ) {
            return readScreen(context)
        }

        // Global navigation actions
        if (lower == "go home" || lower == "home screen" || lower == "home jao") {
            val service = ZaraAccessibilityService.instance
                ?: return AutomationOutcome.Completed("Enable Zara Accessibility Service in Settings to navigate Home.")
            service.performHome()
            return AutomationOutcome.Completed("Going to the Home screen.")
        }
        if (lower == "go back" || lower == "back" || lower == "peeche jao") {
            val service = ZaraAccessibilityService.instance
                ?: return AutomationOutcome.Completed("Enable Zara Accessibility Service in Settings to go Back.")
            service.performBack()
            return AutomationOutcome.Completed("Navigating back.")
        }
        if (lower.contains("recent apps") || lower == "recents" || lower == "show recents") {
            val service = ZaraAccessibilityService.instance
                ?: return AutomationOutcome.Completed("Enable Zara Accessibility Service in Settings to open Recents.")
            service.performRecents()
            return AutomationOutcome.Completed("Opening recent apps.")
        }

        // Scroll commands
        if (lower.contains("scroll down") || lower.contains("neeche scroll")) {
            val service = ZaraAccessibilityService.instance
                ?: return AutomationOutcome.Completed("Enable Zara Accessibility Service in Settings to scroll.")
            val ok = service.scrollScreen(forward = true)
            return AutomationOutcome.Completed(if (ok) "Scrolling down." else "Could not scroll this screen.")
        }
        if (lower.contains("scroll up") || lower.contains("upar scroll")) {
            val service = ZaraAccessibilityService.instance
                ?: return AutomationOutcome.Completed("Enable Zara Accessibility Service in Settings to scroll.")
            val ok = service.scrollScreen(forward = false)
            return AutomationOutcome.Completed(if (ok) "Scrolling up." else "Could not scroll up here.")
        }

        // Tap/Click element commands
        val tapPrefixes = listOf("tap ", "click ", "press ")
        tapPrefixes.firstOrNull { lower.startsWith(it) }?.let { prefix ->
            val label = input.substring(prefix.length).trim()
            if (label.isNotEmpty()) {
                val service = ZaraAccessibilityService.instance
                    ?: return AutomationOutcome.Completed("Enable Zara Accessibility Service in Settings to tap screen elements.")
                val ok = service.clickElementByText(label)
                return AutomationOutcome.Completed(
                    if (ok) "Tapped $label." else "I could not find $label on screen."
                )
            }
        }

        // Code Mode voice triggers
        val codeTriggers = listOf("write code", "generate code", "code mode", "open code mode")
        if (codeTriggers.any { lower.contains(it) }) {
            val lang = when {
                lower.contains("python") -> CodeLanguage.PYTHON
                lower.contains("kotlin") -> CodeLanguage.KOTLIN
                lower.contains("java") -> CodeLanguage.JAVA
                else -> CodeLanguage.HTML
            }
            return AutomationOutcome.CodeModeRequested(lang, input)
        }

        // YouTube search / play intents
        val ytPrefixes = listOf("play ", "search youtube for ", "youtube search ")
        ytPrefixes.firstOrNull { lower.startsWith(it) }?.let { prefix ->
            val query = input.substring(prefix.length)
                .replace("on youtube", "", ignoreCase = true)
                .trim()
            if (query.isNotEmpty() && (lower.contains("youtube") || prefix == "play ")) {
                return searchYouTube(context, query)
            }
        }

        // Open app commands
        val openPrefixes = listOf("open ", "launch ", "start ")
        openPrefixes.firstOrNull { lower.startsWith(it) }?.let { prefix ->
            val target = input.substring(prefix.length).trim()
            if (target.isNotEmpty()) {
                if (target.equals("settings", ignoreCase = true)) {
                    return try {
                        context.startActivity(
                            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                        AutomationOutcome.Completed("Opening Android Settings.")
                    } catch (_: Exception) {
                        AutomationOutcome.Completed("Could not open Settings.")
                    }
                }
                return launchAppByName(context, target)
            }
        }

        return AutomationOutcome.NotHandled
    }

    fun readScreen(context: Context): AutomationOutcome {
        val service = ZaraAccessibilityService.instance
            ?: return AutomationOutcome.Completed(
                "Please enable Zara Accessibility Service in Settings so I can read your screen."
            )
        val screenText = service.readScreenText().trim()
        return if (screenText.isEmpty()) {
            AutomationOutcome.Completed("I could not detect readable text on the current screen.")
        } else {
            AutomationOutcome.ScreenRead(screenText)
        }
    }

    private fun searchYouTube(context: Context, query: String): AutomationOutcome {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
                setPackage("com.google.android.youtube")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                val browserIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/results?search_query=$encoded")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(browserIntent)
            }
            AutomationOutcome.Completed("Searching YouTube for $query.")
        } catch (_: Exception) {
            AutomationOutcome.Completed("Unable to open YouTube right now.")
        }
    }

    private fun launchAppByName(context: Context, appName: String): AutomationOutcome {
        val pm = context.packageManager
        val key = appName.lowercase(Locale.ROOT)

        knownPackages.entries.firstOrNull { key.contains(it.key) }?.value?.forEach { pkg ->
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return AutomationOutcome.Completed("Opening $appName.")
            }
        }

        val mainIntent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val match = apps.firstOrNull {
            val label = it.loadLabel(pm).toString().lowercase(Locale.ROOT)
            label == key || label.contains(key)
        }

        return if (match != null) {
            val intent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                AutomationOutcome.Completed("Opening ${match.loadLabel(pm)}.")
            } else {
                AutomationOutcome.Completed("Found $appName, but could not launch it.")
            }
        } else {
            AutomationOutcome.Completed("I could not find an app named $appName on your phone.")
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun saveCodeToDownloads(context: Context, language: CodeLanguage, code: String): Result<Uri> {
        return try {
            val fileName = "zara_${System.currentTimeMillis()}.${language.extension}"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, language.mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ZaraAI")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(IllegalStateException("Failed to create download entry."))
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(code.toByteArray(Charsets.UTF_8))
                }
                Result.success(uri)
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "ZaraAI"
                )
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, fileName)
                FileOutputStream(file).use { it.write(code.toByteArray(Charsets.UTF_8)) }
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                Result.success(uri)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openInAcode(context: Context, language: CodeLanguage, code: String): Result<String> {
        return try {
            val cacheDir = File(context.cacheDir, "generated_code").apply {
                if (!exists()) mkdirs()
            }
            val file = File(cacheDir, "zara_snippet.${language.extension}")
            FileOutputStream(file).use { it.write(code.toByteArray(Charsets.UTF_8)) }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val acodePackages = listOf("com.foxdebug.acodefree", "com.foxdebug.acode")
            val installedPkg = acodePackages.firstOrNull { pkg ->
                context.packageManager.getLaunchIntentForPackage(pkg) != null
            }

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, language.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                if (installedPkg != null) setPackage(installedPkg)
            }
            context.startActivity(intent)
            Result.success(
                if (installedPkg != null) "Opened in Acode." else "Opened with available code editor."
            )
        } catch (_: Exception) {
            Result.failure(Exception("Acode or a compatible editor is not installed on this device."))
        }
    }
}
