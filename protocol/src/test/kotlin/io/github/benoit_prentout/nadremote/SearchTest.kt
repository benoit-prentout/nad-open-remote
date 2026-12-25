package io.github.benoit_prentout.nadremote

import java.net.InetAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchTest {
    private fun ip(s: String) = InetAddress.getByName(s)

    @Test fun scansTheRestOfTheSubnet() {
        val hosts = subnetHosts(listOf(ip("192.168.1.30")))
        assertEquals(253, hosts.size)
        assertFalse("192.168.1.30" in hosts)
        assertTrue("192.168.1.1" in hosts && "192.168.1.254" in hosts)
    }

    @Test fun sameSubnetIsScannedOnce() {
        val hosts = subnetHosts(listOf(ip("192.168.1.30"), ip("192.168.1.31")))
        assertEquals(252, hosts.size)
        assertEquals(hosts.distinct(), hosts)
    }

    @Test fun ignoresIpv6AndPublicAddresses() { assertEquals(emptyList(), subnetHosts(listOf(ip("fe80::1"), ip("8.8.8.8")))) }

    @Test fun searchesOnlyWhenVisibleIdleAndWithoutAmp() {
        for (visible in listOf(true, false)) for (hasState in listOf(true, false)) for (scanning in listOf(true, false))
            assertEquals(visible && !hasState && !scanning, shouldSearch(visible, hasState, scanning))
    }

    @Test fun outcomes() {
        val one = mapOf("192.168.1.9" to "NADC338"); val two = one + ("192.168.1.10" to "NADC368")
        assertEquals(ScanOutcome.Ignore, scanOutcome(one, visible = false, hasState = false))
        assertEquals(ScanOutcome.Ignore, scanOutcome(one, visible = true, hasState = true))
        assertEquals(ScanOutcome.NoAmp, scanOutcome(emptyMap(), visible = true, hasState = false))
        assertEquals(ScanOutcome.Connect("192.168.1.9"), scanOutcome(one, visible = true, hasState = false))
        assertEquals(ScanOutcome.Choose(two), scanOutcome(two, visible = true, hasState = false))
    }
}
