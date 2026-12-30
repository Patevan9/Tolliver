plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("kotlin-kapt")
}

android {
    namespace = "com.example.scoutface"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.scoutface"
        minSdk = 26
        targetSdk = 36
        // CI passes its run number so each trial APK can update the one before it.
        versionCode = (project.findProperty("trialVersion") as String?)?.toInt() ?: 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            // The app ships arm64 only. The emulator smoke test overrides this
            // (-PsmokeAbi=x86_64) because emulators crash on translated arm64 code.
            abiFilters += (project.findProperty("smokeAbi") as String?) ?: "arm64-v8a"
        }
        externalNativeBuild {
            cmake {
                cppFlags += "-std=c++17"
            }
        }
    }

    // The lasting key for the trial app comes from the build machine's environment. It is
    // never stored in this public repository; without it the trial APK is left unsigned.
    val trialKeystore: String? = System.getenv("TRIAL_KEYSTORE")
    if (!trialKeystore.isNullOrBlank()) {
        signingConfigs {
            create("trial") {
                storeFile = file(trialKeystore)
                storePassword = System.getenv("TRIAL_KEYSTORE_PASSWORD")
                keyAlias = "trial"
                keyPassword = System.getenv("TRIAL_KEYSTORE_PASSWORD")
            }
        }
    }

    // The Google Play upload key, handled the same way as the trial key.
    val playKeystore: String? = System.getenv("PLAY_KEYSTORE")
    if (!playKeystore.isNullOrBlank()) {
        signingConfigs {
            create("play") {
                storeFile = file(playKeystore)
                storePassword = System.getenv("PLAY_KEYSTORE_PASSWORD")
                keyAlias = "upload"
                keyPassword = System.getenv("PLAY_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        all { buildConfigField("boolean", "PLAY_BUILD", "false") }
        release {
            isMinifyEnabled = false
            setProguardFiles(listOf(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro"))
        }
        // "Tolliver New": installs beside the existing app instead of replacing it, so
        // that app and its memories are never touched. Same code as release.
        create("trial") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            applicationIdSuffix = ".trial"
            signingConfig = signingConfigs.findByName("trial")
        }
        // The Google Play build: same app under its permanent ID (set below).
        create("play") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            signingConfig = signingConfigs.findByName("play")
            buildConfigField("boolean", "PLAY_BUILD", "true")
            ndk { debugSymbolLevel = "SYMBOL_TABLE" }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
    androidResources {
        // MobileFaceNet.tflite must stay uncompressed in the APK so it can
        // be mapped directly into memory at runtime.
        noCompress += "tflite"
    }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }

    packaging {
        jniLibs {
            // NDK 28.2 llvm-strip crashes on Windows (STATUS_ILLEGAL_INSTRUCTION) when
            // processing x86_64 ELF binaries from ML Kit AARs. Scout is arm64-only so
            // these files are never loaded. Skipping the strip step avoids the crash.
            // The x86_64 .so files remain in debug APKs but are harmless on arm64 devices.
            keepDebugSymbols += "*/x86_64/*.so"
        }
    }
}

// Must match the Tolliver draft in Play Console (Patrick's screenshot, December 28, 2026).
androidComponents {
    onVariants(selector().withBuildType("play")) { it.applicationId.set("com.scoutface.scout") }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")

    // CameraX
    implementation("androidx.camera:camera-core:1.4.2")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")

    // ML Kit — versions confirmed 16KB page-aligned on arm64-v8a (Scout's only ABI).
    // face-detection 16.1.7: arm64 fixed Dec 2025 (issue #986); 32-bit still 4KB but Scout
    // doesn't ship armeabi-v7a. image-labeling 17.0.9: used by official ML Kit sample;
    // pulls in fixed vision-common that resolves libimage_processing_util_jni.so alignment.
    implementation("com.google.mlkit:face-detection:16.1.7")
    implementation("com.google.mlkit:image-labeling:17.0.9")

    implementation("com.google.ai.edge.litert:litert:2.1.5")

    // Hears his name on the phone (ScoutNameListener). Its native parts are in jniLibs.
    implementation(files("libs/sherpa-onnx-2.0.4.jar"))

    // Networking
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Room (only if you’re using it)
    val roomVersion = "2.8.4"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    kapt("androidx.room:room-compiler:$roomVersion")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
}
