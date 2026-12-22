package dev.aura.voice

import android.app.*
import android.content.*
import android.os.IBinder
import android.provider.AlarmClock
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import dev.aura.accessibility.AuraAccessibilityService
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale
import java.util.UUID

class HandsFreeService : Service() {
    companion object {
        val status = MutableStateFlow("Off")
        val running = MutableStateFlow(false)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var engine: TextToSpeech? = null
    private var worker: Job? = null
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") { stopSelf(); return START_NOT_STICKY }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("voice","Hands-free microphone",NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this,0, Intent(this,javaClass).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
        startForeground(31, Notification.Builder(this,"voice").setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("AURA hands-free is on").setContentText("Listening locally for Hey AURA").setOngoing(true)
            .addAction(Notification.Action.Builder(null,"Stop",stop).build()).build())
        if (worker == null) worker = scope.launch {
            running.value = true
            status.value = "Starting local voice…"
            try {
                val ready = CompletableDeferred<Int>()
                val tts = TextToSpeech(applicationContext) { ready.complete(it) }
                engine = tts
                check(withTimeout(15000) { ready.await() } == TextToSpeech.SUCCESS)
                val voice = tts.voices?.filter { !it.isNetworkConnectionRequired && it.locale.language == "en" &&
                    "notInstalled" !in it.features.orEmpty() }?.sortedBy { it.name }?.firstOrNull()
                check(voice != null && tts.setVoice(voice) == TextToSpeech.SUCCESS) { "Install an offline English voice in Android TTS settings." }
                withContext(Dispatchers.IO) {
                    OfflineEar(applicationContext).use { ear ->
                        while (isActive) {
                            status.value = "Say Hey AURA, then a command"
                            val heard = ear.listen(true)
                            val wake = Regex("""^(?:hey|hi|okay|ok)[ ,]+(?:aura|ora|a\.?r\.?a)[.,! ]*(.*)$""",RegexOption.IGNORE_CASE).matchEntire(heard) ?: continue
                            if (locked()) continue
                            val words = wake.groupValues[1].ifBlank { say("Listening."); ear.listen(true) }
                            try {
                                val pc = Regex("""^(?:pc|p c|computer)[, ]+(.+)$""", RegexOption.IGNORE_CASE)
                                    .matchEntire(words.trim())
                                if (pc != null) {
                                    val request = pc.groupValues[1].trim().trimEnd('.', '!')
                                    if (locked()) continue
                                    say("On your computer: $request. Say confirm or cancel.")
                                    if (!ear.listen(true).trim().trimEnd('.', '!').equals("confirm", true) || locked()) {
                                        say("Cancelled.")
                                        continue
                                    }
                                    val result = dev.aura.assistant.askPC(
                                        dev.aura.assistant.DeviceKeys(this@HandsFreeService),
                                        request.take(1500), dev.aura.assistant.ReplyLanguage.English)
                                    if (!locked()) say(result.display.take(240))
                                    continue
                                }
                                val task = resolve(words, ear) ?: continue
                                if (!locked()) execute(task,ear)
                            } catch (e: CancellationException) { throw e }
                            catch (_: Exception) { say("That action could not be completed.") }
                        }
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { status.value = e.message ?: "Voice session stopped." }
            catch (_: LinkageError) { status.value = "Voice engine unavailable for this device." }
            finally { stopSelf() }
        }
        return START_NOT_STICKY
    }
    private suspend fun resolve(words: String, ear: OfflineEar): Command? {
        command(words)?.let { return it }
        if (words.isBlank()) return null
        if (getSharedPreferences("voice", MODE_PRIVATE).getBoolean("interpret",false)) {
            val key = dev.aura.assistant.DeviceKeys(this).read(dev.aura.assistant.Provider.Router)
            if (key == null) { say("Add an OpenRouter key for flexible phrasing."); return null }
            val interpreted = CommandInterpreter().interpret(key, words)
            if (interpreted != null) {
                say("I understood: ${interpreted.first}. Say confirm or cancel.")
                if (ear.listen(true).trim().trimEnd('.', '!').equals("confirm",true)) return interpreted.second
                say("Cancelled.")
                return null
            }
        }
        say("I could not match that request. Try open Camera, tap Search, scroll down, or go home.")
        return null
    }
    private fun locked() = getSystemService(KeyguardManager::class.java).isDeviceLocked

    private suspend fun say(text: String) = withContext(Dispatchers.Main) {
        status.value = text
        val tts = checkNotNull(engine)
        val id = UUID.randomUUID().toString()
        val done = CompletableDeferred<Boolean>()
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) { if (utteranceId == id) done.complete(true) }
            @Deprecated("Platform callback") override fun onError(utteranceId: String?) { if (utteranceId == id) done.complete(false) }
        })
        check(tts.speak(text,TextToSpeech.QUEUE_FLUSH,null,id) == TextToSpeech.SUCCESS)
        check(withTimeout(30000) { done.await() })
        delay(250)
    }
    private suspend fun execute(task: Command, ear: OfflineEar) {
        val access = AuraAccessibilityService.active
        suspend fun launch(intent: Intent) {
            withContext(Dispatchers.Main) {
                check(!locked())
                (access ?: this@HandsFreeService).startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        when (task) {
            is Command.Navigation -> {
                say(task.readback)
                val action = when (task) {
                    Command.Navigation.Back -> android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
                    Command.Navigation.Home -> android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
                    Command.Navigation.Recents -> android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_RECENTS
                    Command.Navigation.Notifications -> android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
                }
                val done = withContext(Dispatchers.Main) { !locked() && access?.performGlobalAction(action) == true }
                if (!done) say("Navigation unavailable. Check AURA voice actions.")
            }
            is Command.Tap, is Command.Scroll -> {
                if (access == null) { say("Enable AURA voice actions first."); return }
                val root = withContext(Dispatchers.Main) { access.currentAppWindow() }
                if (root == null) { say("Enable screen controls and open the app you want to control."); return }
                val window = root.windowId
                val pkg = root.packageName
                val target = if (task is Command.Tap) withContext(Dispatchers.Main) { access.button(root,task.label) } else null
                if (task is Command.Tap) {
                    if (target == null) { say("I could not identify one visible button named ${task.label}."); return }
                    say("Tap ${task.label}. Say confirm or cancel.")
                    if (!ear.listen(true).trim().trimEnd('.', '!').equals("confirm", true)) { say("Cancelled."); return }
                } else say(if ((task as Command.Scroll).forward) "Scrolling down." else "Scrolling up.")
                val done = withContext(Dispatchers.Main) {
                    val current = access.currentAppWindow() ?: return@withContext false
                    if (current.windowId != window || current.packageName != pkg) return@withContext false
                    if (task is Command.Tap) {
                        val now = access.button(current,task.label)
                        now != null && now == target && now.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                    } else access.scroll(current,(task as Command.Scroll).forward)
                }
                if (!done) say("Could not perform that action on this screen.")
            }
            is Command.Open -> {
                val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val match = packageManager.queryIntentActivities(launcher,0).filter { it.loadLabel(packageManager).toString().equals(task.app,true) }
                    .distinctBy { it.activityInfo.packageName }.singleOrNull()
                if (match == null) { say("I could not identify one app named ${task.app}."); return }
                say("Opening ${task.app}.")
                launch(launcher.setClassName(match.activityInfo.packageName,match.activityInfo.name))
            }
            is Command.Timer -> {
                say("Starting a ${task.minutes} minute timer.")
                launch(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH,60 * task.minutes)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI,true))
            }
            is Command.Message -> {
                if (access == null) { say("Enable AURA voice actions in Accessibility settings first."); return }
                val country = getSystemService(TelephonyManager::class.java).networkCountryIso.orEmpty().ifBlank { Locale.getDefault().country }
                val matches = mutableSetOf<Pair<String,String>>()
                contentResolver.query(Phone.CONTENT_URI,arrayOf(Phone.DISPLAY_NAME,Phone.NUMBER,Phone.NORMALIZED_NUMBER),
                    Phone.DISPLAY_NAME + " = ? COLLATE NOCASE",arrayOf(task.contact),null)?.use { rows ->
                    while (rows.moveToNext()) {
                        val number = rows.getString(2) ?: PhoneNumberUtils.formatNumberToE164(rows.getString(1),country.uppercase(Locale.ROOT))
                        if (number != null && number.matches(Regex("""\+[1-9]\d{6,14}"""))) matches += rows.getString(0) to number
                    }
                }
                val recipient = matches.singleOrNull()
                if (recipient == null) { say("I need one exact contact name with one phone number for ${task.contact}."); return }
                say("WhatsApp to ${recipient.first}, number ending ${recipient.second.takeLast(4).toCharArray().joinToString(" ")}. Message: ${task.body}. Say confirm to send, or cancel.")
                if (!ear.listen(true).trim().trimEnd('.','!').equals("confirm",true) || locked()) { say("Cancelled."); return }
                val clicked = withContext(Dispatchers.Main) { access.send(recipient.first,recipient.second,task.body) }
                say(if (clicked) "Pressed Send in WhatsApp." else "I could not verify the WhatsApp chat and Send button. I did not press Send.")
            }
        }
    }
    override fun onDestroy() {
        scope.cancel()
        engine?.stop(); engine?.shutdown()
        if (running.value && (worker?.isCancelled == true || status.value.startsWith("Say Hey"))) status.value = "Off"
        running.value = false
        super.onDestroy()
    }
}
