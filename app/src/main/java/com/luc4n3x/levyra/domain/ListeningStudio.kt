package com.luc4n3x.levyra.domain

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

internal enum class StudioFeature {
    Analysis, AutoDj, SmartEq, Normalize, PeakGuard, Reactive, Cinema, Black, Clock, Travel, Predict, Stage, Floating, InvertSwipe, Stability, MatchLocal
}

internal enum class TransportKey { Shuffle, Previous, Play, Next, Repeat }

internal data class StudioOptions(
    val enabled: Set<StudioFeature> = emptySet(),
    val controls: List<TransportKey> = TransportKey.entries,
    val hidden: Set<TransportKey> = emptySet(),
    val nightHour: Int = 21,
    val dayHour: Int = 7
) {
    operator fun contains(feature: StudioFeature): Boolean = feature in enabled

    fun darkAt(hour: Int): Boolean =
        StudioFeature.Clock in enabled && if (nightHour > dayHour) {
            hour >= nightHour || hour < dayHour
        } else hour in nightHour until dayHour

    fun visibleControls() = controls.filterNot { it in hidden && it != TransportKey.Play }

    fun move(index: Int, delta: Int): StudioOptions {
        val target = index + delta
        if (target !in controls.indices) return this
        return copy(controls = controls.toMutableList().apply { add(target, removeAt(index)) })
    }
}

internal object ListeningStudio {
    private val mutable = MutableStateFlow(StudioOptions())
    val options = mutable.asStateFlow()
    val original = MutableStateFlow(false)
    val visible = MutableStateFlow(false)
    private val lock = Mutex()
    private lateinit var scope: CoroutineScope
    private lateinit var context: Context
    private fun prefs() = context.getSharedPreferences("listening_studio", Context.MODE_PRIVATE)

    fun start(app: Context, owner: CoroutineScope) {
        context = app.applicationContext
        scope = owner
        scope.launch(Dispatchers.IO) {
            lock.withLock {
                val saved = prefs()
                val enabled = saved.getStringSet("enabled", emptySet()).orEmpty()
                val hidden = saved.getStringSet("hidden", emptySet()).orEmpty()
                val order = saved.getString("order", "").orEmpty().split(',')
                mutable.value = StudioOptions(
                    enabled = StudioFeature.entries.filterTo(mutableSetOf()) { it.name in enabled },
                    controls = TransportKey.entries.sortedBy { order.indexOf(it.name).takeIf { pos -> pos >= 0 } ?: Int.MAX_VALUE },
                    hidden = TransportKey.entries.filterTo(mutableSetOf()) { it != TransportKey.Play && it.name in hidden },
                    nightHour = saved.getInt("night", 21).coerceIn(0, 23),
                    dayHour = saved.getInt("day", 7).coerceIn(0, 23)
                )
            }
        }
    }

    fun save(settings: StudioOptions) {
        scope.launch(Dispatchers.IO) {
            lock.withLock {
                if (prefs().edit()
                        .putStringSet("enabled", settings.enabled.mapTo(hashSetOf()) { it.name })
                        .putStringSet("hidden", settings.hidden.mapTo(hashSetOf()) { it.name })
                        .putString("order", settings.controls.joinToString(",") { it.name })
                        .putInt("night", settings.nightHour)
                        .putInt("day", settings.dayHour)
                        .commit()
                ) mutable.value = settings else Timber.w("Listening studio settings could not be saved")
            }
        }
    }
}
