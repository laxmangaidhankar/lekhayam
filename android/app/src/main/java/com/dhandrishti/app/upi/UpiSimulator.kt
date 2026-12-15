package com.dhandrishti.app.upi

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.dhandrishti.app.BuildConfig
import com.dhandrishti.core.util.Money
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlin.random.Random
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug/demo UPI simulator (spec §7.8): posts a realistic "Received ₹120 from Ramesh" notification from our
 * own channel, so the real listener + parser path runs. If notification access is not granted, it feeds the
 * same text straight into the parser instead.
 */
@Singleton
class UpiSimulator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ingest: UpiIngest,
) {
    suspend fun post(paise: Long, payer: String = "Ramesh") {
        val ref = (1..12).joinToString("") { Random.nextInt(10).toString() }
        val title = "Received ${Money.format(paise)}"
        val text = "${Money.format(paise)} received from $payer. UPI Ref No $ref"
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "UPI simulator (demo)", NotificationManager.IMPORTANCE_DEFAULT))
        val canPost = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (canPost && ingest.listenerConnected) {
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_notify_more)
                .setContentTitle(title).setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true).build()
            nm.notify(Random.nextInt(), n)
        } else {
            ingest.ingest(BuildConfig.APPLICATION_ID, title, text, null)
        }
    }

    companion object { const val CHANNEL = "upi_sim" }
}
