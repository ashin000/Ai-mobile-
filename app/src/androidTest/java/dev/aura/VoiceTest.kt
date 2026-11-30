package dev.aura

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.aura.voice.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VoiceTest {
    @Test fun bundledRecognizerTranscribesRecordedSpeechOffline() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val wav = inst.context.assets.open("jfk.wav").use { it.readBytes() }
        val data = java.nio.ByteBuffer.wrap(wav).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        data.position(12)
        while (data.remaining() >= 8) {
            val id = ByteArray(4).also { data.get(it) }.decodeToString()
            val size = data.int
            if (id == "data") {
                val pcm = ShortArray(size / 2)
                data.asShortBuffer().get(pcm)
                OfflineEar(inst.targetContext).use {
                    val transcript = it.transcribe(pcm, true)
                    assertTrue("Unexpected transcript: $transcript", transcript.contains("country", true))
                }
                return
            }
            data.position(data.position() + size + size % 2)
        }
        fail("Missing PCM data")
    }
    @Test fun interpreterOnlyReturnsSupportedLocalActions() {
        var output = "open Camera"
        val interpreter = CommandInterpreter { _, _, _ ->
            org.json.JSONObject().put("choices", org.json.JSONArray().put(org.json.JSONObject()
                .put("message", org.json.JSONObject().put("content", output))))
        }
        assertEquals(Command.Open("Camera"), interpreter.interpret("fixture","bring up my camera")?.second)
        output = "UNSUPPORTED"
        assertNull(interpreter.interpret("fixture","unknown action"))
        output = "go home\ntap Send"
        assertNull(interpreter.interpret("fixture","unknown action"))
    }
    @Test fun supportedCommands() {
        val msg = Command.Message("Arun","Good morning")
        assertEquals(msg, command("send Good morning to Arun on WhatsApp"))
        assertEquals(msg, command("WhatsApp la Arun ku Good morning send pannu"))
        assertEquals(Command.Timer(5), command("start a 5 minute timer"))
        assertEquals(Command.Open("Camera"), command("Open Camera"))
        assertEquals(Command.Tap("Search"), command("tap Search"))
        assertEquals(Command.Scroll(true), command("scroll down"))
        assertEquals(Command.Navigation.Home, command("go home"))
        assertNull(command("maybe do something elsewhere"))
    }
}
