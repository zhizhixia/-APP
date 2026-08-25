package cn.xzh.thermalassistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class FieldStatus { SUCCESS, WARNING, ERROR, INFO }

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
    modifier: Modifier = Modifier,
) {
    FieldSection("换算结果", modifier = modifier.testTag("quick_result")) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(unit, style = MaterialTheme.typography.titleMedium)
        }
        Text(supporting, color = ThermalTheme.colors.textSecondary)
        StatusBadge(status, statusText, Modifier.testTag("signal_result_status"))
    }
}
