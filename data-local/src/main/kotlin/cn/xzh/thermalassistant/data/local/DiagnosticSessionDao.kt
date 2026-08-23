package cn.xzh.thermalassistant.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class DiagnosticSessionDao {
    @Insert
    protected abstract suspend fun insertSession(session: DiagnosticSessionEntity): Long

    @Insert
    protected abstract suspend fun insertMeasurements(measurements: List<DiagnosticMeasurementEntity>)

    @Transaction
    open suspend fun insert(
        session: DiagnosticSessionEntity,
        measurements: List<DiagnosticMeasurementEntity>,
    ): Long {
        val sessionId = insertSession(session)
        insertMeasurements(measurements.map { it.copy(sessionId = sessionId) })
        return sessionId
    }

    @Query("SELECT * FROM diagnostic_sessions ORDER BY createdAtEpochMillis DESC")
    abstract fun observeAll(): Flow<List<DiagnosticSessionEntity>>

    @Query("SELECT * FROM diagnostic_sessions WHERE id = :id")
    abstract suspend fun findById(id: Long): DiagnosticSessionEntity?

    @Query("SELECT * FROM diagnostic_measurements WHERE sessionId = :sessionId ORDER BY id")
    abstract suspend fun findMeasurements(sessionId: Long): List<DiagnosticMeasurementEntity>

    @Query("DELETE FROM diagnostic_sessions WHERE id = :id")
    abstract suspend fun deleteById(id: Long)
}
