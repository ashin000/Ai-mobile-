package dev.aura.assistant

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

class ProviderError(message: String) : IOException(message)

internal fun postJson(provider: Provider, key: String, payload: JSONObject): JSONObject {
    val url = when (provider) {
        Provider.Router -> "https://openrouter.ai/api/v1/chat/completions"
        Provider.Speech -> "https://api.sarvam.ai/text-to-speech"
    }
    val connection = URL(url).openConnection() as HttpsURLConnection
    try {
        connection.apply {
            requestMethod = "POST"
            instanceFollowRedirects = false
            connectTimeout = 15000
            readTimeout = 60000
            doOutput = true
            useCaches = false
            setRequestProperty("Content-Type", "application/json")
            if (provider == Provider.Router) setRequestProperty("Authorization", "Bearer $key")
            else setRequestProperty("api-subscription-key", key)
        }
        connection.outputStream.use { it.write(payload.toString().toByteArray()) }
        val code = connection.responseCode
        if (code !in 200..299) {
            val detail = when (code) {
                401, 403 -> "rejected the key. Update it in API keys."
                402 -> "requires credits on this account."
                429 -> "is rate limited. Try again later."
                else -> "returned HTTP $code. Try again later."
            }
            throw ProviderError("${provider.label} $detail")
        }
        val bytes = ByteArrayOutputStream()
        connection.inputStream.use { input ->
            val buffer = ByteArray(16384)
            while (true) {
                val size = input.read(buffer)
                if (size < 0) break
                if (bytes.size() + size > 12 * 1024 * 1024) throw ProviderError("Reply too large. Try a shorter question.")
                bytes.write(buffer, 0, size)
            }
        }
        return JSONObject(bytes.toString("UTF-8"))
    } finally { connection.disconnect() }
}

class AnswerService(private val post: (Provider, String, JSONObject) -> JSONObject = ::postJson) {
    fun answer(key: String, question: String, tamil: Boolean): String {
        val language = if (tamil) "Tamil in Tamil script" else "English"
        val messages = JSONArray().put(JSONObject().put("role", "system")
            .put("content", "You are AURA. Answer briefly in $language, in plain text for reading aloud."))
            .put(JSONObject().put("role", "user").put("content", question))
        val request = JSONObject().put("model", "openrouter/free").put("messages", messages).put("max_tokens", 450)
        return post(Provider.Router, key, request).optJSONArray("choices")?.optJSONObject(0)
            ?.optJSONObject("message")?.optString("content")?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
            ?: throw ProviderError("OpenRouter returned no answer. Try again.")
    }

    fun speak(key: String, answer: String, tamil: Boolean): ByteArray {
        val request = JSONObject().put("text", answer.take(2500)).put("language_code", if (tamil) "ta-IN" else "en-IN")
            .put("model", "bulbul:v3").put("speaker", "shubh").put("output_audio_codec", "wav")
        val audio = post(Provider.Speech, key, request).getJSONArray("audios").getString(0)
        return Base64.decode(audio, Base64.DEFAULT)
    }
}
