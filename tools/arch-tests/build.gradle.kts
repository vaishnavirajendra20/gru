plugins {
    id("localtutor.jvm.library")
}

dependencies {
    testImplementation(libs.konsist)
}

// The tests read the whole repository, so Gradle must treat the repository sources as test inputs.
// Without this the test task is considered up to date after a violation is introduced.
tasks.test {
    inputs
        .files(
            rootProject.fileTree(rootProject.projectDir) {
                include("settings.gradle.kts", "**/build.gradle.kts", "**/src/**/*.kt")
                exclude("**/build/**", "build-logic/**", ".gradle/**")
            },
        ).withPropertyName("repositorySources")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
