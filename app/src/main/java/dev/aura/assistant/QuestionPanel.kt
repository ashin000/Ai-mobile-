package dev.aura.assistant

import android.content.Context
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.MediaDataSource
import android.media.MediaPlayer
import android.speech.RecognizerIntent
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
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private suspend fun play(bytes: ByteArray) {
    val player = MediaPlayer()
    try {
        suspendCancellableCoroutine<Unit> { done ->
            player.setDataSource(object : MediaDataSource() {
                override fun getSize() = bytes.size.toLong()
                override fun close() = Unit
                override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
                    if (size == 0) return 0
                    if (position !in 0L until bytes.size.toLong()) return -1
                    val start = position.toInt()
                    val length = minOf(size, bytes.size - start)
                    bytes.copyInto(buffer, offset, start, start + length)
                    return length
                }
            })
            player.setOnPreparedListener { if (done.isActive) it.start() }
            player.setOnCompletionListener { if (done.isActive) done.resume(Unit) }
            player.setOnErrorListener { _, _, _ ->
                if (done.isActive) done.resumeWithException(ProviderError("Audio playback failed. You can still read the reply."))
                true
            }
            player.prepareAsync()
        }
    } finally { player.release() }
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
    var usePC by rememberSaveable { mutableStateOf(paired) }
    val pc = paired && usePC
    val ready = pc || router
    val speech = !pc && keys.has(Provider.Speech)
    var question by rememberSaveable(pc) { mutableStateOf("") }
    var answer by rememberSaveable(pc) { mutableStateOf("") }
    var speechText by rememberSaveable(pc) { mutableStateOf("") }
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
                        if (pc) return@withContext askPC(keys, text.take(1500), answerLanguage)
                        val key = keys.read(Provider.Router) ?: throw ProviderError("Add your OpenRouter key first.")
                        service.answer(key, text.take(1500), answerLanguage)
                    }
                    answer = reply.display
                    speechText = reply.speech
                }
                if (speech) {
                    mode = CoreMode.Speaking
                    val audio = withContext(Dispatchers.IO) {
                        val key = keys.read(Provider.Speech) ?: throw ProviderError("Add your Sarvam key for speech.")
                        service.speak(key, speechText, answerLanguage)
                    }
                    play(audio)
                }
                mode = CoreMode.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mode = CoreMode.Error
                message = (e as? ProviderError)?.message ?: if (answer.isBlank())
                    "Could not get an answer. Check your connection and API keys." else
                    "Could not play the reply. Check your connection and Sarvam key."
            }
        }
    }

    val context = LocalContext.current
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
            TextButton(onClick = configure) { Text("API keys") }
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
        if (paired) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !pc, enabled = !busy, onClick = { usePC = false; message = "" },
                    label = { Text("OpenRouter") })
                FilterChip(selected = pc, enabled = !busy, onClick = { usePC = true; message = "" },
                    label = { Text("My PC") })
            }
        } else Text("Connect your laptop in API keys for shared memory and PC controls.")
        if (pc) Text("Sent to your PC only · text replies. Try “remember I prefer Tamil”, “memory”, “forget 1” or “open calculator”.")
        if (!pc && !router) Text("Open API keys and save your OpenRouter key to ask a question.")
        if (!pc && !speech) Text("Add a Sarvam key for spoken replies.")
        OutlinedTextField(question, { question = it.take(1500) }, modifier = Modifier.fillMaxWidth(),
            enabled = !busy, label = { Text("Your question") }, maxLines = 4)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = ready && !busy && !handsFree, onClick = {
                permission.launch(android.Manifest.permission.RECORD_AUDIO)
            }) { Text("Speak") }
            if (busy) TextButton(onClick = { stop(); message = "Stopped." }) { Text("Stop") }
            else TextButton(enabled = ready && question.isNotBlank(), onClick = { submit(question) }) { Text("Ask") }
        }
        if (busy) Text(when (mode) { CoreMode.Listening -> "Listening locally…"; CoreMode.Processing -> if (pc) "Waiting for PC…" else "Waiting for OpenRouter…"; else -> "Sarvam voice…" })
        if (message.isNotBlank()) Text(message)
        if (answer.isNotBlank()) {
            Text(answer, Modifier.padding(vertical = 12.dp))
            if (speech && !busy) TextButton(onClick = { submit(answer, replay = true) }) { Text("Read aloud") }
        }
    }
}
