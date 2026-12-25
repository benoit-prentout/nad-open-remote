package io.github.benoit_prentout.nadremote

import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Asks one host for its model; returns e.g. "NADC338" or null if it is not an amp. */
fun probe(host: String, port: Int = 30001, timeoutMs: Int = 1500): String? = try {
    Socket().use { s ->
        s.connect(InetSocketAddress(host, port), timeoutMs)
        s.soTimeout = timeoutMs
        s.getOutputStream().apply { write("Main.Model?\r\n".toByteArray()); flush() }
        parseLine(s.getInputStream().bufferedReader().readLine() ?: "")?.takeIf { it.first == "Model" }?.second
    }
} catch (_: Exception) { null }

/** Tries every host in parallel; returns host to model for those that answered. */
fun scan(hosts: List<String>, port: Int = 30001): Map<String, String> {
    val first = scanOnce(hosts, port)
    return if (first.isNotEmpty()) first else scanOnce(hosts, port) // a slow or just-booted amp can miss one pass
}

private fun scanOnce(hosts: List<String>, port: Int): Map<String, String> {
    val pool = Executors.newFixedThreadPool(64)
    val found = java.util.concurrent.ConcurrentHashMap<String, String>()
    hosts.forEach { h -> pool.execute { probe(h, port)?.let { found[h] = it } } }
    pool.shutdown(); pool.awaitTermination(30, TimeUnit.SECONDS)
    return found
}

/** All other addresses of the /24 networks of [own], the phone's Wi-Fi or Ethernet addresses. ponytail: assumes /24, which is what home boxes use. */
fun subnetHosts(own: List<InetAddress>): List<String> {
    val local = own.filter { it is Inet4Address && it.isSiteLocalAddress }.mapNotNull { it.hostAddress }
    return local.map { it.substringBeforeLast('.') }.distinct().flatMap { net -> (1..254).map { "$net.$it" } } - local.toSet()
}
