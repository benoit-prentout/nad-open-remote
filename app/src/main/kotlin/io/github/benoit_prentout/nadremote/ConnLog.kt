package io.github.benoit_prentout.nadremote

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateListOf
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Connection event log, kept on the phone (filesDir) so a drop can be diagnosed later. Newest line last.
 * The file and [kept] belong to one background thread; [lines], shown on screen, only changes on the main thread.
 */
object ConnLog {
    val lines = mutableStateListOf<String>()
    private const val MAX_LINES = 300
    private val kept = ArrayDeque<String>()
    private var loaded = false
    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "conn-log").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())

    private fun file(ctx: Context) = File(ctx.applicationContext.filesDir, "connection.log")

    fun load(ctx: Context) = io.execute { loadOnce(ctx) }

    private fun loadOnce(ctx: Context) {
        if (loaded) return
        loaded = true
        runCatching { kept.addAll(file(ctx).readLines().takeLast(MAX_LINES)) }
        publish()
    }

    fun add(ctx: Context, msg: String) {
        val at = Date()
        io.execute {
            loadOnce(ctx)
            kept.add("${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(at)} · $msg · ${wifi(ctx)}")
            while (kept.size > MAX_LINES) kept.removeFirst()
            runCatching { file(ctx).writeText(kept.joinToString("\n") + "\n") }
            publish()
        }
    }

    fun clear(ctx: Context) = io.execute { loadOnce(ctx); kept.clear(); runCatching { file(ctx).delete() }; publish() }

    private fun publish() { val now = kept.toList(); main.post { lines.clear(); lines.addAll(now) } }

    @Suppress("DEPRECATION")
    private fun wifi(ctx: Context): String = runCatching {
        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val i = wm.connectionInfo
        if (!wm.isWifiEnabled) "Wi-Fi off" else if (i.rssi <= -127) "Wi-Fi ?" else "Wi-Fi ${i.rssi} dBm ${i.linkSpeed} Mbps"
    }.getOrDefault("Wi-Fi ?")
}
