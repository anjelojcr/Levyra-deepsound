package com.luc4n3x.levyra.data.locallibrary

import android.content.Context
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber

internal enum class RepairAction { Apply, Write, Undo }

internal class LocalRepairStore(context: Context) {
    private val preferences by lazy { context.getSharedPreferences("audio_repairs_v1", Context.MODE_PRIVATE) }
    private val cache by lazy { context.getSharedPreferences("audio_matches_v1", Context.MODE_PRIVATE) }
    val revision = MutableStateFlow(0L)
    @Volatile var covers: Map<String, String> = emptyMap()
        private set

    fun project(rows: List<LocalMediaEntity>): List<LocalMediaEntity> {
        if (rows.isEmpty() || preferences.all.isEmpty()) {
            covers = emptyMap()
            return rows
        }
        val images = mutableMapOf<String, String>()
        val projected = rows.map { row ->
            val repair = applied(row) ?: return@map row
            if (repair.proposed.cover.isNotBlank()) images[row.contentUri] = repair.proposed.cover
            if (repair.written) row else repair.proposed.project(row)
        }
        covers = images
        return projected
    }

    fun applied(row: LocalMediaEntity) = load(row, preferences.getString(row.identityKey, null))

    fun cached(row: LocalMediaEntity) = load(row, cache.getString(cacheSlot(row.identityKey), null))

    fun remember(repair: LocalRepair) {
        cache.edit().putString(cacheSlot(repair.identity), Json.encodeToString(repair)).apply()
    }

    fun save(identity: String, repair: LocalRepair?): Boolean {
        val edit = preferences.edit()
        if (repair == null) edit.remove(identity) else edit.putString(identity, Json.encodeToString(repair))
        val saved = edit.commit()
        revision.update { it + 1 }
        return saved
    }

    private fun cacheSlot(identity: String) = "match_${identity.hashCode() and 255}"

    private fun load(row: LocalMediaEntity, text: String?): LocalRepair? {
        if (text == null) return null
        return try {
            Json.decodeFromString<LocalRepair>(text).takeIf { it.matches(row) }
        } catch (failure: SerializationException) {
            Timber.w("Invalid repair record (%s)", failure.javaClass.simpleName)
            null
        }
    }
}
