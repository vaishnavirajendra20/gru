package com.gru.app.core.teaching

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** One approved way of teaching, as data (plan T5.8.1). The running app reads it and never changes it. */
data class Strategy(
    val id: String,
    val version: String,
    val status: String,
    val name: String,
    val purpose: String,
    val procedure: List<String>,
    val whenNotToUse: List<String>,
    val limitations: List<String>,
    /** Titles of the sources it rests on. */
    val sources: List<String>,
) {
    /** As it is recorded: "id@1.0.0". */
    val ref get() = "$id@$version"
}

/** The strategies of the current release, and the rules that pick one. */
object StrategyLibrary {
    private val all: Map<String, Strategy> by lazy {
        read("release.json")
            .getValue("strategies")
            .jsonObject.keys
            .associateWith(::load)
    }

    private val selection by lazy {
        val file = read("rules/selection-v1.json")
        val rules =
            file.getValue("rules").jsonArray.map {
                it.jsonObject.text("when") to it.jsonObject.text("strategy")
            }
        rules to file.text("otherwise")
    }

    fun strategies(): Collection<Strategy> = all.values

    fun strategy(id: String): Strategy = requireNotNull(all[id]) { "no strategy $id" }

    /** The strategy of the first rule whose signal is among [signals] (plan T5.8.3). */
    fun select(signals: Set<String>): Strategy {
        val (rules, otherwise) = selection
        return strategy(rules.firstOrNull { it.first in signals }?.second ?: otherwise)
    }

    private fun load(id: String): Strategy {
        val file = read("strategies/$id.json")

        fun list(key: String) = file.getValue(key).jsonArray.map { it.jsonPrimitive.content }
        return Strategy(
            file.text("id"),
            file.text("version"),
            file.text("status"),
            file.text("name"),
            file.text("purpose"),
            list("procedure"),
            list("whenNotToUse"),
            list("limitations"),
            file.getValue("researchRefs").jsonArray.map { it.jsonObject.text("title") },
        )
    }

    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

    private fun read(path: String): JsonObject {
        val stream = requireNotNull(StrategyLibrary::class.java.getResourceAsStream("/$path")) { "no $path" }
        return Json.parseToJsonElement(stream.bufferedReader().use { it.readText() }).jsonObject
    }
}
