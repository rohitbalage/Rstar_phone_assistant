# Complete Rstar Assistant source structure

One package and one application module are retained. No duplicate fragments or alternative source root.

```text
RstarAssistant/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── assets/
│   │   │   │   ├── gesture_recognizer.task
│   │   │   │   └── vosk-model-small-en-us-0.15.zip
│   │   │   ├── java/
│   │   │   │   └── com/
│   │   │   │       └── rrbofficial/
│   │   │   │           └── rstarassistant/
│   │   │   │               ├── action/
│   │   │   │               │   ├── ActionExecutor.kt
│   │   │   │               │   ├── ActionPolicy.kt
│   │   │   │               │   ├── ActionResult.kt
│   │   │   │               │   ├── ActionType.kt
│   │   │   │               │   └── AudioRecordingService.kt
│   │   │   │               ├── assistant/
│   │   │   │               │   ├── AssistantBridge.kt
│   │   │   │               │   ├── AssistantCoordinator.kt
│   │   │   │               │   ├── LockScreenAssistantActivity.kt
│   │   │   │               │   ├── OfflineSpeaker.kt
│   │   │   │               │   ├── RstarRecognitionService.kt
│   │   │   │               │   ├── RstarVoiceInteractionService.kt
│   │   │   │               │   ├── RstarVoiceSession.kt
│   │   │   │               │   └── RstarVoiceSessionService.kt
│   │   │   │               ├── camera/
│   │   │   │               │   └── GestureCameraController.kt
│   │   │   │               ├── data/
│   │   │   │               │   ├── AiCredentialStore.kt
│   │   │   │               │   ├── AssistantPreferences.kt
│   │   │   │               │   ├── GestureBinding.kt
│   │   │   │               │   └── GestureRepository.kt
│   │   │   │               ├── device/
│   │   │   │               │   └── DeviceContextCollector.kt
│   │   │   │               ├── gesture/
│   │   │   │               │   ├── GestureRecognizerEngine.kt
│   │   │   │               │   ├── GestureStabilizer.kt
│   │   │   │               │   └── GestureType.kt
│   │   │   │               ├── hotword/
│   │   │   │               │   ├── HotwordEngine.kt
│   │   │   │               │   └── HotwordListeningService.kt
│   │   │   │               ├── llm/
│   │   │   │               │   ├── LlmGateway.kt
│   │   │   │               │   ├── LlmProvider.kt
│   │   │   │               │   └── ProviderProtocol.kt
│   │   │   │               ├── ui/
│   │   │   │               │   ├── AiChatViewModel.kt
│   │   │   │               │   ├── AiSettingsActivity.kt
│   │   │   │               │   ├── AssistantChatActivity.kt
│   │   │   │               │   ├── AssistantViewModel.kt
│   │   │   │               │   ├── DeviceInfoActivity.kt
│   │   │   │               │   ├── GestureMappingActivity.kt
│   │   │   │               │   ├── GestureMappingAdapter.kt
│   │   │   │               │   ├── GestureTestActivity.kt
│   │   │   │               │   ├── SettingsActivity.kt
│   │   │   │               │   └── UiInsets.kt
│   │   │   │               └── MainActivity.kt
│   │   │   ├── res/
│   │   │   │   ├── drawable/
│   │   │   │   │   └── ic_rstar_gesture.xml
│   │   │   │   ├── layout/
│   │   │   │   │   ├── activity_ai_settings.xml
│   │   │   │   │   ├── activity_assistant_chat.xml
│   │   │   │   │   ├── activity_device_info.xml
│   │   │   │   │   ├── activity_gesture_mapping.xml
│   │   │   │   │   ├── activity_gesture_test.xml
│   │   │   │   │   ├── activity_main.xml
│   │   │   │   │   ├── activity_settings.xml
│   │   │   │   │   ├── item_gesture_mapping.xml
│   │   │   │   │   └── session_assistant.xml
│   │   │   │   ├── values/
│   │   │   │   │   ├── colors.xml
│   │   │   │   │   ├── strings.xml
│   │   │   │   │   └── themes.xml
│   │   │   │   └── xml/
│   │   │   │       ├── device_admin.xml
│   │   │   │       ├── recognition_service.xml
│   │   │   │       └── voice_interaction_service.xml
│   │   │   └── AndroidManifest.xml
│   │   └── test/
│   │       └── java/
│   │           └── com/
│   │               └── rrbofficial/
│   │                   └── rstarassistant/
│   │                       ├── action/
│   │                       │   └── ActionPolicyTest.kt
│   │                       ├── gesture/
│   │                       │   └── GestureStabilizerTest.kt
│   │                       ├── hotword/
│   │                       │   └── WakePhraseMatcherTest.kt
│   │                       └── llm/
│   │                           └── ProviderProtocolTest.kt
│   └── build.gradle.kts
├── gradle/
│   └── wrapper/
│       ├── gradle-wrapper.jar
│       └── gradle-wrapper.properties
├── .gitignore
├── LICENSE-APACHE-2.0.txt
├── MODEL_ATTRIBUTION.md
├── PROJECT_STRUCTURE.md
├── README.md
├── VALIDATION.md
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
├── settings.gradle.kts
└── version.properties
```

Wake standby → wake phrase → visible assistant → gesture or voice → local action / approved AI question → close → standby. Lock-screen authentication remains under Android control.
