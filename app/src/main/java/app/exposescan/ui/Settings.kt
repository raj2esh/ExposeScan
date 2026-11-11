@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package app.exposescan.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.exposescan.BuildConfig
import app.exposescan.domain.Rubric

@Composable
fun Page(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text(title) }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }) }) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), content = content)
    }
}

@Composable
fun SettingsScreen(s: UiState, onBack: () -> Unit, onTheme: (ThemeMode) -> Unit, onLimits: () -> Unit, onRubric: () -> Unit, onUnlock: () -> Unit, onExport: () -> Unit, onHistory: () -> Unit, onDelete: () -> Unit, onDevPro: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    Page("Settings", onBack) {
        SectionTitle("Theme")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { ThemeMode.entries.forEach { FilterChip(s.theme == it, { onTheme(it) }, label = { Text(it.name.lowercase().replaceFirstChar(Char::uppercase)) }) } }
        if (!BuildConfig.ALL_UNLOCKED) {
        SectionTitle("Unlock")
        Text(if (s.pro) "Unlocked: detailed breakdown, export, scan history and new-app monitoring." else "Free: full scan and a summary score for every app.")
        if (!s.pro) Button(onClick = onUnlock) { Text("See unlock options") }
        Row { OutlinedButton(onClick = onExport, enabled = s.pro && s.results.isNotEmpty(), modifier = Modifier.testTag("export")) { Text("Export report") }; Spacer(Modifier.width(8.dp)); OutlinedButton(onClick = onHistory, enabled = s.pro) { Text("Scan history") } }
        if (BuildConfig.DEBUG) { Row { Text("Developer: pretend unlocked (debug builds only)", modifier = Modifier.weight(1f)); Switch(s.pro, onDevPro, modifier = Modifier.testTag("devPro")) } }
        }
        SectionTitle("About this app")
        TextButton(onClick = onLimits) { Text("What this app can't do (with manifest proof)") }
        TextButton(onClick = onRubric) { Text("How scores are calculated") }
        Text("Tracker data version ${s.trackerDataVersion} (${s.trackerCount} SDKs). It ships with the app and updates only with app updates.", style = MaterialTheme.typography.bodySmall)
        SectionTitle("Diagnostics")
        Text("Nothing is sent anywhere. You can copy a short text report to share yourself if you need support.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { copyDiagnostics(ctx, s) }) { Text("Copy diagnostics") }
        SectionTitle("Your data")
        Text("Scan results are stored only in this app's private storage.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { confirm = true }, modifier = Modifier.testTag("delete")) { Text("Delete all saved scans") }
        Spacer(Modifier.height(24.dp))
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Delete all saved scans?") }, text = { Text("This removes the saved results and history from this phone. You can scan again at any time.") },
        confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Text("Delete") } }, dismissButton = { TextButton(onClick = { confirm = false }) { Text("Keep") } })
}

fun copyDiagnostics(ctx: Context, s: UiState) {
    val text = buildString {
        appendLine("ExposeScan ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) rubric v${Rubric.VERSION} trackers v${s.trackerDataVersion}")
        appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Apps scanned: ${s.results.size}; unreadable: ${s.failures.size}")
        s.failures.take(20).forEach { appendLine("  ${it.packageName}: ${it.reason}") }
    }
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("ExposeScan diagnostics", text))
}

@Composable
fun LimitsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    // Manifest proof: read this app's own installed manifest at runtime instead of just claiming it.
    val declared = remember {
        try { (if (Build.VERSION.SDK_INT >= 33) ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())) else @Suppress("DEPRECATION") ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS)).requestedPermissions?.toList().orEmpty() } catch (_: Exception) { emptyList() }
    }
    Page("What this app can't do", onBack) {
        InfoCard(Modifier.padding(top = 8.dp)) {
            Text("Manifest proof (read live from this app's installed manifest)", style = MaterialTheme.typography.titleSmall)
            Text("Permissions this app declares: ${declared.size}")
            declared.forEach { Text("• ${it.removePrefix("android.permission.")}", style = MaterialTheme.typography.bodySmall) }
            Text(if ("android.permission.INTERNET" in declared) "INTERNET: DECLARED (this should never happen)" else "android.permission.INTERNET: not declared. Without it Android does not let this app use the network.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp).testTag("proof"))
        }
        SectionTitle("What this app cannot do")
        listOf(
            "It does not check apps for malicious behaviour. It is a privacy, permission and exposure inspector, not a security scanner.",
            "'Contains' means the app's code includes a known SDK. It does not prove the SDK is turned on or sends anything.",
            "'Declares' means the app asks for a permission. It does not prove the app uses it.",
            "Apps that hide or rename their code (obfuscation) can hide trackers from name matching. Confidence is shown for each finding.",
            "Code loaded after install, from the internet or from encrypted files, is invisible to a static scan.",
            "Logic written in native code (C/C++) is not inspected.",
            "Apps delivered as split packages may keep some code in files this scan does not read; those are noted as partial.",
            "Apps hidden from this app by Android (other user profiles, private space, restricted visibility) are not listed.",
            "The score is a simple, published formula. It is a guide for comparison, not a verdict.",
            "The tracker list ships with the app and only changes with app updates.",
        ).forEach { Text("• $it", modifier = Modifier.padding(vertical = 3.dp)) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun RubricScreen(onBack: () -> Unit) = Page("How scores work", onBack) {
    Text("Version ${Rubric.VERSION}. Higher means more exposure (0 to 100). Each rule has a cap so no single category dominates.", modifier = Modifier.padding(top = 8.dp))
    listOf(
        "Sensitive permissions: 5 points each (SMS, call log, contacts, microphone, camera, precise/background location, body sensors), other runtime permissions 2 each. Max ${Rubric.CAP_DANGEROUS}.",
        "Special access: 6 points each (overlay, usage stats, install unknown apps, all-files access, see all apps, and similar). Max ${Rubric.CAP_SPECIAL}.",
        "Powerful services declared: accessibility 12, device admin 10, notification listener 8, keyboard 8, VPN 6. Max ${Rubric.CAP_POWERFUL}.",
        "Tracker SDKs contained: 4 points each, 5 for ads and attribution. Max ${Rubric.CAP_TRACKERS}.",
        "Components other apps can reach without a permission (not the launcher): 1 point each, 3 for content providers. Max ${Rubric.CAP_EXPORTED}.",
        "Debuggable build: 10. Allows unencrypted traffic (target API 28+): 3. Backups allowed: 1.",
        "Targets an old Android API: 8 points below API 28, 4 for API 28-29.",
        "Installed from an unknown source (not a known app store, not a system app): 3.",
        "Bands: 0-19 low, 20-39 moderate, 40-59 high, 60 and above very high.",
    ).forEach { Text("• $it", modifier = Modifier.padding(vertical = 3.dp)) }
}

@Composable
fun PaywallScreen(onBack: () -> Unit, priceText: String?, billingReady: Boolean, onBuy: () -> Unit, onRestore: () -> Unit) = Page("Unlock", onBack) {
    SectionTitle("One-time unlock")
    Text("Free forever: scan every app and see a summary score for each one.")
    Text("Unlock adds:", modifier = Modifier.padding(top = 8.dp))
    listOf("Detailed per-app breakdown: named tracker SDKs, permissions explained, exposed components, signing details", "Export a report (PDF, JSON or CSV) to a place you choose", "Scan history to see what changed", "Notification when an app you install or update gains a new tracker or sensitive permission").forEach { Text("• $it", modifier = Modifier.padding(vertical = 2.dp)) }
    Spacer(Modifier.height(12.dp))
    Button(onClick = onBuy, enabled = billingReady, modifier = Modifier.fillMaxWidth().testTag("buy")) { Text(if (priceText != null) "Unlock for $priceText" else "Unlock") }
    OutlinedButton(onClick = onRestore, enabled = billingReady, modifier = Modifier.fillMaxWidth()) { Text("Restore purchase") }
    if (!billingReady) Text("Purchases are not available right now (Google Play billing could not be reached on this device).", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
    Text("One payment, no subscription. Purchase status is checked on this phone through Google Play; there is no account and no server.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
}
