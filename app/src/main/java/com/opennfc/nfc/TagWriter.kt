package com.opennfc.nfc

import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import com.opennfc.core.MifareLayout
import com.opennfc.model.CardType
import com.opennfc.model.ScannedCard

/**
 * Writes a stored [ScannedCard] onto a *writable* physical tag of the same kind.
 * Normal MIFARE Classic tags keep block 0 (UID) read-only — to clone the UID use
 * [MagicCardWriter] instead. Sector trailers are skipped to avoid bricking a card.
 */
object TagWriter {

    data class Result(val written: Int, val skipped: Int, val failed: Int, val messages: List<String>) {
        val ok: Boolean get() = failed == 0 && written > 0
    }

    fun write(tag: Tag, card: ScannedCard, includeTrailers: Boolean = false): Result = when (card.cardType) {
        CardType.MIFARE_CLASSIC -> writeClassic(tag, card, includeTrailers)
        CardType.MIFARE_ULTRALIGHT -> writeUltralight(tag, card)
        else -> Result(0, 0, 0, listOf("Write not supported for ${card.cardType.label}."))
    }

    private fun writeClassic(tag: Tag, card: ScannedCard, includeTrailers: Boolean): Result {
        val mc = MifareClassic.get(tag) ?: return Result(0, 0, 1, listOf("Not a MIFARE Classic tag."))
        var written = 0; var skipped = 0; var failed = 0
        val msgs = mutableListOf<String>()
        mc.connect()
        try {
            for (sector in 0 until minOf(mc.sectorCount, card.sectorKeys.size.coerceAtLeast(mc.sectorCount))) {
                val (keyA, keyB) = card.sectorKeys.getOrNull(sector) ?: (null to null)
                val authed = (keyA != null && runCatching { mc.authenticateSectorWithKeyA(sector, keyA) }.getOrDefault(false)) ||
                    (keyB != null && runCatching { mc.authenticateSectorWithKeyB(sector, keyB) }.getOrDefault(false)) ||
                    runCatching { mc.authenticateSectorWithKeyA(sector, MifareClassic.KEY_DEFAULT) }.getOrDefault(false)
                if (!authed) { skipped += MifareLayout.blocksInSector(sector); continue }

                val first = mc.sectorToBlock(sector)
                for (b in 0 until mc.getBlockCountInSector(sector)) {
                    val block = first + b
                    val data = card.blocks.getOrNull(block)
                    if (data == null) { skipped++; continue }
                    if (block == 0) { skipped++; continue } // manufacturer block
                    if (MifareLayout.isTrailer(block) && !includeTrailers) { skipped++; continue }
                    val wrote = runCatching { mc.writeBlock(block, data.copyOf(16)); true }.getOrDefault(false)
                    if (wrote) written++ else { failed++; msgs += "Write failed: block $block" }
                }
            }
        } finally {
            runCatching { mc.close() }
        }
        return Result(written, skipped, failed, msgs)
    }

    private fun writeUltralight(tag: Tag, card: ScannedCard): Result {
        val mu = MifareUltralight.get(tag) ?: return Result(0, 0, 1, listOf("Not an Ultralight tag."))
        var written = 0; var skipped = 0; var failed = 0
        val msgs = mutableListOf<String>()
        mu.connect()
        try {
            // Pages 0-3 are UID/lock/OTP (read-only); user data starts at page 4.
            card.blocks.forEachIndexed { page, data ->
                if (page < 4 || data == null) { skipped++; return@forEachIndexed }
                val wrote = runCatching { mu.writePage(page, data.copyOf(4)); true }.getOrDefault(false)
                if (wrote) written++ else { failed++; msgs += "Write failed: page $page" }
            }
        } finally {
            runCatching { mu.close() }
        }
        return Result(written, skipped, failed, msgs)
    }
}
