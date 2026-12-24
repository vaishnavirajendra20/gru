plugins {
    id("gru.android.library")
}

dependencies {
    api(project(":core:model"))
    api(project(":core:retrieval"))
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.kotlinx.coroutines.test)
}
