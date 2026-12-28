plugins {
    id("gru.android.library")
    id("gru.android.compose")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:equations"))
    implementation(libs.androidx.lifecycle.runtime.compose)
}
