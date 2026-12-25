package io.github.benoit_prentout.nadremote

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.VolumeProvider
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import kotlin.math.roundToInt

/**
 * Optional: makes the phone's volume buttons control the amp when the app is closed or the screen is off.
 * A MediaSession with remote volume is the standard Android mechanism for this; it needs a foreground
 * service (hence the notification) and keeps one connection to the amp. Off by default, switch in Settings.
 */
class VolumeKeyService : Service() {
    private var client: NadClient? = null
    private var session: MediaSession? = null
    private val prefs by lazy { getSharedPreferences("p", MODE_PRIVATE) }
    private val volume = VolumeControl(now = SystemClock::elapsedRealtime)
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var silent = false
    private var track: AudioTrack? = null

    private val provider = object : VolumeProvider(VOLUME_CONTROL_ABSOLUTE, (MAX_DB - MIN_DB).toInt(), 0) {
        override fun onSetVolumeTo(v: Int) = changeVolume { moveTo(v + MIN_DB) }
        override fun onAdjustVolume(direction: Int) { if (direction != 0) changeVolume { stepBy(direction.toFloat()) } }
    }
    private val showVolume = Runnable { volume.shown()?.let { provider.currentVolume = (it - MIN_DB).roundToInt().coerceIn(0, provider.maxVolume) } }

    private fun changeVolume(change: VolumeControl.() -> Float?) {
        volume.limit = prefs.getFloat("maxVol", MAX_DB)
        volume.change()?.let { client?.set("Volume", formatDb(it)) }
        showVolume.run() // also puts the phone's slider back when the change was refused
        main.removeCallbacks(showVolume); main.postDelayed(showVolume, CONFIRM_MS + 20)
    }

    private fun onAmpState(k: String, v: String) {
        when (k) {
            "Power" -> volume.powerOn = v == "On"
            "Volume" -> { volume.onAmpVolume(v.toFloatOrNull()); showVolume.run() }
        }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        if (i?.action != ACTION_STOP) startInForeground() // first: Android kills an app that skips this, even when it stops right away
        if (i?.action == ACTION_STOP || !prefs.getBoolean("bgKeys", false)) {
            prefs.edit().putBoolean("bgKeys", false).apply()
            stopSelf(); return START_NOT_STICKY
        }
        val host = prefs.getString("ip", "") ?: ""
        if (host.isBlank()) { stopSelf(); return START_NOT_STICKY }
        client?.stop()
        client = NadClient(host, prefs.getInt("port", 30001),
            onState = ::onAmpState, onConnected = { up -> if (!up) volume.reset() },
            onEvent = { ConnLog.add(this, "[background] $it") }).also { it.start() }
        if (session == null) session = MediaSession(this, "NadRemoteVolume").apply {
            setCallback(object : MediaSession.Callback() {}) // required: without a callback Android drops the volume events
            setPlaybackToRemote(provider)
            setPlaybackState(PlaybackState.Builder().setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f).build())
            isActive = true
        }
        startSilence()
        return START_STICKY
    }

    /**
     * Android only routes the volume keys to a media session whose app is really playing audio (and, with the
     * screen off, only while music is active). So we play an inaudible stream of zeros. No audio focus is taken,
     * other apps keep playing normally.
     */
    private fun startSilence() {
        if (silent) return
        val rate = 8000
        val buf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(buf).setTransferMode(AudioTrack.MODE_STREAM).build()
        track = t; silent = true
        t.play()
        Thread({ val zeros = ByteArray(buf); while (silent) { if (t.write(zeros, 0, zeros.size) < 0) break } }, "nad-silence").also { it.isDaemon = true }.start()
    }

    private fun startInForeground() {
        val text = withAppLanguage()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, text.getString(R.string.vol_keys), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, VolumeKeyService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_power).setContentTitle(text.getString(R.string.bg_notif_title)).setContentText(text.getString(R.string.bg_notif_text))
            .setContentIntent(open).setOngoing(true)
            .addAction(Notification.Action.Builder(null, text.getString(R.string.bg_notif_stop), stop).build()).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(ID, n)
    }

    override fun onDestroy() {
        silent = false; runCatching { track?.stop(); track?.release() }; track = null
        client?.stop(); main.removeCallbacksAndMessages(null); session?.release(); session = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "volume_keys"
        private const val ID = 1
        const val ACTION_STOP = "io.github.benoit_prentout.nadremote.STOP"
        fun start(ctx: Context) { ctx.startForegroundService(Intent(ctx, VolumeKeyService::class.java)) }
        fun stop(ctx: Context) { ctx.stopService(Intent(ctx, VolumeKeyService::class.java)) }
    }
}
