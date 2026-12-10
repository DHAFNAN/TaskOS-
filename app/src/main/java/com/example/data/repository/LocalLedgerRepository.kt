package com.example.data.repository

import com.example.core.common.AppDispatchers
import com.example.data.local.dao.LedgerDao
import com.example.data.local.mapper.toDomain
import com.example.data.local.mapper.toEntity
import com.example.domain.models.PointTransaction
import com.example.domain.repository.LedgerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class LocalLedgerRepository(
    private val ledgerDao: LedgerDao,
    private val dispatchers: AppDispatchers,
) : LedgerRepository {

    override suspend fun appendTransaction(transaction: PointTransaction) =
        withContext(dispatchers.io) {
            ledgerDao.insertTransaction(transaction.toEntity())
        }

    override suspend fun getTransactionByIdempotencyKey(key: String): PointTransaction? =
        withContext(dispatchers.io) {
            ledgerDao.getTransactionByIdempotencyKey(key)?.toDomain()
        }

    override suspend fun getTransactionsForOccurrence(occurrenceId: String): List<PointTransaction> =
        withContext(dispatchers.io) {
            ledgerDao.getTransactionsForOccurrence(occurrenceId).map { it.toDomain() }
        }

    override fun observeTotalPoints(profileId: String): Flow<Long> =
        ledgerDao.observeTotalPoints(profileId)

    override suspend fun getTotalPoints(profileId: String): Long = withContext(dispatchers.io) {
        ledgerDao.getTotalPoints(profileId)
    }

    override fun observeTransactions(profileId: String): Flow<List<PointTransaction>> =
        ledgerDao.observeTransactions(profileId).map { list -> list.map { it.toDomain() } }
}
