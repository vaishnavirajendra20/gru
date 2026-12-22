package com.gru.app.core.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * A model the app offers, at one version. [fileName] is what the student looks for when importing; [source] credits
 * its origin. [older] are earlier versions that can still be imported or kept for rolling back, newest first.
 */
data class CatalogueModel(
    val asset: ModelAsset,
    val name: String,
    val fileName: String,
    val source: String,
    val older: List<CatalogueModel> = emptyList(),
) {
    /** This version and all earlier ones, newest first. */
    val releases: List<CatalogueModel> get() = listOf(this) + older
}

/**
 * The catalogue shipped inside the app as `model_catalog.json`, so it is covered by the app's signature (D-027).
 * A model file is accepted only if its size and SHA-256 match a release exactly.
 */
object ModelCatalogue {
    private const val SCHEMA = 1

    val models: List<CatalogueModel> by lazy {
        val stream = requireNotNull(ModelCatalogue::class.java.getResourceAsStream("/model_catalog.json"))
        parse(stream.bufferedReader().use { it.readText() })
    }

    /** Throws on anything unexpected: a broken catalogue is a broken build. */
    fun parse(json: String): List<CatalogueModel> {
        val root = Json.parseToJsonElement(json).jsonObject
        require(root.getValue("schemaVersion").jsonPrimitive.int == SCHEMA) { "unknown catalogue schema" }
        val models = root.getValue("models").jsonArray.map { entry(it.jsonObject) }
        require(models.map { it.asset.id }.toSet().size == models.size) { "duplicate model id" }
        return models
    }

    private fun entry(model: JsonObject): CatalogueModel {
        val releases = model.getValue("releases").jsonArray.map { release(model, it.jsonObject) }
        require(releases.map { it.asset.version }.toSet().size == releases.size) { "duplicate version" }
        return releases.first().copy(older = releases.drop(1))
    }

    private fun release(
        model: JsonObject,
        release: JsonObject,
    ): CatalogueModel {
        fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

        fun texts(key: String) =
            model
                .getValue(key)
                .jsonArray
                .map(JsonElement::jsonPrimitive)
                .map { it.content }
                .toSet()

        val asset =
            ModelAsset(
                id = safe(model.text("id")),
                version = safe(release.text("version")),
                family = model.text("family"),
                quantization = model.text("quantization"),
                sizeBytes = release.getValue("sizeBytes").jsonPrimitive.long,
                sha256 = release.text("sha256"),
                contextLength = model.getValue("contextLength").jsonPrimitive.int,
                languages = texts("languages"),
                licenceId = model.text("licenceId"),
                minRamMb = model.getValue("minRamMb").jsonPrimitive.int,
                supportedProviders = texts("providers"),
                accelerators = texts("accelerators").map(Accelerator::valueOf).toSet(),
                purpose = model["purpose"]?.let { ModelPurpose.valueOf(it.jsonPrimitive.content) } ?: ModelPurpose.LANGUAGE,
            )
        return CatalogueModel(asset, model.text("name"), safe(release.text("fileName")), model.text("source"))
    }

    /** Ids, versions and file names become folder and file names. */
    private fun safe(name: String): String {
        require(name.matches(Regex("[A-Za-z0-9._-]+")) && !name.startsWith(".")) { "unsafe name in catalogue" }
        return name
    }
}
