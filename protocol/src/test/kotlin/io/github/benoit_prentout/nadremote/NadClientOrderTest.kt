package io.github.benoit_prentout.nadremote

import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Records every line it receives and answers a state to each, on as many connections as wanted. */
private class FakeAmp : AutoCloseable {
    private val server = ServerSocket(0, 300, InetAddress.getByName("127.0.0.1"))
    val port get() = server.localPort
    val received = CopyOnWriteArrayList<String>()
    val open = CopyOnWriteArrayList<Socket>()
    val ended = AtomicInteger()

    init {
        thread(isDaemon = true) {
            while (true) {
                val s = try { server.accept() } catch (_: Exception) { break }
                open += s
                thread(isDaemon = true) {
                    runCatching {
                        s.getInputStream().bufferedReader().forEachLine { received += it; s.getOutputStream().write("Main.Power=On\r\n".toByteArray()) }
                    }
                    ended.incrementAndGet()
                }
            }
        }
    }

    fun volumes() = received.filter { it.startsWith("Main.Volume=") }.map { it.substringAfter('=') }
    override fun close() { server.close(); open.forEach { runCatching { it.close() } } }
}

private fun waitUntil(ms: Long = 3000, what: () -> Boolean): Boolean {
    val end = System.nanoTime() + ms * 1_000_000
    while (System.nanoTime() < end) { if (what()) return true; Thread.sleep(5) }
    return what()
}

class NadClientOrderTest {
    private val amp = FakeAmp()
    private var client: NadClient? = null
    @AfterTest fun tearDown() { client?.stop(); amp.close() }

    private fun connected(): NadClient {
        val up = CountDownLatch(1)
        val c = NadClient("127.0.0.1", amp.port, { _, _ -> }, { if (it) up.countDown() })
        client = c; c.start()
        assertTrue(up.await(3, TimeUnit.SECONDS))
        assertTrue(waitUntil { "Main?" in amp.received })
        return c
    }

    @Test fun commandsArriveInOrder() {
        val c = connected()
        repeat(1000) { i -> c.set("Volume", "$i.1"); c.set("Volume", "$i.2"); Thread.sleep(1) }
        assertTrue(waitUntil { amp.volumes().lastOrNull() == "999.2" }, "last received: ${amp.volumes().lastOrNull()}")
        val got = amp.volumes().map { it.toFloat() }
        assertEquals(got.sorted(), got)
    }

    @Test fun waitingVolumesCollapse() {
        val c = connected()
        repeat(200) { i -> c.set("Volume", "-$i.0"); if (i == 100) c.set("Mute", "On") }
        assertTrue(waitUntil { amp.volumes().lastOrNull() == "-199.0" && "Main.Mute=On" in amp.received })
        Thread.sleep(100)
        assertEquals("-199.0", amp.volumes().last())
        assertEquals(1, amp.received.count { it == "Main.Mute=On" })
    }

    @Test fun nothingAfterStop() {
        val late = AtomicInteger()
        repeat(200) { k ->
            val stopped = java.util.concurrent.atomic.AtomicBoolean()
            fun check() { if (stopped.get()) late.incrementAndGet() }
            val c = NadClient("127.0.0.1", amp.port, { _, _ -> check() }, { check() }, onEvent = { check() })
            c.start()
            val until = System.nanoTime() + k * 5_000L
            while (System.nanoTime() < until) Thread.onSpinWait()
            c.stop(); stopped.set(true)
            Thread.sleep(5)
        }
        Thread.sleep(200)
        assertEquals(0, late.get())
    }

    @Test fun stopClosesPendingConnection() {
        repeat(50) { k ->
            val c = NadClient("127.0.0.1", amp.port, { _, _ -> })
            c.start(); Thread.sleep(0, k * 10_000); c.stop()
        }
        Thread.sleep(200) // let the last connections be accepted
        assertTrue(waitUntil(1000) { amp.ended.get() == amp.open.size }, "${amp.open.size - amp.ended.get()} connections still open")
    }

    /** Java only closes a socket that is being opened if its system side already exists: stop at every possible instant. */
    @Test fun stopAtAnyInstantLeavesNoConnection() {
        repeat(3000) { k ->
            val c = NadClient("127.0.0.1", amp.port, { _, _ -> })
            c.start()
            val until = System.nanoTime() + (k % 300) * 1_000L
            while (System.nanoTime() < until) Thread.onSpinWait()
            c.stop()
        }
        Thread.sleep(300)
        assertTrue(waitUntil(3000) { amp.ended.get() == amp.open.size }, "${amp.open.size - amp.ended.get()} connections still open")
    }

    @Test fun commandsWithoutConnectionAreDropped() {
        val ups = AtomicInteger(); val downs = AtomicInteger()
        val c = NadClient("127.0.0.1", amp.port, { _, _ -> }, { if (it) ups.incrementAndGet() else downs.incrementAndGet() })
        client = c
        c.set("Volume", "-10.0")
        c.start()
        assertTrue(waitUntil { ups.get() == 1 })
        assertTrue(waitUntil { amp.open.isNotEmpty() }) // the client may be up before the fake amp has accepted it
        amp.open.forEach { it.close() }
        assertTrue(waitUntil { downs.get() == 1 })
        c.set("Volume", "-10.0")
        assertTrue(waitUntil { ups.get() == 2 }); c.set("Volume", "-50.0")
        assertTrue(waitUntil { amp.volumes().isNotEmpty() })
        assertEquals(listOf("-50.0"), amp.volumes())
    }

    /** A callback may call stop() itself, and stop() may be called while a callback runs: neither may hang. */
    @Test fun stopFromCallbackDoesNotHang() {
        val done = CountDownLatch(1)
        lateinit var c: NadClient
        c = NadClient("127.0.0.1", amp.port, { _, _ -> c.stop(); done.countDown() })
        client = c; c.start()
        assertTrue(done.await(3, TimeUnit.SECONDS))
    }
}
