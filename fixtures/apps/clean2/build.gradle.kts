plugins { id("com.android.application") }
android {
    namespace = "fx.clean2"; compileSdk = 36
    defaultConfig { applicationId = "fx.clean2"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0"; multiDexEnabled = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("androidx.appcompat:appcompat:1.7.1"); implementation("com.google.android.material:material:1.13.0"); implementation("com.squareup.okhttp3:okhttp:5.4.0"); implementation("com.google.code.gson:gson:2.14.0"); implementation("androidx.work:work-runtime:2.11.0"); implementation("androidx.room:room-runtime:2.8.4") }
