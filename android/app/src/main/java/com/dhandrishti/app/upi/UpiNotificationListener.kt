package com.dhandrishti.app.upi

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.dhandrishti.app.BuildConfig
import com.dhandrishti.app.capture.SignalBus
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.core.crypto.Hmac
import com.dhandrishti.core.fusion.UpiCredit
import com.dhandrishti.core.upi.UpiDeduper
import com.dhandrishti.core.upi.UpiParser
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Parses + dedupes UPI notifications and publishes UpiCredit. Shared by the listener and the simulator fallback. */
@Singleton
class UpiIngest @Inject constructor(private val bus: SignalBus, private val settings: SettingsRepository) {
    private val deduper = UpiDeduper()
    @Volatile var listenerConnected = false

    suspend fun allowed(pkg: String): Boolean {
        val s = settings.current()
        val list = s.upiPackagesCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { UpiParser.DEFAULT_PACKAGES }
        val own = pkg == BuildConfig.APPLICATION_ID && (BuildConfig.DEBUG || s.demoMode) // simulator only
        return pkg in list || own
    }

    /** Returns true if a credit was emitted. The raw UPI ref is hashed immediately and then dropped. */
    suspend fun ingest(pkg: String, title: String?, text: String?, bigText: String?, tsMs: Long = System.currentTimeMillis()): Boolean {
        val parsed = UpiParser.parse(title, text, bigText) ?: return false
        if (!deduper.accept(pkg, parsed.paise, tsMs)) return false
        val refHash = parsed.ref?.let { Hmac.shortHash(settings.deviceSalt(), it) }
        bus.emit(UpiCredit(tsMs, parsed.paise, parsed.payerName, refHash, pkg))
        return true
    }
}

/** System notification listener for UPI apps (spec §7.8). The user grants access in system settings. */
@AndroidEntryPoint
class UpiNotificationListener : NotificationListenerService() {
    @Inject lateinit var ingest: UpiIngest
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onListenerConnected() { ingest.listenerConnected = true }
    override fun onListenerDisconnected() { ingest.listenerConnected = false }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val big = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        scope.launch { if (ingest.allowed(pkg)) ingest.ingest(pkg, title, text, big, sbn.postTime) }
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}
