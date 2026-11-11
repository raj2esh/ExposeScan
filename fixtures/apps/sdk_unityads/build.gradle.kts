plugins { id("com.android.application") }
android {
    namespace = "fx.sdkunityads"; compileSdk = 36
    defaultConfig { applicationId = "fx.sdkunityads"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("com.unity3d.ads:unity-ads:4.21.0") }
