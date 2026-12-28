package com.opennfc.nfc

import android.nfc.tech.MifareClassic

/**
 * Reads a MIFARE Classic tag by trying each dictionary key per sector.
 * Returns decoded blocks (null where no key worked) and the keys that unlocked
 * each sector, so a later phase can persist them for cloning.
 */
object MifareClassicReader {

    data class Result(
        val blocks: List<ByteArray?>,
        val sectorKeys: List<Pair<ByteArray?, ByteArray?>>,
        val sectorCount: Int,
        val blockCount: Int,
        val sizeBytes: Int,
    )

    fun read(mc: MifareClassic, dictionary: List<ByteArray> = KeyDictionary.DEFAULT): Result {
        mc.connect()
        try {
            val sectorCount = mc.sectorCount
            val blocks = arrayOfNulls<ByteArray>(mc.blockCount)
            val keys = ArrayList<Pair<ByteArray?, ByteArray?>>(sectorCount)

            for (sector in 0 until sectorCount) {
                val keyA = dictionary.firstOrNull { runCatching { mc.authenticateSectorWithKeyA(sector, it) }.getOrDefault(false) }
                val keyB = dictionary.firstOrNull { runCatching { mc.authenticateSectorWithKeyB(sector, it) }.getOrDefault(false) }
                keys.add(keyA to keyB)

                val authKey = keyA ?: keyB ?: continue
                val useKeyA = keyA != null
                // re-auth with the chosen key before reading
                val ok = if (useKeyA) mc.authenticateSectorWithKeyA(sector, authKey)
                else mc.authenticateSectorWithKeyB(sector, authKey)
                if (!ok) continue

                val first = mc.sectorToBlock(sector)
                for (b in 0 until mc.getBlockCountInSector(sector)) {
                    val block = first + b
                    blocks[block] = runCatching { mc.readBlock(block) }.getOrNull()
                }
            }

            return Result(
                blocks = blocks.toList(),
                sectorKeys = keys,
                sectorCount = sectorCount,
                blockCount = mc.blockCount,
                sizeBytes = mc.size,
            )
        } finally {
            runCatching { mc.close() }
        }
    }
}
