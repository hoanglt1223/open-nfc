package com.opennfc.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HexTest {
    @Test fun roundTrip() {
        val bytes = byteArrayOf(0x04, 0xA2.toByte(), 0xB1.toByte(), 0xC3.toByte())
        assertEquals("04A2B1C3", Hex.toHex(bytes))
        assertTrue(bytes.contentEquals(Hex.toBytes("04 A2:B1C3")))
    }

    @Test fun formatUid() {
        assertEquals("04:A2:B1:C3", Hex.formatUid(Hex.toBytes("04A2B1C3")))
    }

    @Test(expected = IllegalArgumentException::class) fun oddLengthRejected() {
        Hex.toBytes("ABC")
    }
}

class MifareLayoutTest {
    @Test fun blockGeometry1k() {
        assertEquals(0, MifareLayout.firstBlockOf(0))
        assertEquals(4, MifareLayout.firstBlockOf(1))
        assertTrue(MifareLayout.isTrailer(3))
        assertFalse(MifareLayout.isTrailer(2))
        assertEquals(16, MifareLayout.sectorCountForBlocks(64))
    }

    @Test fun blockGeometry4k() {
        assertEquals(128, MifareLayout.firstBlockOf(32))
        assertEquals(16, MifareLayout.blocksInSector(32))
        assertEquals(40, MifareLayout.sectorCountForBlocks(256))
        assertTrue(MifareLayout.isTrailer(143)) // first 4k sector trailer
    }
}

class MifareAccessTest {
    // Standard transport trailer: keyA(6) FF..FF | access FF 07 80 69 | keyB(6)
    private val trailer = Hex.toBytes("FFFFFFFFFFFF" + "FF078069" + "FFFFFFFFFFFF")

    @Test fun validTransportConfig() {
        assertTrue(MifareAccess.isValid(trailer))
        val decoded = MifareAccess.decode(trailer)!!
        assertEquals(0b000, decoded[0].code) // data blocks: transport
        assertEquals(0b001, decoded[3].code) // trailer
    }

    @Test fun detectsCorruptedAccessBits() {
        val bad = trailer.copyOf()
        bad[7] = 0x00
        assertFalse(MifareAccess.isValid(bad))
    }
}
