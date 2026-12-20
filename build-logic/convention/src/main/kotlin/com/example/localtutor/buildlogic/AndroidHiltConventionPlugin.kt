package com.example.localtutor.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project

/** Wires Hilt through KSP. Apply after an Android plugin. */
class AndroidHiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.google.devtools.ksp")
            pluginManager.apply("com.google.dagger.hilt.android")
            dependencies.add("implementation", catalogLibrary("hilt-android"))
            dependencies.add("ksp", catalogLibrary("hilt-compiler"))
        }
    }
}
