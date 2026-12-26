plugins {
    id("gru.android.library")
    id("gru.android.compose")
    id("gru.android.hilt")
}

dependencies {
    implementation(project(":core:ai-api"))
    implementation(project(":core:common"))
    implementation(project(":core:model"))
    implementation(project(":core:voice"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.core)
}
