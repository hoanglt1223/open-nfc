package com.opennfc.nfc

import android.nfc.NdefMessage
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable

/** Writes an [NdefMessage] to a tag, formatting it first when needed. */
object NdefWriter {

    data class Result(val success: Boolean, val message: String)

    fun write(tag: Tag, message: NdefMessage): Result {
        val size = message.toByteArray().size
        Ndef.get(tag)?.let { ndef ->
            return runCatching {
                ndef.connect()
                when {
                    !ndef.isWritable -> Result(false, "Tag is read-only.")
                    ndef.maxSize < size -> Result(false, "Message $size B exceeds tag capacity ${ndef.maxSize} B.")
                    else -> { ndef.writeNdefMessage(message); Result(true, "Wrote $size B of NDEF.") }
                }
            }.getOrElse { Result(false, "Write failed: ${it.message}") }
                .also { runCatching { ndef.close() } }
        }
        NdefFormatable.get(tag)?.let { fmt ->
            return runCatching {
                fmt.connect(); fmt.format(message); Result(true, "Formatted and wrote $size B of NDEF.")
            }.getOrElse { Result(false, "Format failed: ${it.message}") }
                .also { runCatching { fmt.close() } }
        }
        return Result(false, "Tag does not support NDEF.")
    }
}
