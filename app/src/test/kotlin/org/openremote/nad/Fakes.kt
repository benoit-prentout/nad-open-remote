package org.openremote.nad

/** Records what the screen asks for; no amp, no network. */
class Calls {
    val log = mutableListOf<String>()
    val actions = Actions(
        stepVolume = { log += "step $it" }, moveVolume = { log += "move $it" }, setFinish = { log += "finish $it" }, setSources = { log += "sources $it" },
        send = { k, v -> log += "$k=$v" }, raw = { log += "raw $it" }, find = { log += "find" }, connect = { h, p -> log += "connect $h:$p" },
        forget = { log += "forget" }, setTheme = { log += "theme $it" }, setLang = { log += "lang $it" }, setMaxVolume = { log += "max $it" },
        setVolKeys = { log += "volKeys $it" }, setBgKeys = { log += "bgKeys $it" }, setUpdateCheck = { log += "updateCheck $it" },
        checkNow = { log += "checkNow" }, dismissUpdate = { log += "dismiss" }, open = { log += "open $it" },
    )
}

/** An amp in a given state, as the activity would fill it. */
fun ampWith(vararg state: Pair<String, String>, connected: Boolean = true, limit: Float = MAX_DB) = Amp().apply {
    s.putAll(state)
    this.connected = connected
    maxVolume = limit
    shownVolume = s["Volume"]?.toFloatOrNull()
    atLimit = (shownVolume ?: MIN_DB) >= limit
}
