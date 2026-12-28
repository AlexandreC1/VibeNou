package com.vibenou.core.firebase

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private fun value(kind: String, content: JsonElement) = JsonObject(mapOf(kind to content))

internal val nothing = value("nullValue", JsonNull)
internal fun text(content: String) = value("stringValue", JsonPrimitive(content))
internal fun number(content: Int) = value("integerValue", JsonPrimitive(content.toString()))
internal fun flag(content: Boolean) = value("booleanValue", JsonPrimitive(content))
internal fun bytes(content: String) = value("bytesValue", JsonPrimitive(content))
internal fun list(content: List<JsonElement>) = value("arrayValue", JsonObject(mapOf("values" to JsonArray(content))))
internal fun map(content: Map<String, JsonElement>) = value("mapValue", JsonObject(mapOf("fields" to JsonObject(content))))

private fun JsonObject.raw(name: String, kind: String) = get(name)?.jsonObject?.get(kind)

internal fun JsonObject.text(name: String) = raw(name, "stringValue")?.jsonPrimitive?.content.orEmpty()
internal fun JsonObject.number(name: String) = raw(name, "integerValue")?.jsonPrimitive?.content?.toIntOrNull()
internal fun JsonObject.flag(name: String) = raw(name, "booleanValue")?.jsonPrimitive?.content == "true"
internal fun JsonObject.stamp(name: String) = raw(name, "timestampValue")?.jsonPrimitive?.content.orEmpty()
internal fun JsonObject.bytes(name: String) = raw(name, "bytesValue")?.jsonPrimitive?.content
internal fun JsonObject.child(name: String) =
    raw(name, "mapValue")?.jsonObject?.get("fields")?.jsonObject ?: JsonObject(emptyMap())
internal fun JsonObject.texts(name: String): List<String> =
    raw(name, "arrayValue")?.jsonObject?.get("values")?.jsonArray
        ?.mapNotNull { it.jsonObject["stringValue"]?.jsonPrimitive?.content }.orEmpty()
internal fun JsonObject.children(name: String): List<JsonObject> =
    raw(name, "arrayValue")?.jsonObject?.get("values")?.jsonArray
        ?.mapNotNull { it.jsonObject["mapValue"]?.jsonObject?.get("fields")?.jsonObject }.orEmpty()
