package app.exposescan.domain

import org.junit.Assert.*
import org.junit.Test

class DexClassReaderTest {
    @Test fun readsHandMadeDex() {
        val names = listOf("com.example.Main", "com.example.Main\$Inner", "a.b.C", "Zed")
        assertEquals(names.sorted(), DexClassReader.readClassNames(TestDex.build(names)).sorted())
    }
    @Test fun nonAsciiNamesDecode() = assertEquals(listOf("com.ex.Ünï中"), DexClassReader.readClassNames(TestDex.build(listOf("com.ex.Ünï中"))))
    @Test fun emptyDex() = assertEquals(emptyList<String>(), DexClassReader.readClassNames(TestDex.build(emptyList())))
    @Test fun ignoresNonClassStrings() = assertEquals(listOf("x.Y"), DexClassReader.readClassNames(TestDex.build(listOf("x.Y"), listOf("hello", "Lnot/a/class"))))

    private fun fails(b: ByteArray, limits: DexLimits = DexLimits()) { try { DexClassReader.readClassNames(b, limits); fail("expected DexFormatException") } catch (_: DexFormatException) {} }
    @Test fun rejectsTruncated() = fails(ByteArray(10))
    @Test fun rejectsBadMagic() { val d = TestDex.build(listOf("a.B")); d[0] = 'x'.code.toByte(); fails(d) }
    @Test fun rejectsTruncatedBody() { val d = TestDex.build(listOf("a.B", "c.D")); fails(d.copyOf(d.size - 10)) }
    @Test fun rejectsHugeClassCount() { val d = TestDex.build(listOf("a.B")); d[0x60] = 0xFF.toByte(); d[0x61] = 0xFF.toByte(); d[0x62] = 0xFF.toByte(); d[0x63] = 0x7F; fails(d) }
    @Test fun rejectsOffsetPastEnd() { val d = TestDex.build(listOf("a.B")); d[0x65] = 0x7F; fails(d) }
    @Test fun rejectsOversizedDex() = fails(TestDex.build(listOf("a.B")), DexLimits(maxDexBytes = 100))
    @Test fun rejectsStringLongerThanLimit() = fails(TestDex.build(listOf("a." + "x".repeat(5000))), DexLimits(maxStringBytes = 100))
    @Test fun timeBudgetStopsParsing() {
        val d = TestDex.build((0 until 5000).map { "p.C$it" })
        try { DexClassReader.readClassNames(d, DexLimits()) { true }; fail() } catch (_: DexFormatException) {}
    }
    @Test fun randomGarbageNeverCrashes() {
        val rnd = java.util.Random(42)
        repeat(300) {
            val d = TestDex.build(listOf("a.B", "c.D", "e.F")).also { b -> repeat(1 + rnd.nextInt(6)) { b[rnd.nextInt(b.size)] = rnd.nextInt(256).toByte() } }
            try { DexClassReader.readClassNames(d) } catch (_: DexFormatException) {} // any other exception type would fail the test
        }
    }
}
