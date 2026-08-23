package cn.xzh.thermalassistant.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DiagnosticSessionEntity::class, DiagnosticMeasurementEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class ThermalAssistantDatabase : RoomDatabase() {
    abstract fun diagnosticSessionDao(): DiagnosticSessionDao

    companion object {
        fun create(context: Context): ThermalAssistantDatabase = Room.databaseBuilder(
            context.applicationContext,
            ThermalAssistantDatabase::class.java,
            "thermal-assistant.db",
        ).addMigrations(MIGRATION_1_2).build()

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `diagnostic_measurements` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sessionId` INTEGER NOT NULL,
                        `kind` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `value` REAL NOT NULL,
                        `unit` TEXT NOT NULL,
                        FOREIGN KEY(`sessionId`) REFERENCES `diagnostic_sessions`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_diagnostic_measurements_sessionId` " +
                        "ON `diagnostic_measurements` (`sessionId`)",
                )
            }
        }
    }
}
