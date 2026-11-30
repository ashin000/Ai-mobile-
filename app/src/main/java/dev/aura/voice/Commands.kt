package dev.aura.voice

sealed interface Command {
    enum class Navigation(val readback: String) : Command {
        Back("Going back."), Home("Going home."), Recents("Opening recent apps."), Notifications("Opening notifications.")
    }
    data class Tap(val label: String) : Command
    data class Scroll(val forward: Boolean) : Command
    data class Message(val contact: String, val body: String) : Command
    data class Timer(val minutes: Int) : Command
    data class Open(val app: String) : Command
}

fun command(transcript: String): Command? {
    val text = transcript.trim().trimEnd('.', '!', '?')
    when (text.lowercase()) {
        "back", "go back" -> return Command.Navigation.Back
        "home", "go home", "home screen" -> return Command.Navigation.Home
        "recent apps", "open recent apps" -> return Command.Navigation.Recents
        "show notifications", "open notifications" -> return Command.Navigation.Notifications
        "scroll down" -> return Command.Scroll(true)
        "scroll up" -> return Command.Scroll(false)
    }
    Regex("""(?:tap|press) (.+)""", RegexOption.IGNORE_CASE).matchEntire(text)?.let { return Command.Tap(it.groupValues[1]) }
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
