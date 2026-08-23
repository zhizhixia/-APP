package cn.xzh.thermalassistant.content

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object ContentModel {
    const val SCHEMA_VERSION = 1
    const val BUILTIN_VERSION = "builtin-1"

    val json = Json {
        ignoreUnknownKeys = false
        explicitNulls = false
        encodeDefaults = true
        prettyPrint = false
    }

    fun decodeBundle(text: String): ContentBundle = json.decodeFromString(text)
    fun encodeBundle(bundle: ContentBundle): String = json.encodeToString(ContentBundle.serializer(), bundle)
    fun decodeManifest(text: String): UpdateManifest = json.decodeFromString(text)
    fun encodeManifest(manifest: UpdateManifest): String = json.encodeToString(UpdateManifest.serializer(), manifest)
}

@Serializable
data class ContentBundle(
    val schemaVersion: Int,
    val version: String,
    val releasedAt: String,
    val cards: List<KnowledgeCard>,
    val ruleTexts: List<RuleText> = emptyList(),
    val referenceTables: List<ReferenceTable> = emptyList(),
    val checklists: List<Checklist> = emptyList(),
)

@Serializable
data class SourceMetadata(
    val title: String,
    val edition: String,
    val publisher: String,
    val url: String? = null,
    val reviewedAt: String,
)

@Serializable
data class KnowledgeCard(
    val id: String,
    val category: String,
    val title: String,
    val summary: String,
    val sections: List<KnowledgeSection>,
    val keywords: List<String>,
    val relatedIds: List<String> = emptyList(),
    val source: SourceMetadata,
)

@Serializable
data class KnowledgeSection(val heading: String, val body: String)

@Serializable
data class RuleText(
    val id: String,
    val actionType: String,
    val instruction: String,
    val safetyNote: String,
    val source: SourceMetadata,
)

@Serializable
data class ReferenceTable(
    val id: String,
    val title: String,
    val columns: List<String>,
    val rows: List<List<String>>,
    val source: SourceMetadata,
)

@Serializable
data class Checklist(
    val id: String,
    val title: String,
    val steps: List<ChecklistStep>,
    val source: SourceMetadata,
)

@Serializable
data class ChecklistStep(
    val id: String,
    val actionType: ContentActionType,
    val instruction: String,
    val safetyNote: String,
    val relatedCardId: String? = null,
)

@Serializable
enum class ContentActionType {
    READ_CONFIGURATION,
    VISUAL_INSPECTION,
    RECORD_MEASUREMENT,
    COMPARE_DOCUMENTATION,
    MEASURE_DEENERGIZED,
    MEASURE_AT_APPROVED_TEST_POINT,
}
