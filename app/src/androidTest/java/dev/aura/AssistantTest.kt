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
        val reply = service.answer("test-router", text, ReplyLanguage.Tamil)
        assertEquals(text, reply.display)
        assertEquals("RIFF", String(service.speak("test-speech", reply.speech, ReplyLanguage.Tamil)))
    }

    @Test fun tanglishUsesLatinDisplayAndTamilPronunciation() {
        val display = "Phone-a restart pannunga."
        val spoken = "Phone-ஐ ரீஸ்டார்ட் பண்ணுங்க."
        val service = AnswerService { provider, _, body ->
            when (provider) {
                Provider.Router -> {
                    assertTrue(body.getJSONArray("messages").getJSONObject(0).getString("content").contains("Tanglish"))
                    val pair = JSONObject().put("display", display).put("speech", spoken)
                    val message = JSONObject().put("content", "```json\n$pair\n```")
                    JSONObject().put("choices", org.json.JSONArray().put(JSONObject().put("message", message)))
                }
                Provider.Speech -> {
                    assertEquals(spoken, body.getString("text"))
                    assertEquals("ta-IN", body.getString("language_code"))
                    JSONObject("""{"audios":["UklGRg=="]}""")
                }
            }
        }
        val result = service.answer("test-router", "Phone slow-aa irukku", ReplyLanguage.Tanglish)
        assertEquals(display, result.display)
        assertEquals("RIFF", String(service.speak("test-speech", result.speech, ReplyLanguage.Tanglish)))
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
