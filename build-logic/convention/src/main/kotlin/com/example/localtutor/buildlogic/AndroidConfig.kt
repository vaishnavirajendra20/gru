package com.example.localtutor.buildlogic

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project

internal fun Project.configureAndroidCommon(ext: CommonExtension) {
    ext.apply {
        namespace = moduleNamespace()
        compileSdk {
            version = release(Sdk.COMPILE) { minorApiLevel = Sdk.COMPILE_MINOR }
        }
        defaultConfig.minSdk = Sdk.MIN
        compileOptions.sourceCompatibility = JavaVersion.VERSION_17
        compileOptions.targetCompatibility = JavaVersion.VERSION_17
        lint.warningsAsErrors = true
        lint.abortOnError = true
        lint.checkDependencies = false
        // Versions are pinned on purpose in gradle/libs.versions.toml; upgrades are deliberate (see docs/engineering).
        lint.disable.addAll(listOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion"))
    }
}
