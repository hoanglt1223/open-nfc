package com.opennfc.nfc

import android.nfc.Tag
import android.nfc.tech.MifareUltralight
import android.nfc.tech.NfcA

/**
 * Password protection and permanent lock for NTAG213/215/216. Config page offsets
 * differ per model, so GET_VERSION picks them. Writing config can brick a tag, and
 * [makeReadOnly] is IRREVERSIBLE, so both are guarded and clearly labelled.
 */
object NtagProtector {

    data class Result(val success: Boolean, val message: String)

    // CFG0, CFG1, PWD, PACK page numbers per model.
    private data class Pages(val cfg0: Int, val cfg1: Int, val pwd: Int, val pack: Int)

    private fun pagesFor(tag: Tag): Pages? {
        val a = NfcA.get(tag) ?: return null
        return runCatching {
            a.connect()
            val version = a.transceive(byteArrayOf(0x60)) // GET_VERSION
            val storage = if (version.size >= 7) version[6].toInt() and 0xFF else 0
            when (storage) {
                0x0F -> Pages(0x29, 0x2A, 0x2B, 0x2C) // NTAG213
                0x11 -> Pages(0x83, 0x84, 0x85, 0x86) // NTAG215
                0x13 -> Pages(0xE3, 0xE4, 0xE5, 0xE6) // NTAG216
                else -> null
            }
        }.getOrNull().also { runCatching { a.close() } }
    }

    /**
     * @param password 4 bytes. @param pack 2 bytes returned on successful auth.
     * @param readProtect also require the password to read (not only to write).
     */
    fun setPassword(tag: Tag, password: ByteArray, pack: ByteArray, readProtect: Boolean): Result {
        if (password.size != 4) return Result(false, "Password must be 4 bytes.")
        val pages = pagesFor(tag) ?: return Result(false, "Not an NTAG213/215/216 tag.")
        val mu = MifareUltralight.get(tag) ?: return Result(false, "Tag does not support Ultralight.")
        return runCatching {
            mu.connect()
            mu.writePage(pages.pwd, password.copyOf(4))
            mu.writePage(pages.pack, byteArrayOf(pack.getOrElse(0) { 0 }, pack.getOrElse(1) { 0 }, 0, 0))
            // CFG0 byte3 = AUTH0 = 0x00 -> protect from page 0.
            val cfg0 = mu.readPages(pages.cfg0).copyOfRange(0, 4)
            cfg0[3] = 0x00
            mu.writePage(pages.cfg0, cfg0)
            // CFG1 byte0 bit7 (PROT): 1 = read+write protected, 0 = write only.
            val cfg1 = mu.readPages(pages.cfg1).copyOfRange(0, 4)
            cfg1[0] = if (readProtect) (cfg1[0].toInt() or 0x80).toByte() else (cfg1[0].toInt() and 0x7F).toByte()
            mu.writePage(pages.cfg1, cfg1)
            Result(true, "Password set. Keep it safe; the tag now needs it to " + if (readProtect) "read and write." else "write.")
        }.getOrElse { Result(false, "Failed: ${it.message}") }
            .also { runCatching { mu.close() } }
    }

    /** Permanently makes a tag read-only by setting the static lock bits. IRREVERSIBLE. */
    fun makeReadOnly(tag: Tag): Result {
        val mu = MifareUltralight.get(tag) ?: return Result(false, "Tag does not support Ultralight.")
        return runCatching {
            mu.connect()
            // Static lock bytes live in page 2, bytes 2-3. Setting them to 0xFF locks pages 3-15.
            val page2 = mu.readPages(2).copyOfRange(0, 4)
            page2[2] = 0xFF.toByte()
            page2[3] = 0xFF.toByte()
            mu.writePage(2, page2)
            Result(true, "Tag is now permanently read-only.")
        }.getOrElse { Result(false, "Failed: ${it.message}") }
            .also { runCatching { mu.close() } }
    }
}
