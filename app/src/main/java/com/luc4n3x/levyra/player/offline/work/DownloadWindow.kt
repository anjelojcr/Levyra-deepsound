package com.luc4n3x.levyra.player.offline.work

import android.content.Context
import java.time.Duration
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object DownloadWindow {
    private fun storage(context: Context) = context.getSharedPreferences("download_window", Context.MODE_PRIVATE)

    suspend fun hour(context: Context) = withContext(Dispatchers.IO) {
        storage(context).getInt("hour", -1).takeIf { it in 0..23 } ?: -1
    }

    suspend fun save(context: Context, hour: Int) = withContext(Dispatchers.IO) {
        storage(context).edit().putInt("hour", hour).commit()
    }

    fun delayMs(hour: Int, now: ZonedDateTime): Long {
        if (hour !in 0..23 || hour == now.hour) return 0L
        val date = if (hour < now.hour) now.toLocalDate().plusDays(1) else now.toLocalDate()
        return Duration.between(now, date.atTime(hour, 0).atZone(now.zone)).toMillis().coerceAtLeast(0L)
    }
}
