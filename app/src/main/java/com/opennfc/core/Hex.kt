package com.opennfc.core

/** Single source of truth for hex <-> bytes conversion across all layers. */
object Hex {
    fun toHex(bytes: ByteArray, separator: String = ""): String =
        bytes.joinToString(separator) { "%02X".format(it) }

    fun toBytes(hex: String): ByteArray {
        val clean = hex.trim().replace(" ", "").replace(":", "")
        require(clean.length % 2 == 0) { "Hex string must have even length: '$hex'" }
        return ByteArray(clean.length / 2) {
            clean.substring(it * 2, it * 2 + 2).toInt(16).toByte()
        }
    }

    /** Groups a UID into colon-separated pairs, e.g. "04:A2:B1:C3". */
    fun formatUid(bytes: ByteArray): String = toHex(bytes, ":")
}

fun ByteArray.toHex(separator: String = ""): String = Hex.toHex(this, separator)
fun String.hexToBytes(): ByteArray = Hex.toBytes(this)
