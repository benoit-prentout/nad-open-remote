package org.openremote.nad

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color as AColor
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import java.util.Locale

// ponytail: all state lives in this one holder; split into a ViewModel only if screens multiply.
class Amp {
    val s = mutableStateMapOf<String, String>()
    var connected by mutableStateOf(false)
    var scanning by mutableStateOf(false)
    var message by mutableStateOf<Int?>(null)
    var found by mutableStateOf<Map<String, String>>(emptyMap())
    var maxVolume by mutableStateOf(12f)
    var volKeys by mutableStateOf(true)
    var bgKeys by mutableStateOf(false)
    var updateCheck by mutableStateOf(true)
    var update by mutableStateOf<Release?>(null)          // newer release found, not dismissed
    var updateMsg by mutableStateOf<Int?>(null)           // result of the last manual check
    var updateMsgArg by mutableStateOf("")
    var version = ""
    var host by mutableStateOf("")
    var theme by mutableStateOf(ThemeChoice.System)
    var lang by mutableStateOf("system")
    val on get() = s["Power"] == "On"
    val volume get() = s["Volume"]?.toFloatOrNull()
    fun flag(k: String) = s[k] == "On"
}

class Actions(
    val send: (String, String) -> Unit, val raw: (String) -> Unit, val find: () -> Unit, val connect: (String, Int) -> Unit,
    val forget: () -> Unit, val setTheme: (ThemeChoice) -> Unit, val setLang: (String) -> Unit, val setMaxVolume: (Float) -> Unit, val setVolKeys: (Boolean) -> Unit, val setBgKeys: (Boolean) -> Unit, val setUpdateCheck: (Boolean) -> Unit, val checkNow: () -> Unit, val dismissUpdate: () -> Unit, val open: (String) -> Unit,
)

class MainActivity : ComponentActivity() {
    private var client: NadClient? = null
    private val amp = Amp()
    private lateinit var prefs: android.content.SharedPreferences
    private val ui = android.os.Handler(android.os.Looper.getMainLooper())
    private val markDown = Runnable { amp.connected = false }
    private var keyVol = Float.NaN
    private var keyAt = 0L

    private val notifPerm = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {}

    /** Asks GitHub for the latest release (HTTPS, nothing sent but the request itself). A manual check ignores the dismissal. */
    private fun checkUpdate(manual: Boolean) {
        if (manual) { amp.updateMsg = R.string.update_checking; amp.updateMsgArg = "" }
        Thread {
            val rel = runCatching {
                val c = java.net.URL(RELEASES_API).openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 8000; c.setRequestProperty("Accept", "application/vnd.github+json")
                c.inputStream.bufferedReader().use { parseRelease(it.readText()) }
            }.getOrNull()
            runOnUiThread {
                if (rel != null) prefs.edit().putLong("updateAt", System.currentTimeMillis()).apply()
                val newer = rel != null && isNewer(amp.version, rel.tag)
                if (newer && (manual || prefs.getString("dismissed", "") != rel!!.tag)) amp.update = rel
                if (manual) { amp.updateMsg = when { rel == null -> R.string.update_failed; newer -> R.string.update_available_fmt; else -> R.string.up_to_date }; amp.updateMsgArg = rel?.tag ?: "" }
            }
        }.start()
    }

    private fun setBg(on: Boolean) {
        amp.bgKeys = on; prefs.edit().putBoolean("bgKeys", on).apply()
        if (!on) { VolumeKeyService.stop(this); return }
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            notifPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        if (!prefs.getString("ip", "").isNullOrBlank()) VolumeKeyService.start(this)
    }

    // Nothing found (amp still booting, in standby, Wi-Fi slow): keep looking every 15 s while this screen is open.
    private var visible = false
    private var wantAmp = false // a search was started, and no amp was chosen since
    private var clientNo = 0    // messages queued by an older client are ignored
    private val rescan = Runnable { resumeSearch() }
    private fun scheduleRescan() { ui.removeCallbacks(rescan); ui.postDelayed(rescan, 15000) }
    private fun resumeSearch() { if (wantAmp && amp.found.isEmpty() && shouldSearch(visible, amp.s.isNotEmpty(), amp.scanning)) find() }

    override fun onStart() { super.onStart(); visible = true; client?.reconnectNow(); resumeSearch() }
    override fun onStop() { visible = false; ui.removeCallbacks(rescan); super.onStop() }

    /** The phone's own addresses on Wi-Fi and Ethernet only: never scan the mobile network or a VPN. */
    @Suppress("DEPRECATION") // allNetworks: a one-off look is all we need, not a callback
    private fun homeAddresses(): List<java.net.InetAddress> {
        val cm = getSystemService(ConnectivityManager::class.java)
        return cm.allNetworks.filter { n ->
            val c = cm.getNetworkCapabilities(n) ?: return@filter false
            (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) && !c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        }.flatMap { n -> cm.getLinkProperties(n)?.linkAddresses.orEmpty().map { it.address } }
    }

    // Phone volume buttons drive the amp while the app is open. ponytail: foreground only; background needs a MediaSession service.
    private fun volumeKey(code: Int): Boolean {
        val up = code == android.view.KeyEvent.KEYCODE_VOLUME_UP
        if (!amp.volKeys || !amp.connected || (!up && code != android.view.KeyEvent.KEYCODE_VOLUME_DOWN)) return false
        val now = System.currentTimeMillis()
        val base = if (now - keyAt < 700 && !keyVol.isNaN()) keyVol else amp.volume ?: return false
        keyVol = (base + if (up) 1 else -1).coerceIn(-80f, amp.maxVolume); keyAt = now
        client?.set("Volume", "%.1f".format(Locale.US, keyVol))
        return true
    }
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean = volumeKey(keyCode) || super.onKeyDown(keyCode, event)
    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent): Boolean =
        (amp.volKeys && amp.connected && (keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP || keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN)) || super.onKeyUp(keyCode, event)

    override fun attachBaseContext(base: Context) {
        val lang = base.getSharedPreferences("p", MODE_PRIVATE).getString("lang", "system") ?: "system"
        super.attachBaseContext(
            if (lang == "system") base
            else base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocale(Locale(lang)) })
        )
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        prefs = getSharedPreferences("p", MODE_PRIVATE)
        ConnLog.load(this)
        amp.maxVolume = prefs.getFloat("maxVol", 12f)
        amp.volKeys = prefs.getBoolean("volKeys", true)
        amp.bgKeys = prefs.getBoolean("bgKeys", false)
        amp.updateCheck = prefs.getBoolean("updateCheck", true)
        amp.version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: ""
        if (amp.updateCheck && System.currentTimeMillis() - prefs.getLong("updateAt", 0) > 12 * 3600_000L) checkUpdate(manual = false)
        amp.theme = runCatching { ThemeChoice.valueOf(prefs.getString("theme", "")!!) }.getOrDefault(ThemeChoice.System)
        amp.lang = prefs.getString("lang", "system") ?: "system"
        // debug builds only: `am start --es theme Dracula` previews a theme without saving it (used for screenshots)
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0)
            intent.getStringExtra("theme")?.let { t -> runCatching { amp.theme = ThemeChoice.valueOf(t) } }
        val savedHost = prefs.getString("ip", "") ?: ""
        val savedPort = prefs.getInt("port", 30001)

        if (savedHost.isNotBlank()) connect(savedHost, savedPort, rescanIfUnreachable = true) else find()

        val actions = Actions(
            send = { k, v -> client?.set(k, v) }, raw = { client?.sendRaw(it) }, find = ::find, connect = { h, p -> connect(h, p) },
            forget = {
                client?.stop(); client = null; clientNo++; wantAmp = false; ui.removeCallbacks(markDown); VolumeKeyService.stop(this); amp.connected = false; amp.s.clear(); amp.host = ""; amp.found = emptyMap(); amp.message = null
                prefs.edit().remove("ip").remove("port").apply()
            },
            setTheme = { amp.theme = it; prefs.edit().putString("theme", it.name).apply() },
            setLang = { prefs.edit().putString("lang", it).apply(); recreate() },
            setMaxVolume = { amp.maxVolume = it; prefs.edit().putFloat("maxVol", it).apply() },
            setVolKeys = { amp.volKeys = it; prefs.edit().putBoolean("volKeys", it).apply(); if (!it) setBg(false) },
            setBgKeys = ::setBg,
            setUpdateCheck = { amp.updateCheck = it; prefs.edit().putBoolean("updateCheck", it).apply(); if (!it) amp.update = null },
            checkNow = { checkUpdate(manual = true) },
            dismissUpdate = { amp.update?.let { prefs.edit().putString("dismissed", it.tag).apply() }; amp.update = null },
            open = { url -> if (url.startsWith(REPO_URL)) runCatching { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) } },
        )
        setContent {
            val dark = if (amp.theme == ThemeChoice.System) isSystemInDarkTheme() else amp.theme.isDark
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    if (dark) SystemBarStyle.dark(AColor.TRANSPARENT) else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT),
                    if (dark) SystemBarStyle.dark(AColor.TRANSPARENT) else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT),
                )
                onDispose {}
            }
            AmpTheme(amp.theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Screen(amp, actions) }
            }
        }
    }

    private fun connect(h: String, port: Int, rescanIfUnreachable: Boolean = false) {
        amp.host = if (port == 30001) h else "$h:$port"; amp.found = emptyMap(); amp.message = null
        prefs.edit().putString("ip", h).putInt("port", port).apply()
        if (amp.bgKeys) VolumeKeyService.start(this)
        client?.stop()
        ui.removeCallbacks(markDown)
        amp.connected = false; wantAmp = false
        val no = ++clientNo
        fun onUi(f: () -> Unit) = runOnUiThread { if (no == clientNo) f() }
        var ever = false
        client = NadClient(h, port, onState = { k, v -> onUi { amp.s[k] = v } }, onEvent = { ConnLog.add(this, it) }, onConnected = { ok ->
            onUi {
                if (ok) ever = true
                ui.removeCallbacks(markDown)
                if (ok) amp.connected = true else ui.postDelayed(markDown, 2500) // brief drops stay invisible
                if (!ok && !ever && rescanIfUnreachable && !amp.scanning && !wantAmp) { ui.removeCallbacks(markDown); find(R.string.unreachable) } // the saved client keeps retrying meanwhile
            }
        }).also { it.start() }
    }

    /** Scans the local network. One amp: connect at once. Several: let the user pick. */
    private fun find(intro: Int = R.string.searching) {
        if (amp.scanning) return
        wantAmp = true
        amp.scanning = true; amp.message = intro; amp.found = emptyMap()
        Thread {
            val hits = scan(subnetHosts(homeAddresses()))
            runOnUiThread {
                amp.scanning = false
                when (val o = scanOutcome(hits, visible && wantAmp, amp.s.isNotEmpty())) {
                    ScanOutcome.Ignore -> {}
                    ScanOutcome.NoAmp -> { amp.message = R.string.none_found; scheduleRescan() }
                    is ScanOutcome.Connect -> connect(o.host, 30001)
                    is ScanOutcome.Choose -> { amp.message = null; amp.found = o.hits }
                }
            }
        }.start()
    }

    override fun onDestroy() { clientNo++; client?.stop(); ui.removeCallbacksAndMessages(null); super.onDestroy() }
}
