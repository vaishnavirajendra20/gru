package com.example.localtutor.buildlogic

import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.Project
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.kotlin.dsl.configure
import org.jlleitschuh.gradle.ktlint.KtlintExtension

/** ktlint + detekt for every module. Configuration lives in `.editorconfig` and `config/detekt/detekt.yml`. */
internal fun Project.configureQuality() {
    pluginManager.apply("org.jlleitschuh.gradle.ktlint")
    pluginManager.apply("dev.detekt")

    extensions.configure<KtlintExtension> {
        version.set(catalogVersion("ktlintEngine"))
        ignoreFailures.set(false)
    }

    extensions.configure<DetektExtension> {
        buildUponDefaultConfig.set(true)
        allRules.set(false)
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
        parallel.set(true)
    }

    configureDependencyExport()
}

/**
 * Writes the runtime dependency coordinates of this module to build/licenses/<module>.txt.
 * tools/gen_licence_report.py merges them, reads each POM licence and writes docs/licences/dependencies.md.
 */
private fun Project.configureDependencyExport() {
    val moduleName = path.removePrefix(":").replace(":", "_").ifEmpty { "root" }
    val outFile = rootProject.layout.buildDirectory.file("licenses/$moduleName.txt")
    tasks.register("exportDependencies") {
        group = "verification"
        description = "Lists runtime dependency coordinates for the licence report."
        doLast {
            val config = configurations.findByName("releaseRuntimeClasspath")
                ?: configurations.findByName("runtimeClasspath")
            val coordinates = config?.incoming?.resolutionResult?.allComponents.orEmpty()
                .mapNotNull { it.id as? ModuleComponentIdentifier }
                .map { "${it.group}:${it.module}:${it.version}" }
                .sorted()
            outFile.get().asFile.apply {
                parentFile.mkdirs()
                writeText(coordinates.joinToString("\n", postfix = "\n"))
            }
        }
    }
}
