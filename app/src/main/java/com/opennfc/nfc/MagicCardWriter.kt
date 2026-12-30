package com.opennfc.nfc

import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.nfc.tech.NfcA
import com.opennfc.core.MifareLayout
import com.opennfc.model.ScannedCard

/**
 * Writes block 0 (UID) and data onto a UID-changeable "magic" MIFARE Classic.
 *
 * A faithful clone must also restore each sector trailer with the ORIGINAL keys,
 * otherwise the data lands on the card but the sectors keep the magic card's
 * default keys and a reader that authenticates with the real keys is rejected.
 * KeyA always reads back as zeros, so trailers are rebuilt from the keys recovered
 * during the scan ([ScannedCard.sectorKeys]), not from the raw trailer bytes.
 *
 * - Gen2 (CUID/FUID): block 0 is writable after a normal key auth, reliable on Android.
 * - Gen1a: uses the 0x40/0x43 backdoor via raw NfcA frames. Best-effort; prefer Gen2.
 */
object MagicCardWriter {

    private val DEFAULT_ACCESS = byteArrayOf(0xFF.toByte(), 0x07, 0x80.toByte(), 0x69)

    data class Result(val success: Boolean, val method: String, val written: Int, val message: String)

    /** Writes the full card including block 0 and rebuilt trailers, trying Gen2 then Gen1a. */
    fun clone(tag: Tag, card: ScannedCard): Result {
        val gen2 = runCatching { writeGen2(tag, card) }.getOrNull()
        if (gen2 != null && gen2.success) return gen2
        val gen1a = runCatching { writeGen1a(tag, card) }.getOrNull()
        if (gen1a != null && gen1a.success) return gen1a
        // Both paths wrote data but neither changed the UID. The card is not a
        // writable-UID magic card this phone can drive.
        if ((gen2?.written ?: 0) > 0 || (gen1a?.written ?: 0) > 0) {
            return Result(false, "none", maxOf(gen2?.written ?: 0, gen1a?.written ?: 0),
                "Data cloned but the UID would not change. This magic card needs the gen1a backdoor, which this phone blocks. Use a true gen2/CUID card, or a Proxmark/Flipper for the UID.")
        }
        return gen1a ?: gen2 ?: Result(false, "none", 0, "Write failed: not a magic card or unsupported chip.")
    }

    /**
     * Rebuilds a sector trailer: recovered keyA + original access bytes + recovered keyB.
     * Falls back to readable keyB bytes, then the default key, so a reader using the
     * real keys can still authenticate the clone.
     */
    private fun trailerFor(card: ScannedCard, sector: Int, trailerBlock: Int): ByteArray {
        val stored = card.blocks.getOrNull(trailerBlock)
        val (recA, recB) = card.sectorKeys.getOrNull(sector) ?: (null to null)
        val keyA = (recA ?: MifareClassic.KEY_DEFAULT).copyOf(6)
        val access = stored?.takeIf { it.size >= 10 }?.copyOfRange(6, 10) ?: DEFAULT_ACCESS
        val storedKeyB = stored?.takeIf { it.size >= 16 }?.copyOfRange(10, 16)?.takeIf { b -> b.any { it.toInt() != 0 } }
        val keyB = (recB ?: storedKeyB ?: MifareClassic.KEY_DEFAULT).copyOf(6)
        return keyA + access + keyB
    }

    /** Gen2: auth (default on a blank magic card), write data blocks, then the rebuilt trailer. */
    fun writeGen2(tag: Tag, card: ScannedCard): Result {
        val mc = MifareClassic.get(tag) ?: return Result(false, "gen2", 0, "Not a MIFARE Classic tag.")
        var written = 0
        var sectorsMissingKeys = 0
        var block0Written = false
        val hasBlock0 = card.blocks.getOrNull(0) != null
        mc.connect()
        try {
            for (sector in 0 until mc.sectorCount) {
                val (keyA, keyB) = card.sectorKeys.getOrNull(sector) ?: (null to null)
                if (keyA == null && keyB == null) sectorsMissingKeys++
                val authed = listOfNotNull(keyA, keyB, MifareClassic.KEY_DEFAULT).any {
                    runCatching { mc.authenticateSectorWithKeyA(sector, it) }.getOrDefault(false)
                } || runCatching { mc.authenticateSectorWithKeyB(sector, MifareClassic.KEY_DEFAULT) }.getOrDefault(false)
                if (!authed) continue

                val first = mc.sectorToBlock(sector)
                val count = mc.getBlockCountInSector(sector)
                for (b in 0 until count) {
                    val block = first + b
                    val data = if (b == count - 1) trailerFor(card, sector, block)
                    else card.blocks.getOrNull(block) ?: continue
                    val ok = runCatching { mc.writeBlock(block, data.copyOf(16)); true }.getOrDefault(false)
                    if (ok) written++
                    // Many "magic" cards ACK a block-0 write but silently keep their own
                    // UID (they are gen1a, not gen2). Read it back to confirm the UID
                    // actually changed; if not, gen2 failed and clone() tries the backdoor.
                    if (block == 0 && ok) {
                        val back = runCatching { mc.readBlock(0) }.getOrNull()
                        block0Written = back != null && back.copyOfRange(0, 4).contentEquals(data.copyOfRange(0, 4))
                    }
                }
            }
        } finally {
            runCatching { mc.close() }
        }
        // A faithful UID clone requires block 0 to actually take. If the card only
        // ACKs it (gen1a), report failure so clone() falls through to the backdoor.
        val success = if (hasBlock0) block0Written else written > 0
        val warn = if (sectorsMissingKeys > 0) " ($sectorsMissingKeys sectors had no recovered key, cloned with default)." else ""
        val msg = when {
            written == 0 -> "Auth failed, not gen2 or wrong key."
            hasBlock0 && !block0Written -> "Data cloned but the UID did not change (card is not true gen2), trying gen1a backdoor."
            else -> "Wrote $written blocks incl. trailers (gen2).$warn"
        }
        return Result(success, "gen2", written, msg)
    }

    /** Gen1a backdoor via raw frames. Best-effort; writes data then rebuilt trailers. */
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
            val blockCount = card.blockCount.coerceAtLeast(card.blocks.size)
            for (block in 0 until blockCount) {
                val isTrailer = MifareLayout.isTrailer(block)
                val data = if (isTrailer) trailerFor(card, MifareLayout.sectorOf(block), block)
                else card.blocks.getOrNull(block) ?: continue
                val sel = runCatching { a.transceive(byteArrayOf(0xA0.toByte(), block.toByte())) }.getOrNull() ?: continue
                val ack = runCatching { a.transceive(data.copyOf(16)) }.getOrNull()
                if (ack != null) written++
            }
            // Confirm the UID actually changed by reading block 0 back through the backdoor.
            val target = card.blocks.getOrNull(0)
            val back = runCatching { a.transceive(byteArrayOf(0x30, 0x00)) }.getOrNull()
            val uidChanged = target != null && back != null && back.size >= 4 &&
                back.copyOfRange(0, 4).contentEquals(target.copyOfRange(0, 4))
            return Result(uidChanged, "gen1a", written,
                when {
                    written == 0 -> "Backdoor opened but write failed."
                    uidChanged -> "Wrote $written blocks incl. UID and trailers via gen1a backdoor."
                    else -> "Backdoor wrote data but UID did not change."
                })
        } finally {
            runCatching { a.close() }
        }
    }
}
