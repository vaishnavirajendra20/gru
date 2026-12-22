plugins {
    id("gru.android.library")
}

dependencies {
    api(project(":core:ai-api"))
    api(project(":core:common"))
    api(project(":core:device"))
    api(project(":core:model"))
    api(project(":core:storage"))
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.kotlinx.coroutines.test)
}
