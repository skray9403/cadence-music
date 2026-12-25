package com.cadence.music.applebridge

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class ExtensionCatalogParseResult(
    val manifests: List<ExtensionManifest>,
    val rejectedEntries: List<String>,
)

/**
 * Pure-Kotlin JSON parser for Laya-style extension catalog manifests with strict schema
 * and capability allowlist validation. Malformed or unsupported entries are safely rejected.
 */
object ExtensionManifestParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
    }

    private val ID_PATTERN = Regex("""^[a-zA-Z0-9._-]{3,128}$""")
    private val ALLOWED_CAPABILITIES: Map<String, ExtensionCapability> =
        ExtensionCapability.entries.associateBy { it.name }

    fun parseCatalog(jsonBody: String): ExtensionCatalogParseResult {
        val root = runCatching { json.parseToJsonElement(jsonBody) }.getOrNull()
            ?: return ExtensionCatalogParseResult(emptyList(), listOf("Invalid JSON catalog payload"))

        val itemsArray: JsonArray = when (root) {
            is JsonArray -> root
            is JsonObject -> root["extensions"]?.jsonArray
                ?: return ExtensionCatalogParseResult(emptyList(), listOf("Missing 'extensions' array"))
            else -> return ExtensionCatalogParseResult(emptyList(), listOf("Catalog root must be object or array"))
        }

        val valid = mutableListOf<ExtensionManifest>()
        val rejected = mutableListOf<String>()

        itemsArray.forEachIndexed { idx, elem ->
            val obj = elem as? JsonObject
            if (obj == null) {
                rejected.add("Entry #$idx is not a JSON object")
                return@forEachIndexed
            }
            parseSingleObject(obj, idx, valid, rejected)
        }

        return ExtensionCatalogParseResult(manifests = valid, rejectedEntries = rejected)
    }

    private fun parseSingleObject(
        obj: JsonObject,
        idx: Int,
        valid: MutableList<ExtensionManifest>,
        rejected: MutableList<String>,
    ) {
        val id = obj["id"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (!ID_PATTERN.matches(id)) {
            rejected.add("Entry #$idx has invalid id '$id'")
            return
        }
        val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val version = obj["version"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val author = obj["author"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (name.isEmpty() || version.isEmpty() || author.isEmpty()) {
            rejected.add("Entry '$id' missing required name/version/author")
            return
        }

        val rawCaps = runCatching { obj["capabilities"]?.jsonArray }.getOrNull()
        if (rawCaps == null || rawCaps.isEmpty()) {
            rejected.add("Entry '$id' missing non-empty capabilities array")
            return
        }

        val capabilities = mutableSetOf<ExtensionCapability>()
        for (capElem in rawCaps) {
            val capName = runCatching { capElem.jsonPrimitive.contentOrNull }.getOrNull()?.trim()?.uppercase().orEmpty()
            val mapped = ALLOWED_CAPABILITIES[capName]
            if (mapped == null) {
                rejected.add("Entry '$id' contains unsupported capability '$capName'")
                return
            }
            capabilities.add(mapped)
        }

        val priority = obj["priority"]?.jsonPrimitive?.intOrNull ?: 0
        val enabled = obj["enabled"]?.jsonPrimitive?.booleanOrNull ?: true
        val requiresAuth = obj["requiresAuth"]?.jsonPrimitive?.booleanOrNull ?: false
        val homepageUrl = obj["homepageUrl"]?.jsonPrimitive?.contentOrNull
            ?.trim()
            ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }

        valid.add(
            ExtensionManifest(
                id = id,
                name = name,
                version = version,
                author = author,
                capabilities = capabilities,
                priority = priority,
                enabled = enabled,
                requiresAuth = requiresAuth,
                homepageUrl = homepageUrl,
            )
        )
    }
}
