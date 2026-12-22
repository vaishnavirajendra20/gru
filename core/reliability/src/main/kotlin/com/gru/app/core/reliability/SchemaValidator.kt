package com.gru.app.core.reliability

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Checks a value against the part of JSON Schema the app uses. A keyword it does not know is a programming error, so
 * no constraint is ever silently ignored. Problems name the path and the rule, never the value.
 */
object SchemaValidator {
    private val known =
        setOf(
            "type",
            "properties",
            "required",
            "additionalProperties",
            "items",
            "enum",
            "minLength",
            "maxLength",
            "minimum",
            "maximum",
            "minItems",
            "maxItems",
            "title",
            "description",
        )

    fun problems(
        schema: JsonObject,
        value: JsonElement,
        path: String = "$",
    ): List<String> {
        require(known.containsAll(schema.keys)) { "unsupported schema keyword in ${schema.keys - known}" }
        val type = schema["type"]?.jsonPrimitive?.content
        if (type != null && !matches(type, value)) return listOf("$path must be $type")
        val allowed = schema["enum"]?.jsonArray
        if (allowed != null && value !in allowed) return listOf("$path must be one of $allowed")
        return when (value) {
            is JsonObject -> objectProblems(schema, value, path)
            is JsonArray -> arrayProblems(schema, value, path)
            is JsonPrimitive -> primitiveProblems(schema, value, path)
        }
    }

    private fun matches(
        type: String,
        value: JsonElement,
    ): Boolean {
        val plain = (value as? JsonPrimitive)?.takeUnless { it.isString || it == JsonNull }?.content
        return when (type) {
            "object" -> value is JsonObject
            "array" -> value is JsonArray
            "string" -> value is JsonPrimitive && value.isString
            "integer" -> plain?.toLongOrNull() != null
            "number" -> plain?.toDoubleOrNull()?.isFinite() == true
            "boolean" -> plain == "true" || plain == "false"
            "null" -> value == JsonNull
            else -> throw IllegalArgumentException("unsupported schema type $type")
        }
    }

    private fun objectProblems(
        schema: JsonObject,
        value: JsonObject,
        path: String,
    ): List<String> {
        val properties = schema["properties"]?.jsonObject ?: JsonObject(emptyMap())
        val missing =
            schema["required"]
                ?.jsonArray
                .orEmpty()
                .map { it.jsonPrimitive.content }
                .filterNot { it in value }
        val closed = schema["additionalProperties"]?.jsonPrimitive?.content == "false"
        val extra = if (closed) value.keys - properties.keys else emptySet()
        return missing.map { "$path.$it is missing" } +
            listOfNotNull("$path has unknown fields".takeIf { extra.isNotEmpty() }) +
            properties.flatMap { (name, rule) ->
                value[name]?.let { problems(rule.jsonObject, it, "$path.$name") }.orEmpty()
            }
    }

    private fun arrayProblems(
        schema: JsonObject,
        value: JsonArray,
        path: String,
    ): List<String> {
        val items = schema["items"]?.jsonObject
        return lengthProblems(schema, value.size, "Items", path) +
            value.flatMapIndexed { i, item -> items?.let { problems(it, item, "$path[$i]") }.orEmpty() }
    }

    private fun primitiveProblems(
        schema: JsonObject,
        value: JsonPrimitive,
        path: String,
    ): List<String> {
        if (value.isString) return lengthProblems(schema, value.content.length, "Length", path)
        val number = value.content.toDoubleOrNull() ?: return emptyList()
        val low = schema["minimum"]?.jsonPrimitive?.content?.toDouble()
        val high = schema["maximum"]?.jsonPrimitive?.content?.toDouble()
        return listOfNotNull(
            "$path is below $low".takeIf { low != null && number < low },
            "$path is above $high".takeIf { high != null && number > high },
        )
    }

    private fun lengthProblems(
        schema: JsonObject,
        size: Int,
        kind: String,
        path: String,
    ): List<String> {
        val low = schema["min$kind"]?.jsonPrimitive?.int
        val high = schema["max$kind"]?.jsonPrimitive?.int
        return listOfNotNull(
            "$path is shorter than $low".takeIf { low != null && size < low },
            "$path is longer than $high".takeIf { high != null && size > high },
        )
    }
}
