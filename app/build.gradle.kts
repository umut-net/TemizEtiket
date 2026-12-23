import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.temizetiket.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.temizetiket.app"
        minSdk = 26            // ML Kit GenAI Prompt API için en az API 26 gerekir
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }
    }
    buildFeatures { compose = true }
    // Büyük model dosyalarının sıkıştırılıp APK'yı şişirmemesi için (model APK'ya gömülmüyor, ama asset JSON'u sıkıştırılabilir)
    androidResources { noCompress += listOf("litertlm") }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    // --- Compose / AndroidX
    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    // --- Cihaz içi görü (Play Services üzerinden, kamera izni gerektirmez)
    implementation("com.google.mlkit:text-recognition:16.0.1")                    // OCR (Latin: Türkçe karakterler dahil)
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")    // Barkod tarayıcı (UI'ı Google sağlar)

    // --- Cihaz içi yapay zeka
    implementation("com.google.mlkit:genai-prompt:1.0.0")                          // Gemini Nano (AICore), API 26+
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.20.0")  // Gemma (LiteRT-LM); D8/R8 sürümü settings.gradle.kts içinde güncellendi.

    testImplementation("junit:junit:4.13.2")
}
