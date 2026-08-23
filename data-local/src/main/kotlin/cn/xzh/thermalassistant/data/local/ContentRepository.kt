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
        return dao.searchActive(safeQuery)
    }

    suspend fun importAndActivate(bundle: ContentBundle, source: String, now: Long = System.currentTimeMillis()) {
        val validation = ContentValidator.validate(bundle)
        require(validation.isValid) { validation.issues.joinToString { "${it.path}: ${it.message}" } }
        dao.importAndActivate(bundle, source, now, ContentModel.BUILTIN_VERSION)
        for (version in dao.versions().drop(3)) dao.removeVersionIfUnused(version)
    }

    suspend fun rollback(): Boolean = dao.rollback()
}
