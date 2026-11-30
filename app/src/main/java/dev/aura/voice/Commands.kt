package dev.aura.voice

sealed interface Command {
    data class Message(val contact: String, val body: String) : Command
    data class Timer(val minutes: Int) : Command
    data class Open(val app: String) : Command
}

fun command(transcript: String): Command? {
    val text = transcript.trim().trimEnd('.', '!', '?')
    val patterns = listOf(
        Regex("""(?:on )?whatsapp(?: la)? (.+?)(?: ku| kku|க்கு) (.+?) (?:send pannu|send pannunga|anuppu)""", RegexOption.IGNORE_CASE),
        Regex("""(?:send (?:a )?(?:whatsapp )?message to|whatsapp) (.+?)[,:] (.+)""", RegexOption.IGNORE_CASE))
    for (pattern in patterns) {
        val m = pattern.matchEntire(text) ?: continue
        return Command.Message(m.groupValues[1].trim(),m.groupValues[2].trim())
    }
    Regex("""send (.+?) to (.+?) (?:on|via) whatsapp""", RegexOption.IGNORE_CASE).matchEntire(text)?.let {
        return Command.Message(it.groupValues[2],it.groupValues[1])
    }
    Regex("""(?:set |start )?(?:a )?(\d{1,3})[ -]minute(?:s)? timer""", RegexOption.IGNORE_CASE).matchEntire(text)?.let {
        val minutes = it.groupValues[1].toInt()
        if (minutes > 0) return Command.Timer(minutes)
    }
    Regex("""(?:open|launch) (.+)""", RegexOption.IGNORE_CASE).matchEntire(text)?.let { return Command.Open(it.groupValues[1]) }
    return null
}
