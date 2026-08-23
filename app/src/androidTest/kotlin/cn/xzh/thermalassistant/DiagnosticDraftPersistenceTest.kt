package cn.xzh.thermalassistant

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.xzh.thermalassistant.diagnostic.DiagnosticMeasurement
import cn.xzh.thermalassistant.diagnostic.LoopConfiguration
import cn.xzh.thermalassistant.diagnostic.MeasurementKind
import cn.xzh.thermalassistant.diagnostic.MeasurementLocation
import cn.xzh.thermalassistant.diagnostic.RtdWiring
import cn.xzh.thermalassistant.diagnostic.TemperatureLoopType
import cn.xzh.thermalassistant.diagnostic.TemperatureSensorType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiagnosticDraftPersistenceTest {
    @Test
    fun detailedConfigurationAndMeasurementsRoundTripThroughDataStore() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = DiagnosticDraftRepository(context)
        val configuration = LoopConfiguration(
            loopType = TemperatureLoopType.RTD_DIRECT,
            sensorType = TemperatureSensorType.PT100,
            rtdWiring = RtdWiring.THREE_WIRE,
            pointName = "给水温度测点",
            deviceName = "TE-101",
            note = "中文备注｜含分隔符;=",
        )
        val measurements = listOf(
            DiagnosticMeasurement(
                id = "m|1",
                kind = MeasurementKind.RESISTANCE,
                location = MeasurementLocation.JUNCTION_BOX,
                value = 109.7347,
                unit = "Ω",
                locationDetail = "A-B",
                recordedAtEpochMillis = 1234,
                note = "端子 1|2",
            ),
        )
        val draft = PersistedDiagnosticDraft(
            rangeMin = "0",
            rangeMax = "100",
            measuredMilliamp = "12",
            dcsValue = "50",
            loopType = TemperatureLoopType.RTD_DIRECT.name,
            symptom = "INDICATION_HIGH",
            evidence = "",
            userConclusion = "",
            prefillSummary = "",
            namurEnabled = false,
            configuration = configuration,
            measurements = measurements,
        )

        try {
            repository.save(draft)
            val restored = DiagnosticDraftRepository(context).draft.first()
            assertEquals(configuration, restored.configuration)
            assertEquals(measurements, restored.measurements)
        } finally {
            repository.save(
                draft.copy(
                    loopType = TemperatureLoopType.TEMPERATURE_TRANSMITTER.name,
                    configuration = LoopConfiguration(TemperatureLoopType.TEMPERATURE_TRANSMITTER),
                    measurements = emptyList(),
                ),
            )
        }
    }
}
