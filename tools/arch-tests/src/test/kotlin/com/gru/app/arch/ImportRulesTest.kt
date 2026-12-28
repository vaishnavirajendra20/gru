package com.gru.app.arch

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import org.junit.Assert.assertTrue
import org.junit.Test

/** Source-level rules from plan section 6 and the rules R1-R22. */
class ImportRulesTest {
    private val productFiles: List<KoFileDeclaration> by lazy {
        Konsist.scopeFromProject().files.filter { file ->
            val path = file.path.replace('\\', '/')
            path.contains("/src/") &&
                !path.contains("/tools/arch-tests/") &&
                !path.contains("/docs/spikes/") &&
                !path.contains("/docs/prototypes/") &&
                !path.contains("/build/")
        }
    }

    private fun inModule(
        file: KoFileDeclaration,
        module: String,
    ) = file.path.replace('\\', '/').contains("/$module/src/")

    private fun importsOf(file: KoFileDeclaration) = file.imports.map { it.name }

    @Test
    fun konsistSeesTheProjectSources() {
        assertTrue("Konsist found no source files; the rules below would pass vacuously", productFiles.isNotEmpty())
    }

    @Test
    fun coreModelHasNoAndroidImports() {
        val bad =
            productFiles
                .filter { inModule(it, "core/model") }
                .filter { f -> importsOf(f).any { it.startsWith("android.") || it.startsWith("androidx.") } }
        assertTrue("core/model must stay pure Kotlin: ${bad.map { it.path }}", bad.isEmpty())
    }

    @Test
    fun onlyCoreDatabaseTouchesRoom() {
        val bad =
            productFiles
                .filter { !inModule(it, "core/database") }
                .filter { f -> importsOf(f).any { it.startsWith("androidx.room") } }
        assertTrue("Only core/database may import Room: ${bad.map { it.path }}", bad.isEmpty())
    }

    @Test
    fun onlyCoreStorageWritesFiles() {
        val writers = setOf("java.io.FileOutputStream", "java.io.FileWriter", "java.nio.file.Files")
        val bad =
            productFiles
                .filter { !inModule(it, "core/storage") }
                .filter { f -> importsOf(f).any { it in writers } }
        assertTrue("Only core/storage may write files: ${bad.map { it.path }}", bad.isEmpty())
    }

    @Test
    fun runtimeSpecificTypesStayInsideAiModules() {
        val vendor =
            listOf("com.google.ai.edge", "com.google.mediapipe", "ai.onnxruntime", "org.tensorflow", "de.kherud")
        val bad =
            productFiles
                .filter { !it.path.replace('\\', '/').contains("/ai/") }
                .filter { f -> importsOf(f).any { imp -> vendor.any { imp.startsWith(it) } } }
        assertTrue("Vendor runtime types must stay in ai/*: ${bad.map { it.path }}", bad.isEmpty())
    }

    @Test
    fun uiCodeHasNoModelSpecificImports() {
        val bad =
            productFiles
                .filter { f ->
                    val path = f.path.replace('\\', '/')
                    path.contains("/feature/") || path.contains("/app/src/main/kotlin/com/gru/app/ui/")
                }.filter { f -> importsOf(f).any { it.startsWith("com.gru.app.ai.") } }
        assertTrue("UI code must use interfaces, not ai/* classes: ${bad.map { it.path }}", bad.isEmpty())
    }

    @Test
    fun coreModulesDoNotUseCompose() {
        val bad =
            productFiles
                .filter { it.path.replace('\\', '/').contains("/core/") }
                .filter { f -> importsOf(f).any { it.startsWith("androidx.compose") } }
        assertTrue("core must not import Compose: ${bad.map { it.path }}", bad.isEmpty())
    }

    @Test
    fun onlyAiCloudUsesTheNetwork() {
        val network = listOf("java.net.HttpURLConnection", "java.net.URL", "java.net.Socket", "javax.net.", "okhttp3", "io.ktor")
        val bad =
            productFiles
                .filter { !inModule(it, "ai/cloud") && !it.path.replace('\\', '/').contains("/src/test/") }
                .filter { f -> importsOf(f).any { imp -> network.any(imp::startsWith) } }
        assertTrue("Only ai/cloud may use the network (D-128): ${bad.map { it.path }}", bad.isEmpty())
    }

    @Test
    fun noCloudSdkInDefaultBuild() {
        val cloud = listOf("com.google.firebase", "com.amazonaws", "com.microsoft.azure", "io.sentry")
        val bad = productFiles.filter { f -> importsOf(f).any { imp -> cloud.any { imp.startsWith(it) } } }
        assertTrue("No cloud SDK may be imported (rule R1): ${bad.map { it.path }}", bad.isEmpty())
    }
}
