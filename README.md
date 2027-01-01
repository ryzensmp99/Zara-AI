# Zara AI

Futuristic Android AI Assistant built with Kotlin, Jetpack Compose, Material 3 obsidian/midnight glassmorphism UI, and connected exclusively to your self-hosted InstaBox AI Brain + Neural Voice Server.

- Package: `com.zaraai.assistant`
- Min SDK: `26` | Compile/Target SDK: `34`
- Build System: Gradle Wrapper + GitHub Actions (`.github/workflows/build.yml`)
- Creator Credit: Musarof Hussain

## Features
- Obsidian/midnight glassmorphism UI with custom glowing "Z" logo and animated Voice Orb.
- Zero paid API keys and zero cloud AI SDKs.
- Connects exclusively to your self-hosted InstaBox AI Brain + Voice Server:
  - Health check: `GET <SERVER_URL>/` (shows green `Connected` when `status == "online"`).
  - Chat & Voice: `POST <SERVER_URL>/chat` with JSON `{"prompt": "<user_message>", "voice": "<selected_voice>"}`.
  - Automatic neural voice MP3 streaming from `<SERVER_URL><audio_url>` via Android `MediaPlayer`.
- Built-in Neural Voice Selector:
  - Female Hindi/Hinglish: `hi-IN-SwaraNeural` (default)
  - Male Hindi/Hinglish: `hi-IN-MadhurNeural`
  - Female Bengali: `bn-IN-TanishaaNeural`
- Voice input using Android `SpeechRecognizer`.
- Accessibility Service screen reading, UI clicking, scrolling, and global navigation actions.
- Dedicated Code Mode (HTML, Python, Kotlin, Java) with copy, save to `Downloads/ZaraAI`, and Open in Acode.
- Room database storing chat threads, messages, and local memory notes.

## Building with GitHub Actions
Push to `main` or `master` (or trigger `workflow_dispatch`) to build and upload the signed release APK `ZaraAI.apk`.

To sign with your permanent release keystore, add these GitHub repository secrets:
- `KEYSTORE_BASE64`
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

If `KEYSTORE_BASE64` is not set yet, the workflow automatically generates a temporary release keystore with `keytool` so the build still succeeds and outputs a signed `ZaraAI.apk`.
