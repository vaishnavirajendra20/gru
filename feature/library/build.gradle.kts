plugins {
    id("gru.android.library")
    id("gru.android.compose")
    id("gru.android.hilt")
}

dependencies {
    implementation(project(":core:database"))
    implementation(project(":core:ingestion"))
    implementation(project(":core:retrieval"))
    implementation(project(":core:storage"))
    implementation(project(":ui:common"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
}
