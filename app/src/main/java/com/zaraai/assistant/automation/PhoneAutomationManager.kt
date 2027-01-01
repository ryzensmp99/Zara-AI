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

        // YouTube search / play intents
        val ytRegex = Regex("(?:play|search(?: for)?)\\s+(.+?)\\s+(?:on|in)\\s+youtube", RegexOption.IGNORE_CASE)
        ytRegex.find(input)?.let { match ->
            val query = match.groupValues[1].trim()
            if (query.isNotEmpty()) {
                val ok = searchYouTube(context, query)
                return AutomationOutcome.Completed(
                    if (ok) "Searching YouTube for $query." else "Could not launch YouTube."
                )
            }
        }

        // Smart open app commands
        if (lower.startsWith("open ") || lower.endsWith(" kholo")) {
            val appName = if (lower.startsWith("open ")) {
                input.substring(5).trim()
            } else {
                input.substring(0, input.length - 6).trim()
            }
            if (appName.equals("code mode", ignoreCase = true)) {
                return AutomationOutcome.OpenCodeMode("", CodeLanguage.KOTLIN)
            }
            if (appName.isNotEmpty()) {
                val launched = openApp(context, appName)
                return AutomationOutcome.Completed(
                    if (launched) "Opening $appName." else "I could not find $appName installed on your device."
                )
            }
        }

        // Quick switch to Code Mode
        if (lower.startsWith("write python") || lower.startsWith("generate python")) {
            return AutomationOutcome.OpenCodeMode(input, CodeLanguage.PYTHON)
        }
        if (lower.startsWith("write html") || lower.startsWith("generate html")) {
            return AutomationOutcome.OpenCodeMode(input, CodeLanguage.HTML)
        }
        if (lower.startsWith("write kotlin") || lower.startsWith("generate kotlin")) {
            return AutomationOutcome.OpenCodeMode(input, CodeLanguage.KOTLIN)
        }
        if (lower.startsWith("write java") || lower.startsWith("generate java")) {
            return AutomationOutcome.OpenCodeMode(input, CodeLanguage.JAVA)
        }

        return AutomationOutcome.NotHandled
    }

    fun readScreen(context: Context): AutomationOutcome {
        val service = ZaraAccessibilityService.instance
            ?: return AutomationOutcome.Completed(
                "Please enable Zara AI Screen Assistant in Settings under Accessibility first."
            )
        val text = service.readScreenText()
        if (text.isBlank()) {
            return AutomationOutcome.Completed("No readable text was found on the current screen.")
        }
        return AutomationOutcome.ReadScreenResult(text)
    }

    fun openApp(context: Context, appName: String): Boolean {
        val key = appName.trim().lowercase(Locale.ROOT)
        if (key == "settings" || key == "setting") {
            return try {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true
            } catch (_: Exception) {
                false
            }
        }

        val pm = context.packageManager
        knownPackages.entries.firstOrNull { key.contains(it.key) }?.value?.forEach { pkg ->
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return true
            }
        }

        // Search all installed launcher apps dynamically
        return try {
            val queryIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(queryIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(queryIntent, 0)
            }
            val matched = apps.firstOrNull { info ->
                val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
                label == key || label.contains(key)
            }
            if (matched != null) {
                val pkg = matched.activityInfo.packageName
                val launch = pm.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launch)
                    return true
                }
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    fun searchYouTube(context: Context, query: String): Boolean {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val ytIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=$encoded")
            ).apply {
                setPackage("com.google.android.youtube")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (ytIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(ytIntent)
            } else {
                val browserIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/results?search_query=$encoded")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(browserIntent)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun saveCodeToStorage(
        context: Context,
        baseName: String,
        code: String,
        language: CodeLanguage
    ): Result<Uri> {
        val cleanName = baseName.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "zara_snippet" }
        val fileName = "${cleanName}.${language.extension}"

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, language.mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ZaraAI")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(Exception("Could not create file in Downloads/ZaraAI."))
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(code.toByteArray(Charsets.UTF_8))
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
                FileOutputStream(file).use { out ->
                    out.write(code.toByteArray(Charsets.UTF_8))
                }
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

    fun openInAcode(context: Context, code: String, language: CodeLanguage): Result<String> {
        return try {
            val cacheDir = File(context.cacheDir, "code")
            if (!cacheDir.exists()) cacheDir.mkdirs()
            val file = File(cacheDir, "zara_generated.${language.extension}")
            FileOutputStream(file).use { it.write(code.toByteArray(Charsets.UTF_8)) }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val acodePkg = knownPackages["acode"]?.firstOrNull { pkg ->
                context.packageManager.getLaunchIntentForPackage(pkg) != null
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "text/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (acodePkg != null) {
                    setPackage(acodePkg)
                }
            }
            val target = if (acodePkg != null) intent else Intent.createChooser(intent, "Open code with")
            target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(target)
            Result.success(if (acodePkg != null) "Opened in Acode." else "Acode not installed. Opened chooser.")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
