plugins {
    id("gru.android.library")
}

android {
    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
    }
}

dependencies {
    api(project(":core:ai-api"))
    api(project(":core:common"))
    api(project(":core:model"))
    implementation(libs.onnxruntime.android)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.kotlinx.serialization.json)
}
