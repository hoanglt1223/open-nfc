package com.opennfc.nfc

import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.nfc.tech.NfcA
import com.opennfc.core.MifareLayout
import com.opennfc.model.ScannedCard

/**
 * Writes block 0 (UID) and data onto a UID-changeable "magic" MIFARE Classic.
 *
 * - Gen2 (CUID/FUID): block 0 is writable after a normal key auth — reliable on
 *   Android and the recommended card to buy.
 * - Gen1a: uses the 0x40/0x43 backdoor via raw NfcA frames. Android's NfcA always
 *   adds CRC and uses 8-bit framing, so the backdoor is best-effort and fails on
 *   many phones; prefer Gen2.
 */
object MagicCardWriter {

    data class Result(val success: Boolean, val method: String, val written: Int, val message: String)

    /** Writes the full card including block 0, trying Gen2 then Gen1a. */
    fun clone(tag: Tag, card: ScannedCard): Result {
        val gen2 = runCatching { writeGen2(tag, card) }.getOrNull()
        if (gen2 != null && gen2.success) return gen2
        val gen1a = runCatching { writeGen1a(tag, card) }.getOrNull()
        return gen1a ?: gen2 ?: Result(false, "none", 0, "Write failed: not a magic card or unsupported chip.")
    }

    /** Gen2: standard auth then writeBlock on every block, block 0 included. */
    fun writeGen2(tag: Tag, card: ScannedCard): Result {
        val mc = MifareClassic.get(tag) ?: return Result(false, "gen2", 0, "Not a MIFARE Classic tag.")
        var written = 0
        mc.connect()
        try {
            for (sector in 0 until mc.sectorCount) {
                val (keyA, keyB) = card.sectorKeys.getOrNull(sector) ?: (null to null)
                val authed = listOfNotNull(keyA, keyB, MifareClassic.KEY_DEFAULT).any {
                    runCatching { mc.authenticateSectorWithKeyA(sector, it) }.getOrDefault(false)
                }
                if (!authed) continue
                val first = mc.sectorToBlock(sector)
                for (b in 0 until mc.getBlockCountInSector(sector)) {
                    val block = first + b
                    if (MifareLayout.isTrailer(block)) continue // keep keys intact
                    val data = card.blocks.getOrNull(block) ?: continue
                    if (runCatching { mc.writeBlock(block, data.copyOf(16)); true }.getOrDefault(false)) written++
                }
            }
        } finally {
            runCatching { mc.close() }
        }
        val uidWritten = written > 0 && card.blocks.getOrNull(0) != null
        return Result(uidWritten, "gen2", written,
            if (written > 0) "Wrote $written blocks (gen2)." else "Auth failed — not gen2 or wrong key.")
    }

    /** Gen1a backdoor via raw frames. Best-effort; see class note. */
    fun writeGen1a(tag: Tag, card: ScannedCard): Result {
        val a = NfcA.get(tag) ?: return Result(false, "gen1a", 0, "Tag does not support NfcA.")
        a.connect()
        try {
            val unlock1 = runCatching { a.transceive(byteArrayOf(0x40)) }.getOrNull()
            val unlock2 = runCatching { a.transceive(byteArrayOf(0x43)) }.getOrNull()
            if (unlock1 == null || unlock2 == null) {
                return Result(false, "gen1a", 0, "Backdoor 0x40/0x43 rejected (phone cannot send 7-bit frames).")
            }
            var written = 0
            card.blocks.forEachIndexed { block, data ->
                if (data == null || MifareLayout.isTrailer(block)) return@forEachIndexed
                val sel = runCatching { a.transceive(byteArrayOf(0xA0.toByte(), block.toByte())) }.getOrNull()
                if (sel != null) {
                    val ack = runCatching { a.transceive(data.copyOf(16)) }.getOrNull()
                    if (ack != null) written++
                }
            }
            return Result(written > 0, "gen1a", written,
                if (written > 0) "Wrote $written blocks via gen1a backdoor." else "Backdoor opened but write failed.")
        } finally {
            runCatching { a.close() }
        }
    }
}
