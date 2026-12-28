package com.opennfc.core

/**
 * Decodes a MIFARE Classic value block. Layout: value(4, LE) | ~value(4) |
 * value(4) | addr | ~addr | addr | ~addr. Returns null when the integrity
 * pattern does not hold, so callers can tell a value block from raw data.
 */
object ValueBlock {

    data class Value(val value: Int, val address: Int)

    fun decode(block: ByteArray): Value? {
        if (block.size != 16) return null
        val v1 = le(block, 0)
        val v2Inv = le(block, 4)
        val v3 = le(block, 8)
        if (v1 != v3) return null
        if (v1 != v2Inv.inv()) return null

        val a0 = block[12].toInt() and 0xFF
        val a1 = block[13].toInt() and 0xFF
        val a2 = block[14].toInt() and 0xFF
        val a3 = block[15].toInt() and 0xFF
        if (a0 != a2 || a1 != a3 || a0 != (a1.inv() and 0xFF)) return null

        return Value(v1, a0)
    }

    private fun le(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)
}
