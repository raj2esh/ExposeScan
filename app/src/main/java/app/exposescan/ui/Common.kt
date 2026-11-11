package app.exposescan.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.exposescan.domain.RiskLevel

/** Severity is never colour-only: each level has its own icon shape and a text label. */
data class LevelStyle(val label: String, val icon: ImageVector)
fun RiskLevel.style() = when (this) {
    RiskLevel.LOW -> LevelStyle("Low exposure", Icons.Filled.CheckCircle)
    RiskLevel.MODERATE -> LevelStyle("Moderate exposure", Icons.Filled.Info)
    RiskLevel.HIGH -> LevelStyle("High exposure", Icons.Filled.Warning)
    RiskLevel.VERY_HIGH -> LevelStyle("Very high exposure", Icons.Filled.Report)
}

@Composable
fun LevelBadge(score: Int, level: RiskLevel, modifier: Modifier = Modifier) {
    val st = level.style()
    val bg = when (level) { RiskLevel.LOW -> MaterialTheme.colorScheme.secondaryContainer; RiskLevel.MODERATE -> MaterialTheme.colorScheme.tertiaryContainer; RiskLevel.HIGH, RiskLevel.VERY_HIGH -> MaterialTheme.colorScheme.errorContainer }
    Surface(color = bg, shape = RoundedCornerShape(50), modifier = modifier.semantics(mergeDescendants = true) { contentDescription = "${st.label}, score $score out of 100" }) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(st.icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text("$score", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable fun SectionTitle(text: String) = Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp).semantics { })

@Composable
fun InfoCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) { Column(Modifier.padding(14.dp), content = content) }

fun fmtTime(ms: Long): String = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(ms))
