plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    id("com.google.dagger.hilt.android")
    kotlin("kapt")
    kotlin("plugin.serialization") version "2.0.0"
}

android {
    namespace = "ru.nyxsed.thetome"
    compileSdk = 36

    defaultConfig {
        applicationId = "ru.nyxsed.thetome"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Server of the online mode, can be changed in the app. Override: -PthetomeServerUrl=https://...
    val serverUrl = providers.gradleProperty("thetomeServerUrl").orNull

    buildTypes {
        debug {
            // 10.0.2.2 is the development PC as seen from the emulator
            buildConfigField("String", "DEFAULT_SERVER_URL", "\"${serverUrl ?: "http://10.0.2.2:8080"}\"")
        }
        release {
            buildConfigField("String", "DEFAULT_SERVER_URL", "\"${serverUrl.orEmpty()}\"")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    androidResources {
        // Only the app's own languages; library translations (Compose, Material, ...) are dropped.
        localeFilters += listOf("en", "ru")
    }
    bundle {
        language {
            // Online role cards send strings in both languages, so all of them must be in the bundle.
            enableSplit = false
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    // The release APK is named after the app: TheTome.apk instead of app-release.apk
    applicationVariants.matching { it.buildType.name == "release" }.all {
        outputs.all {
            (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName = "TheTome.apk"
        }
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.core)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    // Navigation Compose
    implementation("androidx.navigation:navigation-compose:2.7.0")

    // Hilt
    implementation("com.google.dagger:hilt-android:2.57.2")
    kapt("com.google.dagger:hilt-compiler:2.57.2")
    implementation("androidx.hilt:hilt-navigation-compose:1.1.0")

    // Data store
    implementation("androidx.datastore:datastore-preferences:1.1.0")

    // Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // Online mode: REST and WebSocket in one library. 4.x is built with an older Kotlin than ours
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")

    // QR codes (zxing core only: QRCodeWriter is used directly in GenerateQrUseCase)
    implementation("com.google.zxing:core:3.5.2")

}