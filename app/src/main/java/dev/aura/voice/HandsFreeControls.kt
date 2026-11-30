package dev.aura.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

@Composable
fun HandsFreeControls() {
    val context = LocalContext.current
    val status by HandsFreeService.status.collectAsState()
    val running by HandsFreeService.running.collectAsState()
    var note by remember { mutableStateOf("") }
    fun start() {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            note = "Microphone access is needed for hands-free voice."
            return
        }
        try { context.startForegroundService(Intent(context, HandsFreeService::class.java)); note = "" }
        catch (_: RuntimeException) { note = "Could not start the microphone session." }
    }
    val prefs = remember { context.getSharedPreferences("voice", Context.MODE_PRIVATE) }
    var screenControls by remember { mutableStateOf(prefs.getBoolean("screenControls", false)) }
    Text("Cross-app screen controls")
    Text("Allow AURA to inspect the visible app locally for spoken tap and scroll commands. Taps need voice confirmation.")
    Switch(checked = screenControls, onCheckedChange = {
        prefs.edit().putBoolean("screenControls", it).apply()
        screenControls = it
        dev.aura.accessibility.AuraAccessibilityService.active?.updateScope()
    })
    var interpret by remember { mutableStateOf(prefs.getBoolean("interpret", false)) }
    Text("Flexible command phrasing")
    Text("Send an unrecognized command’s words to OpenRouter for interpretation. AURA reads back the proposed action and waits for confirmation.")
    Switch(checked = interpret, onCheckedChange = {
        prefs.edit().putBoolean("interpret",it).apply()
        interpret = it
    })
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { start() }
    Text("Say “Hey AURA, open Camera”, “Hey AURA, start a 5 minute timer”, or “Hey AURA, send Good morning to Arun on WhatsApp”.")
    Text("Microphone audio stays on this device. Enable voice actions for background app launches and WhatsApp. It checks the visible recipient and message before pressing Send.")
    TextButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        .onFailure { note = "Open Android Settings → Accessibility → AURA voice actions." } }) { Text("Voice actions in Accessibility") }
    TextButton(onClick = {
        if (running) context.stopService(Intent(context,HandsFreeService::class.java))
        else permissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CONTACTS))
    }) { Text(if (running) "Stop hands-free" else "Start hands-free") }
    Text(note.ifBlank { status })
}
