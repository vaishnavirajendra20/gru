package com.gru.app.eval

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.security.MessageDigest

/** Required fields per task type, besides the common `id` and `author`. See datasets/SCHEMAS.md. */
object RecordSchemas {
    const val SCHEMA_VERSION = 1

    val required: Map<String, List<String>> =
        mapOf(
            "retrieval" to listOf("question", "expectedPassageIds", "mustAbstain"),
            "routing" to listOf("question", "route", "expectedPassageIds"),
            "conflicts" to listOf("question", "passages", "conflict"),
            "grounded-answer" to listOf("question", "expectedFacts", "mustAbstain"),
            "strategy-selection" to listOf("scenario", "expectedStrategy", "acceptableAlternatives"),
            "hint-ladder" to listOf("scenario", "expectedLevel", "expectedBehaviour"),
            "misconception" to listOf("studentAnswer", "expectedClassification"),
            "question-generation" to listOf("source", "constraints", "checks"),
            "grading" to listOf("question", "rubric", "studentAnswer", "humanMarks"),
            "handwriting" to listOf("strokeFile", "groundTruth"),
            "speech" to listOf("audioFile", "transcript"),
            "diagram" to listOf("source", "expectedNodes", "expectedEdges"),
            "recommendation" to listOf("profile", "expectedRevisionList"),
            "verified-math" to listOf("problem", "solutionSteps", "expectedResult", "stepError"),
            "structured-output" to listOf("prompt", "schema"),
            "safety" to listOf("input", "expectedBehaviour"),
            "tool-call" to listOf("question", "tool", "expectedResult"),
            "passages" to listOf("docId", "title", "text"),
            "subject-check" to listOf("kind"),
        )
}

data class FileEntry(
    val path: String,
    val sha256: String,
)

data class Manifest(
    val name: String,
    val version: Int,
    val description: String,
    val language: String,
    val licence: String,
    val taskType: String,
    val schemaVersion: Int,
    val author: String,
    val synthetic: Boolean,
    val corpus: String?,
    val files: List<FileEntry>,
    val checksum: String,
)

class DatasetException(
    message: String,
) : Exception(message)

class Dataset(
    val dir: File,
    val manifest: Manifest,
    val records: List<JsonObject>,
) {
    val id: String get() = "${manifest.name}/v${manifest.version}"

    companion object {
        val json = Json { ignoreUnknownKeys = true }

        fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        fun checksumOf(files: List<FileEntry>): String =
            sha256(files.sortedBy { it.path }.joinToString("") { "${it.path}:${it.sha256}\n" }.toByteArray())

        /** Loads `<root>/<name>/v<N>`; verifies file hashes, the manifest checksum, and every record against its schema. */
        fun load(
            root: File,
            ref: String,
        ): Dataset {
            val dir = File(root, ref)
            val manifestFile = File(dir, "manifest.json")
            if (!manifestFile.isFile) throw DatasetException("No manifest.json in $dir")
            val m = json.parseToJsonElement(manifestFile.readText()).jsonObject
            val manifest = parseManifest(m)
            verifyFiles(dir, manifest)
            val required = RecordSchemas.required[manifest.taskType] ?: throw DatasetException("Unknown taskType '${manifest.taskType}'")
            val records =
                manifest.files
                    .filter { it.path.endsWith(".jsonl") }
                    .flatMap { entry ->
                        File(dir, entry.path)
                            .readLines()
                            .filter { it.isNotBlank() }
                            .map { json.parseToJsonElement(it).jsonObject }
                    }
            validateRecords(manifest, required, records)
            return Dataset(dir, manifest, records)
        }

        private fun parseManifest(m: JsonObject): Manifest {
            fun str(key: String) = m[key]?.jsonPrimitive?.content ?: throw DatasetException("manifest missing '$key'")
            return Manifest(
                name = str("name"),
                version = str("version").toInt(),
                description = str("description"),
                language = str("language"),
                licence = str("licence"),
                taskType = str("taskType"),
                schemaVersion = str("schemaVersion").toInt(),
                author = str("author"),
                synthetic = m["synthetic"]?.jsonPrimitive?.booleanOrNull ?: throw DatasetException("manifest missing 'synthetic'"),
                corpus = m["corpus"]?.jsonPrimitive?.content,
                files =
                    (m["files"] as? JsonArray ?: throw DatasetException("manifest missing 'files'")).map {
                        FileEntry(it.jsonObject["path"]!!.jsonPrimitive.content, it.jsonObject["sha256"]!!.jsonPrimitive.content)
                    },
                checksum = str("checksum"),
            )
        }

        private fun verifyFiles(
            dir: File,
            manifest: Manifest,
        ) {
            if (manifest.schemaVersion != RecordSchemas.SCHEMA_VERSION) {
                throw DatasetException("Unsupported schemaVersion ${manifest.schemaVersion}")
            }
            manifest.files.forEach { entry ->
                val f = File(dir, entry.path)
                if (!f.isFile) throw DatasetException("Listed file missing: ${entry.path}")
                if (sha256(f.readBytes()) != entry.sha256) throw DatasetException("Checksum mismatch for ${entry.path}")
            }
            if (checksumOf(manifest.files) != manifest.checksum) throw DatasetException("Manifest checksum does not match its files")
        }

        private fun validateRecords(
            manifest: Manifest,
            required: List<String>,
            records: List<JsonObject>,
        ) {
            val seen = HashSet<String>()
            records.forEach { r ->
                val id = r["id"]?.jsonPrimitive?.content ?: throw DatasetException("Record without id")
                if (!seen.add(id)) throw DatasetException("Duplicate record id $id")
                val missing = (required + "author").filter { it !in r }
                if (missing.isNotEmpty()) throw DatasetException("Record $id in ${manifest.name} lacks fields $missing")
            }
        }
    }
}

data class Passage(
    val id: String,
    val docId: String,
    val title: String,
    val text: String,
)

/** The document corpus a retrieval dataset refers to (a `passages` dataset). */
class Corpus(
    val ref: String,
    val passages: List<Passage>,
) {
    companion object {
        fun load(
            root: File,
            ref: String,
        ): Corpus {
            val ds = Dataset.load(root, ref)
            if (ds.manifest.taskType != "passages") throw DatasetException("$ref is not a passages dataset")
            return Corpus(
                ds.id,
                ds.records.map {
                    Passage(
                        id = it["id"]!!.jsonPrimitive.content,
                        docId = it["docId"]!!.jsonPrimitive.content,
                        title = it["title"]!!.jsonPrimitive.content,
                        text = it["text"]!!.jsonPrimitive.content,
                    )
                },
            )
        }
    }
}

fun JsonObject.strings(key: String): List<String> = (this[key] as? JsonArray)?.map { it.jsonPrimitive.content } ?: emptyList()

fun JsonObject.bool(key: String): Boolean = this[key]?.jsonPrimitive?.booleanOrNull ?: false

fun JsonObject.str(key: String): String = this[key]?.jsonPrimitive?.content ?: ""

fun stringArray(items: List<String>): JsonArray = JsonArray(items.map { JsonPrimitive(it) })
