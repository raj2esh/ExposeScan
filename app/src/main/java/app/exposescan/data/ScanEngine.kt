package app.exposescan.data

import android.content.pm.PackageManager
import app.exposescan.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger

data class AppResult(
    val facts: AppFacts, val dexStatus: DexStatus, val dexIssues: List<String>, val classCount: Int,
    val hits: List<TrackerHit>, val score: Score, val scannedAtMillis: Long,
)

data class Progress(val done: Int, val total: Int, val current: String?)

/** Why a package produced no result (shown in diagnostics; the scan itself carries on). */
data class ScanFailure(val packageName: String, val reason: String)

/** Scans every visible package on a background dispatcher. One bad app never aborts the run: each app is isolated in its own try/catch. */
class ScanEngine(private val pm: PackageManager, private val db: TrackerDb, private val now: () -> Long = System::currentTimeMillis) {
    private val matcher = TrackerMatcher(db)

    /** Daemon worker threads: a call stuck in a binder transaction cannot be interrupted, so it is abandoned after the timeout instead of stalling the whole scan. */
    private val workers = java.util.concurrent.Executors.newCachedThreadPool { r -> Thread(r, "scan-worker").apply { isDaemon = true } }
    val failures = java.util.concurrent.CopyOnWriteArrayList<ScanFailure>()

    private fun scanBounded(name: String, perAppMillis: Long): AppResult? {
        val f = workers.submit<AppResult?> { scanOne(name, perAppMillis) }
        return try { f.get(perAppMillis + 10_000, java.util.concurrent.TimeUnit.MILLISECONDS) }
        catch (_: java.util.concurrent.TimeoutException) { f.cancel(true); failures += ScanFailure(name, "timed out (system or storage busy)"); null }
        catch (_: java.util.concurrent.ExecutionException) { failures += ScanFailure(name, "unexpected error"); null }
    }

    suspend fun scanAll(parallelism: Int = 3, perAppMillis: Long = 20_000, onProgress: (Progress) -> Unit = {}): List<AppResult> = coroutineScope {
        failures.clear()
        val names = withContext(Dispatchers.IO) { PackageAnalyzer.listPackageNames(pm) }
        val gate = Semaphore(parallelism); val done = AtomicInteger(0)
        names.map { name ->
            async(Dispatchers.IO) {
                gate.withPermit {
                    ensureActive()
                    val r = runInterruptible { scanBounded(name, perAppMillis) }
                    if (r == null && failures.none { it.packageName == name }) failures += ScanFailure(name, "could not be read (removed or hidden)")
                    onProgress(Progress(done.incrementAndGet(), names.size, name))
                    r
                }
            }
        }.awaitAll().filterNotNull()
    }

    fun scanOne(packageName: String, perAppMillis: Long = 20_000, cancelled: () -> Boolean = { false }): AppResult? = try {
        val read = PackageAnalyzer.read(pm, packageName)
        if (read == null) null else analyse(read, perAppMillis, cancelled)
    } catch (ce: CancellationException) { throw ce
    } catch (_: Throwable) { null } // isolation: a hostile or broken package must never crash the whole scan

    fun analyse(read: PackageRead, perAppMillis: Long, cancelled: () -> Boolean = { false }): AppResult {
        val deadline = System.nanoTime() + perAppMillis * 1_000_000
        val classes = LinkedHashSet<String>(); val issues = mutableListOf<String>(); var worst = DexStatus.COMPLETE; var any = false
        for (f in read.apkFiles) {
            val s = ApkScanner.scan(f, ApkScanner.Budget(deadlineNanos = deadline), cancelled)
            classes += s.classes; issues += s.issues.map { "${f.name}: $it" }
            if (s.status != ScanStatus.COMPLETE) worst = if (s.status == ScanStatus.UNREADABLE && !any) DexStatus.UNREADABLE else DexStatus.PARTIAL
            if (s.dexFilesRead > 0) any = true
        }
        if (read.apkFiles.isEmpty()) worst = DexStatus.UNREADABLE
        val hits = matcher.match(classes, read.facts.components.map { it.name }, read.metaKeys)
        return AppResult(read.facts, worst, issues, classes.size, hits, Rubric.score(read.facts, hits.map { it.tracker }), now())
    }
}
