package com.opennfc.model

import com.opennfc.core.Hex
import com.opennfc.core.toHex

/** Snapshot of a tag read in one tap, before it is persisted. */
data class ScannedCard(
    val uid: ByteArray,
    val cardType: CardType,
    val technologies: List<String>,
    val atqa: ByteArray? = null,
    val sak: Short? = null,
    val ats: ByteArray? = null,
    val sectorCount: Int = 0,
    val blockCount: Int = 0,
    val sizeBytes: Int = 0,
    /** Decoded block data, index = block number, null = unread/locked. */
    val blocks: List<ByteArray?> = emptyList(),
    /** Recovered keys per sector: Pair(keyA, keyB), null when unknown. */
    val sectorKeys: List<Pair<ByteArray?, ByteArray?>> = emptyList(),
    val manufacturer: String? = null,
    val chipModel: String? = null,
    val ndefRecords: List<com.opennfc.model.ParsedNdefRecord> = emptyList(),
    val ndefWritable: Boolean? = null,
    val ndefMaxSize: Int = 0,
    val ndefCurrentSize: Int = 0,
    /** Free-read DESFire summary (GetVersion), null when unavailable. */
    val desfireVersion: String? = null,
    /** DESFire application IDs (hex) from GetApplicationIDs, empty when none/unavailable. */
    val desfireApplications: List<String> = emptyList(),
    val scannedAt: Long = System.currentTimeMillis(),
) {
    val uidHex: String get() = uid.toHex()
    val uidFormatted: String get() = Hex.formatUid(uid)

    override fun equals(other: Any?): Boolean =
        this === other || (other is ScannedCard && uid.contentEquals(other.uid) && scannedAt == other.scannedAt)

    override fun hashCode(): Int = uid.contentHashCode() * 31 + scannedAt.hashCode()
}
