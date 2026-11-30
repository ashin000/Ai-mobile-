# Project AURA

An offline, native Android home screen built with Kotlin and Jetpack Compose. A single animated core sits at the center of a black screen. Tap the core to reveal your five-app orbit. Tap the center again to ask a question. Long-press for launcher settings. Android 8.0 or later is required.

## Install

Download **Project-AURA-preview.apk** from the newest preview under **Releases**. To download the same build through Actions, open the **Actions** tab, select a successful **Build and test AURA** run, and download **Project-AURA-preview** from Artifacts. Extract the ZIP and open the APK on your Android phone. If prompted, allow installation from the app you used to open it. Alternatively, enable USB debugging and run `adb install -r Project-AURA-preview.apk`. The published preview disables debugging. Each hosted run uses a new signing key. If Android rejects an update, switch back to your usual Home app and uninstall the previous AURA preview before installing. This clears AURA settings and saved keys. For repeated upgrades, build locally with the same debug key.

Before Android Studio sync or a command-line build, run `python3 scripts/prepare_voice.py` (Python 3.12+). This downloads and verifies the pinned whisper.cpp source and multilingual tiny model. Install NDK 27.2.12479018 and CMake 3.22.1. For Android Studio, open this repository, install SDK Platform 35 and Build Tools 34.0.0, choose JDK 17 and run the app module. From a terminal run `./gradlew assembleDebug` (Windows: `gradlew.bat assembleDebug`). The APK is under `app/build/outputs/apk/debug/`. The first build requires internet access.

## Ask a question

Tap the core twice → **API keys**. Enter each personal key on your own phone and press its Save button. OpenRouter provides answers through its free-model router. Sarvam reads replies using the Shubh voice. Save only OpenRouter for text replies. You can replace or remove either key here.

Choose **தமிழ்**, **Tanglish**, or **English**. Tanglish shows conversational Tamil in Latin letters and keeps familiar English words. For playback, AURA asks for the same wording with Tamil words in Tamil script and sends it to the Tamil voice. Your selection is remembered. Tap **Speak** and ask your question, or type it and tap **Ask**. Voice input runs through bundled multilingual whisper.cpp on this device. OpenRouter receives the question and Sarvam receives the reply text when configured. The phone stores encrypted keys using Android Keystore. Source code, CI and downloadable APKs require no provider credentials.

## Choose AURA as Home

Open Project AURA from your existing launcher. Hold the core and choose **Set AURA as default**. Confirm Android's Home role prompt, or select Project AURA in Home app settings. Press Home. You can explore AURA before changing your default.

## Return to your original launcher

1. Hold the core and choose **Disable AURA Launcher**.
2. Select **Choose home app**. On the system screen, select your original launcher (for example, **One UI Home** on Samsung).
3. Press Home to verify your choice. AURA stays installed for later use.

**Switch Home Launcher** opens the same system settings directly. **Reset launcher preference** opens AURA’s App info, where some devices offer **Open by default → Clear defaults**. If the button is absent, select a different Home app. Android owns the choice and requires user interaction.

You can also swipe down from the top to reveal system controls, open Android Settings, and search for **Home app** or **Default apps**. On some devices you need a second swipe to open Quick Settings. If Android shows only AURA, install or re-enable another home app in Android settings before switching.

## Core and permissions

Long-press the ring to change its color, size and speed. Appearance is saved locally.

## Favorite app orbit

The first tap shows a single **+**. Choose an installed app, then use **+** again until there are five favorites. Tap an app to launch it. Hold a favorite to replace or remove it. Back collapses the orbit. The rings follow your core color.

## Hands-free commands

On an unlocked phone, open Settings inside AURA, enable **AURA voice actions** in Android Accessibility, return and tap **Start hands-free**. Grant microphone access. Contacts access is used for named messages. Install a local English Android TTS voice for readback. The session shows a microphone notification with a Stop action. You can also stop it from AURA settings. Restart it from the app after a reboot. Listening uses battery.

Say **Hey AURA, open Camera**, **Hey AURA, start a 5 minute timer**, or **Hey AURA, send Good morning to Arun on WhatsApp**. The small offline model translates speech to English for commands and can mishear names or change wording. Listen to the readback. For messages say **confirm** or **cancel**. AURA requires a single matching phone number, an unlocked device, and an exact match for the visible WhatsApp chat name and draft before pressing Send. WhatsApp UI changes may prevent sending. A successful button press does not prove delivery. Delivery requires connectivity. AURA does not support arbitrary tasks in every app.

Navigation commands include **go back**, **go home**, **open recent apps**, and **show notifications**. To operate inside an app, enable **Cross-app screen controls** in AURA settings. Say **Hey AURA, tap Search**, then **confirm**, or **Hey AURA, scroll down**. AURA needs a unique accessible control on the visible unlocked screen. Apps with custom-drawn or unlabeled controls can limit these actions.

With **Flexible command phrasing** enabled, AURA sends the transcript of an unrecognized command to OpenRouter to map it to one supported action. It reads back that action and waits for voice confirmation. Standard commands continue to work offline.

The separate Ask screen still uses OpenRouter and Sarvam for general questions and responses.

## Project and tests

The app module separates launcher intents and lifecycle, Compose UI, animation, settings, navigation and ViewModel state. Animation preference survives relaunch. Home status is checked on resume. Unsupported settings activities fall back to default-app settings, then general settings and finally visible manual instructions.

Run `./gradlew connectedDebugAndroidTest` on a disposable English AOSP emulator with its stock launcher selected. The device test selects AURA through the Android Home role prompt, long-presses the core, cancels Disable, confirms Disable, chooses the stock launcher through Android Settings, and verifies Home returns there. It restores the original component in a finally block. CI runs this test before publishing the preview APK. OEM settings screens vary, so repeat the three-step recovery flow on your target device.
