plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// GitHub Actions supplies these automatically, so versions and the update source
// follow whatever repository the code lives in. No hard-coded usernames.
val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "0").toInt()
val githubRepo = System.getenv("GITHUB_REPOSITORY")
    ?: (project.findProperty("capkarr.repo") as String?)
    ?: "OWNER/CapKarr"
val keystorePath: String? = System.getenv("CAPKARR_KEYSTORE_PATH")

android {
    namespace = "com.capkarr.filemanager"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.capkarr.filemanager"
        minSdk = 26
        targetSdk = 34
        versionCode = buildNumber + 1
        versionName = "1.0.$buildNumber"
        buildConfigField("String", "GITHUB_REPO", "\"$githubRepo\"")
        buildConfigField("int", "BUILD_NUMBER", "$buildNumber")
    }

    signingConfigs {
        create("release") {
            if (keystorePath != null) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("CAPKARR_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("CAPKARR_KEY_ALIAS") ?: "capkarr"
                keyPassword = System.getenv("CAPKARR_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (keystorePath != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        // Keep CI releases flowing; run `gradle lint` yourself for the full report.
        checkReleaseBuilds = false
        abortOnError = false
    }
    buildFeatures {
        compose = true
        aidl = true
        buildConfig = true
    }
}

dependencies {
    val shizukuVersion = "13.1.5"
    implementation("dev.rikka.shizuku:api:$shizukuVersion")
    implementation("dev.rikka.shizuku:provider:$shizukuVersion")

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
