package cn.xzh.thermalassistant.data.local

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "content_versions")
data class ContentVersionEntity(
    @PrimaryKey val version: String,
    val releasedAt: String,
    val importedAtEpochMillis: Long,
    val source: String,
)

@Entity(tableName = "content_state")
data class ContentStateEntity(
    @PrimaryKey val singletonId: Int = 1,
    val activeVersion: String,
    val previousVersion: String?,
    val builtinVersion: String,
)

@Entity(
    tableName = "knowledge_cards",
    indices = [Index("version"), Index(value = ["version", "cardId"], unique = true)],
)
data class KnowledgeCardEntity(
    @PrimaryKey val uid: String,
    val version: String,
    val cardId: String,
    val category: String,
    val title: String,
    val summary: String,
    val body: String,
    val keywords: String,
    val relatedIds: String,
    val sourceTitle: String,
    val sourceEdition: String,
    val sourcePublisher: String,
    val sourceUrl: String?,
    val reviewedAt: String,
)

@Fts4
@Entity(tableName = "knowledge_cards_fts")
data class KnowledgeCardFtsEntity(
    val uid: String,
    val title: String,
    val summary: String,
    val body: String,
    val keywords: String,
    val source: String,
)

@Entity(tableName = "user_shortcuts")
data class UserShortcutEntity(
    @PrimaryKey val key: String,
    val kind: String,
    val title: String,
    val payload: String,
    val lastUsedAtEpochMillis: Long,
    val favorite: Boolean,
)
