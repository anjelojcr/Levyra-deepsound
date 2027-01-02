package com.luc4n3x.levyra.feature.assistant

import android.content.Context
import com.luc4n3x.levyra.data.security.AndroidKeystoreCredentialStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val LOCAL_DIARY = "djLocalDiaryV1"
private const val TURN_LIMIT = 12
internal const val DJ_TASTE_LIMIT = 120

internal data class DjDiary(
    val turns: List<Pair<String, String>> = emptyList(),
    val taste: String = "",
    val mix: DjPlan? = null
) {
    fun append(question: String, reply: String, plan: DjPlan? = mix) = copy(
        turns = (turns + (question.take(MAX_ASSISTANT_PROMPT_CHARS) to reply.take(2000))).takeLast(TURN_LIMIT),
        mix = plan
    )

    fun encode(): String {
        val rows = JSONArray()
        for ((question, reply) in turns) rows.put(JSONArray().put(question).put(reply))
        return JSONObject().put("taste", taste.take(DJ_TASTE_LIMIT)).put("turns", rows)
            .put("mix", mix?.let { DjRecipe("mix", it).encode() }).toString()
    }

    fun context(byteBudget: Int): List<Pair<String, String>> {
        val window = mutableListOf<Pair<String, String>>()
        var remaining = byteBudget
        for ((question, reply) in turns.asReversed()) {
            if (remaining < 64) break
            val user = djExcerpt(question, minOf(remaining / 3, 180))
            val answer = djExcerpt(reply, minOf(remaining - user.toByteArray().size - 20, 360))
            remaining -= user.toByteArray().size + answer.toByteArray().size + 20
            window.add(user to answer)
        }
        return window.reversed()
    }
}

internal fun decodeDjDiary(text: String): DjDiary {
    val json = JSONObject(text)
    val rows = json.getJSONArray("turns")
    val turns = buildList {
        for (index in (rows.length() - TURN_LIMIT).coerceAtLeast(0) until rows.length()) {
            val row = rows.getJSONArray(index)
            add(row.getString(0).take(MAX_ASSISTANT_PROMPT_CHARS) to row.getString(1).take(2000))
        }
    }
    return DjDiary(turns, json.optString("taste").take(DJ_TASTE_LIMIT),
        json.optJSONObject("mix")?.let { applyDjPlan(DjPlan(), it) })
}

internal class DjDiaryStore(context: Context) {
    private val app = context.applicationContext
    private val store by lazy { AndroidKeystoreCredentialStore(app) }

    suspend fun read(): DjDiary = withContext(Dispatchers.IO) {
        store.read(LOCAL_DIARY)?.let(::decodeDjDiary) ?: DjDiary()
    }

    suspend fun save(diary: DjDiary) = withContext(Dispatchers.IO) {
        if (diary == DjDiary()) {
            store.clear(LOCAL_DIARY)
        } else {
            val encoded = diary.encode()
            store.write(LOCAL_DIARY, encoded)
            check(store.read(LOCAL_DIARY) == encoded)
        }
    }
}
