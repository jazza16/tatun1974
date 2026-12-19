package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TacticalMeshRelayEngineTest {

    private fun sampleEnvelope(
        packetId: String = "PKT-1",
        hopCount: Int = 0,
        ttl: Int = 2,
        seenBy: List<String> = listOf("TRC-01"),
        priority: MeshPacketPriority = MeshPacketPriority.NORMAL,
        timestamp: Long = 1000L
    ) = MeshRelayEnvelope(
        packetId = packetId,
        originNodeId = "TRC-01",
        originNodeType = MeshNodeType.TRC_HP,
        viaNodeId = "TRC-01",
        hopCount = hopCount,
        ttl = ttl,
        seenBy = seenBy,
        priority = priority,
        payloadType = "SOS_BEACON",
        summaryText = "Evakuasi banjir",
        lat = -2.58,
        lon = 101.12,
        batteryPct = 80,
        rssiDbm = -72,
        timestamp = timestamp
    )

    @Test
    fun `forwarding respects ttl and seenBy loop prevention`() {
        val env = sampleEnvelope(hopCount = 0, ttl = 2, seenBy = listOf("TRC-01"))
        assertFalse(TacticalMeshRelayEngine.shouldForward(env, "TRC-01"))
        assertTrue(TacticalMeshRelayEngine.shouldForward(env, "TRC-02"))

        val hop1 = TacticalMeshRelayEngine.forwardEnvelope(env, "TRC-02", MeshNodeType.TRC_HP, -66, 78)
        assertNotNull(hop1)
        assertEquals(1, hop1!!.hopCount)
        assertTrue(hop1.seenBy.contains("TRC-02"))
        assertTrue(TacticalMeshRelayEngine.formatHopBadge(hop1.hopCount, hop1.ttl, hop1.originNodeId, hop1.viaNodeId).contains("HOP 1/2"))

        val hop2 = TacticalMeshRelayEngine.forwardEnvelope(hop1, "DRONE-01", MeshNodeType.DRONE_RELAY, -60, 70)
        assertNotNull(hop2)
        assertEquals(2, hop2!!.hopCount)

        val hop3 = TacticalMeshRelayEngine.forwardEnvelope(hop2, "GW-01", MeshNodeType.GATEWAY, -50, 100)
        assertNull(hop3)
    }

    @Test
    fun `dedupe keeps shortest hop, priority puts SOS first, and drone json roundtrips`() {
        val list = listOf(
            sampleEnvelope(packetId = "P-A", hopCount = 2, priority = MeshPacketPriority.NORMAL, timestamp = 10L),
            sampleEnvelope(packetId = "P-A", hopCount = 1, priority = MeshPacketPriority.NORMAL, timestamp = 20L),
            sampleEnvelope(packetId = "P-SOS", hopCount = 1, priority = MeshPacketPriority.SOS_CRITICAL, timestamp = 5L)
        )
        val deduped = TacticalMeshRelayEngine.dedupeByPacketId(list)
        assertEquals(2, deduped.size)
        assertEquals(1, deduped.first { it.packetId == "P-A" }.hopCount)

        val sorted = TacticalMeshRelayEngine.sortByPriority(deduped)
        assertEquals("P-SOS", sorted.first().packetId)

        val json = TacticalMeshRelayEngine.buildDroneSocketPayloadJson(sorted.first())
        val parsed = TacticalMeshRelayEngine.parseDroneSocketPayloadJson(json)
        assertTrue(parsed.isSuccess)
        assertEquals("P-SOS", parsed.getOrThrow().packetId)
        assertEquals(MeshPacketPriority.SOS_CRITICAL, parsed.getOrThrow().priority)
        assertFalse(TacticalMeshRelayEngine.canOperateMeshRelay("Warga"))
    }
}
