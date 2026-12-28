package com.opennfc.nfc

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import com.opennfc.model.NdefRecordSpec
import java.io.ByteArrayOutputStream

/** Turns [NdefRecordSpec]s into a real [NdefMessage] ready to write to a tag. */
object NdefBuilder {

    fun build(specs: List<NdefRecordSpec>): NdefMessage =
        NdefMessage(specs.map { record(it) }.toTypedArray())

    private fun record(spec: NdefRecordSpec): NdefRecord = when (spec) {
        is NdefRecordSpec.Url -> NdefRecord.createUri(spec.uri)
        is NdefRecordSpec.Text -> NdefRecord.createTextRecord(spec.language, spec.text)
        is NdefRecordSpec.Tel -> NdefRecord.createUri("tel:${spec.number}")
        is NdefRecordSpec.Email -> NdefRecord.createUri(buildMailto(spec))
        is NdefRecordSpec.Sms -> NdefRecord.createUri(buildSms(spec))
        is NdefRecordSpec.App -> NdefRecord.createApplicationRecord(spec.packageName)
        is NdefRecordSpec.Contact -> NdefRecord.createMime("text/vcard", buildVCard(spec).toByteArray())
        is NdefRecordSpec.Wifi -> NdefRecord.createMime("application/vnd.wfa.wsc", buildWsc(spec))
    }

    private fun buildMailto(e: NdefRecordSpec.Email): String {
        val params = buildList {
            if (e.subject.isNotBlank()) add("subject=" + enc(e.subject))
            if (e.body.isNotBlank()) add("body=" + enc(e.body))
        }
        return "mailto:${e.address}" + if (params.isEmpty()) "" else "?" + params.joinToString("&")
    }

    private fun buildSms(s: NdefRecordSpec.Sms): String =
        "sms:${s.number}" + if (s.message.isBlank()) "" else "?body=" + enc(s.message)

    private fun buildVCard(c: NdefRecordSpec.Contact): String = buildString {
        append("BEGIN:VCARD\r\nVERSION:3.0\r\n")
        append("N:${c.name}\r\nFN:${c.name}\r\n")
        if (c.phone.isNotBlank()) append("TEL;TYPE=CELL:${c.phone}\r\n")
        if (c.email.isNotBlank()) append("EMAIL:${c.email}\r\n")
        append("END:VCARD\r\n")
    }

    /** Wi-Fi Simple Config credential payload (used by Android to offer joining a network). */
    private fun buildWsc(w: NdefRecordSpec.Wifi): ByteArray {
        fun tlv(type: Int, value: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            out.write(type shr 8); out.write(type and 0xFF)
            out.write(value.size shr 8); out.write(value.size and 0xFF)
            out.write(value)
            return out.toByteArray()
        }
        fun u16(v: Int) = byteArrayOf((v shr 8).toByte(), (v and 0xFF).toByte())

        val credential = ByteArrayOutputStream().apply {
            write(tlv(0x1026, byteArrayOf(0x01)))                     // Network Index
            write(tlv(0x1045, w.ssid.toByteArray()))                 // SSID
            write(tlv(0x1003, u16(w.auth.wsc)))                      // Auth Type
            write(tlv(0x100F, u16(w.auth.enc)))                      // Encryption Type
            write(tlv(0x1027, w.password.toByteArray()))             // Network Key
            write(tlv(0x1020, ByteArray(6)))                         // MAC Address (unused)
        }.toByteArray()

        return tlv(0x100E, credential)                               // Credential wrapper
    }

    private fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")
}
