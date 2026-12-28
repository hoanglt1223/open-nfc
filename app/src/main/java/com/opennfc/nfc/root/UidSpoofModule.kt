package com.opennfc.nfc.root

import com.opennfc.core.Hex

/**
 * EXPERIMENTAL. Attempts to force the HCE NFCID1 (UID) on a rooted device by
 * overriding the NXP NCI config and restarting NFC. This is inherently device
 * specific: it only has a chance on NXP controllers whose config file is at a
 * known path, and it NEVER guarantees success — stock Android gives apps no API
 * to set the UID, so this edits vendor config behind the OS's back.
 *
 * The module reports exactly what the shell returned; it does not claim the UID
 * changed. Verify by reading the emulated card with a second phone.
 */
object UidSpoofModule {

    private val CONFIG_PATHS = listOf(
        "/data/vendor/nfc/libnfc-nxp.conf",
        "/vendor/etc/libnfc-nxp.conf",
        "/system/etc/libnfc-nci.conf",
    )

    sealed interface Outcome {
        data object NoRoot : Outcome
        data object NoConfig : Outcome
        data class Applied(val configPath: String, val log: String) : Outcome
        data class Failed(val reason: String, val log: String) : Outcome
    }

    fun isSupported(): Boolean = RootShell.isAvailable() && findConfig() != null

    /**
     * @param uid 4- or 7-byte target UID.
     * @param rawOverride optional NXP_CORE_CONF_EXTN TLV bytes supplied by an
     *   advanced user; when null a LA_NFCID1 (0x33) TLV is built from [uid].
     */
    fun applyUid(uid: ByteArray, rawOverride: ByteArray? = null): Outcome {
        if (!RootShell.isAvailable()) return Outcome.NoRoot
        val path = findConfig() ?: return Outcome.NoConfig

        val tlv = rawOverride ?: buildNfcId1Tlv(uid)
        val line = "NXP_CORE_CONF_EXTN={${Hex.toHex(tlv, ", ")}}"

        // Back up the config before touching it, then append the override and
        // restart the NFC service so the new config is loaded.
        val result = RootShell.run(
            "cp -n '$path' '$path.opennfc.bak' || true",
            "grep -q NXP_CORE_CONF_EXTN '$path' && sed -i '/NXP_CORE_CONF_EXTN/d' '$path' || true",
            "printf '\\n%s\\n' \"$line\" >> '$path'",
            "svc nfc disable",
            "sleep 1",
            "svc nfc enable",
        )
        return if (result.ok) {
            Outcome.Applied(path, result.stdout.ifBlank { "config updated; NFC restarted" })
        } else {
            Outcome.Failed("Shell exit ${result.exitCode}", result.stderr.ifBlank { result.stdout })
        }
    }

    /** Restores the backup written by [applyUid]. */
    fun restore(): RootShell.Exec? {
        val path = findConfig() ?: return null
        return RootShell.run(
            "[ -f '$path.opennfc.bak' ] && cp -f '$path.opennfc.bak' '$path'",
            "svc nfc disable", "sleep 1", "svc nfc enable",
        )
    }

    private fun findConfig(): String? =
        CONFIG_PATHS.firstOrNull { runCatching { RootShell.run("[ -f '$it' ] && echo ok").stdout.contains("ok") }.getOrDefault(false) }

    /** LA_NFCID1 config param (id 0x33): TLV = 33 <len> <uid bytes>. */
    private fun buildNfcId1Tlv(uid: ByteArray): ByteArray =
        byteArrayOf(0x33, uid.size.toByte()) + uid
}
