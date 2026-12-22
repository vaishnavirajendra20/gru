package com.gru.app.core.model

/** A model the app offers. [fileName] is what the student looks for when importing; [source] credits its origin. */
data class CatalogueModel(
    val asset: ModelAsset,
    val name: String,
    val fileName: String,
    val source: String,
)

/**
 * The built-in catalogue (D-018: nothing is downloaded by the app). Changing an entry changes `languageModel` in
 * `versions.json`. A file is accepted only if its size and SHA-256 match exactly.
 */
object ModelCatalogue {
    val models: List<CatalogueModel> =
        listOf(
            // D-021: interim choice. The memory figure is a draft until the device round.
            CatalogueModel(
                asset =
                    ModelAsset(
                        id = "qwen3-0.6b-int8",
                        version = "8d42ab5f",
                        family = "qwen3",
                        quantization = "dynamic-int8",
                        sizeBytes = 613_722_264,
                        sha256 = "c5f39b4191926786c3e6668b62af4d6eb15248dfc7a5348252a9b406f33f2108",
                        contextLength = 4096,
                        languages = setOf("en"),
                        licenceId = "apache-2.0",
                        minRamMb = 3500,
                        supportedProviders = setOf("litert"),
                        // GPU is only used where the first load proves it works and is faster (D-026).
                        accelerators = setOf(Accelerator.CPU, Accelerator.GPU),
                    ),
                name = "Qwen3 0.6B",
                fileName = "Qwen3-0.6B.litertlm",
                source = "huggingface.co/litert-community/Qwen3-0.6B, converted from Qwen/Qwen3-0.6B (Alibaba Cloud)",
            ),
        )
}
