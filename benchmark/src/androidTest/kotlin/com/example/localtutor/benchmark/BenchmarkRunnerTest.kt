package com.example.localtutor.benchmark

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.StatFs
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import kotlin.math.ceil
import kotlin.math.ln

/**
 * Runs the seed retrieval workload on the device and writes `files/benchmarks/<timestamp>-<model>.json`
 * to app-private storage; tools/pull_benchmarks.ps1 pulls it over adb.
 *
 * The lexical BM25 here mirrors tools/eval's reference baseline so host and device numbers are comparable
 * (same datasets, same algorithm). Model metrics stay null until a runtime exists (Stage 2).
 */
class BenchmarkRunnerTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val assets = InstrumentationRegistry.getInstrumentation().context.assets

    private class Passage(
        val id: String,
        val tokens: List<String>,
    )

    @Test
    fun runSeedRetrievalBenchmark() {
        val batteryBefore = battery()
        val thermalBefore = thermalStatus()
        val passagesJson = readLines("seed-docs/v1/passages.jsonl").map { JSONObject(it) }
        val questions = readLines("seed-retrieval/v1/questions.jsonl").map { JSONObject(it) }

        val indexTimes = ArrayList<Double>()
        var index: List<Passage> = emptyList()
        repeat(ITERATIONS) {
            val start = System.nanoTime()
            index = passagesJson.map { Passage(it.getString("id"), tokenize(it.getString("title") + " " + it.getString("text"))) }
            indexTimes += (System.nanoTime() - start) / NANOS_PER_MS / passagesJson.size
        }
        val df = index.flatMap { it.tokens.toSet() }.groupingBy { it }.eachCount()
        val avgLen = index.map { it.tokens.size }.average()

        val searchTimes = ArrayList<Double>()
        var hits = 0
        var answerable = 0
        repeat(ITERATIONS) { iteration ->
            questions.forEach { q ->
                val start = System.nanoTime()
                val ranked = search(q.getString("question"), index, df, avgLen).take(TOP_K)
                searchTimes += (System.nanoTime() - start) / NANOS_PER_MS
                if (iteration == 0 && !q.getBoolean("mustAbstain")) {
                    answerable++
                    val expected = q.getJSONArray("expectedPassageIds").getString(0)
                    if (expected in ranked) hits++
                }
            }
        }
        val batteryAfter = battery()
        val result =
            JSONObject().apply {
                put("resultSchema", 1)
                put("timestamp", Instant.now().toString())
                put("device", deviceInfo())
                put("label", if (isEmulator()) "EMULATOR-ONLY" else "REAL-DEVICE")
                put("workload", "seed-retrieval/v1 on seed-docs/v1, $ITERATIONS iterations, lexical BM25")
                put(
                    "timingsMs",
                    JSONObject().apply {
                        put("indexPerPassageP50", percentile(indexTimes, P50))
                        put("searchP50", percentile(searchTimes, P50))
                        put("searchP90", percentile(searchTimes, P90))
                        put("searchP99", percentile(searchTimes, P99))
                    },
                )
                put("quality", JSONObject().put("recallAt5", hits.toDouble() / answerable).put("answerable", answerable))
                put("memory", memory())
                put(
                    "battery",
                    JSONObject()
                        .put("levelBefore", batteryBefore.first)
                        .put("levelAfter", batteryAfter.first)
                        .put("charging", batteryAfter.second)
                        .put("note", "delta over a short run is not an energy claim"),
                )
                put("thermal", JSONObject().put("before", thermalBefore).put("after", thermalStatus()))
                put("model", JSONObject.NULL)
                put(
                    "modelMetrics",
                    JSONObject().apply {
                        listOf("modelLoadMs", "timeToFirstTokenMs", "tokensPerSecond").forEach { put(it, JSONObject.NULL) }
                        put("reason", "NOT-MEASURED: no model runtime until Stage 2")
                    },
                )
            }
        val dir = File(context.filesDir, "benchmarks").apply { mkdirs() }
        val stamp =
            Instant
                .now()
                .toString()
                .replace(":", "")
                .replace("-", "")
                .substringBefore(".")
        File(dir, "$stamp-${Build.MODEL.replace(Regex("[^A-Za-z0-9]"), "_")}.json").writeText(result.toString(2))
        assertTrue(
            "on-device search must find the expected passage in the top $TOP_K for most questions",
            hits.toDouble() / answerable > MIN_RECALL,
        )
    }

    private fun search(
        question: String,
        index: List<Passage>,
        df: Map<String, Int>,
        avgLen: Double,
    ): List<String> {
        val query = tokenize(question).filter { it !in STOPWORDS }.distinct()
        val n = index.size
        return index
            .map { p ->
                val score =
                    query.sumOf { term ->
                        val tf = p.tokens.count { it == term }
                        if (tf == 0) {
                            0.0
                        } else {
                            val d = df[term] ?: 0
                            ln(1 + (n - d + 0.5) / (d + 0.5)) * tf * (K1 + 1) / (tf + K1 * (1 - B + B * p.tokens.size / avgLen))
                        }
                    }
                p.id to score
            }.filter { it.second > 0.0 }
            .sortedWith(compareByDescending<Pair<String, Double>> { it.second }.thenBy { it.first })
            .map { it.first }
    }

    private fun tokenize(text: String): List<String> =
        text
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }

    private fun readLines(path: String): List<String> =
        assets
            .open(path)
            .bufferedReader()
            .readLines()
            .filter { it.isNotBlank() }

    private fun percentile(
        values: List<Double>,
        p: Double,
    ): Double {
        val sorted = values.sorted()
        return sorted[(ceil(p / 100.0 * sorted.size).toInt().coerceAtLeast(1) - 1).coerceAtMost(sorted.size - 1)]
    }

    private fun isEmulator(): Boolean =
        Build.FINGERPRINT.contains("generic") || Build.FINGERPRINT.contains("emulator") || Build.HARDWARE.contains("ranchu") ||
            Build.HARDWARE.contains("goldfish") || Build.MODEL.contains("Emulator") || Build.MODEL.startsWith("sdk_")

    private fun deviceInfo(): JSONObject {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val stat = StatFs(context.filesDir.path)
        val dm = context.resources.displayMetrics
        return JSONObject().apply {
            put("manufacturer", Build.MANUFACTURER)
            put("model", Build.MODEL)
            put("socModel", if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL else "unknown")
            put("androidRelease", Build.VERSION.RELEASE)
            put("sdkInt", Build.VERSION.SDK_INT)
            put("abis", JSONArray(Build.SUPPORTED_ABIS.toList()))
            put("totalRamMb", mem.totalMem / BYTES_PER_MB)
            put("availRamMbAtStart", mem.availMem / BYTES_PER_MB)
            put("dataFreeMb", stat.availableBytes / BYTES_PER_MB)
            put("screen", "${dm.widthPixels}x${dm.heightPixels}@${dm.densityDpi}dpi")
            put("cores", Runtime.getRuntime().availableProcessors())
        }
    }

    private fun memory(): JSONObject {
        val info = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
        val peakKb =
            File("/proc/self/status")
                .readLines()
                .firstOrNull { it.startsWith("VmHWM") }
                ?.filter { it.isDigit() }
                ?.toLongOrNull()
        return JSONObject().put("totalPssKb", info.totalPss).put("peakResidentKb", peakKb ?: JSONObject.NULL)
    }

    private fun battery(): Pair<Int, Boolean> {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val intent: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) to charging
    }

    private fun thermalStatus(): Int = (context.getSystemService(Context.POWER_SERVICE) as PowerManager).currentThermalStatus

    private companion object {
        const val ITERATIONS = 5
        const val TOP_K = 5
        const val MIN_RECALL = 0.8
        const val NANOS_PER_MS = 1_000_000.0
        const val BYTES_PER_MB = 1024 * 1024
        const val P50 = 50.0
        const val P90 = 90.0
        const val P99 = 99.0
        const val K1 = 1.5
        const val B = 0.75
        val STOPWORDS =
            setOf(
                "the",
                "a",
                "an",
                "is",
                "are",
                "was",
                "were",
                "of",
                "in",
                "on",
                "at",
                "to",
                "for",
                "and",
                "or",
                "what",
                "which",
                "who",
                "how",
                "why",
                "when",
                "does",
                "do",
                "did",
                "it",
                "its",
                "that",
                "this",
                "with",
                "by",
                "as",
                "be",
                "from",
                "can",
                "will",
                "than",
                "has",
                "have",
                "into",
                "about",
                "per",
                "one",
                "two",
            )
    }
}
