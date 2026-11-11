plugins { id("com.android.application") }
android {
    namespace = "fx.sdksentry"; compileSdk = 36
    defaultConfig { applicationId = "fx.sdksentry"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("io.sentry:sentry-android:8.63.0") }
