import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use(::load)
}
val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use(::load)
}
val yandexOAuthClientId = (
    project.findProperty("tagforge.yandexOAuthClientId") as? String
        ?: localProps.getProperty("tagforge.yandexOAuthClientId")
        ?: ""
    ).trim().replace("\"", "\\\"")

android {
    namespace = "com.tagforge.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.tagforge.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0.0"

        buildConfigField("String", "YANDEX_OAUTH_CLIENT_ID", "\"$yandexOAuthClientId\"")
        manifestPlaceholders["YANDEX_CLIENT_ID"] = yandexOAuthClientId.ifBlank { "tagforge-unconfigured" }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            val storeFilePath = keystoreProps.getProperty("storeFile")?.trim().orEmpty()
            if (storeFilePath.isNotEmpty()) {
                storeFile = rootProject.file(storeFilePath)
                storePassword = keystoreProps.getProperty("storePassword")?.trim().orEmpty()
                keyAlias = keystoreProps.getProperty("keyAlias")?.trim().orEmpty()
                keyPassword = keystoreProps.getProperty("keyPassword")?.trim().orEmpty()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            val releaseConfig = signingConfigs.getByName("release")
            if (releaseConfig.storeFile?.exists() == true) {
                signingConfig = releaseConfig
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Apple Liquid Glass GPU backdrop blur & refraction (Android 12+ with graceful fallback)
    implementation(libs.haze.core)
    implementation(libs.haze.blur)
    implementation(libs.haze.blur.materials)
    implementation(libs.haze.glass)

    // Room database (Scan history, Encrypted Wi-Fi vault, Automation scenarios)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Coroutines & Serialization
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    // BiometricPrompt for Keystore-encrypted Wi-Fi vault
    implementation(libs.androidx.biometric)

    // CameraX + ML Kit Barcode Scanning for Android "Share Wi-Fi" QR import
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode.scanning)

    // Jetpack Glance Home Screen Widget (Phase 2+ foundation)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    // Native Yandex ID AuthSDK (Apache 2.0) — picks up logged-in Yandex accounts on device for Smart Home
    implementation(libs.yandex.authsdk)

    // Unit tests
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
