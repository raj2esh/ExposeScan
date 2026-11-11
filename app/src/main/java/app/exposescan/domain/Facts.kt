package app.exposescan.domain

/** One declared manifest component. Built either from PackageManager (device) or from REA Evidence (test oracle); both must agree. */
data class ComponentFact(
    val kind: String,            // activity | service | receiver | provider
    val name: String,
    val exported: Boolean,
    val permission: String?,     // guarding permission, if any
    val authorities: String? = null,
    val isLauncher: Boolean = false,
)

/** Everything the rubric needs, independent of Android classes so it can be unit-tested and compared to the REA oracle. */
data class AppFacts(
    val packageName: String,
    val label: String,
    val versionName: String?,
    val versionCode: Long,
    val isSystem: Boolean,
    val installer: Installer,
    val minSdk: Int,
    val targetSdk: Int,
    val debuggable: Boolean,
    val allowBackup: Boolean,
    val cleartextAllowed: Boolean,
    val permissions: Set<String>,
    val components: List<ComponentFact>,
    val signerSha256: List<String> = emptyList(),
    val signerCount: Int = 0,
)

enum class Installer { PLAY_STORE, OTHER_STORE, SIDELOADED_OR_UNKNOWN, SYSTEM }

enum class DexStatus { COMPLETE, PARTIAL, UNREADABLE, NOT_SCANNED }
