package com.opennfc.core

/** Static MIFARE Classic geometry, independent of hardware, for codecs and views. */
object MifareLayout {
    /** First block number of [sector] for a standard 1K/4K layout. */
    fun firstBlockOf(sector: Int): Int =
        if (sector < 32) sector * 4 else 128 + (sector - 32) * 16

    fun blocksInSector(sector: Int): Int = if (sector < 32) 4 else 16

    /** Number of sectors given a total block count (64 -> 16, 256 -> 40). */
    fun sectorCountForBlocks(blockCount: Int): Int = when {
        blockCount <= 64 -> blockCount / 4
        else -> 32 + (blockCount - 128) / 16
    }

    fun isTrailer(block: Int): Boolean {
        val sector = sectorOf(block)
        return block == firstBlockOf(sector) + blocksInSector(sector) - 1
    }

    fun sectorOf(block: Int): Int =
        if (block < 128) block / 4 else 32 + (block - 128) / 16
}
