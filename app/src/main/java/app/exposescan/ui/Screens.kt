@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.exposescan.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.exposescan.data.AppResult
import app.exposescan.domain.*

@Composable
fun HomeScreen(s: UiState, onFixList: () -> Unit, onScan: () -> Unit, onCancel: () -> Unit, onOpenList: () -> Unit, onOpen: (AppResult) -> Unit, onSettings: () -> Unit, onLimits: () -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text("ExposeScan") }, actions = { IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Settings") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.Lock, null); Spacer(Modifier.width(8.dp)); Text("This app cannot send your data anywhere", style = MaterialTheme.typography.titleMedium) }
                Text("It has no internet permission. Everything stays on this phone.", style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onLimits) { Text("See the proof and what it can't do") }
            }
            if (s.scanning) {
                val p = s.progress
                InfoCard {
                    Text(if (p == null || p.total == 0) "Preparing…" else "Scanning ${p.done} of ${p.total} apps", style = MaterialTheme.typography.titleMedium)
                    LinearProgressIndicator(progress = { if (p == null || p.total == 0) 0f else p.done / p.total.toFloat() }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    p?.current?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
                    OutlinedButton(onClick = onCancel) { Text("Cancel") }
                }
            } else {
                Button(onClick = onScan, modifier = Modifier.fillMaxWidth().testTag("scan")) { Icon(Icons.Filled.Search, null); Spacer(Modifier.width(8.dp)); Text(if (s.results.isEmpty()) "Scan my apps" else "Scan again") }
            }
            if (s.results.isNotEmpty()) {
                val byLevel = s.results.groupBy { it.score.level }
                InfoCard {
                    Text("${s.results.size} apps scanned", style = MaterialTheme.typography.titleMedium)
                    s.lastScanMillis?.let { Text("Last scan: ${fmtTime(it)}", style = MaterialTheme.typography.bodySmall) }
                    Spacer(Modifier.height(8.dp))
                    RiskLevel.entries.reversed().forEach { l ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) { Icon(l.style().icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("${l.style().label}: ${byLevel[l]?.size ?: 0}") }
                    }
                    val withTrackers = s.results.count { it.hits.isNotEmpty() }
                    Spacer(Modifier.height(4.dp)); Text("$withTrackers apps contain at least one known tracker SDK")
                }
                SectionTitle("Highest exposure")
                s.results.sortedByDescending { it.score.total }.take(5).forEach { AppRow(it) { onOpen(it) } }
                Button(onClick = onFixList, modifier = Modifier.fillMaxWidth().testTag("fixList")) { Icon(Icons.Filled.Build, null); Spacer(Modifier.width(8.dp)); Text("Fix list: review and remove") }
                OutlinedButton(onClick = onOpenList, modifier = Modifier.fillMaxWidth().testTag("allApps")) { Text("All apps") }
            }
            if (s.failures.isNotEmpty()) Text("${s.failures.size} app(s) could not be read; see Settings > Diagnostics.", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun AppRow(r: AppResult, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick).testTag("row:${r.facts.packageName}"),
        headlineContent = { Text(r.facts.label, maxLines = 1) },
        supportingContent = { Text("${r.facts.packageName}" + (if (r.hits.isNotEmpty()) " · ${r.hits.size} tracker SDK(s)" else "") + (if (r.facts.isSystem) " · system" else ""), maxLines = 1, style = MaterialTheme.typography.bodySmall) },
        trailingContent = { LevelBadge(r.score.total, r.score.level) },
    )
}

private enum class Sort(val label: String) { RISK("Highest exposure"), NAME("Name"), TRACKERS("Most trackers"), PERMS("Most permissions") }
private enum class Scope(val label: String) { USER("User apps"), SYSTEM("System apps"), ALL("All") }

@Composable
fun ListScreen(results: List<AppResult>, onBack: () -> Unit, onOpen: (AppResult) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var scope by rememberSaveable { mutableStateOf(Scope.USER) }
    var sort by rememberSaveable { mutableStateOf(Sort.RISK) }
    var level by rememberSaveable { mutableStateOf<RiskLevel?>(null) }
    var onlyTrackers by rememberSaveable { mutableStateOf(false) }
    var onlySpecial by rememberSaveable { mutableStateOf(false) }
    var onlyDangerous by rememberSaveable { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    val shown = remember(results, query, scope, sort, level, onlyTrackers, onlySpecial, onlyDangerous) {
        results.filter { r ->
            (scope == Scope.ALL || (scope == Scope.SYSTEM) == r.facts.isSystem) &&
                (level == null || r.score.level == level) && (!onlyTrackers || r.hits.isNotEmpty()) &&
                (!onlySpecial || r.facts.permissions.any { Permissions.info(it).kind == PermKind.SPECIAL_ACCESS }) &&
                (!onlyDangerous || r.facts.permissions.any { Permissions.info(it).kind.let { k -> k == PermKind.DANGEROUS || k == PermKind.DANGEROUS_SENSITIVE } }) &&
                (query.isBlank() || r.facts.label.contains(query, true) || r.facts.packageName.contains(query, true))
        }.let { l -> when (sort) {
            Sort.RISK -> l.sortedByDescending { it.score.total }; Sort.NAME -> l.sortedBy { it.facts.label.lowercase() }
            Sort.TRACKERS -> l.sortedByDescending { it.hits.size }; Sort.PERMS -> l.sortedByDescending { it.facts.permissions.size } } }
    }
    Scaffold(topBar = { TopAppBar(title = { Text("All apps") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }) }) { pad ->
        Column(Modifier.padding(pad)) {
            OutlinedTextField(query, { query = it }, label = { Text("Search apps") }, singleLine = true, leadingIcon = { Icon(Icons.Filled.Search, null) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("search"), keyboardOptions = KeyboardOptions.Default)
            FlowRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Scope.entries.forEach { FilterChip(scope == it, { scope = it }, label = { Text(it.label) }) }
                RiskLevel.entries.forEach { l -> FilterChip(level == l, { level = if (level == l) null else l }, label = { Text(l.style().label) }, leadingIcon = { Icon(l.style().icon, null, Modifier.size(16.dp)) }) }
                FilterChip(onlyTrackers, { onlyTrackers = !onlyTrackers }, label = { Text("Has trackers") })
                FilterChip(onlyDangerous, { onlyDangerous = !onlyDangerous }, label = { Text("Dangerous permissions") })
                FilterChip(onlySpecial, { onlySpecial = !onlySpecial }, label = { Text("Special access") })
            }
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${shown.size} apps", modifier = Modifier.weight(1f).testTag("count"))
                Box { TextButton(onClick = { sortMenu = true }) { Icon(Icons.Filled.Sort, null); Spacer(Modifier.width(4.dp)); Text("Sort: ${sort.label}") }
                    DropdownMenu(sortMenu, { sortMenu = false }) { Sort.entries.forEach { DropdownMenuItem(text = { Text(it.label) }, onClick = { sort = it; sortMenu = false }) } } }
            }
            LazyColumn(Modifier.testTag("list")) { items(shown, key = { it.facts.packageName }) { AppRow(it) { onOpen(it) } } }
        }
    }
}

@Composable
fun DetailScreen(r: AppResult, pro: Boolean, onBack: () -> Unit, onUnlock: () -> Unit) {
    val f = r.facts
    Scaffold(topBar = { TopAppBar(title = { Text(f.label, maxLines = 1) }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()).testTag("detail")) {
            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically) { LevelBadge(r.score.total, r.score.level); Spacer(Modifier.width(10.dp)); Text(r.score.level.style().label, style = MaterialTheme.typography.titleMedium) }
                Text("${f.packageName} · version ${f.versionName ?: "?"} · target API ${f.targetSdk}", style = MaterialTheme.typography.bodySmall)
                Text("Installed from: " + when (f.installer) { Installer.PLAY_STORE -> "Google Play"; Installer.OTHER_STORE -> "another app store"; Installer.SYSTEM -> "the system image"; Installer.SIDELOADED_OR_UNKNOWN -> "an unknown source" }, style = MaterialTheme.typography.bodySmall)
                Text("Score ${r.score.total}/100 measures what this app declares or contains, not what it does. It is not a verdict that the app is safe or unsafe.", style = MaterialTheme.typography.bodySmall)
            }
            SectionTitle("Why this score")
            r.score.items.sortedByDescending { it.points }.let { if (pro) it else it.take(3) }.forEach { Text("+${it.points}  ${it.label}: ${it.detail}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
            if (r.score.items.isEmpty()) Text("Nothing in the rubric applies to this app.")
            if (!pro) {
                InfoCard(Modifier.padding(top = 12.dp)) {
                    Text("Full breakdown is part of the one-time unlock", style = MaterialTheme.typography.titleSmall)
                    Text("Permissions with explanations, named tracker SDKs, exposed components and signing details.", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = onUnlock, modifier = Modifier.testTag("unlock")) { Text("See unlock options") }
                }
                SectionTitle("Trackers found: ${r.hits.size}")
                Text(if (r.hits.isEmpty()) "No known tracker SDK found." else "Names are shown after unlock.")
            } else DetailPro(r)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DetailPro(r: AppResult) {
    val f = r.facts
    SectionTitle("Trackers and SDKs (${r.hits.size})")
    if (r.hits.isEmpty()) Text("No known tracker SDK found in the code we could read.")
    r.hits.forEach { h -> InfoCard(Modifier.padding(vertical = 4.dp)) {
        Text("${h.tracker.name} (${h.tracker.vendor})", style = MaterialTheme.typography.titleSmall)
        Text("Category: ${h.tracker.category.replace('_', ' ')} · Confidence: ${h.confidence.name.lowercase()}", style = MaterialTheme.typography.bodySmall)
        Text("Contains code from this SDK (${h.classHits} matching classes${if (h.componentHits.isNotEmpty()) ", ${h.componentHits.size} manifest components" else ""}). Whether it is active is not known.", style = MaterialTheme.typography.bodySmall)
        if (h.sampleClasses.isNotEmpty()) Text("e.g. ${h.sampleClasses.first()}", style = MaterialTheme.typography.bodySmall)
    } }
    SectionTitle("Permissions declared (${f.permissions.size})")
    val grouped = f.permissions.groupBy { Permissions.info(it).kind }
    listOf(PermKind.SPECIAL_ACCESS to "Special access", PermKind.DANGEROUS_SENSITIVE to "Sensitive", PermKind.DANGEROUS to "Other runtime permissions", PermKind.POWERFUL_SERVICE to "Powerful services", PermKind.NORMAL_OR_OTHER to "Other").forEach { (k, title) ->
        val l = grouped[k].orEmpty().sorted(); if (l.isEmpty()) return@forEach
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
        l.forEach { p -> val i = Permissions.info(p); Text("• ${p.removePrefix("android.permission.")}" + if (k != PermKind.NORMAL_OR_OTHER) ": ${i.plain}" else "", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 1.dp)) }
    }
    val powerful = f.components.filter { it.permission in setOf("android.permission.BIND_ACCESSIBILITY_SERVICE", "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE", "android.permission.BIND_DEVICE_ADMIN", "android.permission.BIND_VPN_SERVICE", "android.permission.BIND_INPUT_METHOD") }
    if (powerful.isNotEmpty()) { SectionTitle("Powerful components"); powerful.forEach { c -> Text("• ${c.name}: ${Permissions.info(c.permission!!).plain}", style = MaterialTheme.typography.bodySmall) } }
    val ex = Rubric.unguardedExported(f)
    SectionTitle("Components other apps can reach without a permission (${ex.size})")
    Text("Exported components are not a flaw by themselves; they are how apps share features. This list shows what is reachable.", style = MaterialTheme.typography.bodySmall)
    ex.take(40).forEach { Text("• ${it.kind}: ${it.name}", style = MaterialTheme.typography.bodySmall) }
    if (ex.size > 40) Text("…and ${ex.size - 40} more")
    SectionTitle("Build flags")
    Text("Debuggable: ${yn(f.debuggable)}\nBackup allowed: ${yn(f.allowBackup)}\nAllows cleartext (http): ${yn(f.cleartextAllowed)}\nMin API ${f.minSdk}, target API ${f.targetSdk}", style = MaterialTheme.typography.bodyMedium)
    SectionTitle("Signing certificate")
    if (f.signerSha256.isEmpty()) Text("Not available.") else f.signerSha256.forEach { Text("SHA-256: $it", style = MaterialTheme.typography.bodySmall) }
    SectionTitle("What you can do")
    val ctx = LocalContext.current
    Text("These steps only open the matching Android settings page. ExposeScan never changes anything itself.", style = MaterialTheme.typography.bodySmall)
    val fixes = remember(r) { Fixes.actionsFor(r) }
    if (fixes.isEmpty()) Text("Nothing to suggest for this app.", modifier = Modifier.padding(top = 4.dp))
    fixes.forEachIndexed { i, a -> InfoCard(Modifier.padding(vertical = 4.dp)) {
        Text(a.title, style = MaterialTheme.typography.titleSmall)
        Text(a.why, style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { Fixes.launch(ctx, a, f.packageName) }, modifier = Modifier.testTag("fix$i")) { Text(if (a.title == "Remove the app") "Uninstall…" else "Open settings") }
    } }
    SectionTitle("How completely this app was read")
    Text(when (r.dexStatus) { DexStatus.COMPLETE -> "Code was read completely (${r.classCount} classes)."; DexStatus.PARTIAL -> "Code was only partly readable, so tracker results may be incomplete."; DexStatus.UNREADABLE -> "Code could not be read; tracker results are not available for this app."; DexStatus.NOT_SCANNED -> "Not scanned." }, style = MaterialTheme.typography.bodyMedium)
    r.dexIssues.take(5).forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
}
private fun yn(b: Boolean) = if (b) "yes" else "no"
