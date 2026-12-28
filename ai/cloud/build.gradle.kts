plugins {
    id("gru.android.library")
}

dependencies {
    implementation(project(":core:ai-api"))
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.kotlinx.coroutines.test)
}
