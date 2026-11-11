@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.exposescan.ui

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.exposescan.data.AppResult
import app.exposescan.domain.RiskLevel

private enum class Mode { REMOVE, PERMISSIONS }

/**
 * Fix list: pick apps, then ExposeScan walks through them one at a time, opening Android's own uninstall confirmation or the app's
 * permission page. Android does not let one app revoke another app's permissions or remove it silently, so the user confirms each step.
 */
@Composable
fun FixListScreen(results: List<AppResult>, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val candidates = remember(results) { results.filter { !it.facts.isSystem && it.facts.packageName != ctx.packageName }.sortedByDescending { it.score.total } }
    var picked by rememberSaveable { mutableStateOf(setOf<String>()) }
    var queue by remember { mutableStateOf(listOf<String>()) }
    var mode by remember { mutableStateOf(Mode.REMOVE) }
    var index by remember { mutableStateOf(0) }
    var confirm by remember { mutableStateOf<Mode?>(null) }
    var summary by remember { mutableStateOf<String?>(null) }
    var removed by remember { mutableStateOf(0) }

    fun intentFor(pkg: String): Intent = if (mode == Mode.REMOVE) Fixes.uninstallIntent(pkg) else Fixes.permissionsIntent(pkg)
    lateinit var launchNext: () -> Unit
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (mode == Mode.REMOVE && res.resultCode == Activity.RESULT_OK) removed++
        index++; launchNext()
    }
    launchNext = {
        if (index < queue.size) { try { launcher.launch(intentFor(queue[index])) } catch (_: Exception) { index++; launchNext() } }
        else if (queue.isNotEmpty()) { summary = if (mode == Mode.REMOVE) "Removed $removed of ${queue.size} selected apps." else "Reviewed ${queue.size} apps. Scan again to see the new scores."; queue = emptyList(); picked = emptySet() }
    }
    fun start(m: Mode) { mode = m; queue = candidates.map { it.facts.packageName }.filter { it in picked }; index = 0; removed = 0; summary = null; launchNext() }

    Page("Fix list", onBack) {
        Text("Pick the apps you want to deal with. Android asks you to confirm every step; nothing is changed without your tap.", modifier = Modifier.padding(top = 8.dp))
        Text("System apps are not listed because they cannot be removed from here.", style = MaterialTheme.typography.bodySmall)
        summary?.let { InfoCard(Modifier.padding(top = 8.dp)) { Text(it, style = MaterialTheme.typography.titleSmall, modifier = Modifier.testTag("summary")) } }
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { picked = candidates.filter { it.score.level >= RiskLevel.HIGH }.map { it.facts.packageName }.toSet() }) { Text("Select high exposure") }
            OutlinedButton(onClick = { picked = emptySet() }) { Text("Clear") }
        }
        if (queue.isNotEmpty() && index < queue.size) Text("Working on ${index + 1} of ${queue.size}…", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { confirm = Mode.PERMISSIONS }, enabled = picked.isNotEmpty(), modifier = Modifier.testTag("reviewSel")) { Text("Review permissions (${picked.size})") }
            Button(onClick = { confirm = Mode.REMOVE }, enabled = picked.isNotEmpty(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error), modifier = Modifier.testTag("removeSel")) { Text("Remove (${picked.size})") }
        }
        Spacer(Modifier.height(8.dp))
        // bounded height list inside the scrolling page
        Column { candidates.forEach { r ->
            val on = r.facts.packageName in picked
            Row(Modifier.fillMaxWidth().clickable { picked = if (on) picked - r.facts.packageName else picked + r.facts.packageName }.padding(vertical = 4.dp).testTag("pick:${r.facts.packageName}"), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(on, { picked = if (it) picked + r.facts.packageName else picked - r.facts.packageName })
                Column(Modifier.weight(1f)) { Text(r.facts.label, maxLines = 1); Text(r.facts.packageName, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
                LevelBadge(r.score.total, r.score.level)
            }
        } }
        Spacer(Modifier.height(24.dp))
    }
    confirm?.let { m ->
        val names = candidates.filter { it.facts.packageName in picked }.joinToString { it.facts.label }
        AlertDialog(onDismissRequest = { confirm = null },
            title = { Text(if (m == Mode.REMOVE) "Remove ${picked.size} app(s)?" else "Review permissions for ${picked.size} app(s)?") },
            text = { Text(if (m == Mode.REMOVE) "Android will ask you to confirm each one, and their data will be deleted: $names" else "Android's settings for each app will open one after another: $names") },
            confirmButton = { TextButton(onClick = { confirm = null; start(m) }, modifier = Modifier.testTag("confirmGo")) { Text("Continue") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } })
    }
}
