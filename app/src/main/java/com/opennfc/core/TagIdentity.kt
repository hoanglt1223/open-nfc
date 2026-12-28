package com.opennfc.core

/**
 * Best-effort identification of chip maker and model from the data a tap exposes.
 * Manufacturer comes from UID byte 0 (ISO/IEC 7816-6); the model is inferred from
 * ATQA/SAK for ISO 14443-A and from the Ultralight GET_VERSION product byte.
 */
object TagIdentity {

    private val MANUFACTURERS = mapOf(
        0x04 to "NXP Semiconductors",
        0x05 to "Infineon",
        0x02 to "STMicroelectronics",
        0x07 to "Texas Instruments",
        0x16 to "EM Microelectronic",
        0x21 to "EM Microelectronic",
        0x28 to "Sony",
        0x1D to "Shanghai Fudan (FM)",
        0x2B to "Shanghai Fudan (FM)",
    )

    fun manufacturer(uid: ByteArray): String? =
        uid.firstOrNull()?.let { MANUFACTURERS[it.toInt() and 0xFF] }

    /** Human label for the chip model, or null when it cannot be narrowed down. */
    fun model(sak: Short?, atqa: ByteArray?, ultralightVersion: ByteArray?): String? {
        ultralightVersion?.let { v ->
            // GET_VERSION: byte 2 = product type (0x03 NTAG), byte 6 = storage size code
            if (v.size >= 7) {
                val productType = v[2].toInt() and 0xFF
                val storage = v[6].toInt() and 0xFF
                if (productType == 0x04) return when (storage) {
                    0x0F -> "NTAG213"
                    0x11 -> "NTAG215"
                    0x13 -> "NTAG216"
                    else -> "NTAG"
                }
                if (productType == 0x03) return "MIFARE Ultralight EV1"
            }
        }
        val s = sak?.toInt()?.and(0xFF) ?: return null
        return when (s) {
            0x08 -> "MIFARE Classic 1K"
            0x18 -> "MIFARE Classic 4K"
            0x09 -> "MIFARE Mini"
            0x00 -> "MIFARE Ultralight / NTAG"
            0x20 -> "MIFARE DESFire / Plus (ISO 14443-4)"
            0x28 -> "SmartMX / JCOP"
            else -> null
        }
    }
}
