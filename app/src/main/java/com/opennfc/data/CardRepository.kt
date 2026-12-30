package com.opennfc.data

import com.opennfc.io.DumpFormat
import com.opennfc.model.ScannedCard
import kotlinx.coroutines.flow.Flow

interface CardRepository {
    fun observeAll(): Flow<List<CardEntity>>
    fun search(query: String): Flow<List<CardEntity>>
    suspend fun get(id: Long): CardEntity?
    suspend fun save(card: ScannedCard, label: String): Long
    suspend fun rename(id: Long, label: String)
    suspend fun setMeta(id: Long, category: String, notes: String)

    /** Overwrites the stored block dump (newline-joined hex) after a hex edit. */
    suspend fun setBlocks(id: Long, blocks: List<ByteArray?>)
    suspend fun delete(card: CardEntity)

    /** Serializes a stored card to the chosen format (text formats are UTF-8). */
    suspend fun export(id: Long, format: DumpFormat): ByteArray?

    /** Imports a dump as a new card. For BIN, [uidHint] seeds the UID (block 0). */
    suspend fun import(bytes: ByteArray, format: DumpFormat, label: String): Long
}
