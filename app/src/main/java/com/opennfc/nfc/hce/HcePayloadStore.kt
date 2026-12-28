package com.opennfc.nfc.hce

import android.content.Context
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import com.opennfc.core.Hex

/**
 * Holds the NDEF message the HCE service currently emulates. Backed by
 * SharedPreferences so [OpenNfcHostApduService] can read it synchronously from
 * the APDU path without coroutines.
 */
class HcePayloadStore(context: Context) {
    private val prefs = context.getSharedPreferences("hce", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(v) = prefs.edit().putBoolean(KEY_ENABLED, v).apply()

    /** Raw NDEF message bytes; defaults to a "open-nfc" text record. */
    fun messageBytes(): ByteArray {
        val hex = prefs.getString(KEY_MSG, null) ?: return textMessage("open-nfc").toByteArray()
        return runCatching { Hex.toBytes(hex) }.getOrDefault(textMessage("open-nfc").toByteArray())
    }

    fun setText(text: String) = store(textMessage(text))
    fun setUri(uri: String) = store(NdefMessage(NdefRecord.createUri(uri)))
    fun setRaw(bytes: ByteArray) = prefs.edit().putString(KEY_MSG, Hex.toHex(bytes)).apply()

    fun label(): String = prefs.getString(KEY_LABEL, "Text: open-nfc") ?: "Text: open-nfc"
    fun setLabel(label: String) = prefs.edit().putString(KEY_LABEL, label).apply()

    private fun store(msg: NdefMessage) = prefs.edit().putString(KEY_MSG, Hex.toHex(msg.toByteArray())).apply()

    private fun textMessage(text: String) =
        NdefMessage(NdefRecord.createTextRecord("en", text))

    companion object {
        private const val KEY_ENABLED = "enabled"
        private const val KEY_MSG = "message_hex"
        private const val KEY_LABEL = "label"
    }
}
