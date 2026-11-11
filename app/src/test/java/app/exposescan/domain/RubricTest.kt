package app.exposescan.domain

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class RubricTest {
    private fun expected(module: String): AppFacts {
        val o = JSONObject(String(javaClass.classLoader!!.getResourceAsStream("$module.expected.json")!!.readBytes()))
        val cs = o.getJSONArray("components"); val ps = o.getJSONArray("permissions")
        return AppFacts(o.getString("packageName"), module, "1.0", 1, false, Installer.PLAY_STORE, o.getInt("minSdk"), o.getInt("targetSdk"),
            o.getBoolean("debuggable"), o.getBoolean("allowBackup"), o.getBoolean("cleartextAllowed"),
            (0 until ps.length()).map { ps.getString(it) }.toSet(),
            (0 until cs.length()).map { val c = cs.getJSONObject(it); ComponentFact(c.getString("kind"), c.getString("name"), c.getBoolean("exported"), if (c.isNull("permission")) null else c.getString("permission"), null, c.getBoolean("isLauncher")) })
    }
    /** The fixture APKs are *debug* builds, so REA correctly reports debuggable=true for them; rules that need a neutral baseline switch it off explicitly. */
    private fun neutral(module: String) = expected(module).copy(debuggable = false)
    private val db = TrackerDb.parse(String(javaClass.classLoader!!.getResourceAsStream("trackers.json")!!.readBytes()))
    private fun tr(vararg ids: String) = ids.map { id -> db.trackers.first { it.id == id } }

    @Test fun cleanAppScoresZero() { val s = Rubric.score(neutral("clean"), emptyList()); assertEquals(0, s.total); assertEquals(RiskLevel.LOW, s.level); assertTrue(s.items.isEmpty()) }

    @Test fun riskyFixtureScoreMatchesHandComputation() {
        val s = Rubric.score(expected("risky"), emptyList())
        val by = s.items.associate { it.label to it.points }
        assertEquals(25, by["Sensitive permissions"]); assertEquals(18, by["Special access"]); assertEquals(24, by["Powerful services"]) // 12+8+10 capped at 24
        assertEquals(5, by["Exposed components"]); assertEquals(10, by["Debuggable"]); assertEquals(3, by["Cleartext traffic"]); assertEquals(1, by["Backup allowed"])
        assertEquals(86, s.total); assertEquals(RiskLevel.VERY_HIGH, s.level)
    }

    @Test fun debugFixtureIsReportedDebuggable() = assertEquals(10, Rubric.score(expected("clean"), emptyList()).total)

    @Test fun launcherActivityIsNotCountedAsExposed() = assertTrue(Rubric.unguardedExported(expected("clean")).isEmpty())

    @Test fun trackersAddPointsAndAdsCountMore() {
        val f = neutral("clean")
        assertEquals(4, Rubric.score(f, tr("firebase-analytics")).total); assertEquals(5, Rubric.score(f, tr("google-admob")).total)
        assertEquals(20, Rubric.score(f, tr("google-admob", "applovin", "unity-ads", "adjust", "appsflyer", "sentry", "mixpanel")).total) // capped
    }

    @Test fun totalNeverExceeds100AndLevelsAreOrdered() {
        val worst = expected("risky").copy(targetSdk = 20, installer = Installer.SIDELOADED_OR_UNKNOWN)
        val s = Rubric.score(worst, db.trackers); assertEquals(100, s.total)
        assertEquals(listOf(RiskLevel.LOW, RiskLevel.LOW, RiskLevel.MODERATE, RiskLevel.HIGH, RiskLevel.VERY_HIGH), listOf(0, 19, 20, 40, 60).map { Rubric.level(it) }.let { listOf(it[0], it[1], it[2], it[3], it[4]) })
    }

    @Test fun oldTargetSdkAndSideloadAndSystemRules() {
        val base = neutral("clean").copy(allowBackup = false)
        assertEquals(8, Rubric.score(base.copy(targetSdk = 26), emptyList()).total); assertEquals(4, Rubric.score(base.copy(targetSdk = 29), emptyList()).total)
        assertEquals(3, Rubric.score(base.copy(installer = Installer.SIDELOADED_OR_UNKNOWN), emptyList()).total)
        assertEquals(0, Rubric.score(base.copy(installer = Installer.SIDELOADED_OR_UNKNOWN, isSystem = true), emptyList()).total)
    }

    @Test fun permissionCatalogueSanity() {
        assertEquals(PermKind.SPECIAL_ACCESS, Permissions.info("android.permission.SYSTEM_ALERT_WINDOW").kind)
        assertEquals(PermKind.NORMAL_OR_OTHER, Permissions.info("com.vendor.CUSTOM").kind)
        assertTrue(Permissions.table.values.none { Regex("\\b(virus|malware|protected)\\b", RegexOption.IGNORE_CASE).containsMatchIn(it.plain) })
    }
}
