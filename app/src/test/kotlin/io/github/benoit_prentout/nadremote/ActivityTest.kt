package io.github.benoit_prentout.nadremote

import android.content.Context
import android.content.Intent
import android.os.Looper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import java.time.Duration

/** What the activity and the service do with the saved settings and the connection. The saved amp never answers here. */
@RunWith(RobolectricTestRunner::class)
class ActivityTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val prefs get() = app.getSharedPreferences("p", Context.MODE_PRIVATE)
    private fun looper() = shadowOf(Looper.getMainLooper())

    @Before fun noInternet() { prefs.edit().putBoolean("updateCheck", false).commit() }

    private fun saved(vararg v: Pair<String, String>) = prefs.edit().apply { v.forEach { (k, x) -> putString(k, x) } }.commit()
    private fun launch(): ActivityController<MainActivity> = Robolectric.buildActivity(MainActivity::class.java).setup()
    private fun finishAtLaunch(): FinishChoice { val c = launch(); return c.get().amp.finish.also { c.destroy() } }

    @Test fun newInstallIsGraphite() = assertEquals(FinishChoice.Graphite, startFinish(emptyMap<String, Any>()))
    @Test fun updatedAppThatFollowedThePhoneStillDoes() {
        saved("ip" to "127.0.0.1")
        assertEquals(FinishChoice.Auto, finishAtLaunch())
        assertEquals(FinishChoice.Auto, finishAtLaunch()) // and remembers it
    }
    @Test fun chosenThemeIsCarriedOver() { saved("ip" to "127.0.0.1", "theme" to "Amoled"); assertEquals(FinishChoice.Black, finishAtLaunch()) }

    @Test fun updateNoticeSurvivesAReopening() {
        val c = launch(); val amp = c.get().amp; amp.version = "0.2.0"
        prefs.edit().putBoolean("updateCheck", true).putLong("updateAt", System.currentTimeMillis()).commit()
        c.get().onRelease(Release("v99.0.0", "x"), manual = false)
        assertNotNull(amp.update); c.destroy()
        val again = launch()
        assertEquals("v99.0.0", again.get().amp.update?.tag)
        assertEquals("$REPO_URL/releases/tag/v99.0.0", again.get().amp.update?.url)
        again.destroy()
        saved("dismissed" to "v99.0.0")
        val dismissed = launch(); assertNull(dismissed.get().amp.update); dismissed.destroy()
    }

    @Test fun stoppingFromTheNotificationTurnsTheSwitchOff() {
        prefs.edit().putBoolean("bgKeys", true).commit()
        val c = launch(); assertTrue(c.get().amp.bgKeys)
        Robolectric.buildService(VolumeKeyService::class.java, Intent().setAction(VolumeKeyService.ACTION_STOP)).create().startCommand(0, 1).destroy()
        looper().idle()
        assertFalse(c.get().amp.bgKeys); c.destroy()
    }

    /** Android kills an app whose service, once started in the foreground, stops without showing its notification. */
    @Test fun serviceAlwaysShowsItsNotificationWhenStarted() {
        prefs.edit().putBoolean("bgKeys", false).commit()
        val s = Robolectric.buildService(VolumeKeyService::class.java, Intent()).create().startCommand(0, 1)
        assertNotNull(shadowOf(s.get()).lastForegroundNotification)
        assertTrue(shadowOf(s.get()).isStoppedBySelf); s.destroy()
    }

    @Test fun lossShowsAfterTwoAndAHalfSecondsDespiteRetries() {
        val c = launch(); val a = c.get()
        a.onLink(true); a.onLink(false)
        looper().idleFor(Duration.ofMillis(1500)); assertTrue(a.amp.connected)
        a.onLink(false) // a failed retry
        looper().idleFor(Duration.ofMillis(1100)); assertFalse(a.amp.connected)
        c.destroy()
    }

    @Test fun shortLossStaysInvisible() {
        val c = launch(); val a = c.get()
        a.onLink(true); a.onLink(false); looper().idleFor(Duration.ofMillis(1500)); a.onLink(true)
        looper().idleFor(Duration.ofMillis(5000)); assertTrue(a.amp.connected); c.destroy()
    }

    @Test fun neverSearchesOffScreen() {
        prefs.edit().putString("ip", "127.0.0.1").putInt("port", 9).commit()
        val c = Robolectric.buildActivity(MainActivity::class.java).create(); val a = c.get()
        a.onLink(false)
        assertFalse(a.amp.scanning)
        c.start(); assertTrue(a.amp.scanning); c.destroy()
    }

    @Test fun forcedLanguageLeavesTheRestToThePhone() {
        val o = languageOverride("fr")
        assertEquals("fr", o.locales[0].language); assertEquals(0, o.uiMode); assertEquals(0f, o.fontScale)
    }
}
