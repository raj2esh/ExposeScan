package app.exposescan.domain

/** Limits that bound the work done for one (possibly hostile) DEX file. */
data class DexLimits(
    val maxDexBytes: Int = 64 * 1024 * 1024,
    val maxClasses: Int = 250_000,
    val maxStringBytes: Int = 2048,
)

class DexFormatException(message: String) : Exception(message)

/**
 * Minimal read-only DEX parser that returns the *defined* class names only (class_defs -> type_ids -> string_ids).
 * It never executes or loads code. Every offset is bounds-checked with Long arithmetic, and all loops are bounded by [DexLimits],
 * so malformed or malicious files fail with [DexFormatException] instead of crashing or stalling.
 * Format reference: https://source.android.com/docs/core/runtime/dex-format (public specification).
 */
object DexClassReader {
    private const val HEADER_SIZE = 0x70
    private const val ENDIAN_CONSTANT = 0x12345678

    /** In-memory variant (used by tests and tools). Same code path as the streaming reader. */
    fun readClassNames(dex: ByteArray, limits: DexLimits = DexLimits(), shouldStop: () -> Boolean = { false }): List<String> =
        readClassNames(java.io.ByteArrayInputStream(dex), limits, shouldStop)

    /**
     * Streaming variant: reads the header and the index tables (string_ids, type_ids, class_defs) into memory, then walks forward through the
     * stream and picks up only the string_data items that name classes, in file-offset order. Memory is O(index tables), never O(dex size),
     * and parsing stops as soon as the last needed string is read. At most [DexLimits.maxDexBytes] bytes are ever consumed (zip-bomb guard).
     * Returns names like `com.example.Foo$Bar`; [shouldStop] is polled so callers can enforce a time budget.
     */
    fun readClassNames(raw: java.io.InputStream, limits: DexLimits = DexLimits(), shouldStop: () -> Boolean = { false }): List<String> {
        // Unbuffered ZipFile streams cost a native call per single-byte read (profiled on-device: minutes for large apps), so always buffer.
        val input = if (raw is java.io.BufferedInputStream || raw is java.io.ByteArrayInputStream) raw else java.io.BufferedInputStream(raw, 64 * 1024)
        val head = readFully(input, HEADER_SIZE, "header")
        if (!(head[0] == 'd'.code.toByte() && head[1] == 'e'.code.toByte() && head[2] == 'x'.code.toByte() && head[3] == '\n'.code.toByte())) throw DexFormatException("bad magic")
        if (u32(head, 0x24) != HEADER_SIZE.toLong()) throw DexFormatException("unexpected header size")
        if (u32(head, 0x28).toInt() != ENDIAN_CONSTANT) throw DexFormatException("unsupported endianness")
        val fileSize = u32(head, 0x20)
        if (fileSize > limits.maxDexBytes) throw DexFormatException("dex larger than limit")
        val stringIdsSize = u32(head, 0x38); val stringIdsOff = u32(head, 0x3C)
        val typeIdsSize = u32(head, 0x40); val typeIdsOff = u32(head, 0x44)
        val classDefsSize = u32(head, 0x60); val classDefsOff = u32(head, 0x64)
        if (classDefsSize > limits.maxClasses) throw DexFormatException("too many class definitions ($classDefsSize)")
        if (stringIdsSize > limits.maxClasses * 8L || typeIdsSize > limits.maxClasses * 8L) throw DexFormatException("table too large")
        // The three tables we need must lie inside one contiguous index region directly after the header.
        val tablesEnd = maxOf(stringIdsOff + stringIdsSize * 4, typeIdsOff + typeIdsSize * 4, classDefsOff + classDefsSize * 32)
        if (minOf(stringIdsOff, typeIdsOff, classDefsOff) < HEADER_SIZE || tablesEnd > limits.maxDexBytes || (fileSize in 1 until tablesEnd)) throw DexFormatException("index tables out of bounds")
        val region = readFully(input, (tablesEnd - HEADER_SIZE).toInt(), "index tables")
        fun at(off: Long) = (off - HEADER_SIZE).toInt()

        val dataOffsets = LongArray(classDefsSize.toInt())
        for (i in 0 until classDefsSize.toInt()) {
            if ((i and 0x3FF) == 0 && shouldStop()) throw DexFormatException("time budget exceeded")
            val classIdx = u32(region, at(classDefsOff) + i * 32)
            if (classIdx >= typeIdsSize) throw DexFormatException("class_idx out of range")
            val stringIdx = u32(region, at(typeIdsOff) + (classIdx * 4).toInt())
            if (stringIdx >= stringIdsSize) throw DexFormatException("type string index out of range")
            dataOffsets[i] = u32(region, at(stringIdsOff) + (stringIdx * 4).toInt())
        }
        // Visit needed strings in ascending offset order so a single forward pass over the stream suffices.
        val order = dataOffsets.indices.sortedBy { dataOffsets[it] }
        val names = arrayOfNulls<String>(dataOffsets.size)
        var pos = tablesEnd; var lastOff = -1L; var lastName: String? = null
        for ((n, idx) in order.withIndex()) {
            if ((n and 0x3FF) == 0 && shouldStop()) throw DexFormatException("time budget exceeded")
            val off = dataOffsets[idx]
            if (off == lastOff) { names[idx] = lastName; continue }
            if (off < pos) throw DexFormatException("string offset points into already-consumed data")
            if (off >= limits.maxDexBytes || (fileSize > 0 && off >= fileSize)) throw DexFormatException("string offset out of range")
            pos += skipFully(input, off - pos, shouldStop)
            val counted = CountingMutf8(input, limits.maxStringBytes)
            val str = counted.read(); pos += counted.consumed
            names[idx] = str; lastOff = off; lastName = str
        }
        val out = ArrayList<String>(names.size)
        for (d in names) {
            if (d == null || d.length < 3 || d[0] != 'L' || d.last() != ';') continue // not a plain class descriptor
            out += d.substring(1, d.length - 1).replace('/', '.')
        }
        return out
    }

    private fun readFully(input: java.io.InputStream, n: Int, what: String): ByteArray {
        val b = ByteArray(n); var got = 0
        while (got < n) { val r = input.read(b, got, n - got); if (r < 0) throw DexFormatException("truncated $what"); got += r }
        return b
    }

    private fun skipFully(input: java.io.InputStream, n: Long, shouldStop: () -> Boolean): Long {
        var left = n; val buf = ByteArray(64 * 1024); var chunks = 0
        while (left > 0) {
            if ((++chunks and 0x3F) == 0 && shouldStop()) throw DexFormatException("time budget exceeded")
            val r = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt()); if (r < 0) throw DexFormatException("truncated before string data")
            left -= r
        }
        return n
    }

    /** Reads one string_data_item (uleb128 length + MUTF-8 bytes + NUL) from a stream, counting consumed bytes. */
    private class CountingMutf8(val input: java.io.InputStream, val maxBytes: Int) {
        var consumed = 0L
        private fun next(): Int { val c = input.read(); if (c < 0) throw DexFormatException("unterminated string"); consumed++; return c }
        fun read(): String {
            var shift = 0; var len = 0L
            while (true) { val x = next(); len = len or ((x and 0x7F).toLong() shl shift); shift += 7; if (x and 0x80 == 0) break; if (shift > 28) throw DexFormatException("bad uleb128") }
            if (len > maxBytes) throw DexFormatException("string too long")
            val sb = StringBuilder(len.toInt()); var n = 0
            while (true) {
                val c = next(); if (c == 0) break
                if (++n > maxBytes) throw DexFormatException("string too long")
                when {
                    c < 0x80 -> sb.append(c.toChar())
                    c and 0xE0 == 0xC0 -> sb.append((((c and 0x1F) shl 6) or (next() and 0x3F)).toChar())
                    c and 0xF0 == 0xE0 -> { val b1 = next(); val b2 = next(); sb.append((((c and 0x0F) shl 12) or ((b1 and 0x3F) shl 6) or (b2 and 0x3F)).toChar()) }
                    else -> throw DexFormatException("invalid MUTF-8 lead byte")
                }
            }
            return sb.toString()
        }
    }

    private fun u32(b: ByteArray, off: Int): Long {
        if (off < 0 || off + 4 > b.size) throw DexFormatException("read past end of file")
        return (b[off].toLong() and 0xFF) or ((b[off + 1].toLong() and 0xFF) shl 8) or ((b[off + 2].toLong() and 0xFF) shl 16) or ((b[off + 3].toLong() and 0xFF) shl 24)
    }
}
