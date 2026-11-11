plugins { id("com.android.application") }
android {
    namespace = "fx.sdkappsflyer"; compileSdk = 36
    defaultConfig { applicationId = "fx.sdkappsflyer"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("com.appsflyer:af-android-sdk:7.0.4") }
