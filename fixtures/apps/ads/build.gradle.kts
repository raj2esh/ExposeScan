plugins { id("com.android.application") }
android {
    namespace = "fx.ads"; compileSdk = 36
    defaultConfig { applicationId = "fx.ads"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("com.google.android.gms:play-services-ads:25.5.0") }
