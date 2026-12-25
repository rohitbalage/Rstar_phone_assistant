# Rstar Assistant

An Android digital assistant developed by Rstar Apps. Kotlin, XML/Material 3,
CameraX, MediaPipe, Vosk, Android TextToSpeech and user-supplied LLM API keys.

Package: com.rrbofficial.rstarassistant  
Version: 1.0.0 (version code 100), configured in version.properties.  
Android: API 29–36; compile/target SDK 36; JDK 17; AGP 8.11.2; Kotlin 2.0.21.

## Import and try

1. Extract the entire RstarAssistant directory and open it in Android Studio.
2. Select JDK 17 or newer compatible with Gradle, install Android SDK 36, and sync.
3. Run on a physical Android phone. Open Assistant settings, grant camera, microphone,
   and notification permissions. Try **Test hand gestures** first.
   You can use **Open assistant panel** without selecting a default assistant.
4. In **Configure gesture actions**, choose what each of the seven hand poses does.
   All actions default to None. A score of at least 90% triggers immediately;
   a score of 75–89% needs two consecutive matching frames. No timed hold is required.
   The test screen draws the live hand skeleton and never executes commands.
5. Choose **Set as default assistant**, open Android Default apps and select Rstar Assistant.
6. In Assistant settings, choose Gesture and voice, Gesture only, or Voice only.
   Tap **Enable Hey Rstar** on the home page (or Start Hey Rstar in settings) and explicitly approve the continuous mic notification.
   The first model extraction/load can take time. Say "Hey R star" and pause until the floating panel opens. The wake path activates both camera and voice input when unlocked.
   The system assistant shortcut is the alternative activation path.
7. Configure OpenAI, Claude or Gemini using your own API key and exact model ID.
   Keys are never bundled. Default memory-only keys disappear on process death;
   remember-key mode encrypts with Android Keystore. Provider charges can apply.
8. In the visible assistant panel, ask a question. Recognized local battery charge,
   battery temperature, available RAM/storage and Android version questions are
   answered locally. General questions require a Send tap unless you explicitly enable
   automatic sending. A device snapshot can only be attached in the existing chat
   after reviewing it. TTS uses an installed English offline voice if available.
9. To try lock-screen gestures, enable the separate switch, lock the phone and use
   the system's assistant shortcut or wake phrase while standby remains active.
   Only limited safe gestures are attempted. Android's keyguard handles actual
   authentication. A gesture cannot unlock a secure phone.
10. Stop standby or recording from their persistent notifications at any time.

## Models bundled

| Asset | Source |
|---|---|
| app/src/main/assets/gesture_recognizer.task | Google MediaPipe official Gesture Recognizer, float16 v1: https://storage.googleapis.com/mediapipe-models/gesture_recognizer/gesture_recognizer/float16/1/gesture_recognizer.task |
| app/src/main/assets/vosk-model-small-en-us-0.15.zip | Vosk small English US model 0.15: https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip |

MediaPipe documentation: https://ai.google.dev/edge/mediapipe/solutions/vision/gesture_recognizer  
Vosk models/license list: https://alphacephei.com/vosk/models (small English model: Apache-2.0).
See MODEL_ATTRIBUTION.md and bundled Apache license. Model ZIP is extracted into private
no-backup storage on first use. No network download occurs in the app.
The wake implementation uses constrained Vosk speech recognition with "hey r star"
and "hey are star", not a dedicated hardware/DSP or custom-trained wake-word model.
The phrase detector needs real-device accuracy, power and false-positive testing.

## Feature boundaries

- Recognizes Closed Fist, Open Palm, Pointing Up, Thumb Down, Thumb Up, Victory,
  and I Love You. No gesture is proof of identity. Camera is active only in an
  explicit visible recognition session or gesture test, not continuously in standby.
- Wake standby is user-started, microphone foreground service with a persistent
  notification. No background restart after reboot, force-stop or removal of
  assistant role. Android/OEM power and lock-screen policies may prevent wake
  or camera/microphone access. Screen-off wake cannot be guaranteed.
- Actions: open selected launcher app, YouTube, camera, SMS composer, ringer modes,
  media volume, flashlight on/off, system Wi-Fi/Bluetooth controls, lock phone
  (optional Device Admin, force-lock only), request normal system unlock, and
  explicitly confirmed audio recording (foreground notification, maximum 30 min,
  shared Music/Rstar Assistant). Recording must begin unlocked.
- Android restricts direct Wi-Fi/Bluetooth toggling for normal apps; we open
  appropriate user-controlled panels. DND access may be needed for ringer changes.
- Lock-screen mode is opt-in and does not run general AI queries or expose private
  answers. Opening private apps or recording requires unlocking and retrying.
  The secure camera intent is used when locked. Anyone can mimic the gestures.
- No AccessibilityService, overlay permission, all-package visibility, silent
  SMS sending, hidden recordings, screen capturing, root, or simulated PIN entry.
- The app has no live web search tool; a configured LLM's knowledge and reliability
  depend on its provider/model. No automatic collection of contacts, messages,
  location, or account content. Only explicitly approved sensor/device categories
  may be sent to the provider through the typed chat.
- Rstar owns the in-session Vosk recognizer. The compatibility RecognitionService
  endpoint is not a general third-party speech recognition provider.
- All services and activities use one app process to coordinate exclusive
  microphone access without extra IPC. Settings and mappings use local preferences.
- This is an integrated development source project, not a device-tested release.
  Verify actual assistant role availability, screen-off wake, camera/audio
  permissions, stability, notifications, 16 KB page-size APK packaging, model
  performance, provider access, and Play policy compliance before publishing.
- Set the hosted privacy-policy URL in res/values/strings.xml before Play submission.

## Sources and rights

See MODEL_ATTRIBUTION.md for source links, credits and bundled-model hashes.
The app contains no third-party provider secrets. User-owned API keys and requests
are processed under the respective API provider's terms.
