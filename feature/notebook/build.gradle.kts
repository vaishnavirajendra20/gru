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
    implementation(project(":ui:common"))
    implementation(project(":core:assessment"))
    implementation(project(":core:common"))
    implementation(project(":core:database"))
    implementation(project(":core:handwriting"))
    implementation(project(":core:retrieval"))
    implementation(project(":core:safety"))
    implementation(project(":core:storage"))
    implementation(project(":core:teaching"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
