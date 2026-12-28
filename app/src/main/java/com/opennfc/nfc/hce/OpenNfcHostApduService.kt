package com.opennfc.nfc.hce

import android.nfc.cardemulation.HostApduService
import android.os.Bundle

/**
 * NFC Forum Type-4 tag emulation (ISO 7816-4). This is the only emulation Android
 * exposes to third-party apps: it answers APDUs *after* anticollision, and the UID
 * is a random 0x08-prefixed value chosen by the controller — it CANNOT be set here.
 * So this never reproduces a UID-based access card; it serves the NDEF message held
 * in [HcePayloadStore] to any Type-4 reader.
 */
class OpenNfcHostApduService : HostApduService() {

    private enum class File { NONE, CC, NDEF }

    private lateinit var store: HcePayloadStore
    private var selected = File.NONE

    override fun onCreate() {
        super.onCreate()
        store = HcePayloadStore(applicationContext)
    }

    override fun processCommandApdu(apdu: ByteArray?, extras: Bundle?): ByteArray {
        apdu ?: return SW_INS_NOT_SUPPORTED
        if (!store.enabled) return SW_FILE_NOT_FOUND

        return when {
            apdu.matches(SELECT_APP) -> { selected = File.NONE; SW_OK }
            apdu.matchesSelectFile(FILE_CC) -> { selected = File.CC; SW_OK }
            apdu.matchesSelectFile(FILE_NDEF) -> { selected = File.NDEF; SW_OK }
            apdu.isReadBinary() -> readBinary(apdu)
            else -> SW_INS_NOT_SUPPORTED
        }
    }

    override fun onDeactivated(reason: Int) { selected = File.NONE }

    private fun readBinary(apdu: ByteArray): ByteArray {
        val offset = ((apdu[2].toInt() and 0xFF) shl 8) or (apdu[3].toInt() and 0xFF)
        val le = apdu[4].toInt() and 0xFF
        val file = when (selected) {
            File.CC -> ccFile()
            File.NDEF -> ndefFile()
            File.NONE -> return SW_FILE_NOT_FOUND
        }
        if (offset > file.size) return SW_WRONG_LENGTH
        val len = if (le == 0) file.size - offset else minOf(le, file.size - offset)
        return file.copyOfRange(offset, offset + len) + SW_OK
    }

    private fun ndefFile(): ByteArray {
        val msg = store.messageBytes()
        val nlen = msg.size
        return byteArrayOf((nlen shr 8).toByte(), (nlen and 0xFF).toByte()) + msg
    }

    private fun ByteArray.matches(prefix: ByteArray): Boolean =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

    private fun ByteArray.matchesSelectFile(fileId: ByteArray): Boolean =
        size >= 7 && this[0] == 0x00.toByte() && this[1] == 0xA4.toByte() &&
            this[2] == 0x00.toByte() && this[4] == 0x02.toByte() &&
            this[5] == fileId[0] && this[6] == fileId[1]

    private fun ByteArray.isReadBinary(): Boolean =
        size >= 5 && this[0] == 0x00.toByte() && this[1] == 0xB0.toByte()

    companion object {
        // SELECT application by DF name (the NDEF Type-4 AID, filtered in apduservice.xml)
        private val SELECT_APP = byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00)
        private val FILE_CC = byteArrayOf(0xE1.toByte(), 0x03)
        private val FILE_NDEF = byteArrayOf(0xE1.toByte(), 0x04)

        private val SW_OK = byteArrayOf(0x90.toByte(), 0x00)
        private val SW_FILE_NOT_FOUND = byteArrayOf(0x6A, 0x82.toByte())
        private val SW_WRONG_LENGTH = byteArrayOf(0x67, 0x00)
        private val SW_INS_NOT_SUPPORTED = byteArrayOf(0x6D, 0x00)

        // Capability Container: NDEF file E104, read-only, max 0xFFFE bytes.
        private fun ccFile() = byteArrayOf(
            0x00, 0x0F, 0x20, 0x00, 0x3B, 0x00, 0x34,
            0x04, 0x06, 0xE1.toByte(), 0x04, 0xFF.toByte(), 0xFE.toByte(), 0x00, 0xFF.toByte(),
        )
    }
}
