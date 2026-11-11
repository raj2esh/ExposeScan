package app.exposescan

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.exposescan.data.PackageAnalyzer
import app.exposescan.data.ScanEngine
import app.exposescan.domain.TrackerDb
import kotlinx.coroutines.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Device oracle: the fixture APKs (fixtures/apk, built by me) must be installed first (scripts/install-fixtures.sh).
 * Expected values come from REA Evidence (fixtures/rea-expected, produced by tools/signature-pipeline/expected.mjs), not from this app's code.
 */
@RunWith(AndroidJUnit4::class)
class AnalyzerOracleTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val target: Context = inst.targetContext
    private val modules = listOf("clean", "clean2", "risky", "analytics", "ads", "sdk_crashlytics", "sdk_sentry", "sdk_mixpanel", "sdk_amplitude", "sdk_appsflyer", "sdk_adjust", "sdk_facebook", "sdk_onesignal", "sdk_applovin", "sdk_unityads", "sdk_stripe")
    private fun expected(m: String) = JSONObject(inst.context.assets.open("$m.expected.json").bufferedReader().readText())
    private val db by lazy { TrackerDb.parse(target.assets.open("trackers.json").bufferedReader().readText()) }

    @Test fun factsAndTrackersMatchReaForEveryInstalledFixture() {
        val pm = target.packageManager; val engine = ScanEngine(pm, db)
        for (m in modules) {
            val e = expected(m); val pkg = e.getString("packageName")
            val read = PackageAnalyzer.read(pm, pkg)
            assertNotNull("$pkg not installed: run scripts/install-fixtures.sh", read)
            val f = read!!.facts
            assertEquals("$m minSdk", e.getInt("minSdk"), f.minSdk); assertEquals("$m targetSdk", e.getInt("targetSdk"), f.targetSdk)
            assertEquals("$m debuggable", e.getBoolean("debuggable"), f.debuggable); assertEquals("$m allowBackup", e.getBoolean("allowBackup"), f.allowBackup)
            assertEquals("$m cleartext", e.getBoolean("cleartextAllowed"), f.cleartextAllowed)
            val perms = e.getJSONArray("permissions"); val want = (0 until perms.length()).map { perms.getString(it) }.toSet()
            // Oracle finding: the OS adds permissions the manifest does not literally contain when it merges implied ones (e.g. FINE location implies COARSE).
            // The device view may therefore be a superset, but only by this known implied set; nothing REA lists may be missing.
            val implied = setOf("android.permission.ACCESS_COARSE_LOCATION", "android.permission.READ_EXTERNAL_STORAGE")
            assertTrue("$m permissions missing on device: ${want - f.permissions}", f.permissions.containsAll(want))
            assertTrue("$m unexpected extra permissions: ${f.permissions - want}", implied.containsAll(f.permissions - want))
            val cs = e.getJSONArray("components")
            val wantC = (0 until cs.length()).map { val c = cs.getJSONObject(it); listOf(c.getString("kind"), c.getString("name"), c.getBoolean("exported"), if (c.isNull("permission")) null else c.getString("permission"), c.getBoolean("isLauncher")) }.toSet()
            val gotC = f.components.map { listOf(it.kind, it.name, it.exported, it.permission, it.isLauncher) }.toSet()
            assertEquals("$m components", wantC, gotC)
            val r = engine.analyse(read, 60_000)
            val tids = e.getJSONArray("trackerIds"); val wantT = (0 until tids.length()).map { tids.getString(it) }
            assertEquals("$m trackers (dex status ${r.dexStatus} ${r.dexIssues})", wantT, r.hits.map { it.tracker.id })
        }
    }

    @Test fun scanAllInstalledAppsCompletesWithinBudgetWithoutCrashing() = runBlocking {
        val engine = ScanEngine(target.packageManager, db); val t0 = System.nanoTime(); var last = 0
        val prog = java.io.File(target.cacheDir, "prog.txt").also { it.delete() }
        val res = engine.scanAll(onProgress = { last = it.done; prog.appendText("${it.done}/${it.total} ${it.current} t=${(System.nanoTime() - t0) / 1_000_000}\n") })
        val ms = (System.nanoTime() - t0) / 1_000_000
        android.util.Log.i("PERF", "failures=${engine.failures}")
        java.io.File(target.cacheDir, "scanall.txt").writeText("scanned=${res.size} visible=${PackageAnalyzer.listPackageNames(target.packageManager).size} timeMs=$ms failures=${engine.failures}")
        println("PERF scanned=${res.size} visible=${PackageAnalyzer.listPackageNames(target.packageManager).size} timeMs=$ms")
        assertTrue("expected a realistic number of apps, got ${res.size}", res.size >= 20)
        assertTrue("scan took ${ms}ms", ms < 180_000)
        assertTrue(res.all { it.score.total in 0..100 })
    }

    @Test fun cancellationStopsScanQuickly() = runBlocking {
        val engine = ScanEngine(target.packageManager, db)
        val job = CoroutineScope(Dispatchers.Default).launch { engine.scanAll() }
        delay(300); val t0 = System.nanoTime(); job.cancel(); job.join()
        assertTrue("cancel took ${(System.nanoTime() - t0) / 1_000_000}ms", (System.nanoTime() - t0) / 1_000_000 < 5_000)
    }
}
