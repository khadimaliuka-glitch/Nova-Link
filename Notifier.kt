package com.novalink.app.link

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.novalink.app.Core
import com.novalink.app.MainActivity
import com.novalink.app.R
import java.util.concurrent.ConcurrentHashMap

object Notifier {
    const val CH_SERVICE = "service"
    const val CH_TRUSTED = "trusted"
    const val CH_MSG = "messages"
    const val SERVICE_ID = 1
    private val lastTrusted = ConcurrentHashMap<String, Long>()

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_SERVICE, "Background link", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel(CH_TRUSTED, "Trusted device nearby", NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CH_MSG, "Messages", NotificationManager.IMPORTANCE_HIGH))
    }

    fun canNotify(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    fun serviceNotification(ctx: Context, stop: PendingIntent): Notification =
        NotificationCompat.Builder(ctx, CH_SERVICE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("NOVA LINK is running")
            .setContentText("Listening for trusted devices over Bluetooth LE")
            .setOngoing(true)
            .setContentIntent(openApp(ctx))
            .addAction(0, "Stop", stop)
            .build()

    @SuppressLint("MissingPermission")
    private fun post(ctx: Context, id: Int, n: Notification) {
        if (!canNotify(ctx)) return
        try { NotificationManagerCompat.from(ctx).notify(id, n) } catch (_: SecurityException) {}
    }

    /** Only called after a real, authenticated connection exists. At most one per minute per device. */
    fun trustedConnected(name: String, fp: String) {
        if (!Core.notifyEnabled.value) return
        if (Core.appVisible) return
        val now = System.currentTimeMillis()
        if (now - (lastTrusted[fp] ?: 0L) < 60_000) return
        lastTrusted[fp] = now
        val ctx = Core.app
        post(ctx, fp.hashCode(), NotificationCompat.Builder(ctx, CH_TRUSTED)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Trusted device connected")
            .setContentText("$name is in range and connected.")
            .setContentIntent(openApp(ctx))
            .setAutoCancel(true)
            .build())
    }

    fun message(name: String, text: String, fp: String) {
        if (!Core.notifyEnabled.value) return
        val ctx = Core.app
        post(ctx, fp.hashCode() + 1, NotificationCompat.Builder(ctx, CH_MSG)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(name)
            .setContentText(text.take(120))
            .setContentIntent(openApp(ctx))
            .setAutoCancel(true)
            .build())
    }
}
