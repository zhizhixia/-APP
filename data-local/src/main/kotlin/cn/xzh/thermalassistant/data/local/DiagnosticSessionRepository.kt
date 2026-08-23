package cn.xzh.thermalassistant.data.local

import cn.xzh.thermalassistant.diagnostic.TransmitterDiagnosticInput
import cn.xzh.thermalassistant.diagnostic.TransmitterDiagnosticResult
import cn.xzh.thermalassistant.diagnostic.DiagnosticEvaluation
import cn.xzh.thermalassistant.diagnostic.DiagnosticSessionSnapshot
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

    suspend fun saveFull(
        snapshot: DiagnosticSessionSnapshot,
        evaluation: DiagnosticEvaluation,
        legacyInput: TransmitterDiagnosticInput?,
        legacyResult: TransmitterDiagnosticResult?,
        userConclusion: String,
        createdAtEpochMillis: Long = System.currentTimeMillis(),
    ): Long {
        val session = DiagnosticSessionEntity(
            createdAtEpochMillis = createdAtEpochMillis,
            rangeMin = legacyInput?.rangeMin ?: 0.0,
            rangeMax = legacyInput?.rangeMax ?: 0.0,
            measuredMilliamp = legacyInput?.measuredMilliamp ?: snapshot.loopCurrentMilliamp ?: 0.0,
            dcsValue = legacyInput?.dcsValue ?: 0.0,
            expectedProcessValue = legacyResult?.expectedProcessValue,
            deviation = legacyResult?.deviation,
            classification = legacyResult?.classification?.name ?: "RULE_GUIDED",
            summary = legacyResult?.summary ?: evaluation.conclusion,
            candidateCauses = evaluation.candidateCauses.joinToString("\n") { it.title },
            nextSteps = evaluation.nextChecks.joinToString("\n") { "${it.instruction}｜${it.safetyNote}" },
            loopType = snapshot.loopType.name,
            symptom = snapshot.symptom.name,
            evidenceSummary = snapshot.evidence.entries.joinToString("\n") { "${it.key.name}=${it.value.name}" },
            contradictions = evaluation.contradictions.joinToString("\n") { it.explanation },
            userConclusion = userConclusion,
        )
        return dao.insert(session, emptyList())
    }
}
