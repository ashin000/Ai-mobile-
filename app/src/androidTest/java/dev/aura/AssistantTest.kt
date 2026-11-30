package dev.aura

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.aura.assistant.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AssistantTest {
    @Test fun tamilQuestionAndSpeechUseSeparateProviders() {
        val text = "வணக்கம்"
        val service = AnswerService { provider, key, body ->
            when (provider) {
                Provider.Router -> {
                    assertEquals("test-router", key)
                    assertEquals("openrouter/free", body.getString("model"))
                    assertEquals(text, body.getJSONArray("messages").getJSONObject(1).getString("content"))
                    JSONObject("""{"choices":[{"message":{"content":"வணக்கம்"}}]}""")
                }
                Provider.Speech -> {
                    assertEquals("test-speech", key)
                    assertEquals("ta-IN", body.getString("language_code"))
                    assertEquals(text, body.getString("text"))
                    JSONObject("""{"audios":["UklGRg=="]}""")
                }
            }
        }
        val reply = service.answer("test-router", text, true)
        assertEquals(text, reply)
        assertEquals("RIFF", String(service.speak("test-speech", reply, true)))
    }

    @Test fun deviceKeysCanBeSavedReplacedAndRemoved() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val keys = DeviceKeys(context)
        try {
            keys.save(Provider.Router, "sample-value-one")
            assertEquals("sample-value-one", DeviceKeys(context).read(Provider.Router))
            val prefs = context.getSharedPreferences("provider_credentials", 0)
            assertFalse(prefs.all.values.any { it.toString().contains("sample-value-one") })
            keys.save(Provider.Router, "sample-value-two")
            assertEquals("sample-value-two", keys.read(Provider.Router))
        } finally { keys.remove(Provider.Router) }
        assertNull(keys.read(Provider.Router))
    }
}
