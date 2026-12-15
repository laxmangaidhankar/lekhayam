package com.dhandrishti.app.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings as AndroidSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class Stamp(val tsMs: Long, val monoMs: Long, val bootId: String)

/** Wall clock + monotonic clock + boot id for each payload (spec §5.2). */
@Singleton
class ClockSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    private var cachedBootId: String? = null

    suspend fun now(): Stamp {
        val boot = cachedBootId ?: settings.bootId(bootCount()).also { cachedBootId = it }
        return Stamp(System.currentTimeMillis(), SystemClock.elapsedRealtime(), boot)
    }

    private fun bootCount(): Int =
        runCatching { AndroidSettings.Global.getInt(context.contentResolver, AndroidSettings.Global.BOOT_COUNT) }.getOrDefault(-1)
}
