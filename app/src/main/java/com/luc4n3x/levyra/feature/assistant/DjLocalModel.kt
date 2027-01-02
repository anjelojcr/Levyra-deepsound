package com.luc4n3x.levyra.feature.assistant

import android.app.ActivityManager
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request

internal const val DJ_MODEL_NAME = "Qwen3 0.6B"
internal const val DJ_MODEL_BYTES = 347251840L
private const val MODEL_SHA = "2df6821ec12702dafd33915e7a1a1adc7c4b053f3672fd9555dfaf3a114c4139"
private const val MODEL_URL = "https://huggingface.co/litert-community/Qwen3-0.6B-int4/resolve/677c3daa175e7950962460ef052355a7f92e3049/qwen3_0.6b_nothink_q4_block32_ekv1280.litertlm"
private val modelLock = Mutex()

internal fun enoughDjMemory(total: Long, available: Long, low: Boolean) =
    !low && total >= 3500L * 1048576 && available >= 1536L * 1048576

internal fun localChatPrompt(text: String): String =
    text.trim().replace("<|", "‹|").replace("|>", "|›").take(320)

internal class DjLocalModel(context: Context) {
    private val app = context.applicationContext
    private val weights get() = File(app.noBackupFilesDir, "dj-qwen3-06b-q4.litertlm")
    private val preferences by lazy { app.getSharedPreferences("dj_studio_v1", Context.MODE_PRIVATE) }

    enum class State { Missing, Ready, Active }

    private fun cacheFiles() = app.cacheDir.listFiles().orEmpty().filter {
        it.name.startsWith(weights.name + "_") && it.extension == "xnnpack_cache"
    }

    fun cacheBytes() = cacheFiles().sumOf(File::length)

    private fun deleteCache() {
        for (cached in cacheFiles()) {
            if (!cached.delete() && cached.exists()) throw IOException("DJ model cache removal failed")
        }
    }

    suspend fun clearCache() = modelLock.withLock { deleteCache() }

    suspend fun state(): State = withContext(Dispatchers.IO) {
        when {
            weights.length() != DJ_MODEL_BYTES -> State.Missing
            preferences.getBoolean("localChat", false) -> State.Active
            else -> State.Ready
        }
    }

    suspend fun enable(active: Boolean) = withContext(Dispatchers.IO) {
        modelLock.withLock {
            check(!active || weights.length() == DJ_MODEL_BYTES)
            check(preferences.edit().putBoolean("localChat", active).commit())
        }
    }

    suspend fun remove() = withContext(Dispatchers.IO) {
        modelLock.withLock {
            val file = weights
            deleteCache()
            if (file.exists() && !file.delete()) throw IOException("DJ model removal failed")
            check(preferences.edit().remove("localChat").commit())
        }
    }

    suspend fun install(progress: (Int) -> Unit) = withContext(Dispatchers.IO) {
        modelLock.withLock {
            val file = weights
            if (file.length() == DJ_MODEL_BYTES) return@withLock
            check(!LocalModePolicy.isEnabled())
            check(app.noBackupFilesDir.usableSpace > DJ_MODEL_BYTES * 2 + 128L * 1048576)
            val client = LevyraHttpClientFactory.externalIntegrations().newBuilder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .callTimeout(20, TimeUnit.MINUTES)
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
            val temporary = File(app.noBackupFilesDir, file.name + ".part")
            val call = client.newCall(Request.Builder().url(MODEL_URL).build())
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
                    if (!response.isSuccessful || response.body.contentLength() !in listOf(-1L, DJ_MODEL_BYTES)) {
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
                            if (bytes > DJ_MODEL_BYTES || LocalModePolicy.isEnabled()) throw IOException("Model download stopped")
                            hash.update(buffer, 0, count)
                            sink.write(buffer, 0, count)
                            val next = (bytes * 100 / DJ_MODEL_BYTES).toInt()
                            if (next != percent) {
                                percent = next
                                progress(next)
                            }
                        }
                        if (bytes != DJ_MODEL_BYTES || hash.digest().toHexString() != MODEL_SHA) {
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
        previous: Pair<String, String>?,
        update: suspend (String) -> Unit
    ): String? = withContext(Dispatchers.IO) {
        modelLock.withLock {
            val memory = ActivityManager.MemoryInfo()
            app.getSystemService(ActivityManager::class.java)?.getMemoryInfo(memory)
            if (!enoughDjMemory(memory.totalMem, memory.availMem, memory.lowMemory) || !app.canAnalyzeMusic() ||
                app.cacheDir.usableSpace + cacheBytes() < 480L * 1048576) {
                return@withLock null
            }
            check(state() == State.Active)
            val history = previous?.let { (question, reply) ->
                listOf(Message.user(localChatPrompt(question).take(120)), Message.model(localChatPrompt(reply).take(160)))
            }.orEmpty()
            withTimeoutOrNull(90_000) {
                Engine.setNativeMinLogSeverity(LogSeverity.ERROR)
                val engine = EngineConfig(
                    modelPath = weights.absolutePath,
                    backend = Backend.CPU(threadCount = 3),
                    maxNumTokens = 1024,
                    cacheDir = app.cacheDir.absolutePath
                )
                Engine(engine).use { runtime ->
                    runtime.initialize()
                    ensureActive()
                    val config = ConversationConfig(
                        systemInstruction = Contents.of("You are a music DJ. Reply in $language in 1 or 2 short sentences. Give practical musical advice. Never claim to control playback."),
                        initialMessages = history,
                        samplerConfig = SamplerConfig(topK = 24, topP = 0.85, temperature = 0.55),
                        maxOutputToken = 96,
                        automaticToolCalling = false
                    )
                    runtime.createConversation(config).use { chat ->
                        val reply = StringBuilder()
                        try {
                            chat.sendMessageStream(localChatPrompt(prompt)).collect { token ->
                                ensureActive()
                                reply.append(token.toString())
                                withContext(Dispatchers.Main.immediate) { update(reply.toString().trim()) }
                            }
                        } finally {
                            if (!currentCoroutineContext().isActive) chat.cancelProcess()
                        }
                        reply.toString().trim().ifBlank { throw IOException("Empty local DJ reply") }
                    }
                }
            }
        }
    }
}
