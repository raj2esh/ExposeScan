plugins { id("com.android.application") }
android {
    namespace = "fx.sdkcrashlytics"; compileSdk = 36
    defaultConfig { applicationId = "fx.sdkcrashlytics"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("com.google.firebase:firebase-crashlytics:21.0.1") }
