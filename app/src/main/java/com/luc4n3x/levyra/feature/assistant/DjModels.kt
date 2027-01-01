package com.luc4n3x.levyra.feature.assistant

import okhttp3.Request
import org.json.JSONObject

private const val GEMINI_MODELS = "https://generativelanguage.googleapis.com/v1beta/models"
private val modelId = Regex("[A-Za-z0-9][A-Za-z0-9._:/-]{0,159}")
private val geminiId = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,159}")

internal val AssistantAiProvider.defaultModel: String
    get() = when (this) {
        AssistantAiProvider.Offline -> ""
        AssistantAiProvider.Gemini -> "gemini-3.5-flash-lite"
        else -> requireNotNull(chatRoute).second
    }

internal fun AssistantAiProvider.acceptsModel(id: String): Boolean {
    if (".." in id || "//" in id) return false
    return when (this) {
        AssistantAiProvider.Offline -> false
        AssistantAiProvider.Gemini -> geminiId.matches(id)
        else -> modelId.matches(id)
    }
}

internal fun geminiGenerationUrl(model: String): String {
    require(AssistantAiProvider.Gemini.acceptsModel(model))
    return "$GEMINI_MODELS/$model:generateContent"
}

internal fun AssistantAiProvider.modelRequest(key: String): Request? {
    if (this == AssistantAiProvider.Offline) return null
    return if (this == AssistantAiProvider.Gemini) {
        Request.Builder().url("$GEMINI_MODELS?pageSize=1000").header("x-goog-api-key", key).build()
    } else {
        val base = requireNotNull(chatRoute).first.removeSuffix("/chat/completions")
        Request.Builder().url("$base/models").header("Authorization", "Bearer $key").build()
    }
}

internal fun AssistantAiProvider.parseModels(body: String): List<String> = catalogModels(body).map { it.id }

internal fun AssistantAiProvider.catalogModels(body: String): List<DjModel> {
    val gemini = this == AssistantAiProvider.Gemini
    val entries = JSONObject(body).optJSONArray(if (gemini) "models" else "data") ?: return emptyList()
    val ids = mutableMapOf<String, DjModel>()
    for (index in 0 until entries.length()) {
        val entry = entries.optJSONObject(index) ?: continue
        val id = if (gemini) {
            val methods = entry.optJSONArray("supportedGenerationMethods") ?: continue
            if ((0 until methods.length()).none { methods.optString(it) == "generateContent" }) continue
            entry.optString("name").removePrefix("models/")
        } else {
            if (!entry.optBoolean("active", true)) continue
            val outputs = entry.optJSONObject("architecture")?.optJSONArray("output_modalities")
            if (outputs != null && (0 until outputs.length()).none { outputs.optString(it) == "text" }) continue
            entry.optString("id")
        }
        if (acceptsModel(id)) ids[id] = DjModel(id, entry.modelRate())
        if (ids.size == 1500) break
    }
    return ids.values.sortedBy { it.id }
}
