package com.gru.app.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project

/** Adds the Compose compiler plugin and the common Compose dependencies. Apply after an Android plugin. */
class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            val bom = dependencies.platform(catalogLibrary("androidx-compose-bom"))
            dependencies.add("implementation", bom)
            dependencies.add("androidTestImplementation", bom)
            // A module with no device tests still gets a test package, which crashes without a runner.
            dependencies.add("androidTestImplementation", catalogLibrary("androidx-test-runner"))
            dependencies.add("implementation", catalogLibrary("androidx-compose-ui"))
            dependencies.add("implementation", catalogLibrary("androidx-compose-material3"))
            dependencies.add("implementation", catalogLibrary("androidx-compose-ui-tooling-preview"))
            dependencies.add("debugImplementation", catalogLibrary("androidx-compose-ui-tooling"))
        }
    }
}
