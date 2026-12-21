package com.gru.app.buildlogic

import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension

/** SDK levels, decided in Part 1.3 (D-012). minSdk 26 is provisional until the device round; see docs/engineering/PLATFORM.md. */
internal object Sdk {
    const val COMPILE = 37
    const val COMPILE_MINOR = 1
    const val TARGET = 36
    const val MIN = 26
}

internal const val BASE_PACKAGE = "com.gru.app"

internal fun Project.catalogVersion(name: String): String =
    extensions.getByType(VersionCatalogsExtension::class.java).named("libs").findVersion(name).get().requiredVersion

internal fun Project.catalogLibrary(name: String) =
    extensions.getByType(VersionCatalogsExtension::class.java).named("libs").findLibrary(name).get()

/** `:core:ai-api` becomes `com.gru.app.core.aiapi`. */
internal fun Project.moduleNamespace(): String {
    val suffix = path.removePrefix(":").split(":").joinToString(".") { it.replace("-", "") }
    return if (suffix.isEmpty() || suffix == "app") BASE_PACKAGE else "$BASE_PACKAGE.$suffix"
}
