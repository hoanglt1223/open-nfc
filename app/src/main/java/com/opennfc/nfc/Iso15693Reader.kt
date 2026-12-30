package com.opennfc.nfc

import android.nfc.tech.NfcV

/**
 * Free read of an ISO 15693 (NfcV) tag: reads single blocks (command 0x20) from block
 * 0 upward until a read fails or a sane cap is hit. Non-addressed mode (single tag in
 * field). Best-effort; returns the blocks read so far.
 */
object Iso15693Reader {
    private const val MAX_BLOCKS = 64
    private const val FLAG_HIGH_DATA_RATE = 0x02
    private const val CMD_READ_SINGLE_BLOCK = 0x20

    fun read(nfcV: NfcV): List<ByteArray?> = runCatching {
        nfcV.connect()
        val blocks = ArrayList<ByteArray?>()
        for (block in 0 until MAX_BLOCKS) {
            blocks.add(readBlock(nfcV, block) ?: break)
        }
        blocks.toList()
    }.getOrDefault(emptyList()).also { runCatching { nfcV.close() } }

    private fun readBlock(nfcV: NfcV, block: Int): ByteArray? = runCatching {
        val cmd = byteArrayOf(FLAG_HIGH_DATA_RATE.toByte(), CMD_READ_SINGLE_BLOCK.toByte(), block.toByte())
        val resp = nfcV.transceive(cmd)
        // resp[0] = response flags; bit0 set => error.
        if (resp.isEmpty() || (resp[0].toInt() and 0x01) != 0) null
        else resp.copyOfRange(1, resp.size)
    }.getOrNull()
}
