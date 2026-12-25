plugins {
    id("gru.android.library")
}

android {
    // The strategies and mode rules are data kept outside the code (plan T1.9.2).
    sourceSets.getByName("main").resources.srcDir(rootProject.file("teaching-library"))
}

dependencies {
    api(project(":core:model"))
    api(project(":core:retrieval"))
    api(libs.kotlinx.coroutines.core)
    implementation(project(":core:safety"))
    api(project(":core:verification"))
    api(project(":core:memory"))
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.kotlinx.coroutines.test)
}
