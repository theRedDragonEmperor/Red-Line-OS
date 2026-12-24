import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
}

// Safely read optional API keys from git-ignored local.properties (zero hardcoded secrets)
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun localKey(name: String): String =
    (localProps.getProperty(name) ?: "").replace("\"", "")

android {
    namespace = "com.redline.os"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.redline.os"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-alpha"

        vectorDrawables { useSupportLibrary = true }

        buildConfigField("String", "GEOAPIFY_API_KEY", "\"${localKey("GEOAPIFY_API_KEY")}\"")
        buildConfigField("String", "TOMTOM_API_KEY", "\"${localKey("TOMTOM_API_KEY")}\"")
        buildConfigField("String", "MAPTILER_API_KEY", "\"${localKey("MAPTILER_API_KEY")}\"")
        buildConfigField("String", "FEEDBACK_ENDPOINT_URL", "\"${localKey("FEEDBACK_ENDPOINT_URL")}\"")
        buildConfigField("String", "GITHUB_FEEDBACK_TOKEN", "\"${localKey("GITHUB_FEEDBACK_TOKEN")}\"")
        buildConfigField("String", "GOOGLE_PLACES_API_KEY", "\"${localKey("GOOGLE_PLACES_API_KEY")}\"")
        buildConfigField("String", "MAPPLS_API_KEY", "\"${localKey("MAPPLS_API_KEY")}\"")

        // Bake deterministic Git commit identity into BuildConfig for accurate update checks
        val envSha = System.getenv("BUILD_GIT_SHA") ?: System.getenv("GITHUB_SHA")
        val gitSha = envSha?.trim()?.takeIf { it.matches(Regex("[0-9a-fA-F]{7,40}")) }
            ?: providers.exec {
                commandLine("git", "rev-parse", "HEAD")
                isIgnoreExitValue = true
            }.standardOutput.asText.map { it.trim() }.orNull
                ?.takeIf { it.matches(Regex("[0-9a-fA-F]{7,40}")) }
            ?: ""
        val gitCommitTimeMs = providers.exec {
            commandLine("git", "log", "-1", "--format=%ct")
            isIgnoreExitValue = true
        }.standardOutput.asText.map { it.trim().toLongOrNull()?.times(1000L) ?: 0L }.orNull ?: 0L
        buildConfigField("String", "BUILD_GIT_SHA", "\"$gitSha\"")
        buildConfigField("long", "BUILD_COMMIT_TIME_MS", "${gitCommitTimeMs}L")
    }

    signingConfigs {
        getByName("debug") {
            val ciKeystore = rootProject.file("ci-debug.keystore")
            if (ciKeystore.exists()) {
                storeFile = ciKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ""
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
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

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)

    implementation(libs.maplibre.android)
    implementation(libs.play.services.location)
    implementation(libs.coil.compose)
    implementation(libs.androidx.palette)

    testImplementation("junit:junit:4.13.2")
}
