# Project AURA

An offline, native Android home screen built with Kotlin and Jetpack Compose. A single animated core sits at the center of a black screen. Tap or long-press it for settings. Android 8.0 or later is required.

## Install

Download **Project-AURA-debug.apk** from the newest preview under **Releases**. To download the same build through Actions, open the **Actions** tab, select a successful **Build and test AURA** run, and download **Project-AURA-debug** from Artifacts. Extract the ZIP and open the APK on your Android phone. If prompted, allow installation from the app you used to open it. Alternatively, enable USB debugging and run `adb install -r app-debug.apk`. Each hosted run uses a debug signing key. For repeated upgrades, build locally with the same debug key.

For Android Studio, open this repository, install SDK Platform 35 and Build Tools 34.0.0, choose JDK 17 and run the app module. From a terminal run `./gradlew assembleDebug` (Windows: `gradlew.bat assembleDebug`). The APK is under `app/build/outputs/apk/debug/`. The first build requires internet access.

## Choose AURA as Home

Open Project AURA from your existing launcher. Tap or hold the core and choose **Set AURA as default**. Confirm Android's Home role prompt, or select Project AURA in Home app settings. Press Home. You can explore AURA before changing your default.

## Return to your original launcher

1. Hold or tap the core and choose **Disable AURA Launcher**.
2. Select **Choose home app**. On the system screen, select your original launcher (for example, **One UI Home** on Samsung).
3. Press Home to verify your choice. AURA stays installed for later use.

**Switch Home Launcher** opens the same system settings directly. **Reset launcher preference** opens AURA’s App info, where some devices offer **Open by default → Clear defaults**. If the button is absent, select a different Home app. Android owns the choice and requires user interaction.

You can also swipe down from the top to reveal system controls, open Android Settings, and search for **Home app** or **Default apps**. On some devices you need a second swipe to open Quick Settings. If Android shows only AURA, install or re-enable another home app in Android settings before switching.

## Core and permissions

Settings includes a motion switch and previews for idle, listening, processing, speaking and error. The animation stops when the activity is paused. The initial release contains no AI client, microphone, network permission, background service or app drawer. The abstract accessibility service is reserved for a future opt-in assistive feature and has no manifest registration.

## Project and tests

The app module separates launcher intents and lifecycle, Compose UI, animation, settings, navigation and ViewModel state. Animation preference survives relaunch. Home status is checked on resume. Unsupported settings activities fall back to default-app settings, then general settings and finally visible manual instructions.

Run `./gradlew connectedDebugAndroidTest` on a disposable English AOSP emulator with its stock launcher selected. The device test selects AURA through the Android Home role prompt, long-presses the core, cancels Disable, confirms Disable, chooses the stock launcher through Android Settings, and verifies Home returns there. It restores the original component in a finally block. CI runs this test before publishing the debug APK. OEM settings screens vary, so repeat the three-step recovery flow on your target device.
