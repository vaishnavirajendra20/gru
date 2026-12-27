plugins {
    id("gru.android.library")
    id("gru.android.compose")
    id("gru.android.hilt")
}

dependencies {
    implementation(project(":ui:common"))
    implementation(project(":core:backup"))
    implementation(project(":core:database"))
    implementation(project(":core:ingestion"))
    implementation(project(":core:modelmanager"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
}
