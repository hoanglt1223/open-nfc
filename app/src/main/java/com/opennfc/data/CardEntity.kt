package com.opennfc.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.opennfc.core.Hex
import com.opennfc.core.toHex
import com.opennfc.model.CardType
import com.opennfc.model.ScannedCard

/**
 * Persisted card. Binary blobs are stored as hex strings for portability and
 * easy export; [blocksHex] is newline-joined ("" = unread block) and
 * [sectorKeysHex] is newline-joined "keyA:keyB" ("" = unknown).
 */
@Entity(tableName = "cards")
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val uidHex: String,
    val cardType: String,
    val technologies: String,
    val atqaHex: String?,
    val sak: Int?,
    val atsHex: String?,
    val sectorCount: Int,
    val blockCount: Int,
    val sizeBytes: Int,
    val blocksHex: String,
    val sectorKeysHex: String,
    val scannedAt: Long,
    val category: String = "",
    val notes: String = "",
) {
    val type: CardType get() = runCatching { CardType.valueOf(cardType) }.getOrDefault(CardType.UNKNOWN)

    fun toScannedCard(): ScannedCard = ScannedCard(
        uid = Hex.toBytes(uidHex),
        cardType = type,
        technologies = technologies.split(",").filter { it.isNotBlank() },
        atqa = atqaHex?.let { Hex.toBytes(it) },
        sak = sak?.toShort(),
        ats = atsHex?.let { Hex.toBytes(it) },
        sectorCount = sectorCount,
        blockCount = blockCount,
        sizeBytes = sizeBytes,
        blocks = blocksHex.split("\n").map { if (it.isBlank()) null else Hex.toBytes(it) },
        sectorKeys = sectorKeysHex.split("\n").filter { it.isNotEmpty() }.map { line ->
            val (a, b) = (line.split(":") + "").let { it[0] to it[1] }
            (if (a.isBlank()) null else Hex.toBytes(a)) to (if (b.isBlank()) null else Hex.toBytes(b))
        },
        scannedAt = scannedAt,
    )

    companion object {
        fun from(card: ScannedCard, label: String, id: Long = 0): CardEntity = CardEntity(
            id = id,
            label = label,
            uidHex = card.uidHex,
            cardType = card.cardType.name,
            technologies = card.technologies.joinToString(","),
            atqaHex = card.atqa?.toHex(),
            sak = card.sak?.toInt(),
            atsHex = card.ats?.toHex(),
            sectorCount = card.sectorCount,
            blockCount = card.blockCount,
            sizeBytes = card.sizeBytes,
            blocksHex = card.blocks.joinToString("\n") { it?.toHex() ?: "" },
            sectorKeysHex = card.sectorKeys.joinToString("\n") { (a, b) ->
                "${a?.toHex() ?: ""}:${b?.toHex() ?: ""}"
            },
            scannedAt = card.scannedAt,
        )
    }
}
