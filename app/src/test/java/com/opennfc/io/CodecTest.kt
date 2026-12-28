package com.opennfc.io

import com.opennfc.core.Hex
import com.opennfc.model.CardType
import com.opennfc.model.ScannedCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CodecTest {

    private fun sampleCard(): ScannedCard {
        val blocks = List(8) { i ->
            if (i == 5) null else ByteArray(16) { (i * 16 + it).toByte() }
        }
        return ScannedCard(
            uid = Hex.toBytes("04A2B1C3"),
            cardType = CardType.MIFARE_CLASSIC,
            technologies = listOf("MifareClassic", "NfcA"),
            sak = 0x08,
            atqa = Hex.toBytes("0400"),
            sectorCount = 2,
            blockCount = 8,
            sizeBytes = 128,
            blocks = blocks,
            sectorKeys = listOf(
                Hex.toBytes("FFFFFFFFFFFF") to Hex.toBytes("A0A1A2A3A4A5"),
                null to null,
            ),
            scannedAt = 1_700_000_000_000,
        )
    }

    @Test fun jsonRoundTripPreservesEverything() {
        val card = sampleCard()
        val back = JsonCodec.decode(JsonCodec.encode(card))
        assertEquals(card.uidHex, back.uidHex)
        assertEquals(card.cardType, back.cardType)
        assertEquals(card.sectorCount, back.sectorCount)
        assertNull(back.blocks[5])
        assertTrue(card.blocks[0]!!.contentEquals(back.blocks[0]!!))
        assertTrue(back.sectorKeys[0].first!!.contentEquals(Hex.toBytes("FFFFFFFFFFFF")))
        assertNull(back.sectorKeys[1].first)
    }

    @Test fun mctRoundTripPreservesKnownBlocks() {
        val card = sampleCard()
        val decoded = MctCodec.decode(MctCodec.encode(card))
        assertTrue(card.blocks[0]!!.contentEquals(decoded[0]!!))
        assertNull(decoded[5]) // unread block stays unknown
    }

    @Test fun binDumpHasFixedSize() {
        val card = sampleCard()
        val bin = DumpCodec.encode(card)
        assertEquals(8 * 16, bin.size)
        // Unread block 5 is zero-filled
        assertTrue(bin.copyOfRange(5 * 16, 6 * 16).all { it == 0.toByte() })
        assertEquals(8, DumpCodec.decode(bin).size)
    }
}
