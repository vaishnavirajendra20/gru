package com.gru.app.eval

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.time.Instant
import kotlin.system.exitProcess

private const val EXIT_OK = 0
private const val EXIT_REGRESSION = 1
private const val EXIT_ERROR = 2
private const val DEFAULT_TOLERANCE = 0.02

private class Options(
    val dataset: String,
    val component: String,
    val datasetsDir: File,
    val outDir: File,
    val tolerance: Double,
    val seed: Long,
    val acceptBaseline: Boolean,
    val baselineDir: File,
    val predictions: File?,
)

private fun parse(args: Array<String>): Options {
    val values = HashMap<String, String>()
    var accept = false
    var i = 0
    while (i < args.size) {
        when (val a = args[i]) {
            "--accept-baseline" -> {
                accept = true
            }

            else -> {
                require(a.startsWith("--") && i + 1 < args.size) { "Bad argument: $a" }
                values[a.removePrefix("--")] = args[++i]
            }
        }
        i++
    }
    return Options(
        dataset = requireNotNull(values["dataset"]) { "--dataset <name/vN> is required" },
        component = requireNotNull(values["component"]) { "--component <id> is required" },
        datasetsDir = File(values["datasets-dir"] ?: "datasets"),
        outDir = File(values["out"] ?: "docs/eval-results"),
        tolerance = values["tolerance"]?.toDouble() ?: DEFAULT_TOLERANCE,
        seed = values["seed"]?.toLong() ?: Runner.DEFAULT_SEED,
        acceptBaseline = accept,
        baselineDir =
            File(values["baseline-dir"] ?: "docs/eval-results/baseline").takeIf { "baseline-dir" in values || "out" !in values }
                ?: File(values.getValue("out"), "baseline"),
        predictions = values["predictions"]?.let(::File),
    )
}

fun main(args: Array<String>) {
    exitProcess(execute(args))
}

internal fun execute(
    args: Array<String>,
    components: List<Evaluable> = defaultComponents(),
): Int =
    try {
        run(parse(args), components)
    } catch (e: IllegalArgumentException) {
        System.err.println("ERROR: ${e.message}")
        EXIT_ERROR
    } catch (e: DatasetException) {
        System.err.println("DATASET ERROR: ${e.message}")
        EXIT_ERROR
    }

private fun run(
    o: Options,
    components: List<Evaluable>,
): Int {
    val all = components + listOfNotNull(o.predictions?.let(::ReplayComponent))
    val component = all.firstOrNull { it.component == o.component }
    requireNotNull(component) { "Unknown component '${o.component}'. Known: ${all.joinToString { it.component }}" }
    val dataset = Dataset.load(o.datasetsDir, o.dataset)
    val result = Runner(o.datasetsDir, o.seed).run(dataset, component)
    val stamp = Runner.timestampFormat.format(Instant.now())
    o.outDir.mkdirs()
    val out = File(o.outDir, "$stamp-${component.component}-${dataset.manifest.name}.json")
    val baselineFile = File(o.baselineDir, "${dataset.manifest.name}-v${dataset.manifest.version}-${component.component}.json")
    val regressions =
        if (baselineFile.isFile && !o.acceptBaseline) {
            checkBaseline(baselineFile, dataset, result, o.tolerance)
        } else {
            emptyList()
        }
    val withComparison =
        JsonObject(
            result.json +
                (
                    "comparison" to
                        buildJsonObject {
                            put("baselineFile", if (baselineFile.isFile) baselineFile.path else "none")
                            put("tolerance", o.tolerance)
                            put("regressions", stringArray(regressions))
                            put("status", if (regressions.isEmpty()) "PASS" else "FAIL")
                        }
                ),
        )
    out.writeText(Runner.render(withComparison))
    println("Result written: ${out.path}")
    result.metrics.forEach { (k, v) -> println("  %-22s %.4f".format(k, v)) }
    if (o.acceptBaseline) {
        baselineFile.parentFile.mkdirs()
        baselineFile.writeText(Runner.render(withComparison))
        println("Baseline accepted: ${baselineFile.path}")
    }
    return report(regressions, baselineFile)
}

private fun checkBaseline(
    baselineFile: File,
    dataset: Dataset,
    result: RunResult,
    tolerance: Double,
): List<String> {
    val baseJson = Dataset.json.parseToJsonElement(baselineFile.readText()) as JsonObject
    val baseChecksum = (baseJson["dataset"] as JsonObject).str("checksum")
    if (baseChecksum != dataset.manifest.checksum) {
        return listOf("dataset checksum changed since the baseline; review and re-accept with --accept-baseline")
    }
    return Runner.compare(result.metrics, Runner.baselineMetrics(baselineFile), tolerance)
}

private fun report(
    regressions: List<String>,
    baselineFile: File,
): Int {
    if (!baselineFile.isFile) {
        println("No baseline yet: run with --accept-baseline after reviewing this result.")
        return EXIT_OK
    }
    if (regressions.isEmpty()) {
        println("Baseline comparison: PASS")
        return EXIT_OK
    }
    regressions.forEach { System.err.println("REGRESSION: $it") }
    return EXIT_REGRESSION
}
