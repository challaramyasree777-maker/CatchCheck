plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.catchcheck"
    compileSdk {
        version = release(37)
    }

    // The MediaPipe .task model is mmap'd and must not be compressed inside the APK.
    // (In AGP 9 this block lives inside `android`, via CommonExtension.androidResources.)
    androidResources {
        noCompress += "task"
    }

    defaultConfig {
        applicationId = "com.example.catchcheck"
        minSdk = 28
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    // MediaPipe interactive segmentation (MagicTouch) — pinned stable version
    implementation(libs.mediapipe.tasks.vision)
    // OpenCV — ArUco marker detection + homography (mat calibration). Pinned.
    implementation(libs.opencv)
    // ZXing ("Zebra Crossing") — QR code generation and scanning. Apache-2.0.
    implementation(libs.zxing.core)
    testImplementation(libs.junit)
    // Real org.json implementation for JVM unit tests (Android stubs lack JSONObject.put)
    testImplementation(libs.json)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}