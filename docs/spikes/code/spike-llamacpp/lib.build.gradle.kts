// Replaces examples/llama.android/lib/build.gradle.kts in the assembled copy: AGP 9.5.3 with built-in Kotlin,
// literal dependency versions, our test harness as androidTest, datasets from this repository as test assets.
plugins {
    id("com.android.library")
}

android {
    namespace = "com.arm.aichat"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    // The example pins 29.0.13113456 (r29 beta1, preview licence); the stable r29 below uses the standard SDK licence.
    ndkVersion = "29.0.14206865"

    defaultConfig {
        // The example declares minSdk 33. Kept as is: it is a finding (our product minSdk is 26, D-013).
        minSdk = 33
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
        externalNativeBuild {
            cmake {
                arguments += "-DCMAKE_BUILD_TYPE=Release"
                arguments += "-DBUILD_SHARED_LIBS=ON"
                arguments += "-DLLAMA_BUILD_APP=OFF"
                arguments += "-DLLAMA_BUILD_COMMON=ON"
                arguments += "-DLLAMA_OPENSSL=OFF"
                arguments += "-DGGML_NATIVE=OFF"
                arguments += "-DGGML_BACKEND_DL=ON"
                arguments += "-DGGML_CPU_ALL_VARIANTS=ON"
                arguments += "-DGGML_LLAMAFILE=OFF"
            }
        }
    }
    externalNativeBuild {
        cmake {
            path("src/main/cpp/CMakeLists.txt")
            version = "3.31.6"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // The CPU backends are separate .so files loaded from the native library directory (GGML_BACKEND_DL=ON), so they
    // must be extracted at install; without this llama.cpp reports "no backends are loaded".
    packaging.jniLibs.useLegacyPackaging = true
    sourceSets.getByName("androidTest").assets.srcDir(rootProject.projectDir.resolve("datasets-link"))
}

dependencies {
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.datastore:datastore-preferences:1.2.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
}
