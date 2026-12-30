package com.opennfc.nfc

import android.nfc.tech.IsoDep
import com.opennfc.core.toHex
import java.io.ByteArrayOutputStream

/**
 * Free (no-auth) reads of a DESFire / ISO-DEP tag using native DESFire commands
 * over [IsoDep.transceive]. Best-effort: every exchange is wrapped, failures yield
 * nulls/empties. Never attempts authentication.
 */
object DesfireReader {
    data class Info(val version: String?, val applications: List<String>)

    private const val STATUS_OK = 0x00
    private const val STATUS_MORE = 0xAF // additional frame
    private const val CMD_GET_VERSION = 0x60.toByte()
    private const val CMD_GET_APP_IDS = 0x6A.toByte()

    fun read(isoDep: IsoDep): Info = runCatching {
        isoDep.connect()
        Info(version = readVersion(isoDep), applications = readApplications(isoDep))
    }.getOrDefault(Info(null, emptyList())).also { runCatching { isoDep.close() } }

    /** GetVersion returns three fixed frames: hardware(7), software(7), production(14). */
    private fun readVersion(iso: IsoDep): String? {
        val data = transceiveChained(iso, CMD_GET_VERSION) ?: return null
        val hw = data.sliceOrNull(0, 7)
        val sw = data.sliceOrNull(7, 14)
        return summarize(hw, sw)
    }

    private fun readApplications(iso: IsoDep): List<String> {
        val data = transceiveChained(iso, CMD_GET_APP_IDS) ?: return emptyList()
        // AIDs are 3 bytes, transmitted LSB-first; display MSB-first.
        return data.toList().chunked(3).filter { it.size == 3 }
            .map { it.reversed().toByteArray().toHex() }
    }

    /**
     * Sends a native command and follows 0xAF continuation frames, concatenating the
     * payload (status byte stripped from each frame). Returns null on protocol error.
     */
    private fun transceiveChained(iso: IsoDep, command: Byte): ByteArray? = runCatching {
        val out = ByteArrayOutputStream()
        var resp = iso.transceive(byteArrayOf(command))
        while (true) {
            if (resp.isEmpty()) return@runCatching null
            val status = resp[0].toInt() and 0xFF
            if (status != STATUS_OK && status != STATUS_MORE) return@runCatching null
            if (resp.size > 1) out.write(resp, 1, resp.size - 1)
            if (status != STATUS_MORE) break
            resp = iso.transceive(byteArrayOf(STATUS_MORE.toByte()))
        }
        out.toByteArray()
    }.getOrNull()

    private fun ByteArray.sliceOrNull(from: Int, to: Int): ByteArray? =
        if (size >= to) copyOfRange(from, to) else null

    private fun summarize(hw: ByteArray?, sw: ByteArray?): String? {
        val parts = mutableListOf<String>()
        hw?.let {
            val vendor = if (it[0].toInt() and 0xFF == 0x04) "NXP" else "0x%02X".format(it[0])
            parts += "$vendor DESFire ${generation(it[3])}"
            storage(it[5])?.let { s -> parts += s }
        }
        sw?.let { parts += "SW %d.%d".format(it[3].toInt() and 0xFF, it[4].toInt() and 0xFF) }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" • ")
    }

    private fun generation(major: Byte): String = when (major.toInt() and 0xFF) {
        0x00 -> "D40"
        0x01 -> "EV1"
        0x12 -> "EV2"
        0x33 -> "EV3"
        else -> "EVx"
    }

    private fun storage(code: Byte): String? {
        val bytes = 1 shl ((code.toInt() and 0xFF) shr 1)
        if (bytes < 256) return null
        return if (bytes >= 1024) "~${bytes / 1024}KB" else "~${bytes}B"
    }
}
