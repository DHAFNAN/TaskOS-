package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.PointTransactionEntity
import kotlinx.coroutines.flow.Flow

/**
 * Append-only DAO for the immutable points ledger.
 * Intentionally provides NO @Update or @Delete operations to protect financial/points audit integrity.
 */
@Dao
interface LedgerDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransaction(transaction: PointTransactionEntity)

    @Query("SELECT * FROM point_transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: String): PointTransactionEntity?

    @Query("SELECT * FROM point_transactions WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getTransactionByIdempotencyKey(key: String): PointTransactionEntity?

    @Query("SELECT * FROM point_transactions WHERE occurrenceId = :occurrenceId ORDER BY createdAt ASC")
    suspend fun getTransactionsForOccurrence(occurrenceId: String): List<PointTransactionEntity>

    @Query("SELECT COALESCE(SUM(points), 0) FROM point_transactions WHERE localProfileId = :profileId")
    fun observeTotalPoints(profileId: String): Flow<Long>

    @Query("SELECT COALESCE(SUM(points), 0) FROM point_transactions WHERE localProfileId = :profileId")
    suspend fun getTotalPoints(profileId: String): Long

    @Query("SELECT * FROM point_transactions WHERE localProfileId = :profileId ORDER BY createdAt DESC")
    fun observeTransactions(profileId: String): Flow<List<PointTransactionEntity>>
}
