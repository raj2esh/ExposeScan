package app.exposescan.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.exposescan.data.*
import app.exposescan.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class UiState(
    val results: List<AppResult> = emptyList(), val scanning: Boolean = false, val progress: Progress? = null,
    val lastScanMillis: Long? = null, val failures: List<ScanFailure> = emptyList(), val theme: ThemeMode = ThemeMode.SYSTEM,
    val pro: Boolean = app.exposescan.BuildConfig.ALL_UNLOCKED, val trackerDataVersion: Int = 0, val trackerCount: Int = 0,
)

class ScanViewModel(app: Application) : AndroidViewModel(app) {
    val db: TrackerDb = app.assets.open("trackers.json").bufferedReader().use { TrackerDb.parse(it.readText()) }
    private val store = ResultStore(app, db)
    private val prefs = app.getSharedPreferences("settings", 0)
    private val engine = ScanEngine(app.packageManager, db)
    private val _state = MutableStateFlow(UiState(theme = ThemeMode.valueOf(prefs.getString("theme", "SYSTEM")!!), trackerDataVersion = db.dataVersion, trackerCount = db.trackers.size))
    val state: StateFlow<UiState> = _state
    private var job: Job? = null

    init { viewModelScope.launch(Dispatchers.IO) { store.latest()?.let { s -> _state.update { it.copy(results = s.results, lastScanMillis = s.takenAtMillis) } } } }

    fun history() = store.history()

    fun startScan() {
        if (job?.isActive == true) return
        _state.update { it.copy(scanning = true, progress = Progress(0, 0, null), failures = emptyList()) }
        job = viewModelScope.launch {
            try {
                val res = withContext(Dispatchers.Default) { engine.scanAll(onProgress = { p -> _state.update { s -> s.copy(progress = p) } }) }
                withContext(Dispatchers.IO) { store.save(res, if (_state.value.pro) 30 else 1) }
                _state.update { it.copy(results = res, lastScanMillis = System.currentTimeMillis(), failures = engine.failures.toList()) }
            } finally { _state.update { it.copy(scanning = false, progress = null) } }
        }
    }

    /** Drops apps the user has uninstalled (e.g. through the Fix list) from the shown results. */
    fun pruneUninstalled() {
        val pm = getApplication<Application>().packageManager
        val gone = _state.value.results.filter { r -> r.facts.packageName != getApplication<Application>().packageName && try { pm.getPackageInfo(r.facts.packageName, 0); false } catch (_: Exception) { true } }.map { it.facts.packageName }.toSet()
        if (gone.isNotEmpty()) _state.update { it.copy(results = it.results.filterNot { r -> r.facts.packageName in gone }) }
    }
    fun cancelScan() { job?.cancel() }
    fun setTheme(t: ThemeMode) { prefs.edit().putString("theme", t.name).apply(); _state.update { it.copy(theme = t) } }
    fun setPro(v: Boolean) { _state.update { it.copy(pro = v) } }
    fun deleteAllData() { cancelScan(); viewModelScope.launch(Dispatchers.IO) { store.clearAll() }; _state.update { it.copy(results = emptyList(), lastScanMillis = null) } }
}
