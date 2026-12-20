package com.example.localtutor.buildlogic

import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension

/** Provisional SDK levels. Final values are decided in Part 1.3 (T1.3.2). */
internal object Sdk {
    const val COMPILE = 37
    const val COMPILE_MINOR = 1
    const val TARGET = 36
    const val MIN = 24
}

internal const val BASE_PACKAGE = "com.example.localtutor"

internal fun Project.catalogVersion(name: String): String =
    extensions.getByType(VersionCatalogsExtension::class.java).named("libs").findVersion(name).get().requiredVersion

internal fun Project.catalogLibrary(name: String) =
    extensions.getByType(VersionCatalogsExtension::class.java).named("libs").findLibrary(name).get()

/** `:core:ai-api` becomes `com.example.localtutor.core.aiapi`. */
internal fun Project.moduleNamespace(): String {
    val suffix = path.removePrefix(":").split(":").joinToString(".") { it.replace("-", "") }
    return if (suffix.isEmpty() || suffix == "app") BASE_PACKAGE else "$BASE_PACKAGE.$suffix"
}
