plugins { id("com.android.application") }
android {
    namespace = "fx.sdkfacebook"; compileSdk = 36
    defaultConfig { applicationId = "fx.sdkfacebook"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("com.facebook.android:facebook-core:19.0.1") }
