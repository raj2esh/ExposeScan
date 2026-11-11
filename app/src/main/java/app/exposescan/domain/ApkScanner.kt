package app.exposescan.domain

import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

enum class ScanStatus { COMPLETE, PARTIAL, UNREADABLE }

data class ApkClassScan(
    val classes: Set<String>,
    val dexFilesRead: Int,
    val status: ScanStatus,
    /** Human-readable reasons the result may be incomplete (shown on the limitations screen / diagnostics). */
    val issues: List<String>,
)

/** Reads class names from the classes*.dex files of an APK (read-only ZIP access, never executes anything). */
object ApkScanner {
    private val DEX_NAME = Regex("^classes\\d*\\.dex$")

    data class Budget(
        val deadlineNanos: Long = System.nanoTime() + 20_000_000_000L,
        val maxEntries: Int = 20_000,
        val maxDexFiles: Int = 64,
        val maxTotalDexBytes: Long = 192L * 1024 * 1024,
        val dex: DexLimits = DexLimits(),
    )

    fun scan(apk: File, budget: Budget = Budget(), cancelled: () -> Boolean = { false }): ApkClassScan {
        val issues = mutableListOf<String>()
        val classes = LinkedHashSet<String>()
        var dexRead = 0
        try {
            ZipFile(apk).use { zip ->
                val names = ArrayList<String>()
                val en = zip.entries(); var seen = 0
                while (en.hasMoreElements()) {
                    if (++seen > budget.maxEntries) { issues += "archive has more than ${budget.maxEntries} entries; stopped listing"; break }
                    val e = en.nextElement()
                    if (!e.isDirectory && DEX_NAME.matches(e.name)) names += e.name
                }
                if (names.isEmpty()) issues += "no classes*.dex found (resource-only app, or code outside the base APK)"
                var total = 0L
                for (name in names.sorted().take(budget.maxDexFiles)) {
                    if (cancelled()) { issues += "cancelled"; break }
                    if (System.nanoTime() > budget.deadlineNanos) { issues += "time budget reached before $name"; break }
                    val e = zip.getEntry(name)
                    if (e.size > budget.dex.maxDexBytes) { issues += "$name skipped: ${e.size} bytes exceeds limit"; continue }
                    total += e.size.coerceAtLeast(0)
                    if (total > budget.maxTotalDexBytes) { issues += "total dex budget exceeded at $name"; break }
                    try {
                        zip.getInputStream(e).use { ins -> classes += DexClassReader.readClassNames(ins, budget.dex) { cancelled() || System.nanoTime() > budget.deadlineNanos } }
                        dexRead++
                    } catch (ex: DexFormatException) { issues += "$name unreadable: ${ex.message}" }
                }
                if (names.size > budget.maxDexFiles) issues += "only the first ${budget.maxDexFiles} dex files were read"
            }
        } catch (ex: IOException) {
            return ApkClassScan(emptySet(), 0, ScanStatus.UNREADABLE, issues + "cannot read archive: ${ex.javaClass.simpleName}")
        } catch (ex: RuntimeException) { // ZipException subclasses, SecurityException, malformed entries
            return ApkClassScan(emptySet(), 0, ScanStatus.UNREADABLE, issues + "cannot read archive: ${ex.javaClass.simpleName}")
        } catch (oom: OutOfMemoryError) {
            return ApkClassScan(classes, dexRead, ScanStatus.PARTIAL, issues + "ran out of memory; result is incomplete")
        }
        val onlyBenign = issues.all { it.startsWith("no classes") }
        return ApkClassScan(classes, dexRead, if (issues.isEmpty() || onlyBenign) ScanStatus.COMPLETE else if (dexRead == 0) ScanStatus.UNREADABLE else ScanStatus.PARTIAL, issues)
    }
}
