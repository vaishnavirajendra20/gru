package com.example.localtutor.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            extensions.configure<ApplicationExtension> {
                configureAndroidCommon(this)
                defaultConfig.targetSdk = Sdk.TARGET
            }
            extensions.configure<KotlinAndroidProjectExtension> {
                compilerOptions.applyDefaults()
            }
            configureQuality()
            dependencies.add("testImplementation", catalogLibrary("junit"))
        }
    }
}
