package cn.xzh.thermalassistant.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "diagnostic_sessions")
data class DiagnosticSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAtEpochMillis: Long,
    val rangeMin: Double,
    val rangeMax: Double,
    val measuredMilliamp: Double,
    val dcsValue: Double,
    val expectedProcessValue: Double?,
    val deviation: Double?,
    val classification: String,
    val summary: String,
    val candidateCauses: String,
    val nextSteps: String,
    val loopType: String = "TEMPERATURE_TRANSMITTER",
    val symptom: String = "LOCAL_DCS_MISMATCH",
    val evidenceSummary: String = "",
    val contradictions: String = "",
    val userConclusion: String = "",
)
