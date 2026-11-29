package com.novalink.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import com.novalink.app.Core
import com.novalink.app.data.Fix
import kotlinx.coroutines.flow.MutableStateFlow

/** Uses the phone's GPS/network location only. No internet is needed for GPS fixes. */
object LocationHelper {
    val active = MutableStateFlow(false)
    private var lm: LocationManager? = null
    private var listener: LocationListener? = null

    @SuppressLint("MissingPermission")
    fun start(ctx: Context): String? {
        if (!Perms.hasLocation(ctx)) return "Location permission is not granted."
        val m = ctx.getSystemService(LocationManager::class.java) ?: return "No location service on this phone."
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { try { m.isProviderEnabled(it) } catch (_: Exception) { false } }
        if (providers.isEmpty()) return "Location is turned off. Turn it on in system settings."
        stop()
        val l = object : LocationListener {
            override fun onLocationChanged(loc: Location) {
                Core.onFix(Fix(loc.latitude, loc.longitude, if (loc.hasAccuracy()) loc.accuracy else 0f, System.currentTimeMillis()))
            }
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }
        try {
            providers.forEach { m.requestLocationUpdates(it, 5000L, 3f, l, Looper.getMainLooper()) }
            providers.firstNotNullOfOrNull { m.getLastKnownLocation(it) }?.let { l.onLocationChanged(it) }
        } catch (e: Exception) { return "Could not read location: ${e.message}" }
        lm = m; listener = l; active.value = true
        return null
    }

    fun stop() {
        listener?.let { try { lm?.removeUpdates(it) } catch (_: Exception) {} }
        listener = null
        active.value = false
    }
}
