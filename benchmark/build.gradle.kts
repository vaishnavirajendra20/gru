plugins {
    id("localtutor.android.library")
}

android {
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // The benchmark runs the same versioned datasets as tools/eval: ship them as test assets.
    sourceSets.getByName("androidTest").assets.srcDir(rootProject.file("datasets"))
}

dependencies {
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
