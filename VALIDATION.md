# Wake-word and hand-gesture update: validation

## Changes tested
- WakePhraseGate accepts a complete finalized phrase or two consecutive complete
  partial hypotheses. No rigid individual word-confidence threshold.
- Positive aliases are separated from competitor phrases (e.g. Hey rock star,
  Hey Google). Competitors are recognized but not accepted as a wake phrase.
- GestureStabilizer accepts a >=90% frame immediately or two consecutive >=75%
  frames, with a latch until the gesture is released. No 800 ms hold.
- The camera output carries the model's real 21 landmarks and draws the
  standard hand connections. CameraX Preview and ImageAnalysis share a ViewPort;
  coordinate transforms map rotated image coordinates into the camera preview.
- Wake source explicitly activates both camera and voice for unlocked sessions.
- The home screen includes explicit standby start/stop, permission checks and live
  status. The earlier Android Default apps settings fix is retained.

## Passed
- All production Kotlin sources independently compiled using Kotlin 2.0.21,
  Android API 36, actual dependency class JARs, and compile-time ViewBinding/R
  stubs generated from existing XML layout IDs. This checks API usage and types,
  not the final AGP-generated build.
- AAPT2 compiled the complete application resource directory.
- 21 JVM JUnit tests passed (LLM protocol, action policy, wake-phrase gate, gesture
  timing and repeat protection).
- Exploratory offline speech test with the bundled Vosk English model and
  desktop Vosk 0.3.45: four synthetic English voices saying "hey R star",
  and four synthetic non-target utterances ("hello there", "hey google",
  "hey rock star", "this is a test"). With the final competitor grammar,
  three of four target samples triggered; all four tested non-targets did not.
  This is NOT a production accuracy measurement, speaker verification, or
  a real microphone/Android-device test. One of four synthetic target voices
  was missed. False activations and missed wake phrases remain possible.
- Previous bundled model hashes and native dependency versions are unchanged.

## Still required
- Full Gradle assembleDebug on your Android Studio installation. No final APK
  was built in this update's environment.
- Physical device: confirm actual standby permission, same default assistant
  role, native showSession callback, camera landmark alignment (front-camera
  mirror, portrait/landscape), visible camera/microphone privacy indicators,
  fast gesture commands, wake rearming after closing, and screen-off behavior.
- Native wake is Android/OEM dependent; microphone access can be silenced by
  the operating system or competing recording apps. Vosk is an offline ASR
  engine with a constrained phrase grammar, not a custom trained DSP keyword
  detector. Do not advertise guaranteed always-on or biometric voice unlock.
- Use Android Logcat tag RstarWake to trace: Default assistant service ready,
  Standby microphone started, Wake phrase accepted, Assistant session shown.
  No raw microphone recordings or general spoken transcripts are logged.
