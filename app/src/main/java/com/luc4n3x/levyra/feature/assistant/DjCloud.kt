package com.luc4n3x.levyra.feature.assistant

import android.content.Context
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal const val DJ_CATALOG = "dj_model_catalog_v1"

internal data class DjRate(val input: Double, val output: Double, val request: Double) {
    val free get() = input == 0.0 && output == 0.0 && request == 0.0
}

internal data class DjModel(val id: String, val rate: DjRate? = null)

internal fun JSONObject.modelRate(): DjRate? {
    val pricing = optJSONObject("pricing") ?: return null
    fun price(key: String) = pricing.optDouble(key, Double.NaN).takeIf { it.isFinite() && it >= 0 }
    val input = price("prompt") ?: return null
    val output = price("completion") ?: return null
    val request = if (pricing.has("request")) price("request") ?: return null else 0.0
    return DjRate(input, output, request)
}

internal data class DjUsage(val tokens: Long = 0, val usd: Double? = null, val partial: Boolean = false) {
    fun plusResponse(response: JSONObject, rate: DjRate?): DjUsage {
        val usage = response.optJSONObject("usage") ?: response.optJSONObject("usageMetadata")
            ?: return copy(partial = true)
        val input = usage.optLong("prompt_tokens", usage.optLong("promptTokenCount", -1))
        val output = usage.optLong("completion_tokens", usage.optLong("candidatesTokenCount", -1))
        val total = usage.optLong("total_tokens", usage.optLong("totalTokenCount",
            if (input >= 0 && output >= 0) input + output else 0)).coerceIn(0, 1_000_000_000)
        val quoted = usage.optDouble("cost", Double.NaN).takeIf { it.isFinite() && it >= 0 }
        val estimate = if (rate == null || input < 0 || output < 0) null
            else rate.input * input + rate.output * output + rate.request
        val cost = quoted ?: estimate
        return DjUsage(tokens + total, if (cost != null) (usd ?: 0.0) + cost else usd, partial || cost == null)
    }

    fun label(): String = buildString {
        if (tokens > 0) append(" · $tokens tokens")
        usd?.let {
            append(" · ≈ USD " + String.format(Locale.ROOT, "%.6f", it))
            if (partial) append(" + ?")
        }
    }
}

internal data class DjCloudOptions(
    val autoLoad: Boolean = false,
    val conversation: Boolean = false,
    val backup: AssistantAiProvider = AssistantAiProvider.Offline,
    val chat: String = "",
    val favorites: Set<String> = emptySet(),
    val tested: Set<String> = emptySet()
)

internal data class DjReply(val provider: AssistantAiProvider, val json: JSONObject)

internal class DjCloud(context: Context, private val session: DjSession) {
    private val prefs by lazy { context.getSharedPreferences("dj_studio_v1", Context.MODE_PRIVATE) }
    private val cache by lazy { context.getSharedPreferences(DJ_CATALOG, Context.MODE_PRIVATE) }
    private val history = ArrayDeque<Pair<String, String>>()
    private var previousProvider = AssistantAiProvider.Offline

    fun options(provider: AssistantAiProvider): DjCloudOptions {
        val id = provider.storageId
        return DjCloudOptions(
            autoLoad = prefs.getBoolean("autoModels", false),
            conversation = prefs.getBoolean("context_$id", false),
            backup = AssistantAiProvider.fromStorage(prefs.getString("backup_$id", null)),
            chat = prefs.getString("chat_$id", null)?.takeIf(provider::acceptsModel).orEmpty(),
            favorites = prefs.getStringSet("stars_$id", null).orEmpty().toSet(),
            tested = prefs.getStringSet("tested_$id", null).orEmpty().toSet()
        )
    }

    fun save(provider: AssistantAiProvider, options: DjCloudOptions) {
        val id = provider.storageId
        if (!options.conversation) reset()
        prefs.edit().putBoolean("autoModels", options.autoLoad)
            .putBoolean("context_$id", options.conversation)
            .putString("backup_$id", options.backup.storageId)
            .putString("chat_$id", options.chat)
            .putStringSet("stars_$id", options.favorites)
            .putStringSet("tested_$id", options.tested).apply()
    }

    fun forgetKey(provider: AssistantAiProvider) {
        val id = provider.storageId
        val edit = prefs.edit().remove("tested_$id").remove("backup_$id").remove("context_$id")
        for (other in AssistantAiProvider.entries) {
            val slot = "backup_" + other.storageId
            if (prefs.getString(slot, null) == id) edit.remove(slot)
        }
        edit.apply()
        cache.edit().remove(id).remove("time_$id").apply()
        reset()
    }

    fun reset() {
        history.clear()
        previousProvider = AssistantAiProvider.Offline
    }

    suspend fun cached(provider: AssistantAiProvider): List<DjModel> = withContext(Dispatchers.IO) {
        val id = provider.storageId
        if (System.currentTimeMillis() - cache.getLong("time_$id", 0) !in 0L..86_400_000L) return@withContext emptyList()
        val raw = cache.getString(id, null) ?: return@withContext emptyList()
        try {
            val rows = JSONArray(raw)
            buildList {
                for (i in 0 until minOf(1500, rows.length())) {
                    val row = rows.optJSONObject(i) ?: continue
                    val model = row.optString("id")
                    if (provider.acceptsModel(model)) add(DjModel(model, row.modelRate()))
                }
            }
        } catch (_: JSONException) {
            cache.edit().remove(id).apply()
            emptyList()
        }
    }

    suspend fun refresh(
        provider: AssistantAiProvider, credentials: AssistantCredentials, client: LevyraDjAssistantClient, budget: Int
    ): List<DjModel> = withContext(Dispatchers.IO) {
        val models = client.models(provider, credentials.apiKey(provider), budget)
        if (models.isNotEmpty()) {
            val rows = JSONArray()
            for (model in models) {
                val row = JSONObject().put("id", model.id)
                model.rate?.let { row.put("pricing", JSONObject().put("prompt", it.input)
                    .put("completion", it.output).put("request", it.request)) }
                rows.put(row)
            }
            cache.edit().putString(provider.storageId, rows.toString())
                .putLong("time_" + provider.storageId, System.currentTimeMillis()).apply()
        }
        models
    }

    suspend fun request(
        provider: AssistantAiProvider, model: String, options: DjCloudOptions, budget: Int, prompt: String,
        mix: Boolean, credentials: AssistantCredentials, client: LevyraDjAssistantClient
    ): DjReply? = withContext(Dispatchers.IO) {
        if (provider == AssistantAiProvider.Offline || budget <= 0 || LocalModePolicy.isEnabled()) return@withContext null
        val candidates = listOf(provider, options.backup).distinct().filterNot { it == AssistantAiProvider.Offline }
        for (target in candidates) {
            val key = credentials.apiKey(target)
            if (key.isBlank() || !hasDjBudget(budget, client.bytes)) continue
            val selected = if (target == provider) options else this@DjCloud.options(target)
            val main = if (target == provider) model else session.model(target)
            val chosen = if (!mix && selected.chat.isNotEmpty()) selected.chat else main
            val rate = cached(target).firstOrNull { it.id == chosen }?.rate
            val retain = options.conversation && provider == target
            val conversation = if (retain && target == previousProvider && history.isNotEmpty()) {
                val turns = history.map { JSONObject().put("user", it.first).put("answer", it.second) }
                JSONObject().put("previous", JSONArray(turns)).put("current", prompt).toString()
            } else prompt
            val reply = client.interpret(target, key, conversation, budget, model = chosen, rate = rate)
                ?.let(::djJson) ?: continue
            if (!reply.has("mix") && !reply.has("reply") && !reply.has("curve") && !reply.has("minutes")) continue
            if (previousProvider != target || !retain) reset()
            if (retain) {
                previousProvider = target
                if (history.size == 3) history.removeFirst()
                history.addLast(prompt to reply.toString().take(500))
            }
            return@withContext DjReply(target, reply)
        }
        null
    }
}
