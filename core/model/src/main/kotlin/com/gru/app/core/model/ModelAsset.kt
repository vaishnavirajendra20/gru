package com.gru.app.core.model

/** LANGUAGE models answer and are loaded by the student; SEARCH models only turn text into vectors. */
enum class ModelPurpose { LANGUAGE, SEARCH, READING, FORMULA, QUESTIONS, HANDWRITING, SPEECH }

/** Where inference runs. */
enum class Accelerator { CPU, GPU, NPU }

/** A model file the app knows about (plan T2.3.2). Nothing here is specific to one runtime. */
data class ModelAsset(
    val id: String,
    val version: String,
    val family: String,
    val quantization: String,
    val sizeBytes: Long,
    val sha256: String,
    val contextLength: Int,
    val languages: Set<String>,
    val licenceId: String,
    val minRamMb: Int,
    val supportedProviders: Set<String>,
    val accelerators: Set<Accelerator>,
    val purpose: ModelPurpose = ModelPurpose.LANGUAGE,
)
