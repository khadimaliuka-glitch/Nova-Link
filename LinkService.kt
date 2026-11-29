package com.novalink.app.link

import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.novalink.app.Core

/** Foreground service: keeps BLE discovery and reconnection alive while the user has turned NOVA LINK on. */
class LinkService : Service() {
    companion object {
        const val ACTION_STOP = "com.novalink.app.STOP"
        fun start(ctx: Context) = ContextCompat.startForegroundService(ctx, Intent(ctx, LinkService::class.java))
        fun stop(ctx: Context) { ctx.stopService(Intent(ctx, LinkService::class.java)) }
    }

    private var manager: LinkManager? = null
    private val btReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val st = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
            if (st == BluetoothAdapter.STATE_OFF || st == BluetoothAdapter.STATE_TURNING_OFF) {
                Core.linkError.value = "Bluetooth was turned off."
                stopSelf()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopSelf(); return START_NOT_STICKY }
        if (manager != null) return START_NOT_STICKY
        val stopIntent = PendingIntent.getService(this, 1,
            Intent(this, LinkService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        try {
            val n = Notifier.serviceNotification(this, stopIntent)
            if (Build.VERSION.SDK_INT >= 29) {
                ServiceCompat.startForeground(this, Notifier.SERVICE_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            } else {
                startForeground(Notifier.SERVICE_ID, n)
            }
        } catch (e: Exception) {
            Core.linkError.value = "Android did not allow the background service: ${e.message}"
            stopSelf()
            return START_NOT_STICKY
        }
        ContextCompat.registerReceiver(this, btReceiver, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        val m = LinkManager(applicationContext)
        manager = m
        if (!m.start()) stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        try { unregisterReceiver(btReceiver) } catch (_: Exception) {}
        manager?.stop()
        manager = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
