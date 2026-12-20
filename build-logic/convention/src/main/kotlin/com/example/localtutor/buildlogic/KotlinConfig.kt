package com.example.localtutor.buildlogic

import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions

/** Warnings are errors for all code in this repository; bytecode targets Java 17. */
internal fun KotlinJvmCompilerOptions.applyDefaults() {
    jvmTarget.set(JvmTarget.JVM_17)
    allWarningsAsErrors.set(true)
}
