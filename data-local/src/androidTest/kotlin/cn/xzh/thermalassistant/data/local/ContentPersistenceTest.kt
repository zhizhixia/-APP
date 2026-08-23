package cn.xzh.thermalassistant.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.xzh.thermalassistant.content.ContentBundle
import cn.xzh.thermalassistant.content.KnowledgeCard
import cn.xzh.thermalassistant.content.KnowledgeSection
import cn.xzh.thermalassistant.content.SourceMetadata
import cn.xzh.thermalassistant.diagnostic.DiagnosticEvaluation
import cn.xzh.thermalassistant.diagnostic.DiagnosticFact
import cn.xzh.thermalassistant.diagnostic.DiagnosticMeasurement
import cn.xzh.thermalassistant.diagnostic.DiagnosticSessionSnapshot
import cn.xzh.thermalassistant.diagnostic.LoopConfiguration
import cn.xzh.thermalassistant.diagnostic.MeasurementKind
import cn.xzh.thermalassistant.diagnostic.MeasurementLocation
import cn.xzh.thermalassistant.diagnostic.RtdWiring
import cn.xzh.thermalassistant.diagnostic.TemperatureLoopType
import cn.xzh.thermalassistant.diagnostic.TemperatureSensorType
import cn.xzh.thermalassistant.diagnostic.TemperatureSymptom
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContentPersistenceTest {
    private lateinit var database: ThermalAssistantDatabase
    private lateinit var repository: ContentRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            ThermalAssistantDatabase::class.java,
        ).allowMainThreadQueries().build()
        repository = ContentRepository(database.contentDao())
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun importSearchSwitchAndRollbackAreAtomic() = runBlocking {
        repository.importAndActivate(bundle("builtin-1", "内置热电阻", "Pt100"), "BUILTIN", 1)
        assertEquals("builtin-1", repository.state()?.activeVersion)
        assertEquals("内置热电阻", repository.search("Pt100").single().title)
        assertEquals("内置热电阻", repository.search("机构").single().title)

        repository.importAndActivate(bundle("update-2", "更新热电阻", "Pt100 三线制"), "SIGNED_UPDATE", 2)
        assertEquals("update-2", repository.state()?.activeVersion)
        assertEquals("更新热电阻", repository.observeCards().first().single().title)
        assertTrue(repository.rollback())
        assertEquals("builtin-1", repository.state()?.activeVersion)
    }

    @Test
    fun rejectedBundleKeepsPreviousActiveContent() = runBlocking {
        repository.importAndActivate(bundle("builtin-1", "可靠资料", "Pt100"), "BUILTIN", 1)
        val invalid = bundle("broken", "损坏资料", "test").copy(schemaVersion = 99)
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.importAndActivate(invalid, "SIGNED_UPDATE", 2) }
        }
        assertEquals("builtin-1", repository.state()?.activeVersion)
        assertEquals("可靠资料", repository.observeCards().first().single().title)
        assertFalse(repository.rollback())
    }

    @Test
    fun commonRangeAndFavoritePersistAndCanBeDeleted() = runBlocking {
        val dao = database.userShortcutDao()
        dao.upsert(UserShortcutEntity("range:0:100", "RANGE", "0 ～ 100", "0|100", 1, true))
        assertEquals("0|100", dao.observeAll().first().single().payload)
        dao.setFavorite("range:0:100", false)
        assertFalse(dao.observeAll().first().single().favorite)
        dao.delete("range:0:100")
        assertTrue(dao.observeAll().first().isEmpty())
    }

    @Test
    fun fullDiagnosticConfigurationAndMeasurementsPersistAndDeleteTogether() = runBlocking {
        val repository = DiagnosticSessionRepository(database.diagnosticSessionDao())
        val configuration = LoopConfiguration(
            loopType = TemperatureLoopType.RTD_DIRECT,
            sensorType = TemperatureSensorType.PT100,
            rtdWiring = RtdWiring.THREE_WIRE,
            pointName = "1A 给水温度",
            deviceName = "TE-101",
            note = "停电隔离后测量",
        )
        val measurement = DiagnosticMeasurement(
            id = "m1",
            kind = MeasurementKind.RESISTANCE,
            location = MeasurementLocation.JUNCTION_BOX,
            value = 109.7347,
            unit = "Ω",
            locationDetail = "A-B",
            recordedAtEpochMillis = 1234,
            note = "三线并线前",
        )
        val id = repository.saveFull(
            snapshot = DiagnosticSessionSnapshot(
                loopType = configuration.loopType,
                symptom = TemperatureSymptom.INDICATION_HIGH,
                configuration = configuration,
                measurements = listOf(measurement),
            ),
            evaluation = DiagnosticEvaluation(
                conclusion = "已形成事实",
                candidateCauses = emptyList(),
                nextChecks = emptyList(),
                contradictions = emptyList(),
                facts = listOf(DiagnosticFact("rtd", "109.7347 Ω 对应 25 ℃", "m1", 25.0, "℃")),
            ),
            legacyInput = null,
            legacyResult = null,
            userConclusion = "端子正常",
            createdAtEpochMillis = 10,
        )

        val session = repository.findById(id)!!
        assertEquals("1A 给水温度", session.pointName)
        assertEquals("PT100", session.sensorType)
        assertEquals("THREE_WIRE", session.rtdWiring)
        assertTrue(session.facts.contains("25 ℃"))
        val restored = repository.findMeasurements(id).single()
        assertEquals("JUNCTION_BOX", restored.location)
        assertEquals("A-B", restored.locationDetail)
        assertEquals("三线并线前", restored.note)
        assertEquals(1234L, restored.recordedAtEpochMillis)

        repository.deleteById(id)
        assertTrue(repository.findMeasurements(id).isEmpty())
    }

    private fun bundle(version: String, title: String, keyword: String) = ContentBundle(
        schemaVersion = 1,
        version = version,
        releasedAt = "2026-08-23",
        cards = listOf(
            KnowledgeCard(
                id = "card.rtd",
                category = "温度",
                title = title,
                summary = "摘要",
                sections = listOf(KnowledgeSection("正文", "内容")),
                keywords = listOf(keyword),
                source = SourceMetadata("标准", "1", "机构", reviewedAt = "2026-08-23"),
            ),
        ),
    )
}
