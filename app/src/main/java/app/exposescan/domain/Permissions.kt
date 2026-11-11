package app.exposescan.domain

enum class PermKind { DANGEROUS_SENSITIVE, DANGEROUS, SPECIAL_ACCESS, POWERFUL_SERVICE, NORMAL_OR_OTHER }

data class PermInfo(val kind: PermKind, val group: String, val plain: String)

/**
 * Hand-written catalogue (public Android documentation, no third-party data). Wording is "can" / "declares": a declared permission is not proof of use.
 * Unlisted permissions are treated as NORMAL_OR_OTHER and shown with their raw name.
 */
object Permissions {
    private val s = PermKind.DANGEROUS_SENSITIVE; private val d = PermKind.DANGEROUS; private val sp = PermKind.SPECIAL_ACCESS; private val ps = PermKind.POWERFUL_SERVICE
    private const val A = "android.permission."
    val table: Map<String, PermInfo> = buildMap {
        fun p(n: String, k: PermKind, g: String, t: String) { put(if (n.contains('.')) n else A + n, PermInfo(k, g, t)) }
        p("READ_SMS", s, "SMS", "Can read your text messages."); p("RECEIVE_SMS", s, "SMS", "Can receive and read incoming text messages."); p("SEND_SMS", s, "SMS", "Can send text messages (which may cost money).")
        p("RECEIVE_MMS", s, "SMS", "Can receive picture messages."); p("RECEIVE_WAP_PUSH", s, "SMS", "Can receive WAP push messages.")
        p("READ_CALL_LOG", s, "Phone", "Can read your call history."); p("WRITE_CALL_LOG", s, "Phone", "Can change your call history."); p("PROCESS_OUTGOING_CALLS", s, "Phone", "Can see numbers you dial.")
        p("READ_CONTACTS", s, "Contacts", "Can read your contacts."); p("WRITE_CONTACTS", d, "Contacts", "Can change your contacts."); p("GET_ACCOUNTS", d, "Contacts", "Can see the accounts on this device.")
        p("RECORD_AUDIO", s, "Microphone", "Can record audio through the microphone."); p("CAMERA", s, "Camera", "Can take pictures and record video.")
        p("ACCESS_FINE_LOCATION", s, "Location", "Can find your precise location."); p("ACCESS_COARSE_LOCATION", d, "Location", "Can find your approximate location.")
        p("ACCESS_BACKGROUND_LOCATION", s, "Location", "Can find your location even when the app is not open.")
        p("READ_PHONE_STATE", d, "Phone", "Can read phone status and identity information."); p("READ_PHONE_NUMBERS", d, "Phone", "Can read this phone's number."); p("CALL_PHONE", d, "Phone", "Can place phone calls without opening the dialer.")
        p("ANSWER_PHONE_CALLS", d, "Phone", "Can answer incoming calls."); p("USE_SIP", d, "Phone", "Can make internet calls."); p("ADD_VOICEMAIL", d, "Phone", "Can add voicemail.")
        p("READ_CALENDAR", d, "Calendar", "Can read your calendar."); p("WRITE_CALENDAR", d, "Calendar", "Can change your calendar.")
        p("BODY_SENSORS", s, "Sensors", "Can read body sensors such as heart rate."); p("BODY_SENSORS_BACKGROUND", s, "Sensors", "Can read body sensors in the background."); p("ACTIVITY_RECOGNITION", d, "Sensors", "Can detect physical activity such as walking.")
        p("READ_EXTERNAL_STORAGE", d, "Files", "Can read files on shared storage."); p("WRITE_EXTERNAL_STORAGE", d, "Files", "Can write files to shared storage.")
        p("READ_MEDIA_IMAGES", d, "Files", "Can read your photos."); p("READ_MEDIA_VIDEO", d, "Files", "Can read your videos."); p("READ_MEDIA_AUDIO", d, "Files", "Can read your audio files."); p("READ_MEDIA_VISUAL_USER_SELECTED", d, "Files", "Can read photos and videos you pick.")
        p("ACCESS_MEDIA_LOCATION", d, "Files", "Can read the location stored inside your photos.")
        p("BLUETOOTH_CONNECT", d, "Nearby", "Can connect to paired Bluetooth devices."); p("BLUETOOTH_SCAN", d, "Nearby", "Can scan for nearby Bluetooth devices."); p("BLUETOOTH_ADVERTISE", d, "Nearby", "Can make this phone visible over Bluetooth.")
        p("NEARBY_WIFI_DEVICES", d, "Nearby", "Can find and connect to nearby Wi-Fi devices."); p("UWB_RANGING", d, "Nearby", "Can measure distance to nearby ultra-wideband devices.")
        p("POST_NOTIFICATIONS", d, "Notifications", "Can show notifications."); p("READ_VOICEMAIL", d, "Phone", "Can read voicemail.")
        p("SYSTEM_ALERT_WINDOW", sp, "Special access", "Can draw on top of other apps (overlay).")
        p("PACKAGE_USAGE_STATS", sp, "Special access", "Can see which apps you use and for how long.")
        p("REQUEST_INSTALL_PACKAGES", sp, "Special access", "Can ask to install other apps (install unknown apps).")
        p("MANAGE_EXTERNAL_STORAGE", sp, "Special access", "Can access all files on the device.")
        p("QUERY_ALL_PACKAGES", sp, "Special access", "Can see the full list of apps installed on this device.")
        p("WRITE_SETTINGS", sp, "Special access", "Can change system settings."); p("SCHEDULE_EXACT_ALARM", sp, "Special access", "Can schedule exact alarms.")
        p("USE_FULL_SCREEN_INTENT", sp, "Special access", "Can take over the full screen with a notification.")
        p("ACCESS_NOTIFICATION_POLICY", sp, "Special access", "Can change Do Not Disturb settings.")
        p("BIND_ACCESSIBILITY_SERVICE", ps, "Powerful service", "Declares an accessibility service. If you enable it, it can read what is on screen and perform actions for you.")
        p("BIND_NOTIFICATION_LISTENER_SERVICE", ps, "Powerful service", "Declares a notification listener. If you enable it, it can read your notifications.")
        p("BIND_DEVICE_ADMIN", ps, "Powerful service", "Declares a device-admin component. If you enable it, it can lock the screen or wipe the device.")
        p("BIND_VPN_SERVICE", ps, "Powerful service", "Declares a VPN service. If you enable it, it can see your network traffic.")
        p("BIND_INPUT_METHOD", ps, "Powerful service", "Declares a keyboard. If you enable it, it can see what you type.")
    }
    fun info(permission: String): PermInfo = table[permission] ?: PermInfo(PermKind.NORMAL_OR_OTHER, "Other", "Declares ${permission.substringAfterLast('.')}.")
}
