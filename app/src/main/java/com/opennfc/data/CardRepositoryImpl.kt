package com.opennfc.data

import com.opennfc.core.AppDispatchers
import com.opennfc.core.MifareLayout
import com.opennfc.core.toHex
import com.opennfc.io.DumpCodec
import com.opennfc.io.DumpFormat
import com.opennfc.io.JsonCodec
import com.opennfc.io.MctCodec
import com.opennfc.model.CardType
import com.opennfc.model.ScannedCard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class CardRepositoryImpl(
    private val dao: CardDao,
    private val dispatchers: AppDispatchers = AppDispatchers(),
) : CardRepository {

    override fun observeAll(): Flow<List<CardEntity>> = dao.observeAll()

    override fun search(query: String): Flow<List<CardEntity>> =
        if (query.isBlank()) dao.observeAll() else dao.search(query.trim())

    override suspend fun get(id: Long): CardEntity? = withContext(dispatchers.io) { dao.byId(id) }

    override suspend fun save(card: ScannedCard, label: String): Long =
        withContext(dispatchers.io) { dao.upsert(CardEntity.from(card, label.ifBlank { card.uidHex })) }

    override suspend fun rename(id: Long, label: String) =
        withContext(dispatchers.io) { dao.rename(id, label) }

    override suspend fun setMeta(id: Long, category: String, notes: String) =
        withContext(dispatchers.io) { dao.setMeta(id, category, notes) }

    override suspend fun setBlocks(id: Long, blocks: List<ByteArray?>) =
        withContext(dispatchers.io) { dao.setBlocks(id, blocks.joinToString("\n") { it?.toHex() ?: "" }) }

    override suspend fun delete(card: CardEntity) =
        withContext(dispatchers.io) { dao.delete(card) }

    override suspend fun export(id: Long, format: DumpFormat): ByteArray? =
        withContext(dispatchers.default) {
            val card = get(id)?.toScannedCard() ?: return@withContext null
            when (format) {
                DumpFormat.JSON -> JsonCodec.encode(card).toByteArray()
                DumpFormat.MCT -> MctCodec.encode(card).toByteArray()
                DumpFormat.BIN -> DumpCodec.encode(card)
            }
        }

    override suspend fun import(bytes: ByteArray, format: DumpFormat, label: String): Long =
        withContext(dispatchers.default) {
            val card = when (format) {
                DumpFormat.JSON -> JsonCodec.decode(bytes.decodeToString())
                DumpFormat.MCT -> fromBlocks(MctCodec.decode(bytes.decodeToString()))
                DumpFormat.BIN -> fromBlocks(DumpCodec.decode(bytes))
            }
            save(card, label)
        }

    private fun fromBlocks(blocks: List<ByteArray?>): ScannedCard {
        val uid = blocks.firstOrNull()?.copyOfRange(0, 4) ?: ByteArray(4)
        return ScannedCard(
            uid = uid,
            cardType = CardType.MIFARE_CLASSIC,
            technologies = listOf("MifareClassic", "NfcA"),
            blockCount = blocks.size,
            sectorCount = MifareLayout.sectorCountForBlocks(blocks.size),
            sizeBytes = blocks.size * 16,
            blocks = blocks,
        )
    }
}
