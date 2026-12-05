package com.tiagohenriques.project.timermasterlab.data.repositories

import androidx.room.withTransaction
import com.tiagohenriques.project.timermasterlab.data.dao.SessionResultDao
import com.tiagohenriques.project.timermasterlab.data.database.AppDatabase
import com.tiagohenriques.project.timermasterlab.data.models.SessionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

interface SessionResultRepository {
    suspend fun insert(sessionResult: SessionResult): Long
    suspend fun update(sessionResult: SessionResult)
    suspend fun delete(sessionResult: SessionResult)
    fun getSessionResultsBySessionId(sessionId: Long): Flow<List<SessionResult>>
    suspend fun saveAbortedSession(sessionId: Long, startedResults: List<SessionResult>)
    suspend fun resetStartedGroup(results: List<SessionResult>) {
        throw UnsupportedOperationException("Atomic group start reset is not supported")
    }
}

internal class OfflineSessionResultRepository(
    private val sessionResultDao: SessionResultDao,
    private val database: AppDatabase,
) : SessionResultRepository {
    override suspend fun insert(sessionResult: SessionResult): Long =
        withContext(Dispatchers.IO) {
            sessionResultDao.insertSession(sessionResult)
        }

    override suspend fun update(sessionResult: SessionResult) =
        withContext(Dispatchers.IO) {
            sessionResultDao.upsertSession(sessionResult)
        }

    override suspend fun delete(sessionResult: SessionResult) =
        withContext(Dispatchers.IO) {
            sessionResultDao.deleteSession(sessionResult)
        }

    override fun getSessionResultsBySessionId(sessionId: Long): Flow<List<SessionResult>> =
        sessionResultDao.getSessionResultsBySessionId(sessionId)

    override suspend fun resetStartedGroup(results: List<SessionResult>) {
        withContext(Dispatchers.IO) {
            database.withTransaction {
                results.forEach { sessionResultDao.upsertSession(it.copy(startedAt = null, duration = null)) }
            }
        }
    }

    override suspend fun saveAbortedSession(sessionId: Long, startedResults: List<SessionResult>) {
        withContext(Dispatchers.IO) {
            database.withTransaction {
                if (startedResults.isEmpty()) {
                    database.trialSessionDao().deleteTrialSessionById(sessionId)
                } else {
                    sessionResultDao.deleteUnstarted(sessionId, startedResults.map { it.athleteId })
                    startedResults.forEach { sessionResultDao.upsertSession(it) }
                }
            }
        }
    }
}
