plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.ayach.rafiq"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ayach.rafiq"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "0.2.0"
        // Filament ships native code; phones are arm (keeps the APK small)
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // Test builds share one committed dev key so each new APK installs over the previous one.
    // Not used for Play releases (those get a private upload key).
    signingConfigs {
        getByName("debug") {
            storeFile = file("dev-signing.jks")
            storePassword = "rafiqdev"
            keyAlias = "rafiqdev"
            keyPassword = "rafiqdev"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures { compose = true; buildConfig = true }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.05.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // 3D world. 4.18.0 is the newest SceneView that builds on AGP 8 / compileSdk 36 (see decisions-log)
    implementation("io.github.sceneview:sceneview:4.18.0")
}
