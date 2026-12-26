plugins {
    id("gru.android.library")
}

dependencies {
    api(project(":core:model"))
    api(project(":core:reliability"))
    api(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.kotlinx.coroutines.test)
}
