import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.chandra.clipflow"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.chandra.clipflow"
        minSdk = 29
        targetSdk = 37
        versionCode = 2
        versionName = "1.0.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Release signing. Secrets live in keystore.properties (git-ignored) or CI env vars, never in this file.
    // keystore.properties keys: storeFile, storePassword, keyAlias, keyPassword
    val keystoreProps = Properties().apply {
        val f = rootProject.file("keystore.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    fun secret(key: String, env: String): String? = keystoreProps.getProperty(key) ?: System.getenv(env)
    val releaseStoreFile = secret("storeFile", "CLIPFLOW_STORE_FILE")

    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile)
                storePassword = secret("storePassword", "CLIPFLOW_STORE_PASSWORD")
                keyAlias = secret("keyAlias", "CLIPFLOW_KEY_ALIAS")
                keyPassword = secret("keyPassword", "CLIPFLOW_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8 code shrinking + obfuscation + optimization. Rules: app/src/main/keepRules/rules.keep
            optimization {
                enable = true
            }
            // Native debug symbols for Play Console crash/ANR reports (silences the "no debug symbols" warning).
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
            // Unsigned release builds are allowed locally (for testing); Play uploads must be signed.
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    lint {
        abortOnError = true          // Fail the release build on lint errors (missing permissions, insecure APIs...)
        checkReleaseBuilds = true
        warningsAsErrors = false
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
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.concurrent.futures)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.media3.transformer)
    implementation(libs.androidx.media3.effect)
    implementation(libs.androidx.media3.common)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}