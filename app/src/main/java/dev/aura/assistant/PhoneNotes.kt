package dev.aura.assistant

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** Small encrypted notebook for a phone with neither a network nor a PC. */
internal object PhoneNotes {
    @Synchronized
    fun respond(keys: DeviceKeys, input: String): Answer {
        val text = input.trim()
        val command = text.substringBefore(' ').lowercase(Locale.ROOT).trimEnd('.', '!', '?')
        val body = text.substringAfter(' ', "").trim()
        val data = JSONObject(keys.readPhoneNotes() ?: "{}")
        val entries = data.optJSONArray("entries") ?: JSONArray()
        fun save() = keys.savePhoneNotes(data.put("entries", entries).toString())
        fun list(query: String) = (entries.length() - 1 downTo 0)
            .map { entries.getJSONObject(it) }
            .filter { it.getString("text").contains(query, ignoreCase = true) }
            .take(10)
            .joinToString("\n") { "${it.getInt("id")}. ${it.getString("text")}" }
            .ifBlank { if (query.isEmpty()) "No phone notes yet." else "No matching phone notes." }
        val reply = when (command) {
            "remember" -> when {
                body.length !in 1..300 -> "Use remember followed by 1–300 characters."
                entries.length() >= 200 -> "Phone notebook full. Use forget with an ID to free space."
                else -> {
                    val id = data.optInt("next", 1)
                    entries.put(JSONObject().put("id", id).put("text", body))
                    data.put("next", id + 1)
                    save()
                    "Saved on this phone · $id"
                }
            }
            "memory" -> list("")
            "recall" -> list(body.trimEnd('.', '!', '?'))
            "forget" -> {
                val id = body.trimEnd('.', '!').toIntOrNull()
                val index = (0 until entries.length()).firstOrNull { entries.getJSONObject(it).getInt("id") == id }
                if (index == null) "Use forget with a phone note ID." else {
                    entries.remove(index)
                    save()
                    "Removed phone note $id."
                }
            }
            else -> "Phone notes work offline. Try remember lab at 9, memory, recall lab or forget 1. Choose My PC for local AI."
        }
        return Answer(reply, reply)
    }
}
