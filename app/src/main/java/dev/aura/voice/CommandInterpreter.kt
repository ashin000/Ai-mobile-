package dev.aura.voice

import dev.aura.assistant.Provider
import dev.aura.assistant.postJson
import org.json.JSONArray
import org.json.JSONObject

/** Remote interpretation is opt-in. The response can only select a local command. */
internal class CommandInterpreter(private val post: (Provider, String, JSONObject) -> JSONObject = ::postJson) {
    fun interpret(key: String, words: String): Pair<String, Command>? {
        val instruction = """
            Convert the user's spoken request into exactly one supported command. Output the command alone.
            Options: open APP, go back, go home, open recent apps, show notifications, scroll down,
            scroll up, tap LABEL, start a N minute timer, send MESSAGE to CONTACT on WhatsApp.
            Use only names, labels, message content and durations from the request.
            If the task is ambiguous, unsupported, or needs multiple steps, output UNSUPPORTED.
        """.trimIndent()
        val request = JSONObject().put("model", "openrouter/free").put("max_tokens", 200)
            .put("messages", JSONArray().put(JSONObject().put("role","system").put("content",instruction))
                .put(JSONObject().put("role","user").put("content",words)))
        val line = post(Provider.Router,key,request).optJSONArray("choices")?.optJSONObject(0)
            ?.optJSONObject("message")?.optString("content")?.trim() ?: return null
        if (line.length !in 1..500 || line.any { it.isISOControl() }) return null
        return command(line)?.let { line to it }
    }
}
