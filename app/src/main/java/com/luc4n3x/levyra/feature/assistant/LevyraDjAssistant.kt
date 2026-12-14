package com.luc4n3x.levyra.feature.assistant

import android.content.Context
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.locallibrary.LocalFolderGroup
import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory
import com.luc4n3x.levyra.data.security.AndroidKeystoreCredentialStore
import com.luc4n3x.levyra.domain.LyricLine
import com.luc4n3x.levyra.domain.Track
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    Offline("offline", "Solo Offline"),
    Gemini("gemini", "Gemini Flash (Gratis)"),
    Groq("groq", "Groq Llama 3.3 (Gratis)");

    companion object {
        fun fromStorage(raw: String?): AssistantAiProvider =
            entries.firstOrNull { it.storageId.equals(raw?.trim(), ignoreCase = true) } ?: Offline
    }
}

data class AssistantLibraryContext(
    val currentTrack: Track?,
    val currentLyrics: List<LyricLine>,
    val localSongs: List<Track>,
    val localMediaByUri: Map<String, LocalMediaEntity>,
    val localFolders: List<LocalFolderGroup>,
    val favorites: List<Track>,
    val recentListens: List<Track>,
    val languageCode: String
)

sealed interface AssistantAction {
    data object None : AssistantAction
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

    fun apiKey(): String = store.read(CRED_API_KEY).orEmpty()

    fun hasApiKey(): Boolean = apiKey().isNotBlank()

    fun save(provider: AssistantAiProvider, apiKey: String) {
        store.write(CRED_PROVIDER, provider.storageId)
        val trimmed = apiKey.trim()
        if (provider == AssistantAiProvider.Offline || trimmed.isEmpty()) {
            store.clear(CRED_API_KEY)
        } else {
            store.write(CRED_API_KEY, trimmed)
        }
    }

    fun clearApiKey() {
        store.clear(CRED_API_KEY)
        store.write(CRED_PROVIDER, AssistantAiProvider.Offline.storageId)
    }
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

internal class LevyraDjAssistantClient(context: Context) {
    private val appContext = context.applicationContext
    private val httpClient = LevyraHttpClientFactory.media(appContext).newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun ask(
        prompt: String,
        provider: AssistantAiProvider,
        apiKey: String,
        ctx: AssistantLibraryContext
    ): AssistantTurnOutcome {
        parseOfflineAssistantCommand(prompt, ctx)?.let { return it }

        val spanish = ctx.languageCode.startsWith("es", ignoreCase = true)
        if (provider == AssistantAiProvider.Offline || apiKey.isBlank()) {
            return AssistantTurnOutcome(
                reply = if (spanish) {
                    "Modo Offline: prueba comandos como \"pon favoritas en aleatorio\", \"pon recientes\", \"pon carpeta <nombre>\", \"duerme en 20 min\" o configura tu clave gratis de Gemini/Groq arriba."
                } else {
                    "Offline mode: try \"play favorites shuffle\", \"play recent\", \"play folder <name>\", \"sleep 20 min\", or add your free Gemini/Groq API key above."
                },
                action = AssistantAction.None,
                usedAi = false
            )
        }

        val catalog = (ctx.localSongs + ctx.favorites + ctx.recentListens).distinctBy { it.id }.take(45)
        val systemPrompt = buildSystemPrompt(ctx, catalog, spanish)
        val rawReply = withContext(Dispatchers.IO) {
            when (provider) {
                AssistantAiProvider.Gemini -> callGemini(apiKey, systemPrompt, prompt.take(MAX_ASSISTANT_PROMPT_CHARS))
                AssistantAiProvider.Groq -> callGroq(apiKey, systemPrompt, prompt.take(MAX_ASSISTANT_PROMPT_CHARS))
                AssistantAiProvider.Offline -> null
            }
        }
        if (rawReply.isNullOrBlank()) {
            return AssistantTurnOutcome(
                reply = if (spanish) {
                    "No se pudo conectar con ${provider.displayName}. Verifica tu conexión o API key gratuita."
                } else {
                    "Could not reach ${provider.displayName}. Check your connection or free API key."
                },
                action = AssistantAction.None,
                usedAi = false
            )
        }
        return parseAiAssistantJsonReply(rawReply, catalog)
    }

    private fun buildSystemPrompt(ctx: AssistantLibraryContext, catalog: List<Track>, spanish: Boolean): String = buildString {
        append(
            if (spanish) {
                "Eres el asistente DJ integrado en Levyra. Responde conciso en español. Devuelve SIEMPRE un JSON válido con las claves: reply (string), action (none|play_tracks|queue_tracks|create_playlist|set_sleep_timer|search_play), track_ids (array de ids exactos de la lista), playlist_name (string opcional), sleep_minutes (int opcional), search_query (string opcional).\n"
            } else {
                "You are Levyra's built-in DJ assistant. Reply concisely in English. Always return valid JSON with keys: reply, action (none|play_tracks|queue_tracks|create_playlist|set_sleep_timer|search_play), track_ids (exact ids from list), playlist_name, sleep_minutes, search_query.\n"
            }
        )
        ctx.currentTrack?.let { t ->
            append("NOW_PLAYING: ${t.title} - ${t.artist} (album: ${t.album})\n")
        }
        if (ctx.currentLyrics.isNotEmpty()) {
            append("LYRICS_SNIPPET:\n")
            ctx.currentLyrics.take(24).forEach { line ->
                append(line.text.take(90)).append('\n')
            }
        }
        if (catalog.isNotEmpty()) {
            append("USER_TRACKS (id | title | artist):\n")
            catalog.forEach { t ->
                append(t.id).append(" | ").append(t.title.take(50)).append(" | ").append(t.artist.take(40)).append('\n')
            }
        }
    }

    private fun callGemini(apiKey: String, systemPrompt: String, userPrompt: String): String? {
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
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return executeTextRequest(request) { body ->
            val root = JSONObject(body)
            root.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
        }
    }

    private fun callGroq(apiKey: String, systemPrompt: String, userPrompt: String): String? {
        val payload = JSONObject()
            .put("model", "llama-3.3-70b-versatile")
            .put("temperature", 0.4)
            .put("response_format", JSONObject().put("type", "json_object"))
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", systemPrompt))
                    .put(JSONObject().put("role", "user").put("content", userPrompt))
            )
        val request = Request.Builder()
            .url("https://api.groq.com/openai/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return executeTextRequest(request) { body ->
            val root = JSONObject(body)
            root.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
        }
    }

    private fun executeTextRequest(request: Request, extractor: (String) -> String?): String? =
        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val source = response.body.source()
                source.request(MAX_ASSISTANT_RESPONSE_BYTES.toLong() + 1L)
                if (source.buffer.size > MAX_ASSISTANT_RESPONSE_BYTES.toLong()) {
                    throw IOException("Assistant response too large")
                }
                val text = source.buffer.clone().readUtf8()
                extractor(text)?.trim()?.takeIf(String::isNotEmpty)
            }
        }.onFailure { error ->
            Timber.w(error, "DJ assistant request failed")
        }.getOrNull()
}
