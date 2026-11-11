package app.exposescan.data

import android.content.Context
import app.exposescan.domain.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Scan results kept on the device only (app-private files). Nothing here ever leaves the phone. */
class ResultStore(ctx: Context, private val db: TrackerDb) {
    private val dir = File(ctx.filesDir, "scans").apply { mkdirs() }
    private val byId = db.trackers.associateBy { it.id }

    data class Snapshot(val takenAtMillis: Long, val results: List<AppResult>)

    fun save(results: List<AppResult>, keep: Int) {
        val t = results.maxOfOrNull { it.scannedAtMillis } ?: System.currentTimeMillis()
        val tmp = File(dir, "scan-$t.json.tmp"); tmp.writeText(encode(results).toString())
        tmp.renameTo(File(dir, "scan-$t.json"))
        files().drop(keep.coerceAtLeast(1)).forEach { it.delete() }
    }

    private fun files() = (dir.listFiles { f -> f.name.startsWith("scan-") && f.name.endsWith(".json") } ?: emptyArray()).sortedByDescending { it.name.length * 1_000_000_000_000_000L + it.name.filter(Char::isDigit).toLong() }

    fun history(): List<Snapshot> = files().mapNotNull { f -> try { Snapshot(f.name.filter(Char::isDigit).toLong(), decode(JSONArray(f.readText()))) } catch (_: Exception) { null } }
    fun latest(): Snapshot? = history().firstOrNull()
    fun clearAll() = dir.listFiles()?.forEach { it.delete() }

    fun encode(rs: List<AppResult>): JSONArray = JSONArray().also { arr -> rs.forEach { r ->
        val f = r.facts
        arr.put(JSONObject().put("pkg", f.packageName).put("label", f.label).put("vn", f.versionName ?: JSONObject.NULL).put("vc", f.versionCode).put("sys", f.isSystem)
            .put("inst", f.installer.name).put("min", f.minSdk).put("tgt", f.targetSdk).put("dbg", f.debuggable).put("bak", f.allowBackup).put("clr", f.cleartextAllowed)
            .put("perms", JSONArray(f.permissions.sorted()))
            .put("comps", JSONArray().also { a -> f.components.forEach { c -> a.put(JSONObject().put("k", c.kind).put("n", c.name).put("e", c.exported).put("p", c.permission ?: JSONObject.NULL).put("a", c.authorities ?: JSONObject.NULL).put("l", c.isLauncher)) } })
            .put("sig", JSONArray(f.signerSha256)).put("sigN", f.signerCount)
            .put("dex", r.dexStatus.name).put("issues", JSONArray(r.dexIssues.take(10))).put("cls", r.classCount).put("at", r.scannedAtMillis)
            .put("hits", JSONArray().also { a -> r.hits.forEach { h -> a.put(JSONObject().put("id", h.tracker.id).put("n", h.classHits).put("s", JSONArray(h.sampleClasses)).put("c", JSONArray(h.componentHits)).put("m", JSONArray(h.metaHits)).put("conf", h.confidence.name)) } }))
    } }

    fun decode(arr: JSONArray): List<AppResult> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        fun strs(a: JSONArray) = List(a.length()) { a.getString(it) }
        val cs = o.getJSONArray("comps")
        val facts = AppFacts(o.getString("pkg"), o.getString("label"), o.optString("vn").ifEmpty { null }, o.getLong("vc"), o.getBoolean("sys"), Installer.valueOf(o.getString("inst")),
            o.getInt("min"), o.getInt("tgt"), o.getBoolean("dbg"), o.getBoolean("bak"), o.getBoolean("clr"), strs(o.getJSONArray("perms")).toSet(),
            List(cs.length()) { j -> val c = cs.getJSONObject(j); ComponentFact(c.getString("k"), c.getString("n"), c.getBoolean("e"), if (c.isNull("p")) null else c.getString("p"), if (c.isNull("a")) null else c.getString("a"), c.getBoolean("l")) },
            strs(o.getJSONArray("sig")), o.getInt("sigN"))
        val hits = o.getJSONArray("hits").let { a -> (0 until a.length()).mapNotNull { j ->
            val h = a.getJSONObject(j); val t = byId[h.getString("id")] ?: return@mapNotNull null // tracker removed from the database since the scan
            TrackerHit(t, h.getInt("n"), strs(h.getJSONArray("s")), strs(h.getJSONArray("c")), strs(h.getJSONArray("m")), Confidence.valueOf(h.getString("conf")))
        } }
        AppResult(facts, DexStatus.valueOf(o.getString("dex")), strs(o.getJSONArray("issues")), o.getInt("cls"), hits, Rubric.score(facts, hits.map { it.tracker }), o.getLong("at"))
    }
}
