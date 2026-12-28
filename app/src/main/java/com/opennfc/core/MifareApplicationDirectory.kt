package com.opennfc.core

/**
 * Parses the MIFARE Application Directory (MAD, NXP AN10787). The MAD maps each
 * sector to a 2-byte Application ID (AID). Availability is signalled by the GPB
 * (sector-0 trailer byte 9): DA bit = MAD present, ADV bits = version 1 or 2.
 */
object MifareApplicationDirectory {

    data class Entry(val sector: Int, val aid: String, val label: String?)
    data class Mad(val available: Boolean, val version: Int, val multiApplication: Boolean, val entries: List<Entry>)

    // A few publicly documented AIDs/reserved values; unknown AIDs are shown raw.
    private val KNOWN = mapOf(
        "0000" to "free",
        "0001" to "defect",
        "0002" to "reserved",
        "0003" to "MAD directory",
        "0004" to "card admin",
        "0005" to "not applicable",
        "03E1" to "NFC Forum",
        "4851" to "transport",
    )

    fun parse(blocks: List<ByteArray?>): Mad? {
        val trailer0 = blocks.getOrNull(3) ?: return null
        if (trailer0.size < 10) return null
        val gpb = trailer0[9].toInt() and 0xFF
        val available = gpb and 0x80 != 0
        val version = gpb and 0x03
        val multiApp = gpb and 0x40 != 0
        if (!available || version == 0) return Mad(available, version, multiApp, emptyList())

        val entries = ArrayList<Entry>()
        readAids(blocks.getOrNull(1), blocks.getOrNull(2), startSector = 1, entries)
        if (version == 2) {
            // MAD2 lives in sector 16 (block 64 = trailer-relative blocks 64/65).
            readAids(blocks.getOrNull(64), blocks.getOrNull(65), startSector = 16, entries)
        }
        return Mad(available, version, multiApp, entries)
    }

    private fun readAids(block1: ByteArray?, block2: ByteArray?, startSector: Int, out: MutableList<Entry>) {
        // block1 bytes 2..15 = sectors start..start+6; block2 bytes 0..15 = next 8 sectors.
        var sector = startSector
        block1?.let { b ->
            var i = 2
            while (i + 1 < 16) { out.add(entry(sector++, b[i], b[i + 1])); i += 2 }
        }
        block2?.let { b ->
            var i = 0
            while (i + 1 < 16) { out.add(entry(sector++, b[i], b[i + 1])); i += 2 }
        }
    }

    private fun entry(sector: Int, lo: Byte, hi: Byte): Entry {
        val aid = "%02X%02X".format(hi.toInt() and 0xFF, lo.toInt() and 0xFF)
        return Entry(sector, aid, KNOWN[aid])
    }
}
