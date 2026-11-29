package com.novalink.app

import android.app.Application
import com.novalink.app.crypto.Crypto
import com.novalink.app.data.*
import com.novalink.app.link.LinkManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.UUID

/** Single source of truth shared by the UI and the background service. */
object Core {
    lateinit var app: Application
        private set
    lateinit var store: Store
        private set

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()

    val peers = MutableStateFlow<List<TrustedPeer>>(emptyList())
    val messages = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    val nearby = MutableStateFlow<List<NearbyDevice>>(emptyList())
    val connecting = MutableStateFlow<Set<String>>(emptySet())
    val connected = MutableStateFlow<Set<String>>(emptySet())
    val pairing = MutableStateFlow<PairingRequest?>(null)
    val linkState = MutableStateFlow(LinkState.STOPPED)
    val linkError = MutableStateFlow<String?>(null)
    val myName = MutableStateFlow("")
    val myStatus = MutableStateFlow("")
    val notifyEnabled = MutableStateFlow(true)
    val showTime = MutableStateFlow(true)
    val pairableUntil = MutableStateFlow(0L)
    val myFix = MutableStateFlow<Fix?>(null)
    val liveTargets = MutableStateFlow<Set<String>>(emptySet())
    val events = MutableSharedFlow<String>(extraBufferCapacity = 16)

    @Volatile var appVisible = false
    @Volatile var currentChat: String? = null
    @Volatile var link: LinkManager? = null
    @Volatile var pairingHandler: ((Boolean) -> Unit)? = null
    private var lastLiveSend = 0L

    fun init(a: Application) {
        app = a
        store = Store(a)
        reloadFromStore()
    }

    private fun reloadFromStore() {
        peers.value = store.loadPeers()
        messages.value = peers.value.associate { it.fp to store.loadMessages(it.fp) }
        myName.value = store.name
        myStatus.value = store.status
        notifyEnabled.value = store.notify
        showTime.value = store.showTime
    }

    fun toast(s: String) { events.tryEmit(s) }

    fun peer(fp: String) = peers.value.firstOrNull { it.fp == fp }
    fun peerById(id: String) = peers.value.firstOrNull { it.fp.startsWith(id) }
    fun isPairable() = System.currentTimeMillis() < pairableUntil.value

    fun addPeer(p: TrustedPeer) = synchronized(lock) {
        peers.value = peers.value.filter { it.fp != p.fp } + p
        store.savePeers(peers.value)
    }

    fun removePeer(fp: String) {
        link?.disconnect(fp)
        synchronized(lock) {
            peers.value = peers.value.filter { it.fp != fp }
            store.savePeers(peers.value)
            messages.update { it - fp }
            store.deleteMessages(fp)
        }
    }

    fun touchPeer(fp: String, name: String): Unit = synchronized(lock) {
        val p = peer(fp) ?: return
        peers.value = peers.value.map {
            if (it.fp == fp) p.copy(name = name, lastSeen = System.currentTimeMillis()) else it
        }
        store.savePeers(peers.value)
    }

    fun updatePeerStatus(fp: String, text: String, ts: Long): Unit = synchronized(lock) {
        val p = peer(fp) ?: return
        peers.value = peers.value.map { if (it.fp == fp) p.copy(status = text, statusTs = ts) else it }
        store.savePeers(peers.value)
    }

    fun hasMessage(fp: String, id: String) = messages.value[fp].orEmpty().any { it.id == id }

    fun addMessage(m: ChatMessage) = synchronized(lock) {
        val list = (messages.value[m.peerFp].orEmpty() + m).takeLast(500)
        messages.update { it + (m.peerFp to list) }
        store.saveMessages(m.peerFp, list)
    }

    private fun rank(s: MsgState) = when (s) {
        MsgState.QUEUED -> 0; MsgState.SENT -> 1; MsgState.DELIVERED -> 2; MsgState.RECEIVED -> 3
    }

    fun setState(fp: String, id: String, state: MsgState): Unit = synchronized(lock) {
        val list = messages.value[fp] ?: return
        var changed = false
        val n = list.map {
            if (it.id == id && it.outgoing && rank(state) > rank(it.state)) { changed = true; it.copy(state = state) } else it
        }
        if (changed) {
            messages.update { it + (fp to n) }
            store.saveMessages(fp, n)
        }
    }

    fun clearChat(fp: String) = synchronized(lock) {
        messages.update { it + (fp to emptyList()) }
        store.deleteMessages(fp)
    }

    private fun newId() = UUID.randomUUID().toString()

    fun sendText(fp: String, text: String) {
        val t = text.trim().take(2000)
        if (t.isEmpty()) return
        val m = ChatMessage(newId(), fp, true, MsgKind.TEXT, t, ts = System.currentTimeMillis(), state = MsgState.QUEUED)
        addMessage(m)
        scope.launch(Dispatchers.IO) { link?.session(fp)?.sendChat(m) }
    }

    fun sendLocation(fp: String, f: Fix) {
        val m = ChatMessage(newId(), fp, true, MsgKind.LOCATION, "", f.lat, f.lon, f.acc,
            System.currentTimeMillis(), MsgState.QUEUED)
        addMessage(m)
        scope.launch(Dispatchers.IO) { link?.session(fp)?.sendChat(m) }
    }

    /** Re-sends text messages that were never acknowledged. Receiver de-duplicates by id. */
    fun flushOutbox(fp: String) {
        val pending = messages.value[fp].orEmpty()
            .filter { it.outgoing && it.kind == MsgKind.TEXT && it.state != MsgState.DELIVERED }
        if (pending.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            val s = link?.session(fp) ?: return@launch
            pending.forEach { if (!s.sendChat(it)) return@launch }
        }
    }

    fun setMyStatus(text: String) {
        val t = text.trim().take(80)
        if (t.isEmpty()) return
        store.status = t
        myStatus.value = t
        scope.launch(Dispatchers.IO) { link?.broadcastStatus() }
    }

    fun setMyName(n: String) {
        val t = n.trim().take(30)
        if (t.isEmpty()) return
        store.name = t
        myName.value = t
    }

    fun setNotify(v: Boolean) { store.notify = v; notifyEnabled.value = v }
    fun setShowTime(v: Boolean) { store.showTime = v; showTime.value = v }

    fun answerPairing(accept: Boolean) {
        pairingHandler?.invoke(accept)
        if (!accept) pairing.value = null
    }

    fun onFix(f: Fix) {
        myFix.value = f
        val targets = liveTargets.value
        if (targets.isEmpty()) return
        val now = System.currentTimeMillis()
        if (now - lastLiveSend < 10_000) return
        lastLiveSend = now
        targets.filter { connected.value.contains(it) }.forEach { sendLocation(it, f) }
    }

    fun resetEverything() {
        link?.stop()
        store.clearAll()
        Crypto.resetIdentity()
        liveTargets.value = emptySet()
        myFix.value = null
        reloadFromStore()
    }
}
