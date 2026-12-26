plugins {
    id("gru.android.library")
    id("gru.android.compose")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:equations"))
}
