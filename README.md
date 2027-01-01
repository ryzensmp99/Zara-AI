# Zara AI

Futuristic Android AI Assistant built with Kotlin, Jetpack Compose, Material 3 glassmorphism UI, Google Gemini API (Flash + Live real-time voice), Android TTS fallback, Accessibility phone automation, Room local memory, and a dedicated Code Mode with Acode integration.

- Package: `com.zaraai.assistant`
- Min SDK: `26` | Compile/Target SDK: `34`
- Build System: Gradle Wrapper + GitHub Actions (`.github/workflows/build.yml`)
- Creator Credit: Musarof Hussain

## Features
- Premium dark glassmorphism UI with animated 3D-style Voice Orb.
- Real-time voice calling mode via Gemini Live WebSocket API and Android SpeechRecognizer + TTS fallback.
- Multilingual persona (English, Hindi, Hinglish, Bengali) with selectable modes: Friendly, Companion, Professional, Developer.
- Encrypted API key storage (`EncryptedSharedPreferences`) with Test Connection.
- Accessibility Service screen reading, UI element clicking, scrolling, and global navigation actions.
- Smart app launcher and YouTube search intents.
- Dedicated Code Mode (HTML, Python, Kotlin, Java) with one-tap copy, save to `Downloads/ZaraAI`, and Open in Acode.
- Room database storing chat threads, messages, and user memory.
- Live permissions checklist in Settings.

## Building with GitHub Actions
Push to `main` or `master` (or trigger `workflow_dispatch`) to build `ZaraAI-Debug-APK`.

### Uploading via GitHub API
When uploading or updating files (especially `.github/workflows/build.yml`):
1. Issue a `GET` request first to fetch the existing file `sha` before calling `PUT`.
2. Match the exact authenticated `owner/repo` path to avoid HTTP 404 errors.
3. Ensure the GitHub token has both `repo` and `workflow` scopes.
