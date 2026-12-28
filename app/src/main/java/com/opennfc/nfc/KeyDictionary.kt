package com.opennfc.nfc

import com.opennfc.core.hexToBytes

/**
 * Well-known public MIFARE Classic keys tried during a dictionary read. These are
 * widely published factory/default keys (the std.keys set mirrored across MCT,
 * Proxmark and Flipper). Larger community dictionaries can be loaded at runtime
 * via [CustomKeyStore] and merged in; we do not bundle GPL-licensed key files.
 */
object KeyDictionary {
    private val WELL_KNOWN = listOf(
        "FFFFFFFFFFFF", // factory default
        "000000000000",
        "A0A1A2A3A4A5", // MAD / public transport
        "B0B1B2B3B4B5",
        "C0C1C2C3C4C5",
        "D0D1D2D3D4D5",
        "A0B0C0D0E0F0",
        "A1B1C1D1E1F1",
        "1A2B3C4D5E6F",
        "123456789ABC",
        "010203040506",
        "D3F7D3F7D3F7", // NDEF
        "AABBCCDDEEFF",
        "4D3A99C351DD",
        "1A982C7E459A",
        "714C5C886E97",
        "587EE5F9350F",
        "A0478CC39091",
        "533CB6C723F6",
        "8FD0A4F256E9",
        "B578F38A5C61",
        "96A301BCE267",
        "2BA9621E0A36",
        "00000FFE2488",
        "5C598C9C58B5",
        "E4D2770A89BE",
        "A64598A77478",
        "26940B21FF5D",
        "FC00018778F7",
        "00000000000A",
        "00000000000B",
        "100000000000",
        "AA0720018B7D",
        "27DD91F19022",
        "74A386AD0A6D",
        "BF1F4424AF76",
        "714C5C886E97",
        "47524F555041", // "GROUPA"
        "4752454EB90A",
    ).distinct().map { it.hexToBytes() }

    val DEFAULT: List<ByteArray> get() = WELL_KNOWN

    /** Built-in keys plus any imported custom keys, de-duplicated by hex value. */
    fun merged(extra: List<ByteArray>): List<ByteArray> {
        if (extra.isEmpty()) return WELL_KNOWN
        val seen = HashSet<String>()
        val out = ArrayList<ByteArray>(WELL_KNOWN.size + extra.size)
        for (k in WELL_KNOWN + extra) {
            if (k.size == 6 && seen.add(k.joinToString("") { "%02X".format(it) })) out.add(k)
        }
        return out
    }
}
