package cn.xzh.thermalassistant.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DiagnosticSessionEntity::class,
        DiagnosticMeasurementEntity::class,
        ContentVersionEntity::class,
        ContentStateEntity::class,
        KnowledgeCardEntity::class,
        KnowledgeCardFtsEntity::class,
        UserShortcutEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class ThermalAssistantDatabase : RoomDatabase() {
    abstract fun diagnosticSessionDao(): DiagnosticSessionDao
    abstract fun contentDao(): ContentDao
    abstract fun userShortcutDao(): UserShortcutDao

    companion object {
        fun create(context: Context): ThermalAssistantDatabase = Room.databaseBuilder(
            context.applicationContext,
            ThermalAssistantDatabase::class.java,
            "thermal-assistant.db",
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()

        val MIGRATION_1_2 = object : Migration(1, 2) {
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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `content_versions` (`version` TEXT NOT NULL, `releasedAt` TEXT NOT NULL, `importedAtEpochMillis` INTEGER NOT NULL, `source` TEXT NOT NULL, PRIMARY KEY(`version`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `content_state` (`singletonId` INTEGER NOT NULL, `activeVersion` TEXT NOT NULL, `previousVersion` TEXT, `builtinVersion` TEXT NOT NULL, PRIMARY KEY(`singletonId`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `knowledge_cards` (`uid` TEXT NOT NULL, `version` TEXT NOT NULL, `cardId` TEXT NOT NULL, `category` TEXT NOT NULL, `title` TEXT NOT NULL, `summary` TEXT NOT NULL, `body` TEXT NOT NULL, `keywords` TEXT NOT NULL, `relatedIds` TEXT NOT NULL, `sourceTitle` TEXT NOT NULL, `sourceEdition` TEXT NOT NULL, `sourcePublisher` TEXT NOT NULL, `sourceUrl` TEXT, `reviewedAt` TEXT NOT NULL, PRIMARY KEY(`uid`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_cards_version` ON `knowledge_cards` (`version`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_knowledge_cards_version_cardId` ON `knowledge_cards` (`version`, `cardId`)")
                db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `knowledge_cards_fts` USING FTS4(`uid` TEXT NOT NULL, `title` TEXT NOT NULL, `summary` TEXT NOT NULL, `body` TEXT NOT NULL, `keywords` TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `user_shortcuts` (`key` TEXT NOT NULL, `kind` TEXT NOT NULL, `title` TEXT NOT NULL, `payload` TEXT NOT NULL, `lastUsedAtEpochMillis` INTEGER NOT NULL, `favorite` INTEGER NOT NULL, PRIMARY KEY(`key`))")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `loopType` TEXT NOT NULL DEFAULT 'TEMPERATURE_TRANSMITTER'")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `symptom` TEXT NOT NULL DEFAULT 'LOCAL_DCS_MISMATCH'")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `evidenceSummary` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `contradictions` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `userConclusion` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `pointName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `deviceName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `sessionNote` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `sensorType` TEXT NOT NULL DEFAULT 'UNKNOWN'")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `rtdWiring` TEXT NOT NULL DEFAULT 'UNKNOWN'")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `coldJunctionMode` TEXT NOT NULL DEFAULT 'UNKNOWN'")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `coldJunctionCelsius` REAL")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `transmitterInputType` TEXT NOT NULL DEFAULT 'UNKNOWN'")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `transmitterOutputSignal` TEXT NOT NULL DEFAULT 'MILLIAMP_4_20'")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `transmitterSignalMinimum` REAL NOT NULL DEFAULT 4.0")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `transmitterSignalMaximum` REAL NOT NULL DEFAULT 20.0")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `transmitterSignalUnit` TEXT NOT NULL DEFAULT 'mA'")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `transmitterRangeMinimum` REAL")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `transmitterRangeMaximum` REAL")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `transmitterEngineeringUnit` TEXT NOT NULL DEFAULT '℃'")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `dcsInputSignal` TEXT NOT NULL DEFAULT 'MILLIAMP_4_20'")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `dcsSignalMinimum` REAL NOT NULL DEFAULT 4.0")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `dcsSignalMaximum` REAL NOT NULL DEFAULT 20.0")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `dcsSignalUnit` TEXT NOT NULL DEFAULT 'mA'")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `dcsRangeMinimum` REAL")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `dcsRangeMaximum` REAL")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `dcsProcessing` TEXT NOT NULL DEFAULT 'LINEAR'")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `dcsEngineeringUnit` TEXT NOT NULL DEFAULT '℃'")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `facts` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `diagnostic_sessions` ADD COLUMN `missingInformation` TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `diagnostic_measurements_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sessionId` INTEGER NOT NULL,
                        `kind` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `value` REAL,
                        `unit` TEXT NOT NULL,
                        `location` TEXT NOT NULL DEFAULT 'CUSTOM',
                        `locationDetail` TEXT NOT NULL DEFAULT '',
                        `contactState` TEXT,
                        `recordedAtEpochMillis` INTEGER,
                        `note` TEXT NOT NULL DEFAULT '',
                        `selected` INTEGER NOT NULL DEFAULT 1,
                        FOREIGN KEY(`sessionId`) REFERENCES `diagnostic_sessions`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO `diagnostic_measurements_new`
                        (`id`, `sessionId`, `kind`, `displayName`, `value`, `unit`)
                    SELECT `id`, `sessionId`, `kind`, `displayName`, `value`, `unit`
                    FROM `diagnostic_measurements`
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `diagnostic_measurements`")
                db.execSQL("ALTER TABLE `diagnostic_measurements_new` RENAME TO `diagnostic_measurements`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnostic_measurements_sessionId` ON `diagnostic_measurements` (`sessionId`)")

                db.execSQL("DROP TABLE `knowledge_cards_fts`")
                db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `knowledge_cards_fts` USING FTS4(`uid` TEXT NOT NULL, `title` TEXT NOT NULL, `summary` TEXT NOT NULL, `body` TEXT NOT NULL, `keywords` TEXT NOT NULL, `source` TEXT NOT NULL)")
                db.execSQL(
                    """
                    INSERT INTO `knowledge_cards_fts` (`uid`, `title`, `summary`, `body`, `keywords`, `source`)
                    SELECT `uid`, `title`, `summary`, `body`, `keywords`,
                        `sourceTitle` || ' ' || `sourceEdition` || ' ' || `sourcePublisher`
                    FROM `knowledge_cards`
                    """.trimIndent(),
                )
            }
        }
    }
}
