package com.novalink.app.link

import android.bluetooth.BluetoothSocket
import com.novalink.app.Core
import com.novalink.app.crypto.Crypto
import com.novalink.app.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.io.IOException
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * One encrypted connection to one peer.
 * 1) Both sides send a signed hello (identity key + ephemeral ECDH key).
 * 2) Keys are derived with HKDF; every later frame is AES-256-GCM with a strict counter.
 * 3) Known (trusted) peers are authenticated by their stored identity key.
 *    Unknown peers must pass pairing: both users confirm the same 6-digit code.
 */
class Session(
    private val sock: BluetoothSocket,
    private val initiator: Boolean,
    private val wantPair: Boolean,
    private val link: LinkManager
) {
    companion object {
        private val HELLO_TAG = "NOVALINK-HELLO".toByteArray()
        private const val MAX_FRAME = 16384
    }

    @Volatile var peerFp: String? = null
        private set
    @Volatile private var peerName: String = "Unknown"
    @Volatile private var closed = false
    @Volatile private var handshakeDone = false
    @Volatile private var authorized = false
    @Volatile private var lastRx = System.currentTimeMillis()

    private val inp = sock.inputStream
    private val out = sock.outputStream
    private val buf = ByteArray(8192)
    private var pending = ByteArray(0)
    private val writeLock = Any()

    private var sendKey = ByteArray(0)
    private var recvKey = ByteArray(0)
    private var sendCtr = 0L
    private var recvCtr = 0L

    private val established = AtomicBoolean(false)
    private val userDecision = CompletableDeferred<Boolean>()
    private val peerConfirmed = CompletableDeferred<Unit>()
    private var pairingActive = false

    fun initiatorFp(): String = if (initiator) Crypto.myFingerprint() else (peerFp ?: "")

    fun close() {
        closed = true
        try { sock.close() } catch (_: Exception) {}
    }

    // ---- framing -------------------------------------------------------------------------

    private fun readFrame(): ByteArray {
        while (true) {
            if (pending.size >= 4) {
                val len = ByteBuffer.wrap(pending, 0, 4).int
                if (len < 0 || len > MAX_FRAME) throw IOException("Bad frame length")
                if (pending.size >= 4 + len) {
                    val f = pending.copyOfRange(4, 4 + len)
                    pending = pending.copyOfRange(4 + len, pending.size)
                    return f
                }
            }
            val n = inp.read(buf)
            if (n < 0) throw IOException("Connection closed")
            pending += buf.copyOf(n)
        }
    }

    private fun writeFrame(bytes: ByteArray) = synchronized(writeLock) {
        val all = ByteBuffer.allocate(4 + bytes.size).putInt(bytes.size).put(bytes).array()
        val mtu = sock.maxTransmitPacketSize
        val chunk = if (mtu in 1..512) mtu else 512
        var off = 0
        while (off < all.size) {
            val end = minOf(all.size, off + chunk)
            out.write(all, off, end - off)
            off = end
        }
        out.flush()
    }

    private fun sendEnc(j: JSONObject) = synchronized(writeLock) {
        val ct = Crypto.seal(sendKey, sendCtr++, j.toString().toByteArray(Charsets.UTF_8))
        writeFrame(ct)
    }

    // ---- main ----------------------------------------------------------------------------

    fun run() {
        val watchdog = Core.scope.launch { delay(20_000); if (!handshakeDone) close() }
        try {
            val eph = Crypto.newEphemeral()
            val ephPub = eph.public.encoded
            val nonce = Crypto.random(16)
            val sig = Crypto.sign(HELLO_TAG + ephPub + nonce)
            val myHello = JSONObject().put("v", 1)
                .put("name", Core.myName.value.take(30))
                .put("id", Crypto.b64(Crypto.myPublic()))
                .put("eph", Crypto.b64(ephPub))
                .put("n", Crypto.b64(nonce))
                .put("s", Crypto.b64(sig))
                .toString().toByteArray(Charsets.UTF_8)
            writeFrame(myHello)

            val theirRaw = readFrame()
            val th = JSONObject(String(theirRaw, Charsets.UTF_8))
            if (th.getInt("v") != 1) throw SecurityException("Unsupported version")
            val tName = th.getString("name").take(30).filter { !it.isISOControl() }.ifBlank { "Unknown" }
            val tId = Crypto.unb64(th.getString("id"))
            val tEph = Crypto.unb64(th.getString("eph"))
            val tNonce = Crypto.unb64(th.getString("n"))
            val tSig = Crypto.unb64(th.getString("s"))
            if (!Crypto.verify(tId, HELLO_TAG + tEph + tNonce, tSig)) throw SecurityException("Bad signature")
            val fp = Crypto.fingerprint(tId)
            if (fp == Crypto.myFingerprint()) throw SecurityException("Connected to self")
            peerFp = fp
            peerName = tName

            val secret = Crypto.ecdh(eph.private, tEph)
            val transcript = Crypto.sha256(if (initiator) myHello + theirRaw else theirRaw + myHello)
            val okm = Crypto.hkdf(secret, transcript, "NOVALINK1".toByteArray(), 68)
            val k1 = okm.copyOfRange(0, 32)
            val k2 = okm.copyOfRange(32, 64)
            sendKey = if (initiator) k1 else k2
            recvKey = if (initiator) k2 else k1
            val code = ((ByteBuffer.wrap(okm, 64, 4).int and 0x7fffffff) % 1_000_000).toString().padStart(6, '0')
            handshakeDone = true
            watchdog.cancel()
            startKeepAlive()

            if (Core.peer(fp) != null) {
                authorized = true
                onEstablished()
            } else {
                if (!(wantPair || Core.isPairable())) throw SecurityException("Not in pairing mode")
                startPairing(fp, tId, tName, code)
            }

            while (!closed) {
                val enc = readFrame()
                lastRx = System.currentTimeMillis()
                val plain = Crypto.open(recvKey, recvCtr++, enc)
                handle(JSONObject(String(plain, Charsets.UTF_8)))
            }
        } catch (e: Exception) {
            if (wantPair && !established.get() && !closed) Core.toast("Pairing failed: ${e.message}")
        } finally {
            watchdog.cancel()
            if (pairingActive) { Core.pairing.value = null; Core.pairingHandler = null }
            link.unregister(this)
            close()
        }
    }

    private fun startKeepAlive() {
        Core.scope.launch(Dispatchers.IO) {
            while (!closed) {
                delay(15_000)
                if (System.currentTimeMillis() - lastRx > 50_000) { close(); break }
                try { sendEnc(JSONObject().put("t", "pg")) } catch (_: Exception) { close() }
            }
        }
    }

    private fun onEstablished() {
        if (!established.compareAndSet(false, true)) return
        val fp = peerFp ?: return
        if (!link.register(this)) { close(); return }
        Core.touchPeer(fp, peerName)
        Notifier.trustedConnected(peerName, fp)
        Core.flushOutbox(fp)
        Core.scope.launch(Dispatchers.IO) { sendStatus() }
    }

    private fun startPairing(fp: String, idPub: ByteArray, name: String, code: String) {
        if (Core.pairing.value != null) throw SecurityException("Another pairing is in progress")
        pairingActive = true
        Core.pairing.value = PairingRequest(name, code)
        Core.pairingHandler = { accept -> userDecision.complete(accept) }
        Core.scope.launch(Dispatchers.IO) {
            try {
                val ok = withTimeoutOrNull(120_000) { userDecision.await() } ?: false
                if (!ok) { close(); return@launch }
                Core.pairing.update { it?.copy(localConfirmed = true) }
                sendEnc(JSONObject().put("t", "pc"))
                val peerOk = withTimeoutOrNull(120_000) { peerConfirmed.await() }
                if (peerOk == null) { close(); return@launch }
                val now = System.currentTimeMillis()
                Core.addPeer(TrustedPeer(fp, name, Crypto.b64(idPub), now, now, "", 0))
                authorized = true
                Core.pairing.value = null
                Core.pairingHandler = null
                pairingActive = false
                Core.toast("Paired with $name")
                onEstablished()
            } catch (e: Exception) {
                close()
            }
        }
    }

    // ---- incoming ------------------------------------------------------------------------

    private fun handle(j: JSONObject) {
        val type = j.getString("t")
        if (type == "pg") return
        if (type == "pc") {
            if (pairingActive) {
                peerConfirmed.complete(Unit)
                Core.pairing.update { it?.copy(peerConfirmed = true) }
            }
            return
        }
        if (!authorized) throw SecurityException("Unauthorized frame")
        val fp = peerFp ?: return
        when (type) {
            "m" -> {
                val id = j.getString("id").take(64)
                if (!Core.hasMessage(fp, id)) {
                    val text = j.getString("text").take(4000)
                    Core.addMessage(ChatMessage(id, fp, false, MsgKind.TEXT, text,
                        ts = System.currentTimeMillis(), state = MsgState.RECEIVED))
                    if (!Core.appVisible || Core.currentChat != fp) Notifier.message(peerName, text, fp)
                }
                sendAck(id)
            }
            "l" -> {
                val id = j.getString("id").take(64)
                val lat = j.getDouble("lat")
                val lon = j.getDouble("lon")
                if (lat in -90.0..90.0 && lon in -180.0..180.0 && !Core.hasMessage(fp, id)) {
                    Core.addMessage(ChatMessage(id, fp, false, MsgKind.LOCATION, "", lat, lon,
                        j.optDouble("acc", 0.0).toFloat(), System.currentTimeMillis(), MsgState.RECEIVED))
                    if (!Core.appVisible || Core.currentChat != fp) Notifier.message(peerName, "Shared a location", fp)
                }
                sendAck(id)
            }
            "a" -> Core.setState(fp, j.getString("id"), MsgState.DELIVERED)
            "s" -> Core.updatePeerStatus(fp, j.getString("text").take(80), System.currentTimeMillis())
        }
    }

    private fun sendAck(id: String) {
        try { sendEnc(JSONObject().put("t", "a").put("id", id)) } catch (_: Exception) { close() }
    }

    // ---- outgoing ------------------------------------------------------------------------

    fun sendChat(m: ChatMessage): Boolean {
        if (!authorized || closed) return false
        val j = JSONObject().put("id", m.id)
        if (m.kind == MsgKind.TEXT) j.put("t", "m").put("text", m.text)
        else j.put("t", "l").put("lat", m.lat).put("lon", m.lon).put("acc", m.acc.toDouble())
        j.put("ts", m.ts)
        return try {
            sendEnc(j)
            peerFp?.let { Core.setState(it, m.id, MsgState.SENT) }
            true
        } catch (e: Exception) { close(); false }
    }

    fun sendStatus() {
        if (!authorized || closed) return
        try { sendEnc(JSONObject().put("t", "s").put("text", Core.myStatus.value)) } catch (_: Exception) { close() }
    }
}
