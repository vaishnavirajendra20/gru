plugins {
    id("gru.android.library")
}

dependencies {
    api(project(":core:ai-api"))
    api(project(":core:common"))
    api(project(":core:database"))
    api(project(":core:model"))
    api(project(":core:reliability"))
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.kotlinx.coroutines.test)
}
