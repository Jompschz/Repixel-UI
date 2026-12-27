package com.example.data

import com.example.model.AppShapeCategory
import com.example.model.IconShape
import com.example.model.ReiCategoryRule
import com.example.model.ReiCategoryShapesConfig
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight, zero-dependency JSON serializer for [ReiCategoryShapesConfig].
 * Guarantees that built-in categories (Games, System, Messaging) are always present
 * in canonical order while preserving user-customized shapes, app inclusions/exclusions,
 * and custom categories.
 */
object ReiCategoryConfigCodec {

    private const val KEY_ID = "id"
    private const val KEY_NAME = "name"
    private const val KEY_BUILTIN = "builtIn"
    private const val KEY_SHAPE = "shape"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_INCLUDED = "included"
    private const val KEY_EXCLUDED = "excluded"

    fun encode(config: ReiCategoryShapesConfig): String {
        val array = JSONArray()
        config.rules.forEach { rule ->
            val obj = JSONObject().apply {
                put(KEY_ID, rule.id)
                put(KEY_NAME, rule.name)
                if (rule.builtInCategory != null) {
                    put(KEY_BUILTIN, rule.builtInCategory.name)
                }
                put(KEY_SHAPE, rule.shape.name)
                put(KEY_ENABLED, rule.enabled)
                put(KEY_INCLUDED, JSONArray(rule.includedComponentKeys.toList()))
                put(KEY_EXCLUDED, JSONArray(rule.excludedComponentKeys.toList()))
            }
            array.put(obj)
        }
        return array.toString()
    }

    fun decode(rawJson: String?): ReiCategoryShapesConfig {
        if (rawJson.isNullOrBlank()) return ReiCategoryShapesConfig()
        val parsed = runCatching {
            val array = JSONArray(rawJson)
            buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val id = obj.optString(KEY_ID).trim()
                    if (id.isEmpty()) continue
                    val builtInName = obj.optString(KEY_BUILTIN, "").trim()
                    val builtIn = AppShapeCategory.entries.firstOrNull {
                        it != AppShapeCategory.DEFAULT && it.name == builtInName
                    }
                    val shape = IconShape.fromPersistedName(
                        obj.optString(KEY_SHAPE, "").ifBlank { null }
                    )
                    val enabled = obj.optBoolean(KEY_ENABLED, true)
                    val name = obj.optString(KEY_NAME, "").trim()
                    val included = parseStringSet(obj.optJSONArray(KEY_INCLUDED))
                    val excluded = parseStringSet(obj.optJSONArray(KEY_EXCLUDED))
                    if (builtIn == null && name.isEmpty()) continue
                    add(
                        ReiCategoryRule(
                            id = id,
                            name = name,
                            builtInCategory = builtIn,
                            shape = shape,
                            enabled = enabled,
                            includedComponentKeys = included,
                            excludedComponentKeys = excluded,
                        )
                    )
                }
            }
        }.getOrElse { return ReiCategoryShapesConfig() }

        val parsedById = parsed.associateBy { it.id }
        val defaults = ReiCategoryShapesConfig.defaultRules()
        val builtInRules = defaults.map { defaultRule ->
            val saved = parsedById[defaultRule.id]
            if (saved != null) {
                defaultRule.copy(
                    shape = saved.shape,
                    enabled = saved.enabled,
                    includedComponentKeys = saved.includedComponentKeys,
                    excludedComponentKeys = saved.excludedComponentKeys,
                )
            } else {
                defaultRule
            }
        }
        val builtInIds = defaults.mapTo(HashSet()) { it.id }
        val customRules = parsed.filter { it.id !in builtInIds && !it.isBuiltIn }
        return ReiCategoryShapesConfig(rules = builtInRules + customRules)
    }

    private fun parseStringSet(array: JSONArray?): Set<String> {
        if (array == null || array.length() == 0) return emptySet()
        val result = LinkedHashSet<String>(array.length())
        for (i in 0 until array.length()) {
            val value = array.optString(i).trim()
            if (value.isNotEmpty()) {
                result += value
            }
        }
        return result
    }
}
