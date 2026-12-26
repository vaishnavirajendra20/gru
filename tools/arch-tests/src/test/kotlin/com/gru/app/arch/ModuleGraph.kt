package com.gru.app.arch

import java.io.File

/** The module dependency graph as declared in each module's build.gradle.kts (`project(":a:b")` references). */
internal object ModuleGraph {
    val root: File =
        generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
            .first { File(it, "settings.gradle.kts").exists() }

    private val projectRef = Regex("""project\(\s*"(:[^"]+)"\s*\)""")
    private val quoted = Regex(""""(:[a-z][a-z0-9:\-]*)"""")

    /** Every module listed in settings.gradle.kts via include(...). */
    val modules: List<String> by lazy {
        val text = File(root, "settings.gradle.kts").readText()
        quoted
            .findAll(text)
            .map { it.groupValues[1] }
            .distinct()
            .toList()
    }

    fun dir(module: String): File = File(root, module.removePrefix(":").replace(":", "/"))

    fun dependenciesOf(module: String): Set<String> {
        val build = File(dir(module), "build.gradle.kts")
        if (!build.exists()) return emptySet()
        return projectRef.findAll(build.readText()).map { it.groupValues[1] }.toSet()
    }

    val edges: Map<String, Set<String>> by lazy { modules.associateWith(::dependenciesOf) }
}

internal enum class Layer { APP, BENCHMARK, CORE, AI, FEATURE, UI, TOOLS }

internal fun layerOf(module: String): Layer =
    when {
        module == ":app" -> Layer.APP
        module == ":benchmark" -> Layer.BENCHMARK
        module.startsWith(":core:") -> Layer.CORE
        module.startsWith(":ai:") -> Layer.AI
        module.startsWith(":feature:") -> Layer.FEATURE
        module.startsWith(":ui:") -> Layer.UI
        module.startsWith(":tools:") -> Layer.TOOLS
        else -> error("Unknown layer for $module")
    }
