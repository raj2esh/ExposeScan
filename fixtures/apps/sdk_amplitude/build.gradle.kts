plugins { id("com.android.application") }
android {
    namespace = "fx.sdkamplitude"; compileSdk = 36
    defaultConfig { applicationId = "fx.sdkamplitude"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("com.amplitude:analytics-android:1.37.1") }
