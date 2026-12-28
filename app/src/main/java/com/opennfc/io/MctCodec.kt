package com.opennfc.io

import com.opennfc.core.Hex
import com.opennfc.core.MifareLayout
import com.opennfc.model.ScannedCard

/**
 * MIFARE Classic Tool (.mct) text format:
 *   +Sector: 0
 *   <32 hex chars per block>        (unread -> 32 dashes)
 * Interoperable with the MCT app for backup/restore.
 */
object MctCodec {
    private const val UNKNOWN = "--------------------------------"

    fun encode(card: ScannedCard): String {
        val sectors = if (card.sectorCount > 0) card.sectorCount
        else MifareLayout.sectorCountForBlocks(card.blocks.size)
        val sb = StringBuilder()
        for (sector in 0 until sectors) {
            sb.append("+Sector: ").append(sector).append('\n')
            val first = MifareLayout.firstBlockOf(sector)
            for (b in 0 until MifareLayout.blocksInSector(sector)) {
                val block = card.blocks.getOrNull(first + b)
                sb.append(if (block != null) Hex.toHex(block) else UNKNOWN).append('\n')
            }
        }
        return sb.toString()
    }

    /** Returns blocks indexed by absolute block number (null = unknown). */
    fun decode(text: String): List<ByteArray?> {
        val blocks = sortedMapOf<Int, ByteArray?>()
        var sector = -1
        var offset = 0
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.isEmpty() -> Unit
                line.startsWith("+Sector:") -> {
                    sector = line.substringAfter(":").trim().toInt()
                    offset = 0
                }
                sector >= 0 -> {
                    val block = MifareLayout.firstBlockOf(sector) + offset
                    blocks[block] = if (line.all { it == '-' }) null else Hex.toBytes(line)
                    offset++
                }
            }
        }
        val max = (blocks.keys.maxOrNull() ?: -1) + 1
        return (0 until max).map { blocks[it] }
    }
}
