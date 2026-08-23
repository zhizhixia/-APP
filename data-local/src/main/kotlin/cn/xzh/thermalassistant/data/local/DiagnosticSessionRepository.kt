package cn.xzh.thermalassistant.data.local

import cn.xzh.thermalassistant.diagnostic.TransmitterDiagnosticInput
import cn.xzh.thermalassistant.diagnostic.TransmitterDiagnosticResult
import cn.xzh.thermalassistant.diagnostic.DiagnosticEvaluation
import cn.xzh.thermalassistant.diagnostic.DiagnosticSessionSnapshot
import cn.xzh.thermalassistant.diagnostic.MeasurementKind
import kotlinx.coroutines.flow.Flow

class DiagnosticSessionRepository(private val dao: DiagnosticSessionDao) {
    fun observeAll(): Flow<List<DiagnosticSessionEntity>> = dao.observeAll()

    suspend fun findById(id: Long): DiagnosticSessionEntity? = dao.findById(id)

    suspend fun findMeasurements(sessionId: Long): List<DiagnosticMeasurementEntity> = dao.findMeasurements(sessionId)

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
            candidateCauses = evaluation.candidateCauses.joinToString("\n") { "[${it.assessment.name}] ${it.title}" },
            nextSteps = evaluation.nextChecks.joinToString("\n") { "${it.instruction}｜${it.safetyNote}" },
            loopType = snapshot.loopType.name,
            symptom = snapshot.symptom.name,
            evidenceSummary = snapshot.evidence.entries.joinToString("\n") { "${it.key.name}=${it.value.name}" },
            contradictions = evaluation.contradictions.joinToString("\n") { it.explanation },
            userConclusion = userConclusion,
            pointName = snapshot.configuration.pointName,
            deviceName = snapshot.configuration.deviceName,
            sessionNote = snapshot.configuration.note,
            sensorType = snapshot.configuration.sensorType.name,
            rtdWiring = snapshot.configuration.rtdWiring.name,
            coldJunctionMode = snapshot.configuration.coldJunctionMode.name,
            coldJunctionCelsius = snapshot.configuration.coldJunctionCelsius,
            transmitterInputType = snapshot.configuration.transmitterInputType.name,
            transmitterOutputSignal = snapshot.configuration.transmitterOutputSignal.name,
            transmitterSignalMinimum = snapshot.configuration.transmitterSignalMinimum,
            transmitterSignalMaximum = snapshot.configuration.transmitterSignalMaximum,
            transmitterSignalUnit = snapshot.configuration.transmitterSignalUnit,
            transmitterRangeMinimum = snapshot.configuration.transmitterRangeMinimum,
            transmitterRangeMaximum = snapshot.configuration.transmitterRangeMaximum,
            transmitterEngineeringUnit = snapshot.configuration.transmitterEngineeringUnit,
            dcsInputSignal = snapshot.configuration.dcsInputSignal.name,
            dcsSignalMinimum = snapshot.configuration.dcsSignalMinimum,
            dcsSignalMaximum = snapshot.configuration.dcsSignalMaximum,
            dcsSignalUnit = snapshot.configuration.dcsSignalUnit,
            dcsRangeMinimum = snapshot.configuration.dcsRangeMinimum,
            dcsRangeMaximum = snapshot.configuration.dcsRangeMaximum,
            dcsProcessing = snapshot.configuration.dcsProcessing.name,
            dcsEngineeringUnit = snapshot.configuration.dcsEngineeringUnit,
            facts = evaluation.facts.joinToString("\n") { it.description },
            missingInformation = evaluation.missingInformation.joinToString("\n"),
        )
        val measurements = snapshot.measurements.map { measurement ->
            DiagnosticMeasurementEntity(
                kind = measurement.kind.name,
                displayName = measurementDisplayName(measurement.kind),
                value = measurement.value,
                unit = measurement.unit,
                location = measurement.location.name,
                locationDetail = measurement.locationDetail,
                contactState = measurement.contactState?.name,
                recordedAtEpochMillis = measurement.recordedAtEpochMillis,
                note = measurement.note,
                selected = measurement.selected,
            )
        }
        return dao.insert(session, measurements)
    }

    private fun measurementDisplayName(kind: MeasurementKind): String = when (kind) {
        MeasurementKind.RESISTANCE -> "电阻"
        MeasurementKind.LEAD_RESISTANCE -> "引线/线对电阻"
        MeasurementKind.THERMOCOUPLE_MILLIVOLT -> "热电势"
        MeasurementKind.LOOP_CURRENT -> "回路电流"
        MeasurementKind.VOLTAGE -> "电压"
        MeasurementKind.TEMPERATURE -> "温度"
        MeasurementKind.PERCENTAGE -> "百分比"
        MeasurementKind.CONTACT_STATE -> "通断状态"
    }
}
