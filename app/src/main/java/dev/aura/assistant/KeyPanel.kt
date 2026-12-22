package dev.aura.assistant

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun KeyPanel(keys: DeviceKeys, back: () -> Unit) {
    val activity = LocalContext.current as? Activity
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp)) {
        TextButton(onClick = back) { Text("‹  Back") }
        Text("API keys", style = MaterialTheme.typography.headlineLarge)
        Text("Stored encrypted on this phone. OpenRouter receives your question. Read aloud uses installed offline voices.")
        var code by remember { mutableStateOf("") }
        var paired by remember { mutableStateOf(keys.hasPairing()) }
        var failed by remember { mutableStateOf(false) }
        Spacer(Modifier.height(20.dp))
        Text(if (paired) "PC companion · code saved" else "PC companion")
        Text("Paste the private code from your laptop. Pair again each time the companion starts.")
        OutlinedTextField(code, { code = it; failed = false }, singleLine = true,
            modifier = Modifier.fillMaxWidth(), label = { Text("PC pairing code") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        Row {
            TextButton(enabled = code.isNotBlank(), onClick = {
                failed = runCatching { keys.savePairing(code); paired = true; code = "" }.isFailure
            }) { Text("Save PC code") }
            if (paired) TextButton(onClick = {
                keys.unpair(); paired = false; code = ""; failed = false
            }) { Text("Disconnect") }
        }
        if (failed) Text("Check the complete code and try again.")
        var legacy by remember { mutableStateOf(keys.has(Provider.Speech)) }
        if (legacy) TextButton(onClick = { keys.remove(Provider.Speech); legacy = false }) {
            Text("Remove unused Sarvam key")
        }
        listOf(Provider.Router).forEach { provider ->
            var value by remember { mutableStateOf("") }
            var saved by remember { mutableStateOf(keys.has(provider)) }
            var error by remember { mutableStateOf(false) }
            Spacer(Modifier.height(20.dp))
            Text(provider.label + if (saved) " · configured" else " · not configured")
            OutlinedTextField(value, { value = it; error = false }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                label = { Text(if (saved) "Replacement key" else "API key") }, visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            Row {
                TextButton(enabled = value.isNotBlank(), onClick = {
                    error = runCatching { keys.save(provider, value); saved = true; value = "" }.isFailure
                }) { Text("Save " + provider.label) }
                if (saved) TextButton(onClick = { keys.remove(provider); saved = false; value = "" }) { Text("Remove") }
            }
            if (error) Text("Could not save this key on your device.")
        }
    }
}
