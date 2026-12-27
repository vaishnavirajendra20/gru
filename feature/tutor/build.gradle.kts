plugins {
    id("gru.android.library")
    id("gru.android.compose")
    id("gru.android.hilt")
}

dependencies {
    implementation(project(":core:equations"))
    implementation(project(":ui:common"))
    implementation(project(":core:verification"))
    implementation(project(":core:reliability"))
    implementation(project(":core:memory"))
    implementation(project(":core:safety"))
    implementation(project(":core:teaching"))
    implementation(project(":core:voice"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    testImplementation(libs.kotlinx.coroutines.test)
}
