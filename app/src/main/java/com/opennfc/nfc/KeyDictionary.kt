package com.opennfc.nfc

import com.opennfc.core.hexToBytes

/**
 * Well-known MIFARE Classic keys tried during a dictionary read. Mirrors the
 * std.keys set shipped with MIFARE Classic Tool. Users can extend this at
 * runtime (loaded from a file) in a later phase.
 */
object KeyDictionary {
    val DEFAULT: List<ByteArray> = listOf(
        "FFFFFFFFFFFF", // factory default
        "000000000000",
        "A0A1A2A3A4A5", // MAD key A
        "D3F7D3F7D3F7", // NDEF
        "B0B1B2B3B4B5",
        "4D3A99C351DD",
        "1A982C7E459A",
        "AABBCCDDEEFF",
        "714C5C886E97",
        "587EE5F9350F",
        "A0478CC39091",
        "533CB6C723F6",
        "8FD0A4F256E9",
    ).map { it.hexToBytes() }
}
