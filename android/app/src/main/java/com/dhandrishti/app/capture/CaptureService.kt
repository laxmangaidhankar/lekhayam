package com.dhandrishti.app.capture

import kotlinx.coroutines.launch
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.dhandrishti.app.MainActivity
import com.dhandrishti.app.R
import com.dhandrishti.app.audio.AudioPipeline
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/**
 * Foreground capture service (spec §7.1). Started from the Home screen while the app is visible.
 * Owns the audio pipeline (and the camera from phase 6).
 */
@AndroidEntryPoint
class CaptureService : LifecycleService() {
    @Inject lateinit var audio: AudioPipeline
    @Inject lateinit var camera: CameraHost
    @Inject lateinit var notes: com.dhandrishti.app.vision.NoteHook
    @Inject lateinit var llm: com.dhandrishti.app.llm.LlmClient

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP) { stopSelf(); return START_NOT_STICKY }
        val useCamera = intent?.getBooleanExtra(EXTRA_CAMERA, true) ?: true
        var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        if (useCamera) types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        ServiceCompat.startForeground(this, NOTIF_ID, notification(), types)
        audio.start(lifecycleScope)
        if (useCamera) { notes.attach(); camera.start(this) }
        // Keep the LLM warm while capture runs (spec §9.1), so a resolver call does not pay the load time.
        lifecycleScope.launch { runCatching { llm.warmUp() } }
        running.value = true
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        audio.stop(); camera.stop(); notes.detach()
        running.value = false
        super.onDestroy()
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.capture_channel), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val pause = PendingIntent.getService(this, 1, Intent(this, CaptureService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(getString(R.string.capture_notification, getString(R.string.app_name)))
            .setContentIntent(open).setOngoing(true)
            .addAction(0, getString(R.string.pause), pause)
            .build()
    }

    companion object {
        private const val CHANNEL = "capture"
        private const val NOTIF_ID = 42
        const val ACTION_STOP = "stop"
        const val EXTRA_CAMERA = "camera"
        val running = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> get() = running

        fun start(ctx: Context, camera: Boolean) =
            ContextCompat.startForegroundService(ctx, Intent(ctx, CaptureService::class.java).putExtra(EXTRA_CAMERA, camera))

        fun stop(ctx: Context) = ctx.stopService(Intent(ctx, CaptureService::class.java))
    }
}
