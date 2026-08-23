package cn.xzh.thermalassistant.content

import java.time.LocalDate
import java.time.format.DateTimeParseException

enum class ValidationSeverity { ERROR, WARNING }

data class ContentIssue(
    val severity: ValidationSeverity,
    val code: String,
    val path: String,
    val message: String,
)

data class ContentValidationResult(val issues: List<ContentIssue>) {
    val isValid: Boolean get() = issues.none { it.severity == ValidationSeverity.ERROR }
}

object ContentValidator {
    private val idPattern = Regex("[a-z0-9][a-z0-9._-]{2,63}")
    private val forbiddenDirectives = listOf("强制信号", "短接保护", "旁路联锁", "修改控制逻辑", "带电拆线")

    fun validate(bundle: ContentBundle, supportedSchema: Int = ContentModel.SCHEMA_VERSION): ContentValidationResult {
        val issues = mutableListOf<ContentIssue>()
        if (bundle.schemaVersion != supportedSchema) {
            issues.error("schema.incompatible", "schemaVersion", "资料 Schema 与应用不兼容")
        }
        if (bundle.version.isBlank()) issues.error("version.missing", "version", "资料版本不能为空")
        date(bundle.releasedAt, "releasedAt", issues)

        val allIds = buildList {
            addAll(bundle.cards.map { it.id })
            addAll(bundle.ruleTexts.map { it.id })
            addAll(bundle.referenceTables.map { it.id })
            addAll(bundle.checklists.map { it.id })
        }
        allIds.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.forEach {
            issues.error("id.duplicate", "id:$it", "ID 在资料包中重复")
        }
        allIds.forEach { if (!idPattern.matches(it)) issues.error("id.invalid", "id:$it", "ID 格式不合法") }

        val cardIds = bundle.cards.mapTo(mutableSetOf()) { it.id }
        bundle.cards.forEachIndexed { index, card ->
            val path = "cards[$index]"
            required(card.title, "$path.title", issues)
            required(card.summary, "$path.summary", issues)
            if (card.sections.isEmpty()) issues.error("sections.missing", "$path.sections", "知识卡至少需要一个正文段落")
            source(card.source, "$path.source", issues)
            card.relatedIds.filterNot(cardIds::contains).forEach {
                issues.error("reference.orphan", "$path.relatedIds", "关联知识卡不存在：$it")
            }
        }
        bundle.ruleTexts.forEachIndexed { index, rule ->
            val path = "ruleTexts[$index]"
            required(rule.actionType, "$path.actionType", issues)
            safeText(rule.instruction, "$path.instruction", issues)
            required(rule.safetyNote, "$path.safetyNote", issues)
            source(rule.source, "$path.source", issues)
        }
        bundle.referenceTables.forEachIndexed { index, table ->
            val path = "referenceTables[$index]"
            if (table.columns.isEmpty()) issues.error("table.columns", "$path.columns", "参考表必须包含列")
            table.rows.forEachIndexed { rowIndex, row ->
                if (row.size != table.columns.size) issues.error("table.rowWidth", "$path.rows[$rowIndex]", "行列数不一致")
            }
            source(table.source, "$path.source", issues)
        }
        bundle.checklists.forEachIndexed { index, checklist ->
            val path = "checklists[$index]"
            if (checklist.steps.isEmpty()) issues.error("checklist.empty", "$path.steps", "清单至少需要一步")
            source(checklist.source, "$path.source", issues)
            checklist.steps.forEachIndexed { stepIndex, step ->
                val stepPath = "$path.steps[$stepIndex]"
                safeText(step.instruction, "$stepPath.instruction", issues)
                required(step.safetyNote, "$stepPath.safetyNote", issues)
                step.relatedCardId?.takeUnless(cardIds::contains)?.let {
                    issues.error("reference.orphan", "$stepPath.relatedCardId", "关联知识卡不存在：$it")
                }
            }
        }
        return ContentValidationResult(issues)
    }

    private fun source(source: SourceMetadata, path: String, issues: MutableList<ContentIssue>) {
        required(source.title, "$path.title", issues)
        required(source.edition, "$path.edition", issues)
        required(source.publisher, "$path.publisher", issues)
        date(source.reviewedAt, "$path.reviewedAt", issues)
    }

    private fun date(value: String, path: String, issues: MutableList<ContentIssue>) {
        try {
            LocalDate.parse(value)
        } catch (_: DateTimeParseException) {
            issues.error("date.invalid", path, "日期必须为 ISO-8601 yyyy-MM-dd")
        }
    }

    private fun required(value: String, path: String, issues: MutableList<ContentIssue>) {
        if (value.isBlank()) issues.error("field.missing", path, "必填字段不能为空")
    }

    private fun safeText(value: String, path: String, issues: MutableList<ContentIssue>) {
        required(value, path, issues)
        forbiddenDirectives.firstOrNull(value::contains)?.let {
            issues.error("action.dangerous", path, "内容包含禁止的现场动作：$it")
        }
    }

    private fun MutableList<ContentIssue>.error(code: String, path: String, message: String) {
        add(ContentIssue(ValidationSeverity.ERROR, code, path, message))
    }
}
