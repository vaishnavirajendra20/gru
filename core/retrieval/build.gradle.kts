plugins {
    id("gru.android.library")
}

android {
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // The device test measures the search on the seed set.
    sourceSets.getByName("androidTest").assets.srcDir(rootProject.file("datasets/seed-retrieval/v1"))
    sourceSets.getByName("androidTest").assets.srcDir(rootProject.file("datasets/seed-docs/v1"))
    // Both seed sets have a manifest.json; the test reads neither.
    androidResources.ignoreAssetsPattern = "manifest.json"
}

dependencies {
    api(project(":core:ai-api"))
    api(project(":core:common"))
    api(project(":core:database"))
    api(project(":core:model"))
    api(project(":core:reliability"))
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
