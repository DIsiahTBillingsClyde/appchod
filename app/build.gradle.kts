plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.appchod"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        // Placeholder ID until the project owns a domain; it must not change after the first public release.
        applicationId = "io.github.disiahtbillingsclyde.appchod"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0-dev"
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

    buildFeatures {
        compose = true
    }

    // F-Droid rejects the encrypted dependency-metadata blob that AGP adds by default.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    // The Matrix SDK ships native code for four CPU types. One APK per type keeps downloads small;
    // F-Droid and GitHub releases publish each. versionCode gets the ABI as its last digit.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
            isUniversalApk = false
        }
    }

    packaging {
        jniLibs { useLegacyPackaging = false }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }
}

// Each ABI split gets its own versionCode: base * 10 + ABI digit (F-Droid convention).
val abiDigits = mapOf("armeabi-v7a" to 1, "arm64-v8a" to 2, "x86" to 3, "x86_64" to 4)
androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            val abi = output.filters.find { it.filterType == com.android.build.api.variant.FilterConfiguration.FilterType.ABI }?.identifier
            val base = output.versionCode.orNull ?: 1
            abiDigits[abi]?.let { output.versionCode.set(base * 10 + it) }
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)

    // Matrix client with end-to-end encryption (Apache-2.0). Native Rust code; JNA bridges to it.
    implementation(libs.matrix.rust.sdk) {
        exclude(group = "net.java.dev.jna", module = "jna")
    }
    implementation(libs.jna) { artifact { type = "aar" } }

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
}

// The integration tests only run when a test homeserver is configured. Declaring it as an input
// stops Gradle from reusing results from a run where they were skipped.
tasks.withType<Test>().configureEach {
    inputs.property("testHomeserver", providers.environmentVariable("APPCHOD_TEST_HOMESERVER").orElse(""))
}
