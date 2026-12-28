package com.opennfc.io

import com.opennfc.model.ScannedCard

/** Raw binary dump: blockCount * 16 bytes, unread blocks written as zeros. */
object DumpCodec {
    private const val BLOCK = 16

    fun encode(card: ScannedCard): ByteArray {
        val count = card.blockCount.coerceAtLeast(card.blocks.size)
        val out = ByteArray(count * BLOCK)
        card.blocks.forEachIndexed { i, block ->
            block?.copyInto(out, i * BLOCK, 0, minOf(block.size, BLOCK))
        }
        return out
    }

    /** Splits a raw dump into 16-byte blocks (all considered known). */
    fun decode(bytes: ByteArray): List<ByteArray> =
        (0 until bytes.size / BLOCK).map { bytes.copyOfRange(it * BLOCK, it * BLOCK + BLOCK) }
}
