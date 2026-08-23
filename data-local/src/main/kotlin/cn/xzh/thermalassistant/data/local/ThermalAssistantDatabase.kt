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
    version = 3,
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
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()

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
    }
}
