package app.exposescan.domain

import org.json.JSONObject

data class Tracker(
    val id: String, val name: String, val vendor: String, val category: String,
    val prefixes: List<String>, val components: List<String>, val metaKeys: List<String>,
    val confidence: String, val sourceEvidenceIds: List<String>, val sdkVersionsSeen: List<String>,
)

data class TrackerDb(val dataVersion: Int, val trackers: List<Tracker>) {
    companion object {
        fun parse(json: String): TrackerDb {
            val o = JSONObject(json)
            require(o.getInt("schemaVersion") == 1) { "unsupported trackers.json schema" }
            val arr = o.getJSONArray("trackers")
            fun list(a: org.json.JSONArray) = List(a.length()) { a.getString(it) }
            return TrackerDb(o.getInt("dataVersion"), List(arr.length()) { i ->
                val t = arr.getJSONObject(i)
                Tracker(t.getString("id"), t.getString("name"), t.getString("vendor"), t.getString("category"),
                    list(t.getJSONArray("prefixes")), list(t.getJSONArray("components")), list(t.getJSONArray("metaKeys")),
                    t.getString("confidence"), list(t.getJSONArray("sourceEvidenceIds")), list(t.getJSONArray("sdkVersionsSeen")))
            })
        }
    }
}

enum class Confidence { HIGH, MEDIUM, LOW }

data class TrackerHit(
    val tracker: Tracker, val classHits: Int, val sampleClasses: List<String>, val componentHits: List<String>, val metaHits: List<String>,
    /** How sure we are that this SDK is *present* (not that it is active): class evidence is strongest. */
    val confidence: Confidence,
)

/**
 * Matches an app's observed class names / component names / manifest meta-data keys against the tracker database.
 * Rule (identical to tools/signature-pipeline/lib.mjs): a class matches prefix p iff class == p, or class starts with p followed by '.' or '$'.
 */
class TrackerMatcher(db: TrackerDb) {
    private val byPrefix = HashMap<String, MutableList<Tracker>>()
    private val byComponent = HashMap<String, MutableList<Tracker>>()
    private val byMeta = HashMap<String, MutableList<Tracker>>()
    init {
        for (t in db.trackers) {
            t.prefixes.forEach { byPrefix.getOrPut(it) { mutableListOf() } += t }
            t.components.forEach { byComponent.getOrPut(it) { mutableListOf() } += t }
            t.metaKeys.forEach { byMeta.getOrPut(it) { mutableListOf() } += t }
        }
    }

    fun match(classes: Collection<String>, components: Collection<String>, metaKeys: Collection<String>, classesComplete: Boolean = true): List<TrackerHit> {
        val classHits = HashMap<String, MutableList<String>>(); val classCount = HashMap<String, Int>()
        for (c in classes) {
            for (t in lookupPrefixes(c)) {
                classCount[t.id] = (classCount[t.id] ?: 0) + 1
                val l = classHits.getOrPut(t.id) { mutableListOf() }; if (l.size < 5) l += c
            }
        }
        val comp = HashMap<String, MutableList<String>>(); val meta = HashMap<String, MutableList<String>>()
        for (c in components) byComponent[c]?.forEach { comp.getOrPut(it.id) { mutableListOf() } += c }
        for (k in metaKeys) byMeta[k]?.forEach { meta.getOrPut(it.id) { mutableListOf() } += k }
        val ids = (classCount.keys + comp.keys + meta.keys).toSortedSet()
        val all = byPrefix.values.flatten() + byComponent.values.flatten() + byMeta.values.flatten()
        return ids.map { id ->
            val t = all.first { it.id == id }
            val n = classCount[id] ?: 0; val manifestSignals = (comp[id]?.size ?: 0) + (meta[id]?.size ?: 0)
            val conf = when {
                n >= 3 && manifestSignals > 0 -> Confidence.HIGH
                n >= 3 -> if (t.confidence == "high") Confidence.HIGH else Confidence.MEDIUM
                n > 0 || manifestSignals > 1 -> Confidence.MEDIUM
                else -> Confidence.LOW // a single manifest-only signal
            }
            TrackerHit(t, n, classHits[id].orEmpty(), comp[id].orEmpty(), meta[id].orEmpty(), conf)
        }
    }

    /** Trackers whose prefix equals the class name or one of its enclosing packages / outer classes. */
    private fun lookupPrefixes(cls: String): Set<Tracker> {
        var found: MutableSet<Tracker>? = null
        fun add(p: String) { byPrefix[p]?.let { (found ?: HashSet<Tracker>().also { s -> found = s }).addAll(it) } }
        add(cls)
        for (i in cls.indices) if (cls[i] == '.' || cls[i] == '$') add(cls.substring(0, i))
        return found ?: emptySet()
    }
}
