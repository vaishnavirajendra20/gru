plugins {
    id("gru.android.library")
    id("gru.android.compose")
    id("gru.android.hilt")
}

android {
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

dependencies {
    implementation(project(":core:database"))
    implementation(project(":core:ingestion"))
    implementation(project(":core:learning"))
    implementation(project(":core:model"))
    implementation(project(":core:modelmanager"))
    implementation(project(":core:retrieval"))
    implementation(project(":core:storage"))
    implementation(project(":ui:common"))
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
