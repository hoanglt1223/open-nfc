package com.opennfc.nfc

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import com.opennfc.model.ParsedNdefRecord
import java.nio.charset.Charset

/** Decodes an [NdefMessage] into human-readable [ParsedNdefRecord]s. */
object NdefParser {

    fun parse(message: NdefMessage): List<ParsedNdefRecord> =
        message.records.map { parse(it) }

    private fun parse(r: NdefRecord): ParsedNdefRecord = when {
        r.tnf == NdefRecord.TNF_WELL_KNOWN && r.type.contentEquals(NdefRecord.RTD_TEXT) ->
            ParsedNdefRecord("Text", decodeText(r.payload))

        r.tnf == NdefRecord.TNF_WELL_KNOWN && r.type.contentEquals(NdefRecord.RTD_URI) ->
            classifyUri(runCatching { r.toUri()?.toString() }.getOrNull() ?: decodeUri(r.payload))

        r.tnf == NdefRecord.TNF_ABSOLUTE_URI ->
            classifyUri(runCatching { r.toUri()?.toString() }.getOrNull() ?: String(r.type))

        r.tnf == NdefRecord.TNF_MIME_MEDIA -> {
            val mime = r.toMimeType() ?: "mime"
            when (mime) {
                "text/vcard", "text/x-vcard" -> ParsedNdefRecord("Danh bạ", flatten(String(r.payload)))
                "application/vnd.wfa.wsc" -> ParsedNdefRecord("Wifi", wifiSsid(r.payload))
                else -> ParsedNdefRecord(mime, if (isText(r.payload)) String(r.payload) else "${r.payload.size} bytes")
            }
        }

        r.tnf == NdefRecord.TNF_EXTERNAL_TYPE && String(r.type) == "android.com:pkg" ->
            ParsedNdefRecord("App", String(r.payload))

        else -> ParsedNdefRecord("Khác", if (isText(r.payload)) String(r.payload) else "${r.payload.size} bytes")
    }

    private fun decodeText(payload: ByteArray): String {
        if (payload.isEmpty()) return ""
        val status = payload[0].toInt()
        val langLen = status and 0x3F
        val charset = if (status and 0x80 != 0) Charsets.UTF_16 else Charsets.UTF_8
        val start = 1 + langLen
        if (start > payload.size) return ""
        return String(payload, start, payload.size - start, charset)
    }

    private fun decodeUri(payload: ByteArray): String {
        if (payload.isEmpty()) return ""
        val prefix = URI_PREFIXES.getOrElse(payload[0].toInt() and 0xFF) { "" }
        return prefix + String(payload, 1, payload.size - 1, Charsets.UTF_8)
    }

    private fun classifyUri(uri: String): ParsedNdefRecord = when {
        uri.startsWith("tel:") -> ParsedNdefRecord("Điện thoại", uri.removePrefix("tel:"))
        uri.startsWith("mailto:") -> ParsedNdefRecord("Email", uri.removePrefix("mailto:"))
        uri.startsWith("sms:") -> ParsedNdefRecord("SMS", uri.removePrefix("sms:"))
        else -> ParsedNdefRecord("URL", uri)
    }

    private fun wifiSsid(payload: ByteArray): String {
        // Find SSID TLV (type 0x1045) inside the credential.
        var i = 0
        while (i + 4 <= payload.size) {
            val type = ((payload[i].toInt() and 0xFF) shl 8) or (payload[i + 1].toInt() and 0xFF)
            val len = ((payload[i + 2].toInt() and 0xFF) shl 8) or (payload[i + 3].toInt() and 0xFF)
            val valStart = i + 4
            if (type == 0x1045 && valStart + len <= payload.size) {
                return "SSID: " + String(payload, valStart, len)
            }
            if (type == 0x100E) { i = valStart; continue } // descend into credential wrapper
            i = valStart + len
        }
        return "Wifi credential"
    }

    private fun isText(b: ByteArray): Boolean =
        b.isNotEmpty() && b.all { val c = it.toInt(); c == 9 || c == 10 || c == 13 || (c in 32..126) || (c and 0x80) != 0 }

    private fun flatten(s: String): String = s.replace("\r\n", " ").replace("\n", " ").trim()

    private val URI_PREFIXES = listOf(
        "", "http://www.", "https://www.", "http://", "https://", "tel:", "mailto:",
        "ftp://anonymous:anonymous@", "ftp://ftp.", "ftps://", "sftp://", "smb://",
        "nfs://", "ftp://", "dav://", "news:", "telnet://", "imap:", "rtsp://",
        "urn:", "pop:", "sip:", "sips:", "tftp:", "btspp://", "btl2cap://", "btgoep://",
        "tcpobex://", "irdaobex://", "file://", "urn:epc:id:", "urn:epc:tag:",
        "urn:epc:pat:", "urn:epc:raw:", "urn:epc:", "urn:nfc:",
    )
}
