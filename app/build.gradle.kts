plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.oneftunnel.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.oneftunnel.app.reconstructed"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0-reconstruction"
    }

    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("com.google.android.material:material:1.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    // SSH engine: fork JSch yang dirawat (API identik dengan JSch yang dipakai APK asli).
    implementation("com.github.mwiede:jsch:0.2.21")
}
