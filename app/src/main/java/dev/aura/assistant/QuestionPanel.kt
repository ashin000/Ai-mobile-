package dev.aura.assistant

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.aura.animation.AuraCore
import dev.aura.state.CoreMode
import kotlinx.coroutines.*

private suspend fun readOffline(context: Context, text: String, language: ReplyLanguage) {
    val ready = CompletableDeferred<Int>()
    val engine = TextToSpeech(context.applicationContext) { ready.complete(it) }
    try {
        check(withTimeoutOrNull(12000) { ready.await() } == TextToSpeech.SUCCESS)
        val locale = if (language == ReplyLanguage.English ||
            (language == ReplyLanguage.Tanglish && text.none { it in '஀'..'௿' })) "en" else "ta"
        val voice = engine.voices?.firstOrNull {
            !it.isNetworkConnectionRequired && it.locale.language == locale &&
                "notInstalled" !in it.features.orEmpty()
        } ?: throw ProviderError("Install an offline Android voice for " + locale + " in TTS settings.")
        check(engine.setVoice(voice) == TextToSpeech.SUCCESS)
        val finished = CompletableDeferred<Boolean>()
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { finished.complete(true) }
            override fun onError(id: String?) { finished.complete(false) }
        })
        check(engine.speak(text.take(3900), TextToSpeech.QUEUE_FLUSH, null, "aura") == TextToSpeech.SUCCESS)
        check(withTimeoutOrNull(300000) { finished.await() } == true)
    } finally {
        engine.stop()
        engine.shutdown()
    }
}

@Composable
fun QuestionPanel(keys: DeviceKeys, motion: Boolean, configure: () -> Unit, close: () -> Unit) {
    val service = remember { AnswerService() }
    val scope = rememberCoroutineScope()
    val prefs = LocalContext.current.getSharedPreferences("appearance", Context.MODE_PRIVATE)
    var language by remember { mutableStateOf(ReplyLanguage.entries.firstOrNull {
        it.name == prefs.getString("reply_language", null)
    } ?: ReplyLanguage.Tamil) }
    val router = keys.has(Provider.Router)
    val paired = keys.hasPairing()
    // Never restore a local request into the online input after a pairing change.
    var route by remember(paired) { mutableStateOf(if (paired) "My PC" else "Phone") }
    val pc = route == "My PC"
    val phone = route == "Phone"
    val ready = pc || phone || router
    val context = LocalContext.current
    var question by remember(route) { mutableStateOf("") }
    var answer by remember(route) { mutableStateOf("") }
    var speechText by remember(route) { mutableStateOf("") }
    var answerLanguage by rememberSaveable { mutableStateOf(language) }
    var message by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(CoreMode.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    val busy = mode in listOf(CoreMode.Processing, CoreMode.Speaking, CoreMode.Listening)
    fun stop() {
        job?.cancel()
        mode = CoreMode.Idle
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && job?.isActive == true) {
                stop()
                message = "Stopped."
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); stop() }
    }
    fun submit(text: String, replay: Boolean = false) {
        if (text.isBlank()) return
        stop()
        message = ""
        if (!replay) { question = text.take(1500); answer = ""; speechText = ""; answerLanguage = language }
        job = scope.launch {
            try {
                if (!replay) {
                    mode = CoreMode.Processing
                    val reply = withContext(Dispatchers.IO) {
                        if (phone) return@withContext PhoneNotes.respond(keys, text.take(1500))
                        if (pc) return@withContext askPC(keys, text.take(1500), answerLanguage)
                        val key = keys.read(Provider.Router) ?: throw ProviderError("Add your OpenRouter key first.")
                        service.answer(key, text.take(1500), answerLanguage)
                    }
                    answer = reply.display
                    speechText = reply.speech
                }
                if (replay) {
                    mode = CoreMode.Speaking
                    readOffline(context, speechText, answerLanguage)
                }
                mode = CoreMode.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mode = CoreMode.Error
                message = (e as? ProviderError)?.message ?: if (phone && answer.isBlank())
                    "Could not access this phone’s encrypted notes." else if (answer.isBlank())
                    "Could not get an answer. Check your connection and API keys." else
                    "Could not play the reply. Check offline Android TTS voices."
            }
        }
    }

    val handsFree by dev.aura.voice.HandsFreeService.running.collectAsState()
    fun capture() {
        job = scope.launch {
            mode = CoreMode.Listening
            try {
                val words = withContext(Dispatchers.IO) {
                    dev.aura.voice.OfflineEar(context.applicationContext).use { it.listen(false) }
                }
                mode = CoreMode.Idle
                if (words.isBlank()) message = "No speech heard. Try again." else submit(words)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mode = CoreMode.Error; message = "Offline microphone unavailable. Type your question." }
            catch (_: LinkageError) { mode = CoreMode.Error; message = "Voice engine unavailable on this device." }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) capture() else message = "Allow the microphone or type your question."
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()
        .verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = close) { Text("‹  Home") }
            TextButton(enabled = !busy, onClick = configure) { Text("API keys") }
        }
        Text("Ask AURA", style = MaterialTheme.typography.headlineLarge)
        AuraCore(mode, motion && mode != CoreMode.Idle, Modifier.size(84.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReplyLanguage.entries.forEach { option ->
                FilterChip(language == option, enabled = !busy, onClick = {
                    language = option
                    prefs.edit().putString("reply_language", option.name).apply()
                }, label = { Text(option.label) })
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Phone", "My PC", "Online").forEach { option ->
                FilterChip(selected = route == option, enabled = !busy, onClick = {
                    if (option == "My PC" && !paired) configure()
                    else { route = option; message = "" }
                }, label = { Text(if (option == "My PC" && !paired) "Pair PC" else option) })
            }
        }
        when {
            phone -> Text("Offline notes · Only on this phone. Try “remember lab at 9”, “recall lab” or “forget 1”.")
            pc -> Text("PC memory and local AI · Approve screen and input requests on your PC.")
            !router -> Text("Add your OpenRouter key in API keys to use online chat.")
            else -> Text("Online questions go to OpenRouter’s free router.")
        }
        if (pc || phone) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val options = if (phone) listOf("Memory") else listOf("Offline status", "Memory", "Today", "Reminders", "Files", "Screen")
            options.forEach { action ->
                AssistChip(enabled = !busy, onClick = { submit(action.lowercase(java.util.Locale.ROOT)) }, label = { Text(action) })
            }
        }
        OutlinedTextField(question, { question = it.take(1500) }, modifier = Modifier.fillMaxWidth(),
            enabled = !busy, label = { Text("Your question") }, maxLines = 4)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = ready && !busy && !handsFree, onClick = {
                permission.launch(android.Manifest.permission.RECORD_AUDIO)
            }) { Text("Speak") }
            if (busy) TextButton(onClick = { stop(); message = "Stopped." }) { Text("Stop") }
            else TextButton(enabled = ready && question.isNotBlank(), onClick = { submit(question) }) { Text("Ask") }
        }
        if (busy) Text(when (mode) { CoreMode.Listening -> "Listening locally…"; CoreMode.Processing -> if (pc) "Waiting for PC…" else if (phone) "Reading phone notes…" else "Waiting for OpenRouter…"; else -> "Speaking offline…" })
        if (message.isNotBlank()) Text(message)
        if (answer.isNotBlank()) {
            Text(answer, Modifier.padding(vertical = 12.dp))
            if (!busy) TextButton(onClick = { submit(answer, replay = true) }) { Text("Read aloud") }
        }
    }
}
