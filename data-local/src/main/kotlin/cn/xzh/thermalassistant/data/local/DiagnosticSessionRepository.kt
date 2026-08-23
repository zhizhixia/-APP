package cn.xzh.thermalassistant.data.local

import cn.xzh.thermalassistant.diagnostic.TransmitterDiagnosticInput
import cn.xzh.thermalassistant.diagnostic.TransmitterDiagnosticResult
import kotlinx.coroutines.flow.Flow

class DiagnosticSessionRepository(private val dao: DiagnosticSessionDao) {
    fun observeAll(): Flow<List<DiagnosticSessionEntity>> = dao.observeAll()

    suspend fun findById(id: Long): DiagnosticSessionEntity? = dao.findById(id)

    suspend fun save(
        input: TransmitterDiagnosticInput,
        result: TransmitterDiagnosticResult,
        createdAtEpochMillis: Long = System.currentTimeMillis(),
    ): Long {
        val session = DiagnosticSessionEntity(
            createdAtEpochMillis = createdAtEpochMillis,
            rangeMin = input.rangeMin,
            rangeMax = input.rangeMax,
            measuredMilliamp = input.measuredMilliamp,
            dcsValue = input.dcsValue,
            expectedProcessValue = result.expectedProcessValue,
            deviation = result.deviation,
            classification = result.classification.name,
            summary = result.summary,
            candidateCauses = result.candidateCauses.joinToString("\n"),
            nextSteps = result.nextSteps.joinToString("\n"),
        )
        val measurements = listOf(
            DiagnosticMeasurementEntity(
                kind = "LOOP_CURRENT",
                displayName = "实测回路电流",
                value = input.measuredMilliamp,
                unit = "mA",
            ),
            DiagnosticMeasurementEntity(
                kind = "DCS_DISPLAY",
                displayName = "DCS 示值",
                value = input.dcsValue,
                unit = "工程量",
            ),
        )
        return dao.insert(session, measurements)
    }

    suspend fun deleteById(id: Long) = dao.deleteById(id)
}
