package app.exposescan

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import app.exposescan.ui.*

class MainActivity : ComponentActivity() {
    private val vm: ScanViewModel by viewModels()
    override fun onResume() { super.onResume(); vm.pruneUninstalled() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val s by vm.state.collectAsState()
            val dark = when (s.theme) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.DARK -> true; ThemeMode.LIGHT -> false }
            LaunchedEffect(dark) { enableEdgeToEdge(if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT), if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)) }
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                Surface { AppRoot(vm, s) }
            }
        }
    }
}

@Composable
private fun AppRoot(vm: ScanViewModel, s: UiState) {
    var route by rememberSaveable { mutableStateOf("home") }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val back = { route = when (route) { "detail" -> "list"; "paywall" -> "settings"; "rubric", "limits" -> if (selected == "from-settings") "settings" else "home"; "export", "history" -> "settings"; else -> "home" } }
    if (route != "home") BackHandler { back() }
    when (route) {
        "home" -> HomeScreen(s, { route = "fixlist" }, vm::startScan, vm::cancelScan, { route = "list" }, { selected = it.facts.packageName; route = "detail" }, { route = "settings" }, { selected = "from-home"; route = "limits" })
        "list" -> ListScreen(s.results, { route = "home" }) { selected = it.facts.packageName; route = "detail" }
        "detail" -> s.results.firstOrNull { it.facts.packageName == selected }?.let { DetailScreen(it, s.pro, { route = "list" }, { route = "paywall" }) } ?: run { route = "list" }
        "settings" -> SettingsScreen(s, { route = "home" }, vm::setTheme, { selected = "from-settings"; route = "limits" }, { selected = "from-settings"; route = "rubric" }, { route = "paywall" }, { route = "export" }, { route = "history" }, vm::deleteAllData, vm::setPro)
        "fixlist" -> FixListScreen(s.results, { route = "home" })
        "limits" -> LimitsScreen { back() }
        "rubric" -> RubricScreen { back() }
        "paywall" -> PaywallScreen({ route = "settings" }, null, false, {}, {})
        else -> { route = "home" }
    }
}
