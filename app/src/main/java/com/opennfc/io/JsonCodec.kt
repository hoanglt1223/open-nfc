package com.opennfc.io

import com.opennfc.core.Hex
import com.opennfc.core.toHex
import com.opennfc.model.CardType
import com.opennfc.model.ScannedCard
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Full-fidelity JSON backup of a [ScannedCard] using hex-encoded blobs. */
object JsonCodec {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    @Serializable
    data class CardDto(
        val uid: String,
        val cardType: String,
        val technologies: List<String>,
        val atqa: String? = null,
        val sak: Int? = null,
        val ats: String? = null,
        val sectorCount: Int = 0,
        val blockCount: Int = 0,
        val sizeBytes: Int = 0,
        val blocks: List<String> = emptyList(),
        val sectorKeys: List<String> = emptyList(),
        val scannedAt: Long = 0,
    )

    fun encode(card: ScannedCard): String = json.encodeToString(card.toDto())

    fun decode(text: String): ScannedCard = json.decodeFromString<CardDto>(text).toCard()

    private fun ScannedCard.toDto() = CardDto(
        uid = uidHex,
        cardType = cardType.name,
        technologies = technologies,
        atqa = atqa?.toHex(),
        sak = sak?.toInt(),
        ats = ats?.toHex(),
        sectorCount = sectorCount,
        blockCount = blockCount,
        sizeBytes = sizeBytes,
        blocks = blocks.map { it?.toHex() ?: "" },
        sectorKeys = sectorKeys.map { (a, b) -> "${a?.toHex() ?: ""}:${b?.toHex() ?: ""}" },
        scannedAt = scannedAt,
    )

    private fun CardDto.toCard() = ScannedCard(
        uid = Hex.toBytes(uid),
        cardType = runCatching { CardType.valueOf(cardType) }.getOrDefault(CardType.UNKNOWN),
        technologies = technologies,
        atqa = atqa?.let { Hex.toBytes(it) },
        sak = sak?.toShort(),
        ats = ats?.let { Hex.toBytes(it) },
        sectorCount = sectorCount,
        blockCount = blockCount,
        sizeBytes = sizeBytes,
        blocks = blocks.map { if (it.isBlank()) null else Hex.toBytes(it) },
        sectorKeys = sectorKeys.map { line ->
            val parts = line.split(":") + ""
            (parts[0].ifBlank { null }?.let { Hex.toBytes(it) }) to
                (parts[1].ifBlank { null }?.let { Hex.toBytes(it) })
        },
        scannedAt = if (scannedAt == 0L) System.currentTimeMillis() else scannedAt,
    )
}
