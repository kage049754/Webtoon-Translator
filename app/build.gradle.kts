plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing material is supplied only through the CI environment.
// Never commit the keystore or any signing password to this repository.
val releaseSigningInputs = linkedMapOf(
    "IRISORA_RELEASE_KEYSTORE_PATH" to providers.environmentVariable("IRISORA_RELEASE_KEYSTORE_PATH").orNull,
    "IRISORA_RELEASE_STORE_PASSWORD" to providers.environmentVariable("IRISORA_RELEASE_STORE_PASSWORD").orNull,
    "IRISORA_RELEASE_KEY_ALIAS" to providers.environmentVariable("IRISORA_RELEASE_KEY_ALIAS").orNull,
    "IRISORA_RELEASE_KEY_PASSWORD" to providers.environmentVariable("IRISORA_RELEASE_KEY_PASSWORD").orNull
)
val releaseSigningConfigured = releaseSigningInputs.values.all { !it.isNullOrBlank() }

val verifyReleaseSigning = tasks.register("verifyReleaseSigning") {
    group = "verification"
    description = "Verifies that the stable IRISORA release keystore and credentials are available."
    doLast {
        val missing = releaseSigningInputs.filterValues { it.isNullOrBlank() }.keys
        check(missing.isEmpty()) {
            "Release signing is not configured. Missing environment variables: ${missing.joinToString()}"
        }
        val keystorePath = requireNotNull(releaseSigningInputs["IRISORA_RELEASE_KEYSTORE_PATH"])
        check(file(keystorePath).isFile) {
            "Release keystore file does not exist at IRISORA_RELEASE_KEYSTORE_PATH."
        }
    }
}

// Any direct release APK/AAB packaging must pass the signing preflight first.
// The debug and phone test variants remain buildable without release secrets.
tasks.configureEach {
    if (name == "assembleRelease" || name == "bundleRelease" || name.startsWith("packageRelease")) {
        dependsOn(verifyReleaseSigning)
    }
}

android {
    namespace = "com.claude.webtoontranslator"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.claude.webtoontranslator"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseSigningConfigured) {
            create("irisoraRelease") {
                storeFile = file(requireNotNull(releaseSigningInputs["IRISORA_RELEASE_KEYSTORE_PATH"]))
                storePassword = requireNotNull(releaseSigningInputs["IRISORA_RELEASE_STORE_PASSWORD"])
                keyAlias = requireNotNull(releaseSigningInputs["IRISORA_RELEASE_KEY_ALIAS"])
                keyPassword = requireNotNull(releaseSigningInputs["IRISORA_RELEASE_KEY_PASSWORD"])
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt")
            )
            // Release APKs are built for modern ARM64 phones; debug remains universal.
            ndk {
                abiFilters += "arm64-v8a"
            }
            if (releaseSigningConfigured) {
                signingConfig = signingConfigs.getByName("irisoraRelease")
            }
        }

        // Small, installable arm64 build for physical Android phones.
        // Keep the universal debug variant for x86_64 emulator instrumentation.
        create("phone") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            isDebuggable = false
            ndk {
                abiFilters += "arm64-v8a"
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

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-service:2.8.4")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.exifinterface:exifinterface:1.4.2")

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Provides Task<T>.await() used to bridge ML Kit's Task API into coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // ML Kit - text recognition (multiple scripts)
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:text-recognition-korean:16.0.1")
    implementation("com.google.mlkit:text-recognition-japanese:16.0.1")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")
    implementation("com.google.mlkit:text-recognition-devanagari:16.0.1")

    // ML Kit - language identification + on-device translation
    implementation("com.google.mlkit:language-id:17.0.6")
    implementation("com.google.mlkit:translate:17.0.3")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")

    androidTestImplementation(platform("androidx.compose:compose-bom:2024.06.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
