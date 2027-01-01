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

        if (lower.contains("read screen") || lower.contains("what is on my screen") ||
            lower.contains("what's on my screen") || lower.contains("screen padho") ||
            lower.contains("summarize screen")
        ) {
            return readScreen(context)
        }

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

        val codeTriggers = listOf("open code mode", "code mode", "write code for ", "generate code for ")
        if (codeTriggers.any { lower.startsWith(it) || lower == it.trim() }) {
            val detectedLang = when {
                lower.contains("python") -> CodeLanguage.PYTHON
                lower.contains("kotlin") -> CodeLanguage.KOTLIN
                lower.contains("java") -> CodeLanguage.JAVA
                else -> CodeLanguage.HTML
            }
            val cleanedPrompt = input
                .replace(Regex("^(open code mode|code mode|write code for|generate code for)\\s*", RegexOption.IGNORE_CASE), "")
                .trim()
            return AutomationOutcome.CodeModeRequested(
                prompt = cleanedPrompt,
                language = detectedLang
            )
        }

        val ytSearchMatch = Regex(
            "^(?:search youtube for|search on youtube for|youtube search)\\s+(.+)$",
            RegexOption.IGNORE_CASE
        ).find(input)
        if (ytSearchMatch != null) {
            val query = ytSearchMatch.groupValues[1].trim()
            val opened = searchYouTube(context, query)
            return AutomationOutcome.Completed(
                if (opened) "Searching YouTube for $query." else "Could not open YouTube search."
            )
        }

        val playYtMatch = Regex(
            "^play\\s+(.+?)\\s+on\\s+youtube$",
            RegexOption.IGNORE_CASE
        ).find(input)
        if (playYtMatch != null) {
            val query = playYtMatch.groupValues[1].trim()
            val opened = searchYouTube(context, query)
            return AutomationOutcome.Completed(
                if (opened) "Opening YouTube results for $query." else "Could not open YouTube."
            )
        }

        val openPrefixes = listOf("open ", "launch ")
        openPrefixes.firstOrNull { lower.startsWith(it) }?.let { prefix ->
            val appName = input.substring(prefix.length).trim()
            if (appName.isNotEmpty() && !appName.equals("settings", ignoreCase = true)) {
                val opened = openAppByName(context, appName)
                if (opened) {
                    return AutomationOutcome.Completed("Opening $appName.")
                }
            }
        }

        return AutomationOutcome.NotHandled
    }

    fun readScreen(context: Context): AutomationOutcome {
        val service = ZaraAccessibilityService.instance
            ?: return AutomationOutcome.Completed(
                "Enable Zara Accessibility Service in Settings so I can read your screen."
            )
        val content = service.readScreenText().trim()
        if (content.isEmpty()) {
            return AutomationOutcome.Completed("I could not detect readable text on the current screen.")
        }
        return AutomationOutcome.ScreenRead(content)
    }

    fun searchYouTube(context: Context, query: String): Boolean {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage("com.google.android.youtube")
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                true
            } else {
                val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    fun openAppByName(context: Context, appName: String): Boolean {
        val target = appName.trim().lowercase(Locale.ROOT)
        val pm = context.packageManager

        knownPackages.entries.firstOrNull { target.contains(it.key) }?.value?.forEach { pkg ->
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return true
            }
        }

        return try {
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
            val match = apps.firstOrNull { info ->
                val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
                label == target || label.contains(target)
            }
            if (match != null) {
                val launchIntent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    return true
                }
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String): Boolean {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun saveCodeToDownloads(
        context: Context,
        language: CodeLanguage,
        code: String
    ): Result<String> {
        val fileName = "zara_${language.name.lowercase(Locale.ROOT)}_${System.currentTimeMillis()}.${language.extension}"
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, language.mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ZaraAI")
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(IllegalStateException("Unable to create file in Downloads/ZaraAI."))
                resolver.openOutputStream(uri)?.use { stream ->
                    stream.write(code.toByteArray(Charsets.UTF_8))
                } ?: return Result.failure(IllegalStateException("Unable to write file stream."))
                Result.success("Downloads/ZaraAI/$fileName")
            } else {
                @Suppress("DEPRECATION")
                val downloadsDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "ZaraAI"
                )
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                val outFile = File(downloadsDir, fileName)
                FileOutputStream(outFile).use { stream ->
                    stream.write(code.toByteArray(Charsets.UTF_8))
                }
                Result.success(outFile.absolutePath)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openInAcode(
        context: Context,
        language: CodeLanguage,
        code: String
    ): Result<String> {
        return try {
            val cacheDir = File(context.cacheDir, "zara_code").apply { mkdirs() }
            val file = File(cacheDir, "zara_snippet.${language.extension}")
            file.writeText(code, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val acodePackages = listOf("com.foxdebug.acodefree", "com.foxdebug.acode")
            val pm = context.packageManager
            val installedAcode = acodePackages.firstOrNull { pkg ->
                pm.getLaunchIntentForPackage(pkg) != null
            }

            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, language.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                if (installedAcode != null) setPackage(installedAcode)
            }
            if (viewIntent.resolveActivity(pm) != null) {
                context.startActivity(viewIntent)
                return Result.success(
                    if (installedAcode != null) "Opened in Acode." else "Opened code viewer."
                )
            }

            val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "text/plain")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(fallbackIntent, "Open code with"))
            Result.success("Opened chooser.")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
