package app.exposescan.domain

import org.junit.Assert.*
import org.junit.Test

class TrackerMatcherTest {
    private fun t(id: String, vararg p: String, comps: List<String> = emptyList(), meta: List<String> = emptyList()) =
        Tracker(id, id, "v", "analytics", p.toList(), comps, meta, "high", listOf("ev_x"), listOf("1"))
    private fun m(vararg t: Tracker) = TrackerMatcher(TrackerDb(1, t.toList()))
    private fun ids(h: List<TrackerHit>) = h.map { it.tracker.id }

    @Test fun packageBoundaryOnly() {
        val mm = m(t("a", "com.foo.sdk"))
        assertEquals(listOf("a"), ids(mm.match(listOf("com.foo.sdk.Main"), emptyList(), emptyList())))
        assertEquals(emptyList<String>(), ids(mm.match(listOf("com.foo.sdkextra.Main", "com.foo.sd.X"), emptyList(), emptyList())))
    }
    @Test fun innerClassAndExactClassMatch() {
        val mm = m(t("a", "com.foo.Tracker"))
        assertEquals(listOf("a"), ids(mm.match(listOf("com.foo.Tracker", "com.foo.Tracker\$Inner"), emptyList(), emptyList())))
        assertTrue(mm.match(listOf("com.foo.TrackerImpl"), emptyList(), emptyList()).isEmpty())
    }
    @Test fun sharedPrefixCanBelongToTwoTrackers() {
        val mm = m(t("a", "x.y"), t("b", "x.y"))
        assertEquals(listOf("a", "b"), ids(mm.match(listOf("x.y.Z"), emptyList(), emptyList())))
    }
    @Test fun obfuscatedNamesDoNotMatchPrefixesButManifestStillCan() {
        val mm = m(t("a", "com.foo.sdk", comps = listOf("com.foo.sdk.Svc"), meta = listOf("com.foo.KEY")))
        assertTrue(mm.match(listOf("a.a.a", "b.b"), emptyList(), emptyList()).isEmpty())
        val h = mm.match(listOf("a.a.a"), listOf("com.foo.sdk.Svc"), listOf("com.foo.KEY"))
        assertEquals(listOf("a"), ids(h)); assertEquals(Confidence.MEDIUM, h[0].confidence) // no class evidence -> not HIGH
    }
    @Test fun singleManifestSignalIsLowConfidence() {
        val h = m(t("a", "com.foo.sdk", meta = listOf("com.foo.KEY"))).match(emptyList(), emptyList(), listOf("com.foo.KEY"))
        assertEquals(Confidence.LOW, h.single().confidence)
    }
    @Test fun classAndManifestSignalsGiveHigh() {
        val h = m(t("a", "p.q", comps = listOf("p.q.S"))).match(listOf("p.q.A", "p.q.B", "p.q.C"), listOf("p.q.S"), emptyList())
        assertEquals(Confidence.HIGH, h.single().confidence); assertEquals(3, h.single().classHits)
    }
    @Test fun multidexIsJustMoreClasses() {
        val mm = m(t("a", "p.q"))
        assertEquals(1, mm.match(listOf("z.Z") + (1..1000).map { "p.q.C$it" }, emptyList(), emptyList()).size)
    }
    @Test fun noInputsNoHits() = assertTrue(m(t("a", "p.q")).match(emptyList(), emptyList(), emptyList()).isEmpty())
    @Test fun parsesGeneratedJson() {
        val json = """{"schemaVersion":1,"dataVersion":3,"trackers":[{"id":"i","name":"N","vendor":"V","category":"ads","prefixes":["a.b"],"components":[],"metaKeys":[],"confidence":"high","sourceEvidenceIds":["ev_1"],"sdkVersionsSeen":["1.0"]}]}"""
        val db = TrackerDb.parse(json); assertEquals(3, db.dataVersion); assertEquals("i", db.trackers.single().id)
    }
    @Test fun rejectsUnknownSchema() { try { TrackerDb.parse("""{"schemaVersion":2,"dataVersion":1,"trackers":[]}"""); fail() } catch (_: IllegalArgumentException) {} }
}
