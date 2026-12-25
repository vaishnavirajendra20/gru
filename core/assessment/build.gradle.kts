plugins {
    id("gru.android.library")
}

dependencies {
    api(project(":core:model"))
    api(project(":core:ai-api"))
    api(project(":core:reliability"))
    api(project(":core:retrieval"))
    api(project(":core:verification"))
    api(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.kotlinx.coroutines.test)
}
