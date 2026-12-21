buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // AGP 9 brings Kotlin 2.2; litertlm-android 0.21.0 carries Kotlin 2.4 metadata, so pin the Kotlin plugin.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}

plugins {
    id("com.android.application") version "9.5.3"
}

android {
    namespace = "spikea"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        applicationId = "spikea.app"
        minSdk = 31
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // Reuse the seed datasets as test assets (prompts come from seed-retrieval, seed-docs and structured-output).
    sourceSets.getByName("androidTest").assets.srcDir(rootProject.projectDir.resolve("../../../../datasets"))
}

dependencies {
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
}
