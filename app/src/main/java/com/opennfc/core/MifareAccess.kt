package com.opennfc.core

/**
 * Decodes MIFARE Classic sector-trailer access bits (bytes 6..8). For each of
 * the 4 block positions in a sector it yields the (C1,C2,C3) code and a human
 * description. Non-inverted copies are read; integrity vs the inverted copies
 * is checked in [isValid].
 */
object MifareAccess {

    data class BlockAccess(val c1: Int, val c2: Int, val c3: Int, val description: String) {
        val code: Int get() = (c1 shl 2) or (c2 shl 1) or c3
    }

    /** @param trailer the 16-byte sector trailer block. */
    fun decode(trailer: ByteArray): List<BlockAccess>? {
        if (trailer.size < 9) return null
        val b7 = trailer[7].toInt() and 0xFF
        val b8 = trailer[8].toInt() and 0xFF
        return (0..3).map { i ->
            val c1 = (b7 shr (4 + i)) and 1
            val c2 = (b8 shr i) and 1
            val c3 = (b8 shr (4 + i)) and 1
            val isTrailer = i == 3
            BlockAccess(c1, c2, c3, describe(c1, c2, c3, isTrailer))
        }
    }

    /** Verifies the inverted copies (bytes 6 and low nibble of 7) match. */
    fun isValid(trailer: ByteArray): Boolean {
        if (trailer.size < 9) return false
        val b6 = trailer[6].toInt() and 0xFF
        val b7 = trailer[7].toInt() and 0xFF
        val b8 = trailer[8].toInt() and 0xFF
        val c1 = (b7 shr 4) and 0xF
        val c2 = b8 and 0xF
        val c3 = (b8 shr 4) and 0xF
        val c1Inv = b6 and 0xF
        val c2Inv = (b6 shr 4) and 0xF
        val c3Inv = b7 and 0xF
        return (c1 xor c1Inv) == 0xF && (c2 xor c2Inv) == 0xF && (c3 xor c3Inv) == 0xF
    }

    private fun describe(c1: Int, c2: Int, c3: Int, trailer: Boolean): String {
        val code = (c1 shl 2) or (c2 shl 1) or c3
        return if (trailer) when (code) {
            0b000 -> "KeyA: wr by A; Access: rd by A; KeyB: rd/wr by A"
            0b010 -> "KeyA: none; Access: rd by A; KeyB: none"
            0b100 -> "KeyA: wr by B; Access: rd by A/B; KeyB: wr by B"
            0b110 -> "KeyA: none; Access: rd by A/B; KeyB: none"
            0b001 -> "KeyA: wr by A; Access: rd/wr by A; KeyB: rd/wr by A"
            0b011 -> "KeyA: wr by B; Access: rd/wr by A/B; KeyB: wr by B"
            0b101 -> "KeyA: none; Access: rd/wr by B; KeyB: none"
            else -> "KeyA: none; Access: rd by A/B; KeyB: none (locked)"
        } else when (code) {
            0b000 -> "rd/wr/incr/decr by A|B (transport)"
            0b010 -> "rd by A|B; no write"
            0b100 -> "rd by A|B; wr by B"
            0b110 -> "rd by A|B; wr/decr by B; incr by B"
            0b001 -> "rd by A|B; decr by A|B (value block)"
            0b011 -> "rd/wr by B"
            0b101 -> "rd by B; no write"
            else -> "no access"
        }
    }
}
