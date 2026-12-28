plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "org.schabi.bettertype"
    compileSdk {
        version = release(37)
    }

    ndkVersion = "30.0.16248370" // lets AGP strip debug info from lt:hunspell-android's native library

    defaultConfig {
        applicationId = "org.schabi.bettertype"
        minSdk = 31
        targetSdk = 37
        versionCode = 200
        versionName = "2.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // 64-bit only: every ABI must ship the same native libs (F-Droid check)
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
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
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            // Every LT language module ships this file; languages are registered in code instead.
            excludes += "META-INF/org/languagetool/language-module.properties"
        }
    }
}

// The ART baseline profile (assets/dexopt/baseline.prof/.profm) differs between machines,
// which breaks F-Droid's reproducible-build check.
tasks.matching { it.name.contains("ArtProfile") }.configureEach { enabled = false }

// JAXB implementations come in transitively (segment, LT core) but LanguageTool never uses them,
// and their overlapping copies of com.sun.istack/com.sun.xml.bind classes break dexing.
configurations.configureEach {
    exclude(group = "com.sun.xml.bind")
    exclude(group = "org.glassfish.jaxb")
    exclude(group = "com.sun.istack")
    exclude(group = "com.intellij", module = "annotations") // old duplicate of org.jetbrains:annotations
    // Desktop JNA Hunspell binding; Android uses lt:hunspell-android instead.
    exclude(group = "net.java.dev.jna")
    exclude(group = "com.gitlab.dumonts", module = "hunspell")
    // Network transport for LT's remote ML servers (never used on device), incl. desktop natives: ~13 MB.
    exclude(group = "io.grpc", module = "grpc-netty-shaded")
    // Lucene backs only LT's n-gram language model (needs GBs of data, not shipped);
    // Google's common protos are only used by gRPC status handling for the remote servers.
    exclude(group = "org.apache.lucene")
    exclude(group = "com.google.api.grpc", module = "proto-google-common-protos")
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation(project(":lt:lang-en"))
    implementation(project(":lt:lang-ru"))
    implementation(project(":lt:hunspell-android"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.material) // TextInputLayout around the framework EditText the spell checker attaches to
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}