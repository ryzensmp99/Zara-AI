# Zara AI

Ultra-futuristic Android AI Assistant with a JARVIS cyber-glass HUD, multi-layered holographic arc-reactor energy core, real-time animated audio waveform equalizer, and neural voice streaming from your self-hosted server.

- Package: `com.zaraai.assistant`
- Min SDK: `26` | Compile/Target SDK: `34`
- Build System: Gradle Wrapper + GitHub Actions (`.github/workflows/build.yml`)
- Output Artifact: Signed Release APK (`ZaraAI.apk`)

## Features
- Multi-layered holographic energy core with counter-rotating neon cyan and electric-blue rings, segmented arc-reactor ticks, pulsing inner core, and orbiting glowing particles.
- Smooth real-time animated audio waveform equalizer below the core orb reacting during Listening, Thinking, and Speaking states.
- Deep obsidian-black background with subtle radial cyan/blue ambient glow and faint sci-fi coordinate grid lines.
- Glowing geometric "Z" logo, "ZARA AI" header, and pulsing green "ONLINE" status pill.
- Dark frosted glass chat bubbles with thin glowing neon borders (cyan for Zara, violet for User), animated "Thinking..." indicator, Stop button while speaking, and Replay button on each Zara message.
- Floating neon-bordered glass pill input bar with glowing microphone and send controls.
- Clean glassmorphic Settings:
  - Zara Server URL (default: `https://8000-agrirududv7df77ob4yf6i3434.instabox.tech`, trailing slash removed automatically) + Test Connection
  - Voice Selector: Female Hindi/Hinglish (`hi-IN-SwaraNeural`), Male Hindi/Hinglish (`hi-IN-MadhurNeural`), Female Bengali (`bn-IN-TanishaaNeural`)
  - Auto-Play Voice toggle (ON by default)
  - Device Automation & Accessibility Service controls
  - Clear Chat History
- Zero paid API keys and zero cloud AI SDK references.

## Building Signed Release APK (`ZaraAI.apk`)
Push to `main` or `master` (or trigger `workflow_dispatch`) to run `assembleRelease` and upload strictly `ZaraAI.apk` as the workflow artifact.

Configure these GitHub repository secrets for permanent release signing:
- `KEYSTORE_BASE64`
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

If `KEYSTORE_BASE64` is not set yet, the workflow automatically generates a fallback release keystore using `keytool` so the release build always succeeds and produces a signed `ZaraAI.apk`.
