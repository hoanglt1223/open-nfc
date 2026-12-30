package com.opennfc.nfc

import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import android.nfc.tech.NfcV
import android.nfc.tech.Ndef
import com.opennfc.core.TagIdentity
import com.opennfc.model.CardType
import com.opennfc.model.ScannedCard

/** Turns a discovered [Tag] into a [ScannedCard], reading as deeply as the tech allows. */
object NfcReader {

    fun read(tag: Tag, dictionary: List<ByteArray> = KeyDictionary.DEFAULT): ScannedCard {
        val type = CardType.from(tag)
        val ulVersion = readUltralightVersion(tag)
        var card = ScannedCard(
            uid = tag.id,
            cardType = type,
            technologies = tag.techList.map { it.substringAfterLast('.') },
            atqa = NfcA.get(tag)?.atqa,
            sak = NfcA.get(tag)?.sak,
            ats = IsoDep.get(tag)?.historicalBytes ?: NfcB.get(tag)?.applicationData,
            manufacturer = TagIdentity.manufacturer(tag.id),
        )
        card = card.copy(chipModel = TagIdentity.model(card.sak, card.atqa, ulVersion))

        card = when (type) {
            CardType.MIFARE_CLASSIC -> readMifareClassic(tag, card, dictionary)
            CardType.MIFARE_ULTRALIGHT -> readUltralight(tag, card)
            CardType.ISO_DEP -> readDesfire(tag, card)
            CardType.NFC_V -> readIso15693(tag, card)
            else -> card
        }

        return readNdef(tag, card)
    }

    private fun readUltralightVersion(tag: Tag): ByteArray? {
        val a = NfcA.get(tag) ?: return null
        return runCatching {
            a.connect()
            a.transceive(byteArrayOf(0x60)) // GET_VERSION
        }.getOrNull().also { runCatching { a.close() } }
    }

    private fun readNdef(tag: Tag, base: ScannedCard): ScannedCard {
        val ndef = Ndef.get(tag) ?: return base
        return runCatching {
            ndef.connect()
            val msg = ndef.ndefMessage ?: ndef.cachedNdefMessage
            base.copy(
                ndefRecords = msg?.let { NdefParser.parse(it) } ?: emptyList(),
                ndefWritable = ndef.isWritable,
                ndefMaxSize = ndef.maxSize,
                ndefCurrentSize = msg?.toByteArray()?.size ?: 0,
            )
        }.getOrDefault(base).also { runCatching { ndef.close() } }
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

    private fun readDesfire(tag: Tag, base: ScannedCard): ScannedCard {
        val iso = IsoDep.get(tag) ?: return base
        val info = DesfireReader.read(iso)
        return base.copy(desfireVersion = info.version, desfireApplications = info.applications)
    }

    private fun readIso15693(tag: Tag, base: ScannedCard): ScannedCard {
        val v = NfcV.get(tag) ?: return base
        val blocks = Iso15693Reader.read(v)
        return base.copy(blocks = blocks, blockCount = blocks.size, sizeBytes = blocks.sumOf { it?.size ?: 0 })
    }
}
