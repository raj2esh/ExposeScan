plugins { id("com.android.application"); id("org.jetbrains.kotlin.plugin.compose") }

android {
    namespace = "app.exposescan"; compileSdk = 37
    defaultConfig {
        applicationId = "app.exposescan"; minSdk = 26; targetSdk = 36; versionCode = 1; versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    flavorDimensions += "edition"
    productFlavors {
        create("standard") { dimension = "edition"; buildConfigField("boolean", "ALL_UNLOCKED", "false") }
        // Everything unlocked, no paywall: for testing and for showing the whole app before billing exists.
        create("open") { dimension = "edition"; applicationIdSuffix = ".open"; versionNameSuffix = "-open"; buildConfigField("boolean", "ALL_UNLOCKED", "true") }
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug"; versionNameSuffix = "-debug" }
        release { isMinifyEnabled = true; isShrinkResources = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro") }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures { compose = true; buildConfig = true }
    sourceSets["test"].resources.srcDir("../fixtures/rea")      // REA evidence = oracle
    sourceSets["test"].resources.srcDir("../fixtures/rea-expected")
    sourceSets["test"].resources.srcDir("src/main/assets")      // trackers.json
    sourceSets["androidTest"].assets.srcDir("../fixtures/rea-expected")
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2026.09.00"); implementation(bom); androidTestImplementation(bom)
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui"); implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3"); implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0"); implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.core:core-ktx:1.19.1"); implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("androidx.datastore:datastore-preferences:1.3.0")
    testImplementation("junit:junit:4.13.2"); testImplementation("org.json:json:20260814")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0"); androidTestImplementation("androidx.test:rules:1.7.0"); androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0"); androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
