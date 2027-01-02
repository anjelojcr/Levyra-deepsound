package com.luc4n3x.levyra.feature.assistant

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.luc4n3x.levyra.data.security.AndroidKeystoreCredentialStore
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private const val LOCAL_DIARY = "djLocalDiaryV1"
private const val CLEANUP_WORK = "dj_chat_expiry"
private val archiveLock = Mutex()
internal val djExpiryOptions = listOf(0, 1, 7, 30)
internal val djStorageOptions = listOf(128, 512, 1024)

internal data class DjThread(
    val id: String,
    val title: String,
    val updated: Long,
    val pinned: Boolean,
    val diary: DjDiary
) {
    fun encode(): JSONObject = JSONObject().put("id", id).put("title", title).put("updated", updated)
        .put("pinned", pinned).put("diary", JSONObject(diary.encode()))
}

internal data class DjShelf(
    val chats: List<DjThread> = emptyList(),
    val active: String = "",
    val taste: String = "",
    val days: Int = 0,
    val limitKiB: Int = 512,
    val enabled: Boolean = false,
    val storedBytes: Int = 0
) {
    fun diary(): DjDiary = (chats.find { it.id == active }?.diary ?: DjDiary()).copy(taste = taste)

    fun remove(id: String) = copy(chats = chats.filterNot { it.id == id }, active = if (id == active) "" else active)

    fun update(diary: DjDiary, now: Long): DjShelf {
        val old = chats.find { it.id == active }
        if (diary.turns.isEmpty() && diary.mix == null) return remove(active).copy(taste = diary.taste)
        val entry = DjThread(
            active.ifEmpty { UUID.randomUUID().toString() },
            old?.title ?: diary.turns.firstOrNull()?.first.orEmpty().take(60).ifBlank { "Mix Studio" },
            if (old != null && old.diary.turns == diary.turns) old.updated else now,
            old?.pinned == true, diary.copy(taste = "")
        )
        return copy(chats = listOf(entry) + chats.filterNot { it.id == entry.id }, active = entry.id, taste = diary.taste)
    }

    fun prune(now: Long): DjShelf {
        if (days == 0) return this
        val cutoff = now - TimeUnit.DAYS.toMillis(days.toLong())
        val kept = chats.filter { it.updated > cutoff }
        return copy(chats = kept, active = active.takeIf { id -> kept.any { it.id == id } }.orEmpty())
    }

    fun encode(): String {
        val rows = JSONArray()
        val json = JSONObject().put("chats", rows).put("active", active).put("taste", taste)
            .put("days", days).put("limitKiB", limitKiB).put("enabled", enabled)
        var available = limitKiB * 1024 * 3 / 4 - json.toString().toByteArray().size - 64
        for (thread in chats.sortedWith(compareByDescending<DjThread> { it.id == active }
            .thenByDescending { it.pinned }.thenByDescending { it.updated })) {
            val row = thread.encode()
            val bytes = row.toString().toByteArray().size + 1
            if (bytes > available) {
                check(!thread.pinned && thread.id != active)
                continue
            }
            available -= bytes
            rows.put(row)
        }
        return json.toString()
    }
}

internal fun decodeDjShelf(text: String, now: Long): DjShelf {
    val json = JSONObject(text)
    val storedBytes = 17 + 4 * ((text.toByteArray().size + 18) / 3)
    if (!json.has("chats")) return DjShelf(active = "legacy", storedBytes = storedBytes).update(decodeDjDiary(text), now)
    val rows = json.getJSONArray("chats")
    val chats = List(rows.length()) { index ->
        val row = rows.getJSONObject(index)
        DjThread(row.getString("id"), row.getString("title").take(60), row.getLong("updated"),
            row.optBoolean("pinned"), decodeDjDiary(row.getJSONObject("diary").toString()))
    }.sortedWith(compareByDescending<DjThread> { it.pinned }.thenByDescending { it.updated })
    return DjShelf(
        chats, json.optString("active"), json.optString("taste").take(DJ_TASTE_LIMIT),
        json.optInt("days").takeIf { it in djExpiryOptions } ?: 0,
        json.optInt("limitKiB").takeIf { it in djStorageOptions } ?: 512,
        json.optBoolean("enabled"), storedBytes
    )
}

internal class DjDiaryStore(context: Context) {
    private val app = context.applicationContext
    private val store by lazy { AndroidKeystoreCredentialStore(app) }

    suspend fun read(): DjDiary = load().diary()

    suspend fun save(
        diary: DjDiary,
        source: AssistantAiProvider = AssistantAiProvider.Offline,
        temporary: Boolean = false
    ): DjShelf? {
        if (temporary) return null
        return load(source) { it.update(diary, System.currentTimeMillis()) }
    }

    suspend fun load(
        source: AssistantAiProvider = AssistantAiProvider.Offline,
        edit: ((DjShelf) -> DjShelf)? = null
    ): DjShelf = withContext(Dispatchers.IO) {
        archiveLock.withLock {
            val key = if (source == AssistantAiProvider.Offline) LOCAL_DIARY else LOCAL_DIARY + "_" + source.storageId
            val now = System.currentTimeMillis()
            val previous = store.read(key)?.let { decodeDjShelf(it, now) } ?: DjShelf()
            val live = previous.prune(now)
            val next = (edit?.invoke(live) ?: live).prune(now)
            if (previous == next) return@withLock next
            val saved = if (next.copy(storedBytes = 0) == DjShelf()) {
                store.clear(key)
                DjShelf()
            } else {
                val encoded = next.encode()
                store.write(key, encoded)
                check(store.read(key) == encoded)
                decodeDjShelf(encoded, now)
            }
            val wasTimed = previous.days > 0 && previous.chats.isNotEmpty()
            val timed = saved.days > 0 && saved.chats.isNotEmpty()
            if (timed != wasTimed) {
                val scheduler = WorkManager.getInstance(app)
                val name = CLEANUP_WORK + key
                if (timed) {
                    val work = PeriodicWorkRequestBuilder<DjExpiryWorker>(12, TimeUnit.HOURS)
                        .setInputData(workDataOf("provider" to source.storageId)).build()
                    scheduler.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.KEEP, work)
                } else scheduler.cancelUniqueWork(name)
            }
            saved
        }
    }
}

internal class DjExpiryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val provider = AssistantAiProvider.entries.find { it.storageId == inputData.getString("provider") }
            ?: return Result.failure()
        return try {
            DjDiaryStore(applicationContext).load(provider)
            Result.success()
        } catch (_: JSONException) {
            Result.failure()
        } catch (_: IllegalStateException) {
            Result.retry()
        }
    }
}
