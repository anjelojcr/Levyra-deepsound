package com.luc4n3x.levyra.feature.assistant

import android.os.SystemClock
import com.google.ai.edge.litertlm.Channel
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.ThinkingConfig
import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.LogSeverity
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request

private val modelLock = Mutex()
private const val SMALL_THINK_TEMPLATE = """
{%- for message in messages -%}
{{- '<|im_start|>' + message.role + '\n' -}}
{%- if message.content is string -%}
{{- message.content -}}
{%- else -%}
{%- for part in message.content -%}
{{- part.text -}}
{%- endfor -%}
{%- endif -%}
{{- '<|im_end|>\n' -}}
{%- endfor -%}
{%- if add_generation_prompt -%}
{{- '<|im_start|>assistant\n' -}}
{%- endif -%}
"""

internal fun localChatPrompt(text: String, limit: Int = 320): String =
    text.trim().replace("<|", "‹|").replace("|>", "|›")
        .replace("<think>", "‹think›").replace("</think>", "‹/think›").take(limit)

internal fun djExcerpt(text: String, bytes: Int): String {
    val safe = localChatPrompt(text, MAX_ASSISTANT_PROMPT_CHARS)
    val encoded = safe.toByteArray()
    if (encoded.size <= bytes) return safe
    var end = bytes.coerceAtLeast(0)
    while (end > 0 && encoded[end].toInt() and 0xc0 == 0x80) end--
    return String(encoded, 0, end, Charsets.UTF_8)
}

internal class DjLocalModel(context: Context) {
    private val app = context.applicationContext
    private fun weights(size: DjSize) = File(app.noBackupFilesDir, size.fileName)
    private val preferences by lazy { app.getSharedPreferences("dj_studio_v1", Context.MODE_PRIVATE) }
    private val selected: DjSize
        get() {
            val key = preferences.getString("localSize", null)
            return DjSize.entries.find { it.name == key } ?: DjSize.Light
        }

    enum class State { Missing, Ready, Active }

    private fun installed(size: DjSize) = weights(size).length() == size.bytes

    suspend fun options(): DjLocalOptions = withContext(Dispatchers.IO) {
        val size = selected
        val length = preferences.getString("localLength", null)
        DjLocalOptions(
            size, state(size) == State.Active,
            preferences.getBoolean("localThink", false),
            DjLength.entries.find { it.name == length } ?: DjLength.Short,
            preferences.getBoolean("localDiary", false)
        )
    }

    suspend fun report() = withContext(Dispatchers.IO) {
        DjReport(app.djHardware(), DjSize.entries.filterTo(mutableSetOf(), ::installed),
            DjSize.entries.associateWith { preferences.getLong("localFirst_" + it.name, 0L) })
    }

    suspend fun configure(next: DjLocalOptions) = withContext(Dispatchers.IO) {
        modelLock.withLock {
            check(!next.active || installed(next.selected))
            check(preferences.edit().putBoolean("localChat", next.active).putString("localSize", next.selected.name)
                .putBoolean("localThink", next.think).putString("localLength", next.length.name)
                .putBoolean("localDiary", next.remember).commit())
        }
    }

    private fun partial(size: DjSize) = File(app.noBackupFilesDir, size.fileName + ".part")

    private fun cacheFiles(size: DjSize?) = buildList {
        val models = if (size == null) DjSize.entries else listOf(size)
        for (file in app.cacheDir.listFiles().orEmpty()) {
            if (file.extension == "xnnpack_cache" && models.any { file.name.startsWith(it.fileName + "_") }) add(file)
        }
        for (entry in models) {
            val unfinished = partial(entry)
            if (unfinished.isFile) add(unfinished)
        }
    }

    fun cacheBytes(size: DjSize? = null) = cacheFiles(size).sumOf(File::length)

    private fun deleteCache(size: DjSize?) {
        for (cached in cacheFiles(size)) {
            if (!cached.delete() && cached.exists()) throw IOException("DJ model cache removal failed")
        }
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) { modelLock.withLock { deleteCache(null) } }

    suspend fun state(size: DjSize = DjSize.Light): State = withContext(Dispatchers.IO) {
        when {
            !installed(size) -> State.Missing
            selected == size && preferences.getBoolean("localChat", false) -> State.Active
            else -> State.Ready
        }
    }

    suspend fun remove(size: DjSize = DjSize.Light) = withContext(Dispatchers.IO) {
        modelLock.withLock {
            val file = weights(size)
            deleteCache(size)
            if (file.exists() && !file.delete()) throw IOException("DJ model removal failed")
            if (size == selected) check(preferences.edit().remove("localChat").commit())
        }
    }

    suspend fun install(size: DjSize = DjSize.Light, progress: (Int) -> Unit) = withContext(Dispatchers.IO) {
        modelLock.withLock {
            val file = weights(size)
            if (installed(size)) return@withLock
            check(!LocalModePolicy.isEnabled())
            val device = app.djHardware()
            check(device.ready && device.fits(size) && device.storage >= size.downloadReserve)
            val client = LevyraHttpClientFactory.externalIntegrations().newBuilder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .callTimeout(45, TimeUnit.MINUTES)
                .followRedirects(true)
                .followSslRedirects(false)
                .addNetworkInterceptor { chain ->
                    val url = chain.request().url
                    if (!url.isHttps || (url.host != "huggingface.co" && !url.host.endsWith(".hf.co") &&
                            !url.host.endsWith(".huggingface.co")) || LocalModePolicy.isEnabled()) {
                        throw IOException("Unexpected model source")
                    }
                    chain.proceed(chain.request())
                }.build()
            val temporary = partial(size)
            val call = client.newCall(Request.Builder().url(size.url).build())
            val cancelCall = launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    awaitCancellation()
                } finally {
                    call.cancel()
                }
            }
            try {
                val hash = MessageDigest.getInstance("SHA-256")
                call.execute().use { response ->
                    if (!response.isSuccessful || response.body.contentLength() !in listOf(-1L, size.bytes)) {
                        throw IOException("Unexpected DJ model response")
                    }
                    val input = response.body.byteStream()
                    temporary.outputStream().buffered(65536).use { sink ->
                        val buffer = ByteArray(65536)
                        var bytes = 0L
                        var percent = -1
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            bytes += count
                            if (bytes > size.bytes || LocalModePolicy.isEnabled()) throw IOException("Model download stopped")
                            hash.update(buffer, 0, count)
                            sink.write(buffer, 0, count)
                            val next = (bytes * 100 / size.bytes).toInt()
                            if (next != percent) {
                                if (!app.canAnalyzeMusic()) throw IOException("DJ resource limit")
                                percent = next
                                progress(next)
                            }
                        }
                        if (bytes != size.bytes || hash.digest().toHexString() != size.sha256) {
                            throw IOException("Invalid DJ model")
                        }
                    }
                }
                currentCoroutineContext().ensureActive()
                if (!temporary.renameTo(file)) throw IOException("DJ model storage failed")
            } finally {
                cancelCall.cancel()
                if (temporary.exists() && !temporary.delete()) throw IOException("DJ model cleanup failed")
            }
        }
    }

    suspend fun answer(
        prompt: String,
        language: String,
        diary: DjDiary,
        update: suspend (String) -> Unit
    ): String? = withContext(Dispatchers.IO) {
        modelLock.withLock {
            val settings = options()
            val size = settings.selected
            val device = app.djHardware()
            if (!settings.active || !device.fits(size) || !device.ready ||
                app.cacheDir.usableSpace + cacheBytes(size) < size.cacheReserve) {
                return@withLock null
            }
            val thinking = size.thinking(settings.think)
            val thoughtBudget = if (thinking) 160 else 0
            val maxTokens = settings.length.tokens + thoughtBudget
            val taste = djExcerpt(diary.taste, 120)
            val instruction = "You are a music DJ. Reply in $language in " + settings.length.sentences +
                ". Give practical musical advice. Never claim to control playback." +
                if (taste.isEmpty()) "" else " Musical preferences: " + taste
            val remaining = size.contextTokens - maxTokens - instruction.toByteArray().size - 100
            val question = djExcerpt(prompt, minOf(remaining, 640))
            val history = diary.context(remaining - question.toByteArray().size).flatMap { (query, reply) ->
                listOf(Message.user(query), Message.model(reply))
            }
            withTimeoutOrNull(if (size == DjSize.Light && settings.length == DjLength.Short) 90_000L else 240_000L) {
                val started = SystemClock.elapsedRealtime()
                Engine.setNativeMinLogSeverity(LogSeverity.ERROR)
                val engine = EngineConfig(
                    modelPath = weights(size).absolutePath,
                    backend = Backend.CPU(threadCount = 3),
                    maxNumTokens = size.contextTokens,
                    cacheDir = app.cacheDir.absolutePath
                )
                Engine(engine).use { runtime ->
                    runtime.initialize()
                    ensureActive()
                    val config = ConversationConfig(
                        systemInstruction = Contents.of(instruction),
                        initialMessages = history,
                        samplerConfig = SamplerConfig(topK = 24, topP = 0.85, temperature = 0.55),
                        maxOutputToken = maxTokens,
                        automaticToolCalling = false,
                        channels = listOf(Channel("thought", "<think>", "</think>")),
                        extraContext = mapOf("enable_thinking" to thinking),
                        thinkingConfig = if (thinking) ThinkingConfig(true, thoughtBudget) else ThinkingConfig(false),
                        chatTemplate = if (size == DjSize.Think) SMALL_THINK_TEMPLATE else null
                    )
                    runtime.createConversation(config).use { chat ->
                        val reply = StringBuilder()
                        var lastCheck = started
                        var complete = false
                        try {
                            chat.sendMessageStream(question).collect { token ->
                                ensureActive()
                                val now = SystemClock.elapsedRealtime()
                                if (now - lastCheck >= 3000) {
                                    lastCheck = now
                                    if (!app.canAnalyzeMusic()) throw IOException("DJ resource limit")
                                }
                                for (part in token.contents.contents) {
                                    if (part !is Content.Text || part.text.isEmpty()) continue
                                    if (reply.isEmpty() && part.text.isBlank()) continue
                                    if (reply.isEmpty()) {
                                        preferences.edit().putLong("localFirst_" + size.name, now - started).apply()
                                    }
                                    reply.append(part.text)
                                }
                                if (reply.isNotBlank()) withContext(Dispatchers.Main.immediate) {
                                    update(reply.toString().trim())
                                }
                            }
                            complete = true
                        } finally {
                            if (!complete) chat.cancelProcess()
                        }
                        reply.toString().trim().ifBlank { throw IOException("Empty local DJ reply") }
                    }
                }
            }
        }
    }
}
