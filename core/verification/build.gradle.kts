plugins {
    id("gru.android.library")
}

android {
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // The timing test works through the dataset on the device.
    sourceSets.getByName("androidTest").assets.srcDir(rootProject.file("datasets/verified-math/v1"))
}

dependencies {
    api(project(":core:model"))
    api(libs.kotlinx.serialization.json)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
