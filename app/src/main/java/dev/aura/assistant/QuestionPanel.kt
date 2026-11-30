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
    var question by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }
    var speechText by rememberSaveable { mutableStateOf("") }
    var answerLanguage by rememberSaveable { mutableStateOf(language) }
    var message by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(CoreMode.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    val router = keys.has(Provider.Router)
    val speech = keys.has(Provider.Speech)
    val busy = mode == CoreMode.Processing || mode == CoreMode.Speaking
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

    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        mode = CoreMode.Idle
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && !heard.isNullOrBlank()) submit(heard)
        else message = "No speech received. Try again or type your question."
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
        if (!router) Text("Open API keys and save your OpenRouter key to ask a question.")
        if (!speech) Text("Add a Sarvam key for spoken replies.")
        OutlinedTextField(question, { question = it.take(1500) }, modifier = Modifier.fillMaxWidth(),
            enabled = !busy, label = { Text("Your question") }, maxLines = 4)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = router && !busy, onClick = {
                try {
                    mode = CoreMode.Listening
                    listen.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.locale))
                } catch (_: ActivityNotFoundException) {
                    mode = CoreMode.Error; message = "This phone has no speech input app. Type your question."
                } catch (_: SecurityException) {
                    mode = CoreMode.Error; message = "Voice input is blocked. Type your question."
                }
            }) { Text("Speak") }
            if (busy) TextButton(onClick = { stop(); message = "Stopped." }) { Text("Stop") }
            else TextButton(enabled = router && question.isNotBlank(), onClick = { submit(question) }) { Text("Ask") }
        }
        if (busy) Text(if (mode == CoreMode.Processing) "Waiting for OpenRouter…" else "Sarvam voice…")
        if (message.isNotBlank()) Text(message)
        if (answer.isNotBlank()) {
            Text(answer, Modifier.padding(vertical = 12.dp))
            if (speech && !busy) TextButton(onClick = { submit(answer, replay = true) }) { Text("Read aloud") }
        }
    }
}
