import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// ABIs whose core library is present in jniLibs. The repository ships arm64-v8a only; the CI
// build adds armeabi-v7a, x86 and x86_64 by compiling tslib_multi (see android-build.yml).
val tslibAbis = listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
    .filter { file("src/main/jniLibs/$it/libtslib_jni.so").exists() }

android {
    namespace = "dev.tsdroid.han"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.app.ts6droid"
        minSdk = 29
        targetSdk = 35
        versionCode = 14
        versionName = "2.2.0-Han"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            // Only ABIs that have a libtslib_jni.so may be packaged: TsDroidApp loads it during
            // class initialisation, so a device whose ABI lacks it dies on launch. With a single
            // ABI (what the repository ships: arm64-v8a) the filter is set here; with several, the
            // ABI splits below take over, since AGP refuses both at once.
            if (tslibAbis.size <= 1) abiFilters += tslibAbis.ifEmpty { listOf("arm64-v8a") }
        }
    }

    // One APK per ABI plus a universal one, whenever more than one ABI has the native library
    // (the CI build compiles the missing ones from tslib_multi before Gradle runs).
    if (tslibAbis.size > 1) {
        splits {
            abi {
                isEnable = true
                reset()
                include(*tslibAbis.toTypedArray())
                isUniversalApk = true
            }
        }
    }

    signingConfigs {
        // Signing credentials come from environment variables (CI) or from a
        // gitignored keystore.properties next to release.keystore (local
        // builds). No password is ever stored in this repository. Without
        // either source the build falls back to the debug key, so plain
        // `assembleDebug` keeps working out of the box.
        val keystoreFile = file(System.getenv("SIGNING_KEYSTORE_FILE") ?: "${rootDir}/release.keystore")
        val localProps = Properties().apply {
            val f = file("${rootDir}/keystore.properties")
            if (f.exists()) f.inputStream().use { load(it) }
        }
        fun credential(envName: String, propName: String): String? =
            System.getenv(envName) ?: localProps.getProperty(propName)

        val storePass = credential("SIGNING_STORE_PASSWORD", "storePassword")
        val keyAliasName = credential("SIGNING_KEY_ALIAS", "keyAlias")
        val keyPass = credential("SIGNING_KEY_PASSWORD", "keyPassword")
        if (keystoreFile.exists() && storePass != null && keyAliasName != null && keyPass != null) {
            create("release") {
                storeFile = keystoreFile
                storePassword = storePass
                keyAlias = keyAliasName
                keyPassword = keyPass
            }
        }
    }

    buildTypes {
        debug {
            if (signingConfigs.names.contains("release")) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        release {
            // Shrinking is what keeps the APK near ~15 MB instead of ~70 MB:
            // without it every unused class is packaged, including the ~11k
            // Material icon classes (see proguard-rules.pro for the JNI keep
            // rule). Crash reports then need mapping.txt to be readable, which
            // the release workflow archives.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (signingConfigs.names.contains("release")) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                // No release credentials on this machine: fall back to the debug
                // key so `assembleRelease` still emits an installable APK for
                // local size/behaviour testing. The release workflow always
                // injects the real keystore, so published builds are unaffected.
                logger.warn(
                    "release: SIGNING_* credentials are not set — signing with the " +
                        "DEBUG key. Do not distribute this APK."
                )
                signingConfig = signingConfigs.getByName("debug")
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

    sourceSets {
        getByName("main") {
            java.srcDirs("src/main/java", "src/main/kotlin")
        }
    }
}

// Task to build Rust native libraries via cargo-ndk
tasks.register<Exec>("buildRustLibs") {
    workingDir = file("${rootDir}/../tslib_multi")
    environment("ANDROID_NDK_HOME", System.getenv("ANDROID_NDK_HOME")
        ?: "${System.getProperty("user.home")}/Android/Sdk/ndk/27.2.12479018")
    environment("ANDROID_NDK", System.getenv("ANDROID_NDK_HOME")
        ?: "${System.getProperty("user.home")}/Android/Sdk/ndk/27.2.12479018")
    environment("CMAKE_POLICY_VERSION_MINIMUM", "3.5")
    commandLine(
        "cargo", "ndk",
        "-t", "arm64-v8a",
        "-t", "armeabi-v7a",
        "-t", "x86",
        "-t", "x86_64",
        "--platform", "29",
        "-o", "${projectDir}/src/main/jniLibs",
        "build", "--release", "-p", "tslib-jni",
        "--features", "vendored-openssl",
        "-j10"
    )
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.mikepenz.markdown.m3)
    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)
}

tasks.withType<Test>().configureEach {
    // Non-ASCII project paths on Windows break class loading unless the
    // test worker reads paths as UTF-8
    jvmArgs("-Dfile.encoding=UTF-8")
}
