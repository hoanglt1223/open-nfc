package com.opennfc.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

class ValueBlockTest {
    @Test fun decodesValidValueBlock() {
        // value = 100 (0x64 LE), address = 5
        val b = Hex.toBytes("64000000" + "9BFFFFFF" + "64000000" + "05FA05FA")
        val v = ValueBlock.decode(b)!!
        assertEquals(100, v.value)
        assertEquals(5, v.address)
    }

    @Test fun rejectsNonValueBlock() {
        assertNull(ValueBlock.decode(Hex.toBytes("00112233445566778899AABBCCDDEEFF")))
    }
}

class MadTest {
    @Test fun parsesMad1Aids() {
        val blocks = arrayOfNulls<ByteArray>(64).toMutableList()
        // trailer = keyA(6) + access(3: FF0780) + GPB(1) + keyB(6);
        // GPB = DA(0x80) | MA(0x40) | ADV v1(0x01) = 0xC1
        blocks[3] = Hex.toBytes("A0A1A2A3A4A5" + "FF0780" + "C1" + "FFFFFFFFFFFF")
        // block1: crc, info, then sector1 AID stored lo=E1 hi=03 -> "03E1"
        blocks[1] = Hex.toBytes("0001" + "E103" + "0000".repeat(6))
        blocks[2] = ByteArray(16)
        val mad = MifareApplicationDirectory.parse(blocks)!!
        assertTrue(mad.available)
        assertEquals(1, mad.version)
        val s1 = mad.entries.first { it.sector == 1 }
        assertEquals("03E1", s1.aid)
        assertEquals("NFC Forum", s1.label)
    }
}

class TagIdentityTest {
    @Test fun manufacturerFromUid() {
        assertEquals("NXP Semiconductors", TagIdentity.manufacturer(Hex.toBytes("04A2B1C3")))
        assertNull(TagIdentity.manufacturer(Hex.toBytes("FFA2B1C3")))
    }

    @Test fun modelFromSakAndVersion() {
        assertEquals("MIFARE Classic 1K", TagIdentity.model(0x08, null, null))
        assertEquals("MIFARE Classic 4K", TagIdentity.model(0x18, null, null))
        // GET_VERSION: header,vendor,productType=04(NTAG),subtype,major,minor,storage=11(215),protocol
        val v = Hex.toBytes("0004040201001103")
        assertEquals("NTAG215", TagIdentity.model(0x00, null, v))
    }
}

class DumpDiffTest {
    @Test fun detectsChangedBytes() {
        val a = listOf(Hex.toBytes("00112233"), Hex.toBytes("AABBCCDD"))
        val b = listOf(Hex.toBytes("00112233"), Hex.toBytes("AABB99DD"))
        val r = DumpDiff.compare(a, b)
        assertEquals(1, r.changedBlocks)
        assertEquals(1, r.diffs.size)
        assertEquals(1, r.diffs[0].block)
        assertEquals(listOf(2), r.diffs[0].changedBytes)
    }

    @Test fun identicalDumps() {
        val a = listOf(Hex.toBytes("00112233"))
        assertTrue(DumpDiff.compare(a, a).identical)
    }
}

class KeyDictionaryTest {
    @Test fun mergeDedupesAndKeepsValid() {
        val extra = listOf(Hex.toBytes("FFFFFFFFFFFF"), Hex.toBytes("A1A2A3A4A5A6"))
        val merged = com.opennfc.nfc.KeyDictionary.merged(extra)
        // FFFFFFFFFFFF already built-in -> not duplicated; new key added once
        assertEquals(1, merged.count { Hex.toHex(it) == "A1A2A3A4A5A6" })
        assertEquals(1, merged.count { Hex.toHex(it) == "FFFFFFFFFFFF" })
    }
}

class CardMatcherTest {
    private val dumpA = listOf(Hex.toBytes("00112233"), Hex.toBytes("AABBCCDD"))

    @Test fun matchesSameUidCaseInsensitive() {
        val saved = listOf(CardMatcher.Candidate("04A2B1C3", emptyList()))
        val m = CardMatcher.match("04a2b1c3", emptyList(), saved)!!
        assertEquals(0, m.index)
        assertFalse(m.dumpIdentical)
    }

    @Test fun flagsIdenticalDump() {
        val saved = listOf(
            CardMatcher.Candidate("DE", emptyList()),
            CardMatcher.Candidate("04A2B1C3", dumpA),
        )
        val m = CardMatcher.match("04A2B1C3", dumpA, saved)!!
        assertEquals(1, m.index)
        assertTrue(m.dumpIdentical)
    }

    @Test fun sameUidDifferentDumpNotIdentical() {
        val other = listOf(Hex.toBytes("00112233"), Hex.toBytes("AABB99DD"))
        val saved = listOf(CardMatcher.Candidate("04A2B1C3", other))
        val m = CardMatcher.match("04A2B1C3", dumpA, saved)!!
        assertFalse(m.dumpIdentical)
    }

    @Test fun noMatchForDifferentUid() {
        val saved = listOf(CardMatcher.Candidate("FFFFFFFF", dumpA))
        assertNull(CardMatcher.match("04A2B1C3", dumpA, saved))
    }

    @Test fun blocklessScanNeverIdentical() {
        // Two UID-only cards (no readable blocks) must not be reported identical.
        val saved = listOf(CardMatcher.Candidate("04A2B1C3", emptyList()))
        val m = CardMatcher.match("04A2B1C3", emptyList(), saved)!!
        assertFalse(m.dumpIdentical)
    }
}

class SecurityAuditTest {
    private val ff = Hex.toBytes("FFFFFFFFFFFF")
    private val custom = Hex.toBytes("112233445566")

    private fun card(
        type: com.opennfc.model.CardType = com.opennfc.model.CardType.MIFARE_CLASSIC,
        sectorCount: Int = 0,
        keys: List<Pair<ByteArray?, ByteArray?>> = emptyList(),
        blocks: List<ByteArray?> = emptyList(),
    ) = com.opennfc.model.ScannedCard(
        uid = Hex.toBytes("04A2B1C3"),
        cardType = type,
        technologies = emptyList(),
        sectorCount = sectorCount,
        sectorKeys = keys,
        blocks = blocks,
    )

    private fun levels(c: com.opennfc.model.ScannedCard) =
        SecurityAudit.audit(c).findings.map { it.level }

    @Test fun allDefaultKeysIsBad() {
        val keys = List(3) { ff to ff }
        val report = SecurityAudit.audit(card(sectorCount = 3, keys = keys, blocks = listOf(ff)))
        assertTrue(report.findings.any { it.level == SecurityAudit.Level.BAD })
    }

    @Test fun mixedDefaultKeysWarns() {
        val keys = listOf(ff to custom, custom to custom)
        val report = SecurityAudit.audit(card(sectorCount = 4, keys = keys, blocks = listOf(ff)))
        assertTrue(report.findings.any { it.level == SecurityAudit.Level.WARN })
    }

    @Test fun noDefaultKeysHasNoBad() {
        val keys = listOf(custom to custom)
        val report = SecurityAudit.audit(card(sectorCount = 16, keys = keys, blocks = listOf(ff)))
        assertFalse(report.findings.any { it.level == SecurityAudit.Level.BAD })
    }

    @Test fun uidOnlyClassicWarnsClonable() {
        val report = SecurityAudit.audit(card(sectorCount = 0, keys = emptyList(), blocks = emptyList()))
        assertTrue(report.findings.any { it.level == SecurityAudit.Level.WARN })
    }

    @Test fun neverEmpty() {
        assertTrue(levels(card(type = com.opennfc.model.CardType.NFC_V)).isNotEmpty())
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
