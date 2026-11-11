package app.exposescan.data

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import app.exposescan.domain.AppFacts
import app.exposescan.domain.ComponentFact
import app.exposescan.domain.Installer
import java.io.File
import java.security.MessageDigest

/** Everything read from the installed-package record plus the metadata keys and APK paths needed for the DEX scan. Nothing is executed. */
data class PackageRead(val facts: AppFacts, val metaKeys: Set<String>, val apkFiles: List<File>)

object PackageAnalyzer {
    private val OTHER_STORES = setOf(
        "com.sec.android.app.samsungapps", "com.amazon.venezia", "com.huawei.appmarket", "com.xiaomi.mipicks", "com.xiaomi.market", "org.fdroid.fdroid",
        "com.heytap.market", "com.oppo.market", "com.vivo.appstore", "com.bbk.appstore", "com.aurora.store", "com.google.android.packageinstaller.noop",
    )

    private fun flags(): Int {
        var f = PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS or PackageManager.GET_META_DATA or PackageManager.MATCH_DISABLED_COMPONENTS
        f = f or if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        return f
    }

    /** Names of all installed packages visible to this app. Uses a flag-less query so the binder transaction stays small. */
    fun listPackageNames(pm: PackageManager): List<String> =
        (if (Build.VERSION.SDK_INT >= 33) pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0)) else @Suppress("DEPRECATION") pm.getInstalledPackages(0))
            .map { it.packageName }.sorted()

    /** One package at a time (avoids TransactionTooLargeException from huge bulk queries). Returns null if the package vanished or cannot be read. */
    fun read(pm: PackageManager, packageName: String): PackageRead? {
        val pi: PackageInfo = try {
            if (Build.VERSION.SDK_INT >= 33) pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags().toLong()))
            else @Suppress("DEPRECATION") pm.getPackageInfo(packageName, flags())
        } catch (_: PackageManager.NameNotFoundException) { return null } catch (_: RuntimeException) { return null } // incl. DeadObject / TransactionTooLarge
        val ai = pi.applicationInfo ?: return null
        val launchers = launcherActivities(pm, packageName)
        val comps = ArrayList<ComponentFact>()
        val meta = HashSet<String>().also { s -> ai.metaData?.keySet()?.let(s::addAll) }
        pi.activities?.forEach { comps += ComponentFact("activity", it.name, it.exported, it.permission, null, it.name in launchers); it.metaData?.keySet()?.let(meta::addAll) }
        pi.services?.forEach { comps += ComponentFact("service", it.name, it.exported, it.permission); it.metaData?.keySet()?.let(meta::addAll) }
        pi.receivers?.forEach { comps += ComponentFact("receiver", it.name, it.exported, it.permission); it.metaData?.keySet()?.let(meta::addAll) }
        pi.providers?.forEach { comps += ComponentFact("provider", it.name, it.exported, if (it.readPermission != null && it.writePermission != null) it.readPermission else null, it.authority); it.metaData?.keySet()?.let(meta::addAll) }
        val system = ai.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        val (sha, count) = signers(pi)
        val facts = AppFacts(
            packageName = packageName, label = try { pm.getApplicationLabel(ai).toString() } catch (_: RuntimeException) { packageName },
            versionName = pi.versionName, versionCode = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong(),
            isSystem = system, installer = installer(pm, packageName, system),
            minSdk = if (Build.VERSION.SDK_INT >= 24) ai.minSdkVersion else 0, targetSdk = ai.targetSdkVersion,
            debuggable = ai.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
            allowBackup = ai.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0,
            cleartextAllowed = ai.flags and FLAG_USES_CLEARTEXT_TRAFFIC != 0,
            permissions = pi.requestedPermissions?.toSet().orEmpty(),
            components = comps.sortedWith(compareBy({ it.kind }, { it.name })),
            signerSha256 = sha, signerCount = count,
        )
        val files = buildList { ai.sourceDir?.let { add(File(it)) }; ai.splitSourceDirs?.forEach { add(File(it)) } }
        return PackageRead(facts, meta, files)
    }

    private const val FLAG_USES_CLEARTEXT_TRAFFIC = 1 shl 27 // ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC (same value on all supported API levels)

    private fun launcherActivities(pm: PackageManager, pkg: String): Set<String> = try {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg)
        val r = if (Build.VERSION.SDK_INT >= 33) pm.queryIntentActivities(i, PackageManager.ResolveInfoFlags.of(0)) else @Suppress("DEPRECATION") pm.queryIntentActivities(i, 0)
        r.mapNotNull { it.activityInfo?.name }.toSet()
    } catch (_: RuntimeException) { emptySet() }

    private fun signers(pi: PackageInfo): Pair<List<String>, Int> = try {
        val sigs = if (Build.VERSION.SDK_INT >= 28) {
            val si = pi.signingInfo
            if (si == null) emptyArray() else if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
        } else @Suppress("DEPRECATION") (pi.signatures ?: emptyArray())
        val md = MessageDigest.getInstance("SHA-256")
        sigs.map { s -> md.reset(); md.digest(s.toByteArray()).joinToString("") { "%02x".format(it) } }.distinct() to sigs.size
    } catch (_: Exception) { emptyList<String>() to 0 }

    private fun installer(pm: PackageManager, pkg: String, system: Boolean): Installer {
        val src = try {
            if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName else @Suppress("DEPRECATION") pm.getInstallerPackageName(pkg)
        } catch (_: Exception) { null }
        return when {
            src == "com.android.vending" -> Installer.PLAY_STORE
            src != null && src in OTHER_STORES -> Installer.OTHER_STORE
            system -> Installer.SYSTEM
            else -> Installer.SIDELOADED_OR_UNKNOWN
        }
    }
}
