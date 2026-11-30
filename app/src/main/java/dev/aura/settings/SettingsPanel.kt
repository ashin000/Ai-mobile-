package dev.aura.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.aura.launcher.HomeControl
import dev.aura.state.CoreMode
import dev.aura.ui.Ice
import dev.aura.ui.Muted

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(26.dp))
    Text(title.uppercase(), color = Ice, fontSize = 12.sp, letterSpacing = 2.sp, fontFamily = FontFamily.Monospace)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Action(title: String, color: Color = Color.White, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = click)
        .heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = color)
        Text("›", color = Muted, fontSize = 24.sp)
    }
    HorizontalDivider(color = Color(0xFF233036))
}

@Composable
fun SettingsPanel(default: Boolean, motion: Boolean, setMotion: (Boolean) -> Unit,
                  ringChange: (dev.aura.animation.Ring) -> Unit, preview: (CoreMode) -> Unit, controls: HomeControl, keys: () -> Unit, close: () -> Unit) {
    var dialog by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()
        .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
        TextButton(onClick = close) { Text("‹   Back to core") }
        Text("AURA settings", fontSize = 32.sp, color = Color.White)
        Text(if (default) "Current home app: AURA" else "AURA is available as a home app", color = Muted)
        Section("Home launcher")
        Action("Disable AURA Launcher", Color(0xFFFFAC94)) { dialog = "disable" }
        Action("Switch Home Launcher") { message = controls.switchHome() }
        if (!default) Action("Set AURA as default") { message = controls.requestDefault() }
        Action("Reset launcher preference") { dialog = "reset" }
        Spacer(Modifier.height(10.dp))
        Text(HomeControl.manual, color = Muted)
        if (message.isNotEmpty()) Text(message, Modifier.padding(top = 8.dp).semantics {
            liveRegion = LiveRegionMode.Polite
        }, color = Ice)
        Section("Hands-free assistant")
        dev.aura.voice.HandsFreeControls()
        Section("Animation")
        val ring = dev.aura.animation.LocalRing.current
        dev.aura.animation.AuraCore(CoreMode.Idle, motion)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            dev.aura.animation.RingColor.entries.forEach { color ->
                FilterChip(ring.color == color, { ringChange(ring.copy(color = color)) }, { Text(color.name) })
            }
        }
        Text("Ring size")
        Slider(ring.scale, { ringChange(ring.copy(scale = it)) }, valueRange = .65f..1.2f)
        Text("Rotation speed")
        Slider(ring.speed, { ringChange(ring.copy(speed = it)) }, valueRange = .5f..2f)
        Row(Modifier.fillMaxWidth().toggleable(value = motion, role = Role.Switch, onValueChange = setMotion)
            .heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Animate core", Modifier.weight(1f), color = Color.White)
            Switch(motion, onCheckedChange = null)
        }
        Action("Preview core states") { dialog = "preview" }
        Section("About AURA")
        Text("Project AURA · 0.4.0", color = Color.White)
        Text("An offline Android home screen. Tap the core for favorite apps. Tap it again to ask a question. Hold it for settings.", color = Muted)
        Section("AI integration")
        Action("API keys", click = keys)
        Text("OpenRouter answers questions. Sarvam reads replies aloud.", color = Muted)
        Section("Permissions")
        Text("The home screen works offline. Questions and spoken replies use the internet. Speech recognition and hands-free commands run on this device.", color = Muted)
        Spacer(Modifier.height(28.dp))
    }
    if (dialog == "preview") AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("Preview a state") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            CoreMode.entries.forEach { mode -> Action(mode.name) { dialog = ""; preview(mode) } }
        } }, confirmButton = { TextButton(onClick = { dialog = "" }) { Text("Close") } })
    if (dialog == "disable" || dialog == "reset") {
        val disable = dialog == "disable"
        AlertDialog(onDismissRequest = { dialog = "" },
            title = { Text(if (disable) "Disable AURA Launcher?" else "Reset launcher preference?") },
            text = { Text(if (disable) "Select your normal launcher on the next Android screen. Press Home to return to it. AURA stays installed. You can cancel without changing your home app."
                else "Android manages launcher defaults. In App info, choose Open by default and Clear defaults if offered. On newer devices, use Switch Home Launcher to select a replacement.") },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancel") } },
            confirmButton = { TextButton(onClick = {
                dialog = ""
                message = if (disable) controls.switchHome() else controls.reset()
            }) { Text(if (disable) "Choose home app" else "Open app info") } })
    }
}
