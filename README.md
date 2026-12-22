# JARVIS AI — AYU CIPHER

A native Android personal AI voice assistant powered exclusively by **Google Gemini** and the **Gemini Live API**, built with Kotlin, Jetpack Compose, Material 3, Room, Android Keystore, and legitimate Android control APIs.

**Developer:** AYU CIPHER  
**Brand:** MADE BY AYU  
**AI Engine:** Google Gemini  
**YouTube:** https://www.youtube.com/@Ayucipher  
**Instagram:** https://www.instagram.com/ayu_cipher/  
**Telegram:** https://t.me/ayu_cipher  

> All social links are centralized in `app/src/main/java/com/example/core/AppConfig.kt`.

---

## Key Features

- **Google Gemini Exclusively (BYOK):** Users enter their own Google Gemini API key on first launch. The key is validated against Gemini's live `/v1beta/models` endpoint and encrypted locally using **Android Keystore (AES-256-GCM)**.
- **Gemini Live Real-Time Voice:** Bidirectional WebSocket (`BidiGenerateContent`) streaming 16 kHz PCM microphone input and 24 kHz PCM voice output with natural interruptions (barge-in) and configurable voices/models.
- **Hindi, English & Hinglish:** Natural conversational responses and speech recognition across English, Hindi, and Hinglish.
- **Customizable Local Wake Word:** Default phrase `"Hello AYU Jarvis"`. Detection runs locally via Android `SpeechRecognizer` without streaming idle background audio to Gemini.
- **Background Listening Service:** Compliant Android `foregroundServiceType="microphone"` Foreground Service with persistent notification and Pause / Resume / Stop actions.
- **Validated Android Phone Control:** Structured Gemini function calling mapped strictly to predefined, allow-listed Android APIs and Intents (apps, YouTube search, battery, time/date, connectivity, media volume, flashlight, system settings, device info, alarms/reminders with confirmation dialog).
- **Optional Privacy-First Accessibility Service:** Used strictly for explicit global navigation commands (`BACK`, `HOME`, `RECENTS`). Does **not** retrieve window text, monitor other apps, or collect passwords.
- **Local Conversation History:** Stored locally on-device with Room SQLite, toggleable and clearable at any time.

---

## Architecture (`app/src/main/java/com/example/`)

- `core/` — `AppConfig`, `SecureKeyStore`, `PreferencesRepository`, `JarvisModels`
- `data/` — `JarvisDatabase`, `ConversationDao`, `ConversationRepository` (Room)
- `ai/` — `GeminiApiClient`, `GeminiLiveClient`, `JarvisToolDeclarations`
- `voice/` — `AudioCaptureManager`, `AudioPlaybackManager`, `TtsManager`
- `wakeword/` — `WakeWordDetector`
- `devicecontrol/` — `DeviceActionExecutor`
- `accessibility/` — `JarvisAccessibilityService`
- `service/` — `JarvisForegroundService`
- `permissions/` — `PermissionHelper`
- `viewmodel/` — `JarvisViewModel`
- `ui/` — Futuristic obsidian/cyan/purple Compose theme, animated Arc-Reactor `JarvisCoreCanvas`, `StartupSplashScreen`, `ApiSetupScreen`, `DashboardScreen`, `ChatScreen`, `SettingsScreen`, adaptive `JarvisApp`

---

## Android Platform Notes & Limitations

- **No Unrestricted Background Mic / Auto-Start on Boot:** Android 14+ requires foreground services with microphone access to be user-initiated with a visible persistent notification.
- **Local Wake-Word Detector:** Uses Android's `SpeechRecognizer` (on-device where supported). Some OEM ROMs aggressively stop background recognition to save battery.
- **Accessibility Service:** Optional and manually enabled by the user in Android Settings. Intentionally sets `canRetrieveWindowContent="false"` for privacy.
- **System Settings:** Certain toggles (such as Wi-Fi or Bluetooth on Android 10+) open the corresponding system settings sheet instead of toggling silently, per Android platform security rules.

---

## Building the APK

### Debug APK (Local / Android Studio)
```bash
./gradlew :app:assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk`

### GitHub Actions CI
Push this repository to GitHub. The workflow in `.github/workflows/android-build.yml` compiles a debug APK, runs unit tests, and uploads `JARVIS-AI-AYU-CIPHER-debug-apk` as a downloadable artifact.

### Release Build Instructions
1. Generate an upload keystore:
   ```bash
   keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
2. Set environment variables `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD`.
3. Build the signed release APK/AAB:
   ```bash
   ./gradlew :app:assembleRelease
   # or for Play Store:
   ./gradlew :app:bundleRelease
   ```
Never commit your keystore file or passwords to GitHub.

---

## Security & Privacy

- No developer API key is embedded in the source code or APK.
- API keys are encrypted locally using Android Keystore and excluded from cloud backups (`backup_rules.xml` & `data_extraction_rules.xml`).
- Never logs API keys or executes arbitrary shell commands.
