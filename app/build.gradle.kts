import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
}

// Published saint places (decision 6). Override at build time with -PplacesUrl=... (e.g. a local test server).
val placesUrl: String = (findProperty("placesUrl") as String?)
    ?: "https://raw.githubusercontent.com/Ancairon/orthodox_synaxarion/main/data/places.json"

// Repository the debug-only places editor opens pull requests on (docs/DESIGN.md, decision 41).
val placesRepo: String = (findProperty("placesRepo") as String?) ?: "Ancairon/orthodox_synaxarion"

// Repository whose GitHub releases the app checks for updates (decision 76).
val updateRepo: String = (findProperty("updateRepo") as String?) ?: "Ancairon/orthodox_synaxarion"

// Release CI passes the tag's X.Y.Z; versionCode follows from it so every release increases it.
val appVersionName: String = (findProperty("appVersionName") as String?) ?: "1.0.0"
val appVersionCode: Int = appVersionName.split('.').let { parts ->
    require(parts.size == 3 && parts.all { it.toIntOrNull() in 0..99 }) { "appVersionName must be X.Y.Z with parts 0–99: $appVersionName" }
    parts[0].toInt() * 10000 + parts[1].toInt() * 100 + parts[2].toInt()
}

// Release signing, from environment variables (CI) or local.properties; unsigned when absent.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun signingValue(env: String, local: String): String? = System.getenv(env) ?: localProperties.getProperty(local)
val releaseKeystore: String? = signingValue("SYNAXARION_KEYSTORE", "synaxarion.keystore")

android {
    namespace = "gr.orthodox.synaxarion"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "gr.orthodox.synaxarion"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "PLACES_URL", "\"$placesUrl\"")
        buildConfigField("String", "PLACES_REPO", "\"$placesRepo\"")
        buildConfigField("String", "UPDATE_REPO", "\"$updateRepo\"")
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = signingValue("SYNAXARION_KEYSTORE_PASSWORD", "synaxarion.keystorePassword")
                keyAlias = signingValue("SYNAXARION_KEY_ALIAS", "synaxarion.keyAlias")
                keyPassword = signingValue("SYNAXARION_KEY_PASSWORD", "synaxarion.keyPassword")
            }
        }
    }

    buildTypes {
        // Installs beside the GitHub release, so one phone can hold both (decision 77).
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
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
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.work)
    implementation(libs.androidx.hilt.navigation.compose)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.maplibre.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.androidx.room.testing)
}
