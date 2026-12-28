plugins {
    id("gru.android.library")
}

dependencies {
    api(project(":core:ai-api"))
    api(project(":core:common"))
    api(project(":core:model"))
    implementation(project(":core:safety"))
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.serialization.json)

    testImplementation(libs.kotlinx.coroutines.test)
}
