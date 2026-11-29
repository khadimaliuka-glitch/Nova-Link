package com.novalink.app.link

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import com.novalink.app.Core
import com.novalink.app.crypto.Crypto
import com.novalink.app.data.LinkState
import com.novalink.app.data.NearbyDevice
import java.io.IOException
import kotlinx.coroutines.flow.update
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Discovery: BLE advertising + scanning (service UUID + 8-byte id derived from the identity key).
 * Data link: a BLE L2CAP connection-oriented channel (a real stream socket). The PSM is published
 * in a GATT characteristic. Everything sent over it is encrypted by [Session].
 */
@SuppressLint("MissingPermission")
class LinkManager(private val ctx: Context) {
    companion object {
        val SERVICE_UUID: UUID = UUID.fromString("7a0f7e10-4e0a-4c6f-9a31-6e6f76616c6b")
        val PSM_UUID: UUID = UUID.fromString("7a0f7e11-4e0a-4c6f-9a31-6e6f76616c6b")
    }

    private val bm = ctx.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? = bm?.adapter
    private val handler = Handler(Looper.getMainLooper())
    private val myId = Crypto.myFingerprint().take(16)

    @Volatile private var running = false
    private var serverSocket: BluetoothServerSocket? = null
    private var gattServer: BluetoothGattServer? = null
    private var scanner: BluetoothLeScanner? = null
    private var advertiser: BluetoothLeAdvertiser? = null

    private val sessions = ConcurrentHashMap<String, Session>()
    private val seen = ConcurrentHashMap<String, NearbyDevice>()
    private val firstSeen = ConcurrentHashMap<String, Long>()
    private val lastAttempt = ConcurrentHashMap<String, Long>()
    private var lastPublish = 0L

    private fun fail(msg: String): Boolean {
        Core.linkError.value = msg
        Core.linkState.value = LinkState.STOPPED
        return false
    }

    fun start(): Boolean {
        val a = adapter ?: return fail("This phone has no Bluetooth.")
        if (!ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) return fail("This phone does not support Bluetooth LE.")
        if (!a.isEnabled) return fail("Bluetooth is turned off.")
        return try {
            running = true
            val ss = a.listenUsingInsecureL2capChannel()
            serverSocket = ss
            startGatt(ss.psm)
            startAdvertising(a)
            startScanning(a)
            thread(name = "nl-accept", isDaemon = true) { acceptLoop() }
            handler.postDelayed(pruneTask, 5_000)
            Core.link = this
            Core.linkError.value = null
            Core.linkState.value = LinkState.RUNNING
            true
        } catch (e: Exception) {
            stop()
            fail("Could not start: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    fun stop() {
        running = false
        handler.removeCallbacks(pruneTask)
        try { scanner?.stopScan(scanCb) } catch (_: Exception) {}
        try { advertiser?.stopAdvertising(advCb) } catch (_: Exception) {}
        try { gattServer?.close() } catch (_: Exception) {}
        try { serverSocket?.close() } catch (_: Exception) {}
        sessions.values.forEach { it.close() }
        sessions.clear()
        seen.clear(); firstSeen.clear()
        if (Core.link === this) Core.link = null
        Core.connecting.value = emptySet()
        Core.connected.value = emptySet()
        Core.nearby.value = emptyList()
        Core.linkState.value = LinkState.STOPPED
    }

    // ---- advertising / GATT --------------------------------------------------------------

    private val advCb = object : AdvertiseCallback() {
        override fun onStartFailure(errorCode: Int) {
            Core.linkError.value = "Bluetooth advertising failed (code $errorCode). Other phones may not see this one."
        }
    }

    private fun startAdvertising(a: BluetoothAdapter) {
        val adv = a.bluetoothLeAdvertiser ?: throw IOException("This phone cannot advertise over Bluetooth LE.")
        advertiser = adv
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(true)
            .build()
        val data = AdvertiseData.Builder().setIncludeDeviceName(false)
            .addServiceUuid(ParcelUuid(SERVICE_UUID)).build()
        val resp = AdvertiseData.Builder().setIncludeDeviceName(false)
            .addServiceData(ParcelUuid(SERVICE_UUID), Crypto.unhex(myId)).build()
        adv.startAdvertising(settings, data, resp, advCb)
    }

    private fun startGatt(psm: Int) {
        val psmBytes = byteArrayOf((psm shr 8).toByte(), psm.toByte())
        val server = bm.openGattServer(ctx, object : BluetoothGattServerCallback() {
            override fun onCharacteristicReadRequest(
                device: BluetoothDevice, requestId: Int, offset: Int, characteristic: BluetoothGattCharacteristic
            ) {
                if (characteristic.uuid == PSM_UUID) {
                    val o = offset.coerceIn(0, psmBytes.size)
                    gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, o, psmBytes.copyOfRange(o, psmBytes.size))
                } else {
                    gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_FAILURE, 0, null)
                }
            }
        }) ?: throw IOException("Could not open the Bluetooth GATT server.")
        gattServer = server
        val svc = BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)
        svc.addCharacteristic(BluetoothGattCharacteristic(PSM_UUID,
            BluetoothGattCharacteristic.PROPERTY_READ, BluetoothGattCharacteristic.PERMISSION_READ))
        server.addService(svc)
    }

    // ---- scanning ------------------------------------------------------------------------

    private val scanCb = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) = handleResult(result)
        override fun onBatchScanResults(results: MutableList<ScanResult>) = results.forEach { handleResult(it) }
        override fun onScanFailed(errorCode: Int) {
            Core.linkError.value = "Bluetooth scan failed (code $errorCode)."
        }
    }

    private fun startScanning(a: BluetoothAdapter) {
        val sc = a.bluetoothLeScanner ?: throw IOException("Bluetooth LE scanner unavailable.")
        scanner = sc
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE_UUID)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_BALANCED).build()
        sc.startScan(listOf(filter), settings, scanCb)
    }

    private fun handleResult(r: ScanResult) {
        val data = r.scanRecord?.getServiceData(ParcelUuid(SERVICE_UUID)) ?: return
        if (data.size != 8) return
        val id = Crypto.hex(data)
        if (id == myId) return
        val now = System.currentTimeMillis()
        seen[id] = NearbyDevice(id, r.device, r.rssi, now)
        firstSeen.putIfAbsent(id, now)
        if (now - lastPublish > 1000) publish()
        maybeAutoConnect(id)
    }

    private fun publish() {
        lastPublish = System.currentTimeMillis()
        Core.nearby.value = seen.values.sortedByDescending { it.rssi }
    }

    private val pruneTask = object : Runnable {
        override fun run() {
            if (!running) return
            val cutoff = System.currentTimeMillis() - 30_000
            seen.entries.removeIf { if (it.value.lastSeen < cutoff) { firstSeen.remove(it.key); true } else false }
            publish()
            handler.postDelayed(this, 5_000)
        }
    }

    /** Automatic reconnection to trusted devices. Lower id initiates; the other waits 12 s then tries too. */
    private fun maybeAutoConnect(id: String) {
        val peer = Core.peerById(id) ?: return
        if (sessions.containsKey(peer.fp) || Core.connecting.value.contains(id)) return
        val now = System.currentTimeMillis()
        if (now - (lastAttempt[id] ?: 0L) < 20_000) return
        val waited = now - (firstSeen[id] ?: now)
        if (myId > id && waited < 12_000) return
        val dev = seen[id] ?: return
        lastAttempt[id] = now
        connectTo(dev, false)
    }

    // ---- connections ---------------------------------------------------------------------

    fun pair(id: String) {
        val dev = seen[id] ?: run { Core.toast("That device is no longer in range."); return }
        connectTo(dev, true)
    }

    fun connect(id: String) {
        val dev = seen[id] ?: run { Core.toast("That device is no longer in range."); return }
        connectTo(dev, false)
    }

    fun disconnect(fp: String) { sessions[fp]?.close() }
    fun session(fp: String): Session? = sessions[fp]
    fun broadcastStatus() { sessions.values.forEach { it.sendStatus() } }

    private fun connectTo(dev: NearbyDevice, wantPair: Boolean) {
        if (Core.connecting.value.contains(dev.id)) return
        Core.connecting.update { it + dev.id }
        thread(name = "nl-connect", isDaemon = true) {
            var sock: BluetoothSocket? = null
            try {
                val psm = readPsm(dev.device) ?: throw IOException("Could not reach NOVA LINK on that phone.")
                sock = dev.device.createInsecureL2capChannel(psm)
                sock.connect()
                Core.connecting.update { it - dev.id }
                Session(sock, true, wantPair, this).run()
            } catch (e: Exception) {
                if (wantPair) Core.toast("Connection failed: ${e.message ?: "unknown error"}")
                try { sock?.close() } catch (_: Exception) {}
            } finally {
                Core.connecting.update { it - dev.id }
            }
        }
    }

    private fun readPsm(device: BluetoothDevice): Int? {
        val latch = CountDownLatch(1)
        var psm: Int? = null
        val cb = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) g.discoverServices()
                else if (newState == BluetoothProfile.STATE_DISCONNECTED) latch.countDown()
            }
            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                val c = g.getService(SERVICE_UUID)?.getCharacteristic(PSM_UUID)
                if (c == null || !g.readCharacteristic(c)) g.disconnect()
            }
            @Deprecated("Deprecated in Java")
            override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
                val v = c.value
                if (status == BluetoothGatt.GATT_SUCCESS && v != null && v.size == 2) {
                    psm = ((v[0].toInt() and 0xff) shl 8) or (v[1].toInt() and 0xff)
                }
                g.disconnect()
            }
        }
        val gatt = device.connectGatt(ctx, false, cb, BluetoothDevice.TRANSPORT_LE)
        try { latch.await(10, TimeUnit.SECONDS) } finally { try { gatt.close() } catch (_: Exception) {} }
        return psm
    }

    private fun acceptLoop() {
        while (running) {
            try {
                val s = serverSocket?.accept() ?: break
                thread(name = "nl-session", isDaemon = true) { Session(s, false, false, this).run() }
            } catch (e: IOException) {
                if (running) Core.linkError.value = "Bluetooth listener stopped: ${e.message}"
                break
            }
        }
    }

    // ---- session registry ----------------------------------------------------------------

    /** Keeps one session per peer. Both phones pick the same winner: the lower initiator fingerprint. */
    fun register(s: Session): Boolean {
        val fp = s.peerFp ?: return false
        synchronized(sessions) {
            val ex = sessions[fp]
            if (ex != null && s.initiatorFp() >= ex.initiatorFp()) return false
            sessions[fp] = s
            ex?.close()
        }
        Core.connected.value = sessions.keys.toSet()
        return true
    }

    fun unregister(s: Session) {
        val fp = s.peerFp ?: return
        sessions.remove(fp, s)
        Core.connected.value = sessions.keys.toSet()
    }
}
