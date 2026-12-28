package com.opennfc.nfc

import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import com.opennfc.model.CardType
import com.opennfc.model.ScannedCard

/** Turns a discovered [Tag] into a [ScannedCard], reading as deeply as the tech allows. */
object NfcReader {

    fun read(tag: Tag, dictionary: List<ByteArray> = KeyDictionary.DEFAULT): ScannedCard {
        val type = CardType.from(tag)
        val base = ScannedCard(
            uid = tag.id,
            cardType = type,
            technologies = tag.techList.map { it.substringAfterLast('.') },
            atqa = NfcA.get(tag)?.atqa,
            sak = NfcA.get(tag)?.sak,
            ats = IsoDep.get(tag)?.historicalBytes ?: NfcB.get(tag)?.applicationData,
        )

        return when (type) {
            CardType.MIFARE_CLASSIC -> readMifareClassic(tag, base, dictionary)
            CardType.MIFARE_ULTRALIGHT -> readUltralight(tag, base)
            else -> base
        }
    }

    private fun readMifareClassic(tag: Tag, base: ScannedCard, dictionary: List<ByteArray>): ScannedCard {
        val mc = MifareClassic.get(tag) ?: return base
        val r = runCatching { MifareClassicReader.read(mc, dictionary) }.getOrNull() ?: return base
        return base.copy(
            sectorCount = r.sectorCount,
            blockCount = r.blockCount,
            sizeBytes = r.sizeBytes,
            blocks = r.blocks,
            sectorKeys = r.sectorKeys,
        )
    }

    private fun readUltralight(tag: Tag, base: ScannedCard): ScannedCard {
        val mu = MifareUltralight.get(tag) ?: return base
        val pages = runCatching { UltralightReader.read(mu) }.getOrDefault(emptyList())
        return base.copy(blocks = pages, blockCount = pages.size, sizeBytes = pages.size * 4)
    }
}
