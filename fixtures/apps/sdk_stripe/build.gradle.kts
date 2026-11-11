plugins { id("com.android.application") }
android {
    namespace = "fx.sdkstripe"; compileSdk = 36
    defaultConfig { applicationId = "fx.sdkstripe"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("com.stripe:stripe-android:23.26.0") }
