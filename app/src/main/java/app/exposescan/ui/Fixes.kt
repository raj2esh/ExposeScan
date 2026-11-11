package app.exposescan.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import app.exposescan.data.AppResult
import app.exposescan.domain.*

/** A suggested step. ExposeScan never changes anything itself: each action only opens the matching Android settings page, where the user decides. */
data class FixAction(val title: String, val why: String, val intent: () -> Intent)

object Fixes {
    private fun pkgUri(p: String) = Uri.parse("package:$p")
    private fun appInfo(p: String) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri(p))

    fun actionsFor(r: AppResult): List<FixAction> {
        val f = r.facts; val p = f.packageName; val perms = f.permissions
        val out = mutableListOf<FixAction>()
        val runtime = perms.count { Permissions.info(it).kind.let { k -> k == PermKind.DANGEROUS || k == PermKind.DANGEROUS_SENSITIVE } }
        if (runtime > 0) out += FixAction("Review permissions ($runtime runtime permissions declared)", "Open this app's settings, then Permissions, and switch off anything it does not need. Choose \"Allow only while using the app\" for location.") { appInfo(p) }
        if ("android.permission.SYSTEM_ALERT_WINDOW" in perms) out += FixAction("Overlay (draw over other apps)", "Turn this off unless the app clearly needs it, for example a chat bubble or screen recorder.") { Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkgUri(p)) }
        if ("android.permission.PACKAGE_USAGE_STATS" in perms) out += FixAction("Usage access", "Lets the app see which apps you use. Remove it if it is not a screen-time or similar tool.") { Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS) }
        if ("android.permission.REQUEST_INSTALL_PACKAGES" in perms) out += FixAction("Install unknown apps", "Turn this off so the app cannot install other apps.") { Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, pkgUri(p)) }
        if ("android.permission.MANAGE_EXTERNAL_STORAGE" in perms) out += FixAction("All files access", "Turn this off unless the app is a file manager or backup tool.") { Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkgUri(p)) }
        fun has(x: String) = f.components.any { it.permission == "android.permission.$x" }
        if (has("BIND_ACCESSIBILITY_SERVICE")) out += FixAction("Accessibility service", "If this app is listed as On, switch it off unless you set it up on purpose.") { Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS) }
        if (has("BIND_NOTIFICATION_LISTENER_SERVICE")) out += FixAction("Notification access", "If this app is allowed to read notifications and you do not need that, switch it off.") { Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS") }
        if (has("BIND_DEVICE_ADMIN")) out += FixAction("Device admin apps", "If this app is an active device admin, deactivate it here before uninstalling.") { Intent("android.settings.SECURITY_SETTINGS") }
        if (f.installer == Installer.SIDELOADED_OR_UNKNOWN && !f.isSystem) out += FixAction("Unknown source", "This app was not installed from a known app store. Consider reinstalling it from Google Play, or remove it if you do not recognise it.") { appInfo(p) }
        if (r.hits.isNotEmpty()) out += FixAction("Trackers (${r.hits.joinToString { it.tracker.name }})", "Trackers cannot be removed from inside an app. Options: limit permissions, reset your advertising ID (Settings > Google > Ads), use the app's own privacy settings, or choose a different app.") { appInfo(p) }
        if (f.debuggable) out += FixAction("Debuggable build", "This is a developer build. If you did not install it for development, replace it with the store version.") { appInfo(p) }
        if (!f.isSystem) out += FixAction("Remove the app", "Android will ask you to confirm. System apps cannot be removed from here.") { uninstallIntent(p) }
        return out
    }

    fun uninstallIntent(pkg: String) = Intent(Intent.ACTION_DELETE, pkgUri(pkg)).putExtra(Intent.EXTRA_RETURN_RESULT, true)
    fun permissionsIntent(pkg: String) = appInfo(pkg)

    /** Opens the action; if this phone has no such settings page, falls back to the app's own settings page. */
    fun launch(ctx: Context, a: FixAction, pkg: String) {
        try { ctx.startActivity(a.intent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: Exception) { try { ctx.startActivity(appInfo(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {} }
    }
}
