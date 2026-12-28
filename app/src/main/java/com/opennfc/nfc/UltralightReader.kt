package com.opennfc.nfc

import android.nfc.tech.MifareUltralight

/** Reads NTAG / MIFARE Ultralight pages (4 bytes each) until a read fails. */
object UltralightReader {
    private const val MAX_PAGES = 231 // NTAG216 upper bound

    fun read(mu: MifareUltralight): List<ByteArray?> {
        mu.connect()
        try {
            val pages = ArrayList<ByteArray?>()
            var page = 0
            while (page < MAX_PAGES) {
                // readPages returns 4 pages (16 bytes) starting at `page`.
                val chunk = runCatching { mu.readPages(page) }.getOrNull() ?: break
                for (i in 0 until 4) pages.add(chunk.copyOfRange(i * 4, i * 4 + 4))
                page += 4
            }
            return pages
        } finally {
            runCatching { mu.close() }
        }
    }
}
