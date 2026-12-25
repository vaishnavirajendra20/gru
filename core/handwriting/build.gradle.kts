plugins {
    id("gru.android.library")
}

dependencies {
    api(project(":core:ai-api"))
    api(project(":core:common"))
    api(project(":core:model"))
    api(project(":core:storage"))
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(project(":core:verification"))
    testImplementation(libs.kotlinx.coroutines.test)
}
