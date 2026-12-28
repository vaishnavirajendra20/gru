import java.util.Properties

plugins {
    id("gru.android.application")
    id("gru.android.compose")
    id("gru.android.hilt")
}

// Release signing is optional and local: keystore.properties is git-ignored and owned by the owner.
val keystoreProperties =
    Properties().apply {
        val file = rootProject.file("keystore.properties")
        if (file.exists()) file.inputStream().use { load(it) }
    }

android {
    defaultConfig {
        applicationId = "com.gru.app" // placeholder, see DECISION_LOG D-002
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // 64-bit only: TierClassifier already refuses 32-bit devices, so their libraries were weight. x86_64 is the emulator.
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }

    signingConfigs {
        if (keystoreProperties.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }
}

dependencies {
    implementation(project(":core:ai-api"))
    implementation(project(":core:common"))
    implementation(project(":core:model"))
    implementation(project(":core:database"))
    implementation(project(":core:device"))
    implementation(project(":core:storage"))
    implementation(project(":ui:common"))
    implementation(project(":core:ingestion"))
    implementation(project(":core:retrieval"))
    implementation(project(":core:teaching"))
    implementation(project(":ai:embedding"))
    implementation(project(":feature:dashboard"))
    implementation(project(":feature:library"))
    implementation(project(":feature:reader"))
    implementation(project(":feature:notebook"))
    implementation(project(":core:modelmanager"))
    implementation(project(":core:reliability"))
    implementation(project(":core:memory"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:testbook"))
    implementation(project(":feature:diagram"))
    implementation(project(":feature:voice"))
    implementation(project(":ai:speech"))
    implementation(project(":core:voice"))
    implementation(project(":core:diagram"))
    implementation(project(":feature:tutor"))
    implementation(project(":ai:litert"))
    implementation(project(":ai:ink"))
    implementation(project(":ai:math"))
    implementation(project(":ai:cloud"))
    implementation(project(":core:assessment"))
    implementation(project(":core:backup"))
    implementation(project(":core:learning"))
    implementation(project(":feature:progress"))
    implementation(project(":core:handwriting"))
    implementation(project(":ai:ocr"))
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.material3.adaptive)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
