package com.opennfc.model

import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV

enum class CardType(val label: String) {
    MIFARE_CLASSIC("MIFARE Classic"),
    MIFARE_ULTRALIGHT("MIFARE Ultralight / NTAG"),
    ISO_DEP("ISO-DEP (Type 4 / DESFire)"),
    NFC_A("ISO 14443-A"),
    NFC_B("ISO 14443-B"),
    NFC_F("FeliCa"),
    NFC_V("ISO 15693"),
    UNKNOWN("Unknown");

    companion object {
        /** Pick the most specific type from a tag's advertised technologies. */
        fun from(tag: Tag): CardType {
            val techs = tag.techList.toSet()
            return when {
                MifareClassic::class.java.name in techs -> MIFARE_CLASSIC
                MifareUltralight::class.java.name in techs -> MIFARE_ULTRALIGHT
                IsoDep::class.java.name in techs -> ISO_DEP
                NfcF::class.java.name in techs -> NFC_F
                NfcV::class.java.name in techs -> NFC_V
                NfcB::class.java.name in techs -> NFC_B
                NfcA::class.java.name in techs -> NFC_A
                else -> UNKNOWN
            }
        }
    }
}
