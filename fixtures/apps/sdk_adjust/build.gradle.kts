plugins { id("com.android.application") }
android {
    namespace = "fx.sdkadjust"; compileSdk = 36
    defaultConfig { applicationId = "fx.sdkadjust"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("com.adjust.sdk:adjust-android:5.8.1") }
