package cn.xzh.thermalassistant.data.local

import cn.xzh.thermalassistant.content.ContentBundle
import cn.xzh.thermalassistant.content.ContentModel
import cn.xzh.thermalassistant.content.ContentValidator
import kotlinx.coroutines.flow.Flow

class ContentRepository(private val dao: ContentDao) {
    fun observeCards(): Flow<List<KnowledgeCardEntity>> = dao.observeActiveCards()
    fun observeState(): Flow<ContentStateEntity?> = dao.observeState()
    suspend fun card(id: String): KnowledgeCardEntity? = dao.activeCard(id)
    suspend fun state(): ContentStateEntity? = dao.state()
    suspend fun activeCardCount(): Int = dao.activeCardCount()

    suspend fun search(query: String): List<KnowledgeCardEntity> {
        val terms = query.trim().split(Regex("\\s+")).filter(String::isNotBlank)
        if (terms.isEmpty()) return emptyList()
        val safeQuery = terms.joinToString(" AND ") { "\"${it.replace("\"", "\"\"")}\"*" }
        return dao.searchActive(safeQuery).sortedWith(
            compareBy<cn.xzh.thermalassistant.data.local.KnowledgeCardEntity> { card -> relevance(card, terms) }
                .thenBy { it.title },
        )
    }

    suspend fun importAndActivate(bundle: ContentBundle, source: String, now: Long = System.currentTimeMillis()) {
        val validation = ContentValidator.validate(bundle)
        require(validation.isValid) { validation.issues.joinToString { "${it.path}: ${it.message}" } }
        dao.importAndActivate(bundle, source, now, ContentModel.BUILTIN_VERSION)
        for (version in dao.versions().drop(3)) dao.removeVersionIfUnused(version)
    }

    suspend fun rollback(): Boolean = dao.rollback()

    private fun relevance(card: KnowledgeCardEntity, terms: List<String>): Int {
        val loweredTerms = terms.map(String::lowercase)
        val keywordTokens = card.keywords.lowercase().split(Regex("\\s+")).filter(String::isNotBlank)
        val title = card.title.lowercase()
        val keywords = card.keywords.lowercase()
        val source = "${card.sourceTitle} ${card.sourceEdition} ${card.sourcePublisher}".lowercase()
        return when {
            loweredTerms.all { it in keywordTokens } -> 0
            loweredTerms.all(title::contains) -> 1
            loweredTerms.all(keywords::contains) -> 2
            loweredTerms.all(source::contains) -> 3
            else -> 4
        }
    }
}
