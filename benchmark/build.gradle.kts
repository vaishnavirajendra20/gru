plugins {
    id("gru.android.library")
}

android {
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // The benchmark runs the same versioned datasets as tools/eval: ship them as test assets.
    sourceSets.getByName("androidTest").assets.srcDir(rootProject.file("datasets"))
}

dependencies {
    androidTestImplementation(project(":ai:litert"))
    androidTestImplementation(project(":ai:math"))
    androidTestImplementation(project(":ai:speech"))
    androidTestImplementation(project(":core:diagram"))
    androidTestImplementation(project(":core:voice"))
    androidTestImplementation(project(":ai:ocr"))
    androidTestImplementation(libs.pdfbox.android)
    androidTestImplementation(project(":core:device"))
    androidTestImplementation(project(":core:ingestion"))
    androidTestImplementation(project(":core:storage"))
    androidTestImplementation(project(":core:retrieval"))
    androidTestImplementation(project(":core:database"))
    androidTestImplementation(project(":ai:embedding"))
    androidTestImplementation(project(":core:ai-api"))
    androidTestImplementation(project(":core:assessment"))
    androidTestImplementation(project(":core:common"))
    androidTestImplementation(project(":core:model"))
    androidTestImplementation(project(":core:memory"))
    androidTestImplementation(project(":core:reliability"))
    androidTestImplementation(project(":core:teaching"))
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
