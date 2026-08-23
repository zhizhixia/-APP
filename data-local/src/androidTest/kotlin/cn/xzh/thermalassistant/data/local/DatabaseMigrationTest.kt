package cn.xzh.thermalassistant.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {
    @Test
    fun migrateTwoToFourPreservesSessionAndMeasurementsAndValidatesCurrentSchema() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "manual-migration-test"
        context.deleteDatabase(name)
        val legacy = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `diagnostic_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `createdAtEpochMillis` INTEGER NOT NULL, `rangeMin` REAL NOT NULL, `rangeMax` REAL NOT NULL, `measuredMilliamp` REAL NOT NULL, `dcsValue` REAL NOT NULL, `expectedProcessValue` REAL, `deviation` REAL, `classification` TEXT NOT NULL, `summary` TEXT NOT NULL, `candidateCauses` TEXT NOT NULL, `nextSteps` TEXT NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `diagnostic_measurements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sessionId` INTEGER NOT NULL, `kind` TEXT NOT NULL, `displayName` TEXT NOT NULL, `value` REAL NOT NULL, `unit` TEXT NOT NULL, FOREIGN KEY(`sessionId`) REFERENCES `diagnostic_sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnostic_measurements_sessionId` ON `diagnostic_measurements` (`sessionId`)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                }).build(),
        )
        legacy.writableDatabase.execSQL(
            "INSERT INTO diagnostic_sessions (id, createdAtEpochMillis, rangeMin, rangeMax, measuredMilliamp, dcsValue, expectedProcessValue, deviation, classification, summary, candidateCauses, nextSteps) VALUES (1, 1, 0, 100, 12, 50, 50, 0, 'MATCH', '保留记录', '', '复核')",
        )
        legacy.writableDatabase.execSQL(
            "INSERT INTO diagnostic_measurements (id, sessionId, kind, displayName, value, unit) VALUES (1, 1, 'LOOP_CURRENT', '实测电流', 12, 'mA')",
        )
        legacy.close()

        val migrated = Room.databaseBuilder(context, ThermalAssistantDatabase::class.java, name)
            .addMigrations(ThermalAssistantDatabase.MIGRATION_2_3, ThermalAssistantDatabase.MIGRATION_3_4)
            .build()
        assertEquals("保留记录", migrated.diagnosticSessionDao().findById(1)?.summary)
        assertEquals("TEMPERATURE_TRANSMITTER", migrated.diagnosticSessionDao().findById(1)?.loopType)
        assertEquals(emptyList<String>(), migrated.contentDao().versions())
        assertEquals("UNKNOWN", migrated.diagnosticSessionDao().findById(1)?.sensorType)
        val measurement = migrated.diagnosticSessionDao().findMeasurements(1).single()
        assertEquals(12.0, measurement.value ?: Double.NaN, 0.0)
        assertEquals("CUSTOM", measurement.location)
        assertEquals(true, measurement.selected)
        migrated.close()
        context.deleteDatabase(name)
        Unit
    }
}
