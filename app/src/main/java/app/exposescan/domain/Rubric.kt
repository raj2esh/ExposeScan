package app.exposescan.domain

enum class RiskLevel { LOW, MODERATE, HIGH, VERY_HIGH }

data class ScoreItem(val label: String, val points: Int, val detail: String)
data class Score(val total: Int, val level: RiskLevel, val items: List<ScoreItem>)

/**
 * Transparent 0-100 exposure rubric (shown in-app, documented in docs/scoring.md). Higher = more exposure. It measures what an app *declares or contains*,
 * not what it does. Every rule has a cap so no single category can drown out the rest.
 */
object Rubric {
    const val VERSION = 1
    const val CAP_DANGEROUS = 30; const val CAP_SPECIAL = 18; const val CAP_POWERFUL = 24; const val CAP_TRACKERS = 20; const val CAP_EXPORTED = 10
    private val AD_LIKE = setOf("ads", "attribution")

    /** Components exposed to other apps without a guarding permission, excluding the launcher entry (that exposure is expected). */
    fun unguardedExported(f: AppFacts) = f.components.filter { it.exported && it.permission == null && !it.isLauncher }

    fun score(f: AppFacts, trackers: List<Tracker>): Score {
        val items = mutableListOf<ScoreItem>()
        fun add(label: String, pts: Int, detail: String) { if (pts > 0) items += ScoreItem(label, pts, detail) }
        val kinds = f.permissions.map { it to Permissions.info(it).kind }
        val sens = kinds.count { it.second == PermKind.DANGEROUS_SENSITIVE }; val dang = kinds.count { it.second == PermKind.DANGEROUS }
        add("Sensitive permissions", minOf(sens * 5 + dang * 2, CAP_DANGEROUS), "$sens sensitive + $dang other runtime permissions declared (5 and 2 points each, max $CAP_DANGEROUS)")
        val special = kinds.count { it.second == PermKind.SPECIAL_ACCESS }
        add("Special access", minOf(special * 6, CAP_SPECIAL), "$special special-access permissions (6 points each, max $CAP_SPECIAL)")
        var power = 0; val powerNames = mutableListOf<String>()
        fun powerful(perm: String, pts: Int, nm: String) { if (f.components.any { it.permission == "android.permission.$perm" }) { power += pts; powerNames += nm } }
        powerful("BIND_ACCESSIBILITY_SERVICE", 12, "accessibility service"); powerful("BIND_NOTIFICATION_LISTENER_SERVICE", 8, "notification listener")
        powerful("BIND_DEVICE_ADMIN", 10, "device admin"); powerful("BIND_VPN_SERVICE", 6, "VPN service"); powerful("BIND_INPUT_METHOD", 8, "keyboard")
        add("Powerful services", minOf(power, CAP_POWERFUL), "Declares: ${powerNames.joinToString()} (max $CAP_POWERFUL)")
        val tp = trackers.fold(0) { a, t -> a + if (t.category in AD_LIKE) 5 else 4 }
        add("Trackers / SDKs", minOf(tp, CAP_TRACKERS), "${trackers.size} tracker SDK(s) found: ${trackers.joinToString { it.name }} (4 points each, 5 for ads/attribution, max $CAP_TRACKERS)")
        val ex = unguardedExported(f)
        add("Exposed components", minOf(ex.fold(0) { a, c -> a + if (c.kind == "provider") 3 else 1 }, CAP_EXPORTED), "${ex.size} component(s) reachable by other apps without a permission (1 point each, 3 for content providers, max $CAP_EXPORTED)")
        if (f.debuggable) add("Debuggable", 10, "Built as debuggable, which weakens isolation")
        if (f.cleartextAllowed && f.targetSdk >= 28) add("Cleartext traffic", 3, "Explicitly allows unencrypted (http) traffic")
        if (f.allowBackup && !f.isSystem) add("Backup allowed", 1, "App data may be included in backups")
        add("Old target SDK", when { f.targetSdk in 1..27 -> 8; f.targetSdk in 28..29 -> 4; else -> 0 }, "Targets Android API ${f.targetSdk}, so newer privacy protections do not apply to it")
        if (f.installer == Installer.SIDELOADED_OR_UNKNOWN && !f.isSystem) add("Unknown source", 3, "Not installed from a known app store")
        val total = minOf(100, items.sumOf { it.points })
        return Score(total, level(total), items)
    }

    fun level(total: Int) = when { total < 20 -> RiskLevel.LOW; total < 40 -> RiskLevel.MODERATE; total < 60 -> RiskLevel.HIGH; else -> RiskLevel.VERY_HIGH }
}
