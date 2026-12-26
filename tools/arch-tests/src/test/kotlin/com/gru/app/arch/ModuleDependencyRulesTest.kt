package com.gru.app.arch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan section 6 dependency rules. A failing rule fails the build. */
class ModuleDependencyRulesTest {
    private val aiAllowed = setOf(":core:common", ":core:model", ":core:ai-api")

    @Test
    fun everyModuleIsRegisteredAndHasABuildFileAndReadme() {
        val missing =
            ModuleGraph.modules.filter { module ->
                val dir = ModuleGraph.dir(module)
                !dir.resolve("build.gradle.kts").exists() || !dir.resolve("README.md").exists()
            }
        assertTrue("Modules without build.gradle.kts or README.md: $missing", missing.isEmpty())
        assertTrue("Expected the full module list, found ${ModuleGraph.modules.size}", ModuleGraph.modules.size >= 37)
    }

    @Test
    fun coreModelDependsOnNothing() {
        assertEquals(emptySet<String>(), ModuleGraph.dependenciesOf(":core:model"))
    }

    @Test
    fun coreModulesOnlyDependOnCoreModules() {
        val violations =
            violations { module, deps ->
                layerOf(module) == Layer.CORE && deps.any { layerOf(it) != Layer.CORE }
            }
        assertTrue("core must not depend on app/ai/feature/benchmark/tools: $violations", violations.isEmpty())
    }

    @Test
    fun aiModulesOnlyUseCommonModelAndAiApi() {
        val violations =
            violations { module, deps ->
                layerOf(module) == Layer.AI && !aiAllowed.containsAll(deps)
            }
        assertTrue("ai/* may depend only on $aiAllowed: $violations", violations.isEmpty())
    }

    @Test
    fun featureModulesOnlyDependOnCoreAndUiModules() {
        val violations =
            violations { module, deps ->
                layerOf(module) == Layer.FEATURE && deps.any { layerOf(it) != Layer.CORE && layerOf(it) != Layer.UI }
            }
        assertTrue("feature/* may depend only on core/* and ui/*: $violations", violations.isEmpty())
    }

    @Test
    fun uiModulesOnlyDependOnCoreModules() {
        val violations =
            violations { module, deps ->
                layerOf(module) == Layer.UI && deps.any { layerOf(it) != Layer.CORE }
            }
        assertTrue("ui/* may depend only on core/*: $violations", violations.isEmpty())
    }

    @Test
    fun nothingDependsOnAppOrFeatureModulesExceptApp() {
        val violations =
            violations { module, deps ->
                module != ":app" && deps.any { layerOf(it) == Layer.APP || layerOf(it) == Layer.FEATURE }
            }
        assertTrue("Only :app may depend on app/feature modules: $violations", violations.isEmpty())
    }

    @Test
    fun toolsModulesDoNotDependOnProductModules() {
        val violations =
            violations { module, deps ->
                layerOf(module) == Layer.TOOLS && deps.any { layerOf(it) !in setOf(Layer.CORE, Layer.TOOLS) }
            }
        assertTrue("tools/* may depend only on core/* and tools/*: $violations", violations.isEmpty())
    }

    @Test
    fun moduleGraphHasNoCycles() {
        // Kahn's algorithm: repeatedly remove modules whose dependencies are all removed. Leftovers form a cycle.
        val remaining = ModuleGraph.edges.mapValues { it.value.toMutableSet() }.toMutableMap()
        while (true) {
            val free = remaining.filterValues { it.isEmpty() }.keys
            if (free.isEmpty()) break
            free.forEach { remaining.remove(it) }
            remaining.values.forEach { it.removeAll(free) }
        }
        assertTrue("Dependency cycle among: ${remaining.keys}", remaining.isEmpty())
    }

    private fun violations(rule: (String, Set<String>) -> Boolean): List<String> =
        ModuleGraph.edges
            .filter { (module, deps) -> rule(module, deps) }
            .map { (module, deps) -> "$module -> $deps" }
}
