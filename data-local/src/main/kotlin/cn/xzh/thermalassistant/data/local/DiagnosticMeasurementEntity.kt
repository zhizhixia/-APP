package cn.xzh.thermalassistant.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "diagnostic_measurements",
    foreignKeys = [
        ForeignKey(
            entity = DiagnosticSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class DiagnosticMeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long = 0,
    val kind: String,
    val displayName: String,
    val value: Double?,
    val unit: String,
    val location: String = "CUSTOM",
    val locationDetail: String = "",
    val contactState: String? = null,
    val recordedAtEpochMillis: Long? = null,
    val note: String = "",
    val selected: Boolean = true,
)
