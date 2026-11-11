plugins { id("com.android.application") }
android {
    namespace = "fx.sdkmixpanel"; compileSdk = 36
    defaultConfig { applicationId = "fx.sdkmixpanel"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("com.mixpanel.android:mixpanel-android:8.12.0") }
