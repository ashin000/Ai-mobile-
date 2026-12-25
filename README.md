# Project AURA

An offline, native Android home screen built with Kotlin and Jetpack Compose. A single animated core sits at the center of a black screen. Tap the core to reveal your five-app orbit. Tap the center again to ask a question. Long-press for launcher settings. Android 8.0 or later is required.

## Offline first run on Windows

1. Install [Python 3.12 with Tcl/Tk](https://www.python.org/downloads/windows/), [Node.js 24 LTS](https://nodejs.org/) for local note search and [Ollama](https://ollama.com/download/windows) for local AI. No paid API key or npm install is needed.
2. Download the two models once. If you only need memory, shortcuts, files or reminders you can skip Ollama.

```powershell
ollama pull qwen2.5:3b
ollama pull gemma3:4b
ollama list
```

3. Double-click **Start-AURA.cmd** once while online to prepare the Python environment. Close the overlay after setup. Keep this folder and its .venv together on this computer.
4. Double-click **Start-AURA-Offline.cmd**. This path skips package downloads, disables web actions and bypasses external Freefall and MiniSkydive adapters. Press Enter for desktop only. Enter your private Wi-Fi IPv4 address for a phone on the same LAN. Keep the pairing code private.
5. Type **offline status** in the bar. Check for Nova memory, input parser and local model availability. Drag the title to move the bar. Press Enter to submit, × to exit. The offline launcher restricts AURA's routes, not other software on the PC. A browser shortcut can still interact with a connected browser.

### Verify without internet

Disconnect internet while keeping local Wi-Fi if using the phone. Use the following in the bar or in My PC.

| Request | Expected behavior |
|---|---|
| `remember My database lab is on Friday` then `recall database` | Local ranked search returns the saved note with its ID |
| `plan page down then next tab` | Display two parsed actions without moving the cursor or calling AI |
| `do page down then next tab` | Approve each step individually and switch focus to the target within two seconds. Declining stops the remaining steps |
| `inbox` | Offline mode declines the web request |
| `screen explain this window` | With PC approval and Gemma installed, analyze one local frame |

The [bundled source](THIRD_PARTY.md) runs directly. Freefall recognizes local input phrases and filters repeated screen frames. MiniSkydive parses the actions and sends approved input on Windows. NovaPersonalAgent filters and ranks notes in a local Node process. No separate clone of the three apps is required.

The overlay accepts up to four input steps joined by **then**. Use **plan** to preview and **do** to request execution. Unrecognized plans can request screen access for local visual guidance. Model replies are never executed automatically. The screen and keyboard controls operate on the primary display. Check the active window before approving. With phone pairing, allow time for approval and inference. Cancelling the phone request cannot undo a submitted action.

On a 6 GB GPU, model loading may take time and use CPU and system RAM. In regular mode, set AURA_MODEL or AURA_VISION to choose other installed local models. The offline launcher uses the two names above. AURA calls Ollama only at 127.0.0.1 and has no automatic cloud fallback. Local chat includes up to eight relevant or recent notes. Vision requests exclude notes. The Nova filter processes up to 5,000 recent notes. If Node is unavailable, note saves and search report the missing dependency and chat runs without memory.

## More commands

| Try in the overlay or Android My PC | Result |
|---|---|
| `screen explain this error` | One primary-screen snapshot sent to local Ollama |
| `move 600 320`, `click 600 320`, `scroll down` | Primary display input after a two-second delay |
| `key copy`, `key new tab` | Switch focus to the target window during the delay. Also supports select all, undo, next tab, back, find and refresh |
| `write lab.txt Study graphs`, `files`, `read lab.txt`, `rename lab.txt daa.txt` | Create, list, read or rename simple text files inside ~/.aura/files without overwriting |
| `search Python tuples`, `inbox`, `email is:unread` | Regular mode opens Google search or Gmail using your browser session |
| `compose name@example.org Meeting at 4`, `whatsapp 919999999999 Hello` | Regular mode opens a draft for manual review. The destination service receives the draft via URL and it may remain in browser history |
| `remind me in 15 minutes stretch`, `reminders`, `cancel reminder 1` | Persistent PC reminders. Alerts display while the overlay is running, including overdue reminders on restart |
| `today` | Counts of AURA requests by category, including declined attempts. No continuous app or keystroke log |
| `memory`, `remember I study AI`, `forget 1` | Shared notes in the PC database |

**Live** asks before repeatedly capturing your primary screen. It checks every eight seconds after a reply, skipping similar frames until a change or the one-minute refresh. Hide sensitive data first. **Stop live** stops new samples. A pending model request may finish. Screen, file, web and input commands require PC approval within 35 seconds each. No raw shell or arbitrary keyboard sequences. Verify the target before approving. Commands, drafts and file contents can be visible on screen. Notes, reminders and daily counters are local plaintext in ~/.aura/memory.db.

On Android, enable hands-free and say **Hey AURA, computer, open calculator**, then confirm. The PC prefix uses English readback. Phone responses may be audible to others. The laptop relies on the phone for wake-word input. Shared state requires a running, paired PC on the same network.

### Optional external Freefall planner in regular mode

[Freefall](https://github.com/walidboulanouar/freefall) is an independent MIT-licensed Skydive alternative. Windows support is in preview. Install its Python CLI separately following its repository, check `freefall doctor` and confirm local-only providers before use. Set AURA_FREEFALL to the full path of freefall.exe. The command `plan find the Settings button` runs the CLI with `--dry-run`, the local Ollama vision model and local decider. It can capture your screen. Check the Freefall terminal for consent prompts. The Windows CLI path needs device verification. AURA never executes generated plans. Its own input controls work independently.

## Install

Download **Project-AURA-preview.apk** from the newest preview under **Releases**. To download the same build through Actions, open the **Actions** tab, select a successful **Build and test AURA** run, and download **Project-AURA-preview** from Artifacts. Extract the ZIP and open the APK on your Android phone. If prompted, allow installation from the app you used to open it. Alternatively, enable USB debugging and run `adb install -r Project-AURA-preview.apk`. The published preview disables debugging. Each hosted run uses a new signing key. If Android rejects an update, switch back to your usual Home app and uninstall the previous AURA preview before installing. This clears AURA settings and saved keys. For repeated upgrades, build locally with the same debug key.

Before Android Studio sync or a command-line build, run `python3 scripts/prepare_voice.py` (Python 3.12+). This downloads and verifies the pinned whisper.cpp source and multilingual tiny model. Install NDK 27.2.12479018 and CMake 3.22.1. For Android Studio, open this repository, install SDK Platform 35 and Build Tools 34.0.0, choose JDK 17 and run the app module. From a terminal run `./gradlew assembleDebug` (Windows: `gradlew.bat assembleDebug`). The APK is under `app/build/outputs/apk/debug/`. The first build requires internet access.

## Ask a question

In Ask AURA, select one of the three routes.

* **Phone** works without a PC, Wi-Fi or key. Try `remember lab on Friday`, `memory`, `recall lab` or `forget 1`. This encrypted local notebook holds 200 short notes and lists ten at a time. It stays separate from PC memory. Uninstalling the app clears the notebook. This mode does not include a general-purpose language model.
* **My PC** uses the paired laptop over the local network, including when the router has no internet. Use **Offline status** to check the companion.
* **Online** sends the question to OpenRouter's free-model router using your own key. To avoid cloud use in the separate hands-free service, leave Flexible command phrasing off.

Free service capacity and model availability can vary. Use **Read aloud** for on-device playback. Install offline Tamil and English voices through Android TTS settings. No paid voice key is required. Latin-script Tanglish may sound different with an English voice.

Choose **தமிழ்**, **Tanglish**, or **English**. Tanglish shows conversational Tamil in Latin letters and keeps familiar English words. For playback, AURA asks for the same wording with Tamil words in Tamil script and sends it to the Tamil voice. Your selection is remembered. Tap **Speak** and ask your question, or type it and tap **Ask**. Voice input runs through bundled multilingual whisper.cpp on this device. Only online mode sends Ask questions to OpenRouter. The phone stores encrypted keys using Android Keystore. Source code, CI and downloadable APKs require no provider credentials.

## Connect AURA to Windows

AURA can use a private PC companion on your Wi-Fi. The phone and desktop CLI share the same SQLite notes and local Ollama model. Android microphone transcription stays on the phone. **My PC** sends the text to your companion and displays a text reply. It never falls back to a cloud provider. The separate hands-free service continues to handle phone commands.

### First run

For manual setup, install Python 3.12 and Node.js 24 on Windows. Open PowerShell in the repository root.

```powershell
py -3.12 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r companion\requirements.txt
.\.venv\Scripts\python.exe companion\aura.py --ask "remember I prefer Tanglish"
ipconfig
```

For general questions, install [Ollama](https://ollama.com/) on the PC, start it and run `ollama pull qwen2.5:3b`. Set `$env:AURA_MODEL` to choose another installed local model. Memory and launch commands work without Ollama.

Replace the example IP with your Wi-Fi adapter's private IPv4 address.

```powershell
.\.venv\Scripts\python.exe companion\aura.py --offline --overlay 192.168.1.25
```

1. Use a trusted private Wi-Fi network. Allow inbound TCP 8743 only from your phone on that network. Keep this terminal running and never forward the port to the internet.
2. Transfer the full private pairing line securely to your phone. In AURA tap the core twice → **API keys** → **PC pairing code** → **Save PC code**. Clear the clipboard. Saving checks the format. Your first request checks the certificate and token.
3. In **Ask AURA**, select **My PC** and type or speak **memory**. Look for your Tanglish preference. Try **remember my lab is on Friday**, **forget 1**, **open calculator**, **open paint** or **open notepad**. Use English command words. General replies use the selected language, with quality depending on your model.
4. Stop with Ctrl+C to revoke the code. Each restart generates a new TLS certificate and token. Restart before 30 days when the certificate expires. Disconnect in Android to erase the phone's copy.

Explicit notes, reminder entries and daily request counts persist in the companion, in plaintext under `~/.aura/memory.db`. Run memory to list up to 20 recent notes and recall followed by a search term for older notes. Anyone with the active code and network access can read, edit and delete notes and launch the three apps. Do not save secrets. Stop the service and remove that file to clear all notes. Stopping an Android request may leave an already submitted action running.

### Optional external integrations in regular mode

* [MiniSkydive](https://github.com/MiG-NJU/MiniSkydive/tree/main/plugin/skydive-computer-use) (Apache 2.0). Install its Windows MCP server separately. Before starting AURA, set `$env:AURA_SKYDIVE` to the absolute path of `skydive-agent-mcp.exe`. AURA then dispatches the three allowed apps via `computer_open` over stdio. Unset the variable to use Windows directly. The model has no access to shell commands or screen control.
* [NovaPersonalAgent / NearSide](https://github.com/deepnovacore/NovaPersonalAgent) (GPL v3 or later). For a desktop client supporting local stdio MCP servers, configure the following with your actual checkout paths. Approve tool calls individually. This exposes explicit AURA notes to the client and potentially its model provider. It does not copy NearSide's internal memories.

```json
{
  "mcpServers": {
    "aura-memory": {
      "command": "C:/Projects/Ai-mobile-/.venv/Scripts/python.exe",
      "args": ["C:/Projects/Ai-mobile-/companion/aura.py", "--mcp"]
    }
  }
}
```

Test in the client by asking it to call `recall`, then `remember` with a sample note. Ask **memory** on Android to check the result. These optional MCP processes are independent of the bundled offline modules.

Run `.\.venv\Scripts\python.exe -m unittest discover -s companion -v` with the companion stopped to test local memory, TLS, authorization, command restrictions and the MCP server.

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

The Ask screen uses the selected route and offline Android speech playback.

## Project and tests

The app module separates launcher intents and lifecycle, Compose UI, animation, settings, navigation and ViewModel state. Animation preference survives relaunch. Home status is checked on resume. Unsupported settings activities fall back to default-app settings, then general settings and finally visible manual instructions.

Run `./gradlew connectedDebugAndroidTest` on a disposable English AOSP emulator with its stock launcher selected. The device test selects AURA through the Android Home role prompt, long-presses the core, cancels Disable, confirms Disable, chooses the stock launcher through Android Settings, and verifies Home returns there. It restores the original component in a finally block. CI runs this test before publishing the preview APK. OEM settings screens vary, so repeat the three-step recovery flow on your target device.
