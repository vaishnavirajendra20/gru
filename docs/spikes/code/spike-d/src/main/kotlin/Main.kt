package spiked

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.math.ceil

class Rec(val id: String, val kind: String, val problem: String, val steps: List<String>, val expected: String, val errorIndex: Int?)

fun load(file: File): List<Rec> =
    file.readLines().filter { it.isNotBlank() }.map {
        val o = Json.parseToJsonElement(it).jsonObject
        val err = o["stepError"]
        Rec(
            o["id"]!!.jsonPrimitive.content, o["kind"]!!.jsonPrimitive.content, o["problem"]!!.jsonPrimitive.content,
            (o["solutionSteps"] as JsonArray).map { s -> s.jsonPrimitive.content }, o["expectedResult"]!!.jsonPrimitive.content,
            if (err == null || err is JsonNull) null else (err as JsonObject)["index"]!!.jsonPrimitive.content.toInt(),
        )
    }

/** Recompute the answer from the problem text only. */
fun solveProblem(r: Rec): Any =
    when (r.kind) {
        "linear", "quadratic" -> Engine.solve(Engine.equation(r.problem.removePrefix("Solve ").removeSuffix(".")))
        "derivative" -> Engine.parse(r.problem.substringAfter("f(x) =").removeSuffix(".")).derivative()
        "integral" -> {
            val m = Regex("integral of (.+) dx from 0 to (\\d+)").find(r.problem)!!
            val f = Engine.parse(m.groupValues[1]).antiderivative()
            f.eval(Engine.parseRational(m.groupValues[2])) - f.eval(Q.ZERO)
        }
        "fractions" -> {
            val m = Regex("(\\d+)/(\\d+) \\+ (\\d+)/(\\d+)").find(r.problem)!!
            val (a, b, c, d) = m.destructured
            Engine.parseRational("$a/$b") + Engine.parseRational("$c/$d")
        }
        else -> error("unknown kind ${r.kind}")
    }

fun parseExpected(r: Rec): Any =
    when (r.kind) {
        "linear", "quadratic" -> Solutions.Exact(Engine.parseRootList(r.expected))
        "derivative" -> Engine.parse(r.expected)
        else -> Engine.parseRational(r.expected)
    }

/** true = consistent, false = inconsistent, null = not checkable by this spike's patterns. */
fun checkStep(r: Rec, step: String, answer: Any): Boolean? =
    try {
        when (r.kind) {
            "linear", "quadratic" -> checkRootStep(step, answer as Solutions.Exact)
            "derivative" -> checkDerivativeStep(r, step)
            "integral" -> checkIntegralStep(r, step, answer as Q)
            "fractions" -> checkFractionStep(r, step, answer as Q)
            else -> null
        }
    } catch (e: ParseError) {
        false
    } catch (e: NumberFormatException) {
        false
    }

fun checkRootStep(step: String, expected: Solutions.Exact): Boolean? =
    when {
        step.startsWith("x = ") && " or " in step || step.matches(Regex("x = -?\\d+(/\\d+)?")) -> Engine.parseRootList(step) == expected.roots
        "=" in step -> Engine.solve(Engine.equation(step.substringAfter(":"))) == expected
        else -> null
    }

fun checkDerivativeStep(r: Rec, step: String): Boolean? {
    val f = Engine.parse(r.problem.substringAfter("f(x) =").removeSuffix("."))
    Regex("d/dx of (.+) is (.+)").matchEntire(step)?.let { return Engine.parse(it.groupValues[1]).derivative() == Engine.parse(it.groupValues[2]) }
    if (step.startsWith("f'(x) =")) return f.derivative() == Engine.parse(step.substringAfter("="))
    return null
}

fun checkIntegralStep(r: Rec, step: String, answer: Q): Boolean? {
    val m = Regex("integral of (.+) dx from 0 to (\\d+)").find(r.problem)!!
    val integrand = Engine.parse(m.groupValues[1])
    val f = integrand.antiderivative()
    Regex("Antiderivative: (.+)").matchEntire(step)?.let { return Engine.parse(it.groupValues[1]).derivative() == integrand }
    Regex("At x = (\\d+): (.+)").matchEntire(step)?.let { return Engine.parse(it.groupValues[2]).constant == f.eval(Engine.parseRational(it.groupValues[1])) }
    Regex("At x = (\\d+) the value is (.+)").matchEntire(step)?.let { return Engine.parseRational(it.groupValues[2]) == f.eval(Engine.parseRational(it.groupValues[1])) }
    if (step.startsWith("Result =")) return Engine.parseRational(step.substringAfter("=")) == answer
    return null
}

fun checkFractionStep(r: Rec, step: String, answer: Q): Boolean? {
    val m = Regex("(\\d+)/(\\d+) \\+ (\\d+)/(\\d+)").find(r.problem)!!
    val b = m.groupValues[2].toBigInteger(); val d = m.groupValues[4].toBigInteger()
    Regex("Common denominator (\\d+)").matchEntire(step)?.let {
        val den = it.groupValues[1].toBigInteger()
        return den.mod(b).signum() == 0 && den.mod(d).signum() == 0
    }
    Regex("(\\d+/\\d+) \\+ (\\d+/\\d+)").matchEntire(step)?.let { return Engine.parseRational(it.groupValues[1]) + Engine.parseRational(it.groupValues[2]) == answer }
    Regex("= (\\d+/\\d+)").matchEntire(step)?.let { return Engine.parseRational(it.groupValues[1]) == answer }
    Regex("Simplify: (.+)").matchEntire(step)?.let { return Engine.parseRational(it.groupValues[1]) == answer }
    return null
}

fun percentile(values: List<Double>, p: Double): Double {
    val s = values.sorted()
    return s[(ceil(p / 100 * s.size).toInt().coerceAtLeast(1) - 1).coerceAtMost(s.size - 1)]
}

fun main() {
    val recs = load(File("datasets/verified-math/v1/problems.jsonl"))
    val t0 = System.nanoTime()
    solveProblem(recs.first())
    val firstCallMs = (System.nanoTime() - t0) / 1e6

    var correct = 0
    var detected = 0
    var injected = 0
    var falseFlags = 0
    var unchecked = 0
    val failures = mutableListOf<String>()
    for (r in recs) {
        val answer = try { solveProblem(r) } catch (e: Exception) { failures += "${r.id}: solve failed ${e.message}"; continue }
        if (answer == parseExpected(r)) correct++ else failures += "${r.id}: wrong result $answer vs ${r.expected}"
        val flagged = r.steps.indices.filter { checkStep(r, r.steps[it], parseExpected(r)) == false }
        unchecked += r.steps.indices.count { checkStep(r, r.steps[it], parseExpected(r)) == null }
        if (r.errorIndex != null) {
            injected++
            if (r.errorIndex in flagged) detected++ else failures += "${r.id}: injected error at ${r.errorIndex} missed (flagged $flagged)"
        } else if (flagged.isNotEmpty()) {
            falseFlags++
            failures += "${r.id}: false flag at $flagged"
        }
    }

    repeat(30) { recs.forEach { r -> solveProblem(r); r.steps.forEach { s -> checkStep(r, s, parseExpected(r)) } } } // warm-up
    val perCall = mutableMapOf<String, MutableList<Double>>()
    repeat(200) {
        for (r in recs) {
            val start = System.nanoTime()
            solveProblem(r)
            val exp = parseExpected(r)
            r.steps.forEach { s -> checkStep(r, s, exp) }
            perCall.getOrPut(r.kind) { mutableListOf() } += (System.nanoTime() - start) / 1e6
        }
    }
    val all = perCall.values.flatten()
    val json = buildString {
        appendLine("{")
        appendLine("""  "label": "HOST-JVM (${System.getProperty("os.name")}, java ${System.getProperty("java.version")}); Android timing not measured",""")
        appendLine("""  "records": ${recs.size}, "resultCorrect": $correct, "injectedErrors": $injected, "detected": $detected,""")
        appendLine("""  "falseFlagsOnCorrect": $falseFlags, "uncheckedSteps": $unchecked, "firstCallMs": ${"%.2f".format(firstCallMs)},""")
        appendLine("""  "warmLatencyMsPerProblem": {"p50": ${"%.4f".format(percentile(all, 50.0))}, "p99": ${"%.4f".format(percentile(all, 99.0))}, "max": ${"%.4f".format(all.max())}},""")
        appendLine("""  "p99ByKind": {${perCall.entries.joinToString(", ") { "\"${it.key}\": ${"%.4f".format(percentile(it.value, 99.0))}" }}},""")
        appendLine("""  "failures": [${failures.joinToString(", ") { "\"" + it.replace("\"", "'") + "\"" }}]""")
        appendLine("}")
    }
    File("docs/spikes/results").mkdirs()
    File("docs/spikes/results/spike-d-host.json").writeText(json)
    print(json)
}
