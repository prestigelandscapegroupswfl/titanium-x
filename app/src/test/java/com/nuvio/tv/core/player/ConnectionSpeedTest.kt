package com.nuvio.tv.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionSpeedTest {
    private val found = mutableListOf<Pair<Long, Boolean>>()
    private val window = SpeedWindow { bps, first -> found += bps to first }

    /** [bytesPerTick] every 100 ms from [fromMs] to [toMs]. */
    private fun download(fromMs: Long, toMs: Long, bytesPerTick: Int) {
        for (now in fromMs..toMs step 100) window.add(bytesPerTick, now)
    }

    @Test
    fun `measures a steady download`() {
        download(1_000, 6_000, 1_000_000)
        assertEquals(1, found.size)
        assertTrue(found[0].second)
        assertEquals(80_000_000.0, found[0].first.toDouble(), 4_000_000.0)
    }

    @Test
    fun `keeps the best and ignores the trickle of a full buffer`() {
        download(1_000, 6_000, 1_000_000)
        download(6_100, 20_000, 100_000)
        assertEquals(1, found.size)
    }

    @Test
    fun `what piled up during a pause does not count`() {
        download(1_000, 6_000, 1_000_000)
        window.add(60_000_000, 30_000)
        download(30_100, 36_000, 1_000_000)
        assertEquals(1, found.size)
    }

    @Test
    fun `home network and this device are not the internet`() {
        listOf("127.0.0.1", "localhost", "192.168.1.5", "10.0.0.2", "172.20.1.1", "nas.local", "nas", "[::1]", "fe80::1", null)
            .forEach { assertFalse("$it", ConnectionSpeed.isInternetHost(it)) }
        listOf("example.com", "8.8.8.8", "172.40.1.1", "2606:4700::1").forEach {
            assertTrue(it, ConnectionSpeed.isInternetHost(it))
        }
    }
}
