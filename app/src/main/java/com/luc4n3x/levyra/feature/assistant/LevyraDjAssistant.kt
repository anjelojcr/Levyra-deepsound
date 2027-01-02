package com.luc4n3x.levyra.feature.assistant

import android.content.Context
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.locallibrary.LocalFolderGroup
import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory
import com.luc4n3x.levyra.data.security.AndroidKeystoreCredentialStore
import com.luc4n3x.levyra.domain.LyricLine
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.queue.PlaybackQueueSnapshot
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

internal const val MAX_ASSISTANT_PROMPT_CHARS = 500
private const val MAX_ASSISTANT_RESPONSE_BYTES = 128 * 1024
private const val CRED_PROVIDER = "fork_dj_assistant_provider"
private const val CRED_API_KEY = "fork_dj_assistant_api_key"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
private val SLEEP_TIMER_REGEX = Regex("""(?:apaga|duerme|dormir|sleep|timer|temporizador)[^\d]{0,18}(\d{1,3})\s*(?:m|min|minuto|minutos|minute|minutes)?""", RegexOption.IGNORE_CASE)

enum class AssistantAiProvider(val storageId: String, val displayName: String) {
    Offline("offline", "Offline"),
    Gemini("gemini", "Gemini 3.5 Flash-Lite"),
    Groq("groq", "Groq · GPT-OSS 120B"),
    OpenAI("openai", "OpenAI · GPT-4.1 mini"),
    DeepSeek("deepseek", "DeepSeek · Flash"),
    OpenRouter("openrouter", "OpenRouter · Free");

    internal val chatRoute: Pair<String, String>?
        get() = when (this) {
            OpenAI -> "https://api.openai.com/v1/chat/completions" to "gpt-4.1-mini"
            DeepSeek -> "https://api.deepseek.com/chat/completions" to "deepseek-flash"
            OpenRouter -> "https://openrouter.ai/api/v1/chat/completions" to "openrouter/free"
            Groq -> "https://api.groq.com/openai/v1/chat/completions" to "openai/gpt-oss-120b"
            Offline, Gemini -> null
        }

    companion object {
        fun fromStorage(raw: String?): AssistantAiProvider =
            entries.firstOrNull { it.storageId.equals(raw?.trim(), ignoreCase = true) } ?: Offline
    }
}

internal data class AssistantLibraryContext(
    val currentTrack: Track?,
    val currentLyrics: List<LyricLine>,
    val localSongs: List<Track>,
    val localMediaByUri: Map<String, LocalMediaEntity>,
    val localFolders: List<LocalFolderGroup>,
    val favorites: List<Track>,
    val recentListens: List<Track>,
    val languageCode: String,
    val queue: () -> List<Track> = { emptyList() },
    val snapshot: PlaybackQueueSnapshot? = null,
    val playing: Boolean = false,
    val canUpdate: Boolean = false,
    val music: DjMusicAccess? = null,
    val catalog: suspend (Boolean, Boolean) -> List<DjCandidate> = { _, _ -> emptyList() }
)

sealed interface AssistantAction {
    data object None : AssistantAction
    data object Pause : AssistantAction
    data object StopAnnouncements : AssistantAction
    data object StopLive : AssistantAction
    data class ApplyMix(
        val tracks: List<Track>,
        val after: PlaybackQueueSnapshot?,
        val announce: Boolean = false,
        val live: Boolean = false,
        val pinned: Set<String> = emptySet()
    ) : AssistantAction
    data class PlayTracks(val tracks: List<Track>, val shuffle: Boolean = false) : AssistantAction
    data class QueueTracks(val tracks: List<Track>) : AssistantAction
    data class CreatePlaylist(val name: String, val tracks: List<Track>) : AssistantAction
    data class SetSleepTimer(val minutes: Int) : AssistantAction
    data class SetUltraLite(val enabled: Boolean) : AssistantAction
    data class SearchAndPlay(val query: String) : AssistantAction
}

internal data class AssistantTurnOutcome(
    val reply: String,
    val action: AssistantAction = AssistantAction.None,
    val usedAi: Boolean = false
)

internal class AssistantCredentials(context: Context) {
    private val store = AndroidKeystoreCredentialStore(context.applicationContext)

    fun provider(): AssistantAiProvider = AssistantAiProvider.fromStorage(store.read(CRED_PROVIDER))

    fun apiKey(provider: AssistantAiProvider): String {
        if (provider == AssistantAiProvider.Offline) return ""
        return store.read(slot(provider)).orEmpty()
    }

    fun select(provider: AssistantAiProvider, draft: String = ""): Boolean {
        val old = this.provider()
        val legacy = store.read(CRED_API_KEY)
        if (legacy != null) {
            if (old == AssistantAiProvider.Offline) return false
            if (apiKey(old).isBlank()) store.write(slot(old), legacy)
            if (apiKey(old).isBlank()) return false
            store.clear(CRED_API_KEY)
        }
        if (provider != AssistantAiProvider.Offline && draft.isNotBlank()) {
            val key = draft.trim()
            if (key.any { it.code !in 33..126 }) return false
            store.write(slot(provider), key)
            if (apiKey(provider) != key) return false
        }
        if (old != provider) store.write(CRED_PROVIDER, provider.storageId)
        return this.provider() == provider
    }

    fun clearApiKey(provider: AssistantAiProvider) {
        store.clear(slot(provider))
        if (this.provider() == provider) store.clear(CRED_API_KEY)
    }

    private fun slot(provider: AssistantAiProvider) = CRED_API_KEY + "_" + provider.storageId
}

internal fun parseOfflineAssistantCommand(
    rawPrompt: String,
    ctx: AssistantLibraryContext
): AssistantTurnOutcome? {
    val prompt = rawPrompt.trim().take(MAX_ASSISTANT_PROMPT_CHARS)
    if (prompt.isEmpty()) return null
    val lower = prompt.lowercase(Locale.ROOT)
    val spanish = ctx.languageCode.startsWith("es", ignoreCase = true)
    val shuffle = lower.contains("aleatorio") || lower.contains("random") || lower.contains("shuffle") || lower.contains("mezcla")

    SLEEP_TIMER_REGEX.find(lower)?.let { match ->
        val minutes = match.groupValues[1].toIntOrNull()?.coerceIn(1, 240)
        if (minutes != null) {
            return AssistantTurnOutcome(
                reply = if (spanish) "Temporizador configurado a $minutes min." else "Sleep timer set to $minutes min.",
                action = AssistantAction.SetSleepTimer(minutes)
            )
        }
    }

    if (lower.contains("ultra ligero") || lower.contains("ultra-ligero") || lower.contains("ultra lite") || lower.contains("ahorro de bateria") || lower.contains("ahorro de batería")) {
        val disable = lower.contains("desactiva") || lower.contains("apaga") || lower.contains("quita") || lower.contains("off") || lower.contains("disable")
        val target = !disable
        return AssistantTurnOutcome(
            reply = if (spanish) {
                if (target) "Activando modo ultra ligero." else "Desactivando modo ultra ligero."
            } else {
                if (target) "Enabling Ultra-Lite mode." else "Disabling Ultra-Lite mode."
            },
            action = AssistantAction.SetUltraLite(target)
        )
    }

    if (lower.contains("carpeta") || lower.contains("folder")) {
        val folder = ctx.localFolders.firstOrNull { group ->
            val name = group.name.trim()
            name.isNotBlank() && lower.contains(name.lowercase(Locale.ROOT))
        }
        if (folder != null && folder.tracks.isNotEmpty()) {
            return AssistantTurnOutcome(
                reply = if (spanish) {
                    "Reproduciendo carpeta ${folder.name} (${folder.tracks.size} canciones)."
                } else {
                    "Playing folder ${folder.name} (${folder.tracks.size} tracks)."
                },
                action = AssistantAction.PlayTracks(folder.tracks, shuffle = shuffle)
            )
        }
    }

    if (lower.contains("reciente") || lower.contains("nuevas") || lower.contains("recent") || lower.contains("newest")) {
        val recentLocal = ctx.localSongs.sortedByDescending { ctx.localMediaByUri[it.streamUrl]?.dateAddedMs ?: 0L }.take(30)
        val pool = recentLocal.ifEmpty { ctx.recentListens.take(30) }
        if (pool.isNotEmpty()) {
            return AssistantTurnOutcome(
                reply = if (spanish) "Poniendo tus ${pool.size} canciones más recientes." else "Playing your ${pool.size} newest tracks.",
                action = AssistantAction.PlayTracks(pool, shuffle = shuffle)
            )
        }
    }

    if (lower.contains("favorit")) {
        if (ctx.favorites.isNotEmpty()) {
            return AssistantTurnOutcome(
                reply = if (spanish) "Reproduciendo tus favoritas (${ctx.favorites.size})." else "Playing your favorites (${ctx.favorites.size}).",
                action = AssistantAction.PlayTracks(ctx.favorites, shuffle = shuffle)
            )
        }
    }

    if (lower.contains("no escucho") || lower.contains("olvidad") || lower.contains("forgotten") || lower.contains("rarely")) {
        val recentIds = ctx.recentListens.mapTo(HashSet()) { it.id }
        val forgotten = (ctx.localSongs + ctx.favorites).distinctBy { it.id }.filterNot { it.id in recentIds }.take(30)
        if (forgotten.isNotEmpty()) {
            return AssistantTurnOutcome(
                reply = if (spanish) "Rescatando ${forgotten.size} canciones que no escuchabas hace tiempo." else "Bringing back ${forgotten.size} tracks you have not played recently.",
                action = AssistantAction.PlayTracks(forgotten, shuffle = true)
            )
        }
    }

    val playIntent = lower.startsWith("pon ") || lower.startsWith("reproduce ") || lower.startsWith("play ")
    if (playIntent) {
        val cleanedQuery = prompt
            .replace(Regex("""^(?:pon|reproduce|play)\s+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:en aleatorio|aleatorio|shuffle|de mi dispositivo|local|locales)\b""", RegexOption.IGNORE_CASE), "")
            .trim()
        if (cleanedQuery.length >= 2) {
            val allLocalAndFav = (ctx.localSongs + ctx.favorites).distinctBy { it.id }
            val matched = allLocalAndFav.filter { track ->
                track.title.contains(cleanedQuery, ignoreCase = true) ||
                    track.artist.contains(cleanedQuery, ignoreCase = true) ||
                    track.album.contains(cleanedQuery, ignoreCase = true)
            }
            if (matched.isNotEmpty()) {
                return AssistantTurnOutcome(
                    reply = if (spanish) "Encontré ${matched.size} temas locales/guardados para \"$cleanedQuery\"." else "Found ${matched.size} local/saved tracks for \"$cleanedQuery\".",
                    action = AssistantAction.PlayTracks(matched.take(35), shuffle = shuffle)
                )
            }
            return AssistantTurnOutcome(
                reply = if (spanish) "Buscando \"$cleanedQuery\" para reproducir..." else "Searching \"$cleanedQuery\" to play...",
                action = AssistantAction.SearchAndPlay(cleanedQuery)
            )
        }
    }

    return null
}

internal fun parseAiAssistantJsonReply(
    rawText: String,
    catalog: List<Track>
): AssistantTurnOutcome {
    val trimmed = rawText.trim()
    val jsonSlice = extractJsonObjectSlice(trimmed)
    val obj = jsonSlice?.let { runCatching { JSONObject(it) }.getOrNull() }
    if (obj == null) {
        return AssistantTurnOutcome(reply = trimmed.ifBlank { "..." }, action = AssistantAction.None, usedAi = true)
    }
    val reply = obj.optString("reply").trim().ifBlank { trimmed }
    val actionName = obj.optString("action").trim().lowercase(Locale.ROOT)
    val byId = catalog.associateBy { it.id }
    val requestedTracks = buildList {
        val ids = obj.optJSONArray("track_ids")
        if (ids != null) {
            for (i in 0 until minOf(ids.length(), 40)) {
                val id = ids.optString(i).trim()
                byId[id]?.let { add(it) }
            }
        }
    }.distinctBy { it.id }

    val action = when (actionName) {
        "play_local", "play_tracks" -> if (requestedTracks.isNotEmpty()) AssistantAction.PlayTracks(requestedTracks) else AssistantAction.None
        "queue_local", "queue_tracks" -> if (requestedTracks.isNotEmpty()) AssistantAction.QueueTracks(requestedTracks) else AssistantAction.None
        "create_playlist" -> {
            val name = obj.optString("playlist_name").trim().ifBlank { "DJ Mix" }.take(60)
            if (requestedTracks.isNotEmpty()) AssistantAction.CreatePlaylist(name, requestedTracks) else AssistantAction.None
        }
        "set_sleep_timer" -> {
            val mins = obj.optInt("sleep_minutes", 0).coerceIn(0, 240)
            if (mins > 0) AssistantAction.SetSleepTimer(mins) else AssistantAction.None
        }
        "search_play" -> {
            val q = obj.optString("search_query").trim().take(120)
            if (q.isNotEmpty()) AssistantAction.SearchAndPlay(q) else AssistantAction.None
        }
        else -> AssistantAction.None
    }
    return AssistantTurnOutcome(reply = reply, action = action, usedAi = true)
}

private fun extractJsonObjectSlice(raw: String): String? {
    val start = raw.indexOf('{')
    val end = raw.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    return raw.substring(start, end + 1)
}

internal class LevyraDjAssistantClient {
    private val httpClient by lazy {
        LevyraHttpClientFactory.externalIntegrations().newBuilder()
            .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private val history = LinkedHashMap<Triple<AssistantAiProvider, String, String>, String>()
    private val lock = Mutex()
    private val traffic = AtomicLong()
    private val requests = AtomicLong()
    var usage = DjUsage()
        private set
    val bytes get() = traffic.get()
    val calls get() = requests.get()

    suspend fun resetHistory() = lock.withLock { history.clear() }

    suspend fun models(provider: AssistantAiProvider, apiKey: String, budgetMb: Int): List<DjModel> =
        withContext(Dispatchers.IO) {
            lock.withLock {
                if (apiKey.isBlank() || apiKey.any { it.code !in 33..126 } || LocalModePolicy.isEnabled() ||
                    !hasDjBudget(budgetMb, bytes)) return@withLock emptyList()
                val request = provider.modelRequest(apiKey) ?: return@withLock emptyList()
                val limit = minOf(budgetMb * 1_000_000L - bytes - 8192, 2_000_000L)
                executeRequest(request, limit, provider::catalogModels).orEmpty()
            }
        }

    suspend fun interpret(
        provider: AssistantAiProvider,
        apiKey: String,
        prompt: String,
        budgetMb: Int,
        test: Boolean = false,
        model: String = provider.defaultModel,
        rate: DjRate? = null
    ): String? = withContext(Dispatchers.IO) {
        if (provider == AssistantAiProvider.Offline || apiKey.isBlank() || apiKey.any { it.code !in 33..126 } || LocalModePolicy.isEnabled() || budgetMb <= 0) return@withContext null
        lock.withLock {
            if (!provider.acceptsModel(model)) return@withLock null
            val cacheKey = Triple(provider, model, prompt)
            if (!test) history[cacheKey]?.let { return@withLock it }
            val instruction = if (test) """Return JSON {"ok":true}.""" else DJ_SYSTEM_PROMPT
            if (!hasDjBudget(budgetMb, bytes)) return@withLock null
            val raw = when (provider) {
                AssistantAiProvider.Gemini -> callGemini(apiKey, model, instruction, prompt, rate)
                else -> provider.chatRoute?.let { (endpoint, _) ->
                    callChat(endpoint, model, apiKey, instruction, prompt, rate)
                }
            } ?: return@withLock null
            if (!test && djJson(raw) != null) {
                if (history.size >= 20) history.remove(history.keys.first())
                history[cacheKey] = raw
            }
            raw
        }
    }

    private fun callGemini(apiKey: String, model: String, systemPrompt: String, userPrompt: String, rate: DjRate?): String? {
        val payload = JSONObject()
            .put(
                "system_instruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                )
            )
            .put(
                "generationConfig",
                JSONObject().put("responseMimeType", "application/json").put("temperature", 0.4)
            )
        val request = Request.Builder()
            .url(geminiGenerationUrl(model))
            .header("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return executeTextRequest(request) { body ->
            val root = JSONObject(body)
            usage = usage.plusResponse(root, rate)
            root.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
        }
    }

    private fun callChat(endpoint: String, model: String, apiKey: String, systemPrompt: String, userPrompt: String, rate: DjRate?): String? {
        val payload = JSONObject()
            .put("model", model)
            .put("response_format", JSONObject().put("type", "json_object"))
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", systemPrompt))
                    .put(JSONObject().put("role", "user").put("content", userPrompt))
            )
        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return executeTextRequest(request) { body ->
            val root = JSONObject(body)
            usage = usage.plusResponse(root, rate)
            root.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
        }
    }

    private fun executeTextRequest(request: Request, extractor: (String) -> String?): String? =
        executeRequest(request, MAX_ASSISTANT_RESPONSE_BYTES.toLong(), extractor)?.trim()?.takeIf(String::isNotEmpty)

    private fun <T> executeRequest(request: Request, limit: Long, extractor: (String) -> T?): T? {
        val size = request.body?.contentLength() ?: 0
        if (size !in 0..16384L || LocalModePolicy.isEnabled()) return null
        traffic.addAndGet(size)
        requests.incrementAndGet()
        return try {
            httpClient.newCall(request).execute().use { response ->
                val source = response.body.source()
                source.request(limit + 1L)
                traffic.addAndGet(source.buffer.size)
                if (!response.isSuccessful || source.buffer.size > limit) return@use null
                extractor(source.buffer.readUtf8())
            }
        } catch (failure: IOException) {
            Timber.w("DJ connection failed (%s)", failure.javaClass.simpleName)
            null
        } catch (_: JSONException) {
            Timber.w("Invalid DJ response")
            null
        }
    }
}

internal fun hasDjBudget(megabytes: Int, used: Long) =
    megabytes * 1_000_000L - used >= MAX_ASSISTANT_RESPONSE_BYTES + 32_768L

private const val DJ_SYSTEM_PROMPT = """Interpret this music request. Return only a JSON object describing a LOCAL playlist. Never invent titles. Include only fields explicitly requested. Set "mix":true for a mix, music recommendation or editing a mix. Fields: minutes (integer 1..240), curve (exactly five integer energy levels 0..100 in chronological order), downloads (downloads only), favorites, forgotten, unique (no repeated artist), similar (similar to current song), genre (one short genre), replaceLast (number of last tracks to change). All flags are booleans. If asked a general question, return "mix":false and "reply" in the user's language. Do not claim access to user data."""

internal fun djJson(raw: String): JSONObject? = try {
    JSONObject(raw)
} catch (_: JSONException) {
    null
}

internal fun applyDjPlan(base: DjPlan, json: JSONObject): DjPlan {
    val energy = json.optJSONArray("curve")
    val points = if (energy?.length() == 5) List(5) { energy.optInt(it, -1) } else emptyList()
    return base.copy(
        minutes = json.optInt("minutes", base.minutes).takeIf { it in 1..240 } ?: base.minutes,
        curve = points.takeIf { it.size == 5 && it.all { n -> n in 0..100 } } ?: base.curve,
        downloads = base.downloads || json.optBoolean("downloads"),
        favorites = json.optBoolean("favorites", base.favorites),
        forgotten = json.optBoolean("forgotten", base.forgotten),
        similar = json.optBoolean("similar", base.similar),
        unique = json.optBoolean("unique", base.unique),
        genre = json.optString("genre").trim().take(30).ifBlank { base.genre },
        replaceLast = json.optInt("replaceLast", base.replaceLast).coerceIn(0, 100)
    )
}
