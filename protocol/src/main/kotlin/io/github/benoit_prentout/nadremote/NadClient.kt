package io.github.benoit_prentout.nadremote

import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.ArrayDeque
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Parses one protocol line "Main.Key=Value"; null if it is not one. */
fun parseLine(line: String): Pair<String, String>? {
    val l = line.trim()
    if (!l.startsWith("Main.")) return null
    val i = l.indexOf('=')
    if (i < 0) return null
    return l.substring(5, i) to l.substring(i + 1)
}

private const val VOLUME = "Main.Volume="

/**
 * Minimal NAD C 338 client (TCP, lines ending CRLF, never start a command with a newline).
 * Stays connected: TCP keep-alive, a ping every [pingMs], a read timeout of 3 pings, fast reconnect with small backoff.
 *
 * Commands leave in the order they were asked, from one thread per connection; a volume still waiting is replaced by
 * the newer one. Commands asked while there is no connection are dropped, never replayed later.
 *
 * [onState] receives every pushed or answered key/value. All callbacks come from a background thread, and none is
 * made once [stop] has returned. A callback must not wait for a thread that may be calling [stop].
 */
class NadClient(
    private val host: String,
    private val port: Int = 30001,
    private val onState: (String, String) -> Unit,
    private val onConnected: (Boolean) -> Unit = {},
    private val pingMs: Long = 5000,
    private val onEvent: (String) -> Unit = {},
) {
    private val lock = Any()              // guards running and socket, and is held during callbacks
    private var running = false
    private var socket: Socket? = null    // the current one, even while still connecting, so that stop() can close it
    @Volatile private var link: Link? = null
    private val wake = Semaphore(0)

    fun start() {
        synchronized(lock) { running = true }
        thread(name = "nad-client", isDaemon = true) { loop() }
    }

    fun stop() {
        synchronized(lock) { running = false; socket?.let { runCatching { it.close() } } }
        link?.close()
        wake.release()
    }

    /** Fire-and-forget: the amp echoes the new value, which arrives through [onState]. */
    fun set(key: String, value: String) = sendRaw("Main.$key=$value")

    fun refresh() = sendRaw("Main?")

    /** Call when the app comes back to the foreground: reconnect now if down, else just refresh the state. */
    fun reconnectNow() { if (link == null) wake.release() else refresh() }

    /** Sends a full command line as typed; callers must make sure it is a protocol command. */
    fun sendRaw(line: String) { link?.send(line) }

    /** The sending side of one connection. Its queue dies with it. */
    private inner class Link(private val s: Socket) {
        private val queue = ArrayDeque<String>()
        private val monitor = Object()
        private var closed = false

        fun send(line: String): Unit = synchronized(monitor) {
            if (closed) return
            if (line.startsWith(VOLUME)) queue.removeAll { it.startsWith(VOLUME) }
            queue.add(line)
            monitor.notifyAll()
        }

        fun close() {
            synchronized(monitor) { closed = true; queue.clear(); monitor.notifyAll() }
            runCatching { s.close() }
        }

        /** Next command, or the ping when it is due; null once closed. */
        private fun next(pingAt: Long): String? = synchronized(monitor) {
            while (!closed) {
                val left = pingAt - System.nanoTime()
                if (left <= 0) return PING
                queue.poll()?.let { return it }
                monitor.wait(left / 1_000_000 + 1)
            }
            null
        }

        fun run() {
            try {
                val out = s.getOutputStream()
                var pingAt = System.nanoTime() + pingMs * 1_000_000
                while (true) {
                    val line = next(pingAt) ?: return
                    if (line === PING) pingAt = System.nanoTime() + pingMs * 1_000_000
                    out.write((line + "\r\n").toByteArray()); out.flush()
                }
            } catch (_: Exception) { close() } // the reader notices and reconnects
        }
    }

    private inline fun ifRunning(call: () -> Unit) = synchronized(lock) { if (running) call() }

    private fun loop() {
        var attempt = 0
        while (true) {
            val s = Socket()
            runCatching { s.keepAlive = true } // before stop() can see it: this creates the system socket, without which close() would do nothing
            var up = false
            synchronized(lock) { if (!running) return; socket = s }
            try {
                s.connect(InetSocketAddress(host, port), 3000)
                s.soTimeout = (pingMs * 3).toInt() // silence for 3 pings (the amp answers every ping) = dead link
                up = true
                attempt = 0
                val l = Link(s)
                ifRunning {
                    link = l
                    onEvent("connected to $host:$port")
                    onConnected(true)
                }
                l.send("Main?")
                thread(name = "nad-writer", isDaemon = true) { l.run() }
                s.getInputStream().bufferedReader().forEachLine { line -> parseLine(line)?.let { ifRunning { onState(it.first, it.second) } } }
                ifRunning { onEvent("dropped: the amp closed the connection") }
            } catch (e: SocketTimeoutException) {
                ifRunning { onEvent(if (up) "dropped: no reply for ${pingMs * 3 / 1000} s (Wi-Fi down or amp unreachable)" else "connect failed: no reply from $host:$port") }
            } catch (e: Exception) {
                ifRunning { onEvent("${if (up) "dropped" else "connect failed"}: ${e.javaClass.simpleName} ${e.message ?: ""}") }
            }
            link?.close(); link = null
            runCatching { s.close() }
            ifRunning { onConnected(false) }
            wake.tryAcquire(minOf(500L shl minOf(attempt++, 4), 5000L), TimeUnit.MILLISECONDS) // 0.5s, 1s, 2s, 4s, 5s
            wake.drainPermits()
        }
    }

    private companion object { const val PING = "Main.Power?" }
}
