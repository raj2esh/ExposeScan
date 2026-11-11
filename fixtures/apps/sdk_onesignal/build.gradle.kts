plugins { id("com.android.application") }
android {
    namespace = "fx.sdkonesignal"; compileSdk = 36
    defaultConfig { applicationId = "fx.sdkonesignal"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("com.onesignal:OneSignal:5.11.0") }
