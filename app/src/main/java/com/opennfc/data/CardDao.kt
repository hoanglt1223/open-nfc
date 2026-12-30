package com.opennfc.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {
    @Query("SELECT * FROM cards ORDER BY scannedAt DESC")
    fun observeAll(): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards WHERE id = :id")
    suspend fun byId(id: Long): CardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(card: CardEntity): Long

    @Query("UPDATE cards SET label = :label WHERE id = :id")
    suspend fun rename(id: Long, label: String)

    @Query("UPDATE cards SET category = :category, notes = :notes WHERE id = :id")
    suspend fun setMeta(id: Long, category: String, notes: String)

    @Query("UPDATE cards SET blocksHex = :blocksHex WHERE id = :id")
    suspend fun setBlocks(id: Long, blocksHex: String)

    @Query(
        "SELECT * FROM cards WHERE label LIKE '%' || :q || '%' OR uidHex LIKE '%' || :q || '%' " +
            "OR category LIKE '%' || :q || '%' OR notes LIKE '%' || :q || '%' ORDER BY scannedAt DESC",
    )
    fun search(q: String): Flow<List<CardEntity>>

    @Delete
    suspend fun delete(card: CardEntity)
}
