package cn.xzh.thermalassistant.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import cn.xzh.thermalassistant.content.ContentBundle
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ContentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertVersion(version: ContentVersionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertState(state: ContentStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertCards(cards: List<KnowledgeCardEntity>)

    @Insert
    protected abstract suspend fun insertFts(cards: List<KnowledgeCardFtsEntity>)

    @Query("DELETE FROM knowledge_cards_fts WHERE uid IN (SELECT uid FROM knowledge_cards WHERE version = :version)")
    protected abstract suspend fun deleteFtsForVersion(version: String)

    @Query("DELETE FROM knowledge_cards WHERE version = :version")
    protected abstract suspend fun deleteCardsForVersion(version: String)

    @Query("DELETE FROM content_versions WHERE version = :version")
    protected abstract suspend fun deleteVersion(version: String)

    @Query("SELECT * FROM content_state WHERE singletonId = 1")
    abstract suspend fun state(): ContentStateEntity?

    @Query("SELECT * FROM content_state WHERE singletonId = 1")
    abstract fun observeState(): Flow<ContentStateEntity?>

    @Query("SELECT * FROM knowledge_cards WHERE version = (SELECT activeVersion FROM content_state WHERE singletonId = 1) ORDER BY category, title")
    abstract fun observeActiveCards(): Flow<List<KnowledgeCardEntity>>

    @Query("SELECT * FROM knowledge_cards WHERE version = (SELECT activeVersion FROM content_state WHERE singletonId = 1) AND cardId = :cardId LIMIT 1")
    abstract suspend fun activeCard(cardId: String): KnowledgeCardEntity?

    @Query("SELECT COUNT(*) FROM knowledge_cards WHERE version = (SELECT activeVersion FROM content_state WHERE singletonId = 1)")
    abstract suspend fun activeCardCount(): Int

    @Query(
        "SELECT * FROM knowledge_cards WHERE version = (SELECT activeVersion FROM content_state WHERE singletonId = 1) " +
            "AND uid IN (SELECT uid FROM knowledge_cards_fts WHERE knowledge_cards_fts MATCH :ftsQuery) ORDER BY title",
    )
    abstract suspend fun searchActive(ftsQuery: String): List<KnowledgeCardEntity>

    @Query("SELECT version FROM content_versions ORDER BY importedAtEpochMillis DESC")
    abstract suspend fun versions(): List<String>

    @Transaction
    open suspend fun importAndActivate(
        bundle: ContentBundle,
        source: String,
        importedAtEpochMillis: Long,
        builtinVersion: String,
    ) {
        val oldState = state()
        deleteFtsForVersion(bundle.version)
        deleteCardsForVersion(bundle.version)
        val cards = bundle.cards.map { card ->
            val uid = "${bundle.version}:${card.id}"
            KnowledgeCardEntity(
                uid = uid,
                version = bundle.version,
                cardId = card.id,
                category = card.category,
                title = card.title,
                summary = card.summary,
                body = card.sections.joinToString("\n\n") { "${it.heading}\n${it.body}" },
                keywords = card.keywords.joinToString(" "),
                relatedIds = card.relatedIds.joinToString("\n"),
                sourceTitle = card.source.title,
                sourceEdition = card.source.edition,
                sourcePublisher = card.source.publisher,
                sourceUrl = card.source.url,
                reviewedAt = card.source.reviewedAt,
            )
        }
        insertVersion(ContentVersionEntity(bundle.version, bundle.releasedAt, importedAtEpochMillis, source))
        insertCards(cards)
        insertFts(
            cards.map {
                KnowledgeCardFtsEntity(
                    it.uid,
                    it.title,
                    it.summary,
                    it.body,
                    it.keywords,
                    "${it.sourceTitle} ${it.sourceEdition} ${it.sourcePublisher}",
                )
            },
        )
        insertState(
            ContentStateEntity(
                activeVersion = bundle.version,
                previousVersion = oldState?.activeVersion?.takeIf { it != bundle.version },
                builtinVersion = builtinVersion,
            ),
        )
    }

    @Transaction
    open suspend fun rollback(): Boolean {
        val current = state() ?: return false
        val target = current.previousVersion ?: current.builtinVersion
        if (target == current.activeVersion) return false
        insertState(current.copy(activeVersion = target, previousVersion = current.activeVersion))
        return true
    }

    @Transaction
    open suspend fun removeVersionIfUnused(version: String) {
        val current = state()
        if (version == current?.activeVersion || version == current?.previousVersion || version == current?.builtinVersion) return
        deleteFtsForVersion(version)
        deleteCardsForVersion(version)
        deleteVersion(version)
    }
}
