package dev.aura

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.aura.voice.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VoiceTest {
    @Test fun loadBundledRecognizer() {
        OfflineEar(InstrumentationRegistry.getInstrumentation().targetContext).use { }
    }
    @Test fun supportedCommands() {
        val msg = Command.Message("Arun","Good morning")
        assertEquals(msg, command("send Good morning to Arun on WhatsApp"))
        assertEquals(msg, command("WhatsApp la Arun ku Good morning send pannu"))
        assertEquals(Command.Timer(5), command("start a 5 minute timer"))
        assertEquals(Command.Open("Camera"), command("Open Camera"))
        assertNull(command("maybe do something elsewhere"))
    }
}
