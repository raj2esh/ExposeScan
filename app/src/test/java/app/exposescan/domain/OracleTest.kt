package app.exposescan.domain

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Oracle: REA (JADX engine, run on the dev machine) produced class inventories / manifests for each fixture APK (fixtures/rea (json), with Evidence IDs).
 * The lightweight on-device logic must agree with that heavy trusted engine.
 */
class OracleTest {
    private fun res(name: String) = javaClass.classLoader!!.getResourceAsStream(name)!!.readBytes()
    private val fixtures = File(System.getProperty("user.dir"), "../fixtures/apk").canonicalFile.listFiles { f -> f.extension == "apk" }!!.sortedBy { it.name }

    private fun reaClasses(name: String): Set<String> {
        val m = JSONObject(String(res("$name.classes.json"))).getJSONObject("normalized_result").getJSONArray("matches")
        return (0 until m.length()).map { m.getString(it) }.toSet()
    }

    @Test fun fixturesPresent() = assertTrue("expected >=16 fixture apks, got ${fixtures.size}", fixtures.size >= 16)

    /** JADX strips '-' from simple names (legal in DEX, e.g. Kotlin facades `okio/-Base64`, `Foo-IA` markers) to a valid identifier, and puts default-package classes into `defpackage`; second finding of the first oracle run. */
    private fun jadxAlias(c0: String): String { val c = if ('.' in c0) c0 else "defpackage.$c0"; val i = c.lastIndexOf('.') + 1; return c.substring(0, i) + c.substring(i).replace("-", "") }
    private fun pkg(c: String) = c.substringBefore('$').substringBeforeLast('.', "")

    /**
     * Finding from the first oracle run: REA/JADX lists only the classes it "admits" (it folds nested and some synthetic classes), while the DEX
     * class_defs table is the complete list. So the correct agreement check is: (1) the reader misses NO class REA lists, and
     * (2) both see exactly the same set of packages, which is what prefix matching depends on. Extras are reported, not hidden.
     */
    @Test fun dexReaderAgreesWithReaClassInventory() {
        for (apk in fixtures) {
            val mine = ApkScanner.scan(apk)
            val rea = reaClasses(apk.nameWithoutExtension)
            assertEquals("${apk.name}: scan status ${mine.issues}", ScanStatus.COMPLETE, mine.status)
            val aliased = (mine.classes + mine.classes.map(::jadxAlias)).toSet() // raw names plus the JADX-renamed form (JADX keeps `package-info` but renames other dashed names)
            val reaReal = rea.filterNot { it.startsWith("defpackage.") && it !in aliased }.toSet() // third finding: JADX synthesizes default-package classes (`defpackage.R`, `defpackage.DropdownMenu`) that exist in no DEX
            val missing = reaReal - aliased
            assertTrue("${apk.name}: REA lists ${missing.size} classes the reader missed, e.g. ${missing.take(5)}", missing.isEmpty())
            val pr0Has = reaReal.any { it.startsWith("defpackage.") }
            val pm = aliased.map(::pkg).filter { it.isNotEmpty() && (it != "defpackage" || pr0Has) }.toSet(); val pr = reaReal.map(::pkg).toSet()
            assertEquals("${apk.name}: package sets differ (reader-only ${pm - pr}, REA-only ${pr - pm})", pr, pm)
            println("oracle ${apk.name}: reader=${mine.classes.size} rea=${rea.size} extra(nested/synthetic, same packages)=${mine.classes.size - rea.size}")
        }
    }

    private fun db() = TrackerDb.parse(String(res("trackers.json")))

    @Test fun trackerMatchesAgreeWithManifestOfSdkMapping() {
        val manifest = JSONObject(String(Files.readAllBytes(File(System.getProperty("user.dir"), "../fixtures/sdk-manifest.json").toPath())))
        val matcher = TrackerMatcher(db())
        val apps = manifest.getJSONArray("apps")
        for (i in 0 until apps.length()) {
            val a = apps.getJSONObject(i); val module = a.getString("module")
            val scan = ApkScanner.scan(File(fixtures.first().parentFile, "$module.apk"))
            val pkg = JSONObject(String(res("$module.package.json"))).getJSONObject("normalized_result")
            val items = pkg.getJSONObject("components").getJSONArray("items")
            val comps = (0 until items.length()).map { items.getJSONObject(it).getString("name") }
            val manifestText = pkg.getJSONObject("manifest").getString("text")
            val metas = Regex("<meta-data[^>]*?android:name=\"([^\"]+)\"").findAll(manifestText).map { it.groupValues[1] }.toSet()
            val got = matcher.match(scan.classes, comps, metas).map { it.tracker.id }
            val expected = if (a.optBoolean("clean")) emptyList() else listOf(a.getString("id"))
            assertEquals("$module", expected, got)
        }
    }
}
