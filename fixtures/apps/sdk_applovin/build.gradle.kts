plugins { id("com.android.application") }
android {
    namespace = "fx.sdkapplovin"; compileSdk = 36
    defaultConfig { applicationId = "fx.sdkapplovin"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("com.applovin:applovin-sdk:13.7.0") }
