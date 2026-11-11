plugins { id("com.android.application") }
android {
    namespace = "fx.analytics"; compileSdk = 36
    defaultConfig { applicationId = "fx.analytics"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("com.google.firebase:firebase-analytics:24.0.0") }
