package app.exposescan.domain

import java.io.ByteArrayOutputStream

/** Hand-made DEX writer for tests: produces a structurally valid DEX (header, string_ids, type_ids, class_defs, string data) with the given class descriptors. */
object TestDex {
    fun build(classNames: List<String>, extraStrings: List<String> = emptyList()): ByteArray {
        val descs = classNames.map { "L" + it.replace('.', '/') + ";" }
        val strings = (descs + extraStrings).sorted().distinct()
        val typeStrings = descs.sorted()
        val headerSize = 0x70
        val stringIdsOff = headerSize; val typeIdsOff = stringIdsOff + strings.size * 4
        val classDefsOff = typeIdsOff + typeStrings.size * 4; val dataOff = classDefsOff + classNames.size * 32
        val data = ByteArrayOutputStream(); val offs = ArrayList<Int>()
        for (s in strings) { offs += dataOff + data.size(); uleb(data, s.length); data.write(mutf8(s)); data.write(0) }
        val out = ByteArrayOutputStream()
        fun w32(v: Int) { out.write(v and 0xFF); out.write((v shr 8) and 0xFF); out.write((v shr 16) and 0xFF); out.write((v shr 24) and 0xFF) }
        out.write("dex\n035\u0000".toByteArray(Charsets.ISO_8859_1))
        w32(0); repeat(5) { w32(0) } // checksum + signature(20 bytes = 5 ints)
        w32(dataOff + data.size()); w32(headerSize); w32(0x12345678); w32(0); w32(0); w32(0) // file_size, header_size, endian, link_size, link_off, map_off
        w32(strings.size); w32(stringIdsOff); w32(typeStrings.size); w32(typeIdsOff); w32(0); w32(0); w32(0); w32(0); w32(0); w32(0)
        w32(classNames.size); w32(classDefsOff); w32(data.size()); w32(dataOff)
        check(out.size() == headerSize) { "header ${out.size()}" }
        for (o in offs) w32(o)
        for (t in typeStrings) w32(strings.indexOf(t))
        for (c in classNames) { w32(typeStrings.indexOf("L" + c.replace('.', '/') + ";")); repeat(7) { w32(0) } }
        out.write(data.toByteArray())
        return out.toByteArray()
    }
    private fun uleb(o: ByteArrayOutputStream, v0: Int) { var v = v0; while (true) { val b = v and 0x7F; v = v ushr 7; if (v == 0) { o.write(b); return }; o.write(b or 0x80) } }
    private fun mutf8(s: String): ByteArray { val o = ByteArrayOutputStream(); for (ch in s) { val c = ch.code; when { c in 1..0x7F -> o.write(c); c < 0x800 -> { o.write(0xC0 or (c shr 6)); o.write(0x80 or (c and 0x3F)) } else -> { o.write(0xE0 or (c shr 12)); o.write(0x80 or ((c shr 6) and 0x3F)); o.write(0x80 or (c and 0x3F)) } } }; return o.toByteArray() }
}
