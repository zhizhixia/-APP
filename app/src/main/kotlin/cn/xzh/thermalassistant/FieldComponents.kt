package cn.xzh.thermalassistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class FieldStatus { SUCCESS, WARNING, ERROR, INFO }

data class FieldChoice<T>(val value: T, val label: String, val tag: String)

@Composable
fun FieldChoiceButton(
    label: String,
    value: String,
    testTag: String,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(testTag),
    ) {
        Text("$label：$value")
    }
}

@Composable
fun <T> FieldChoiceDialog(
    title: String,
    choices: List<FieldChoice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    cancelTag: String = "setting_choice_cancel",
    choiceTagPrefix: String = "choice_",
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(choices, key = { it.tag }) { choice ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = choice.value == selected,
                                role = Role.RadioButton,
                                onClick = { onSelect(choice.value) },
                            )
                            .testTag("$choiceTagPrefix${choice.tag}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = choice.value == selected,
                            onClick = { onSelect(choice.value) },
                        )
                        Text(
                            text = if (choice.value == selected) "${choice.label}（当前）" else choice.label,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.testTag(cancelTag)) { Text("取消") }
        },
    )
}

@Composable
fun FieldSection(title: String, description: String? = null, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = ThermalTheme.colors.raised),
        border = BorderStroke(if (ThermalTheme.colors.highContrast) 2.dp else 1.dp, ThermalTheme.colors.border),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            description?.let { Text(it, color = ThermalTheme.colors.textSecondary) }
            content()
        }
    }
}

@Composable
fun StepHeader(step: Int, total: Int, title: String, description: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "步骤 $step / $total",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        description?.let { Text(it, color = ThermalTheme.colors.textSecondary) }
    }
}

@Composable
fun StatusBadge(status: FieldStatus, text: String, modifier: Modifier = Modifier) {
    val colors = ThermalTheme.colors
    val (foreground, background, symbol) = when (status) {
        FieldStatus.SUCCESS -> Triple(colors.success, colors.successContainer, "✓")
        FieldStatus.WARNING -> Triple(colors.warning, colors.warningContainer, "!")
        FieldStatus.ERROR -> Triple(colors.error, colors.errorContainer, "×")
        FieldStatus.INFO -> Triple(colors.info, colors.infoContainer, "i")
    }
    Card(
        modifier = modifier.heightIn(min = 48.dp),
        colors = CardDefaults.cardColors(containerColor = background),
        border = BorderStroke(if (colors.highContrast) 2.dp else 1.dp, foreground),
        shape = RoundedCornerShape(24.dp),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(symbol, color = foreground, fontWeight = FontWeight.Bold)
            Text(text, color = foreground, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ResultConsole(
    value: String,
    unit: String,
    supporting: String,
    status: FieldStatus,
    statusText: String,
    copyText: String? = null,
    modifier: Modifier = Modifier,
) {
    FieldSection("换算结果", modifier = modifier.testTag("quick_result")) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(unit, style = MaterialTheme.typography.titleMedium)
        }
        StatusBadge(
            status,
            statusText,
            Modifier.testTag("signal_result_status").semantics {
                contentDescription = "result_status_${status.name.lowercase()}"
            },
        )
        if (status != FieldStatus.SUCCESS) {
            val statusColor = when (status) {
                FieldStatus.WARNING -> ThermalTheme.colors.warning
                FieldStatus.ERROR -> ThermalTheme.colors.error
                FieldStatus.INFO -> ThermalTheme.colors.info
                FieldStatus.SUCCESS -> ThermalTheme.colors.success
            }
            Text(
                statusText,
                color = statusColor,
                modifier = Modifier.testTag(
                    when (status) {
                        FieldStatus.ERROR -> "conversion_error"
                        FieldStatus.WARNING -> "conversion_warning"
                        else -> "conversion_status"
                    },
                ),
            )
        }
        Text(supporting, color = ThermalTheme.colors.textSecondary)
        copyText?.let { textToCopy ->
            val context = androidx.compose.ui.platform.LocalContext.current
            OutlinedButton(
                onClick = {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("换算结果", textToCopy))
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("copy_result"),
            ) { Text("复制结果摘要") }
        }
    }
}
