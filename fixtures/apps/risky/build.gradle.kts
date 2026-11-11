plugins { id("com.android.application") }
android {
    namespace = "fx.risky"; compileSdk = 36
    defaultConfig { applicationId = "fx.risky"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {  }
