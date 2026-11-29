package com.novalink.app.ui

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.novalink.app.Core
import com.novalink.app.data.LinkState
import com.novalink.app.link.LinkService
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeScreen(onChat: (String) -> Unit, onNearby: () -> Unit) {
    val ctx = LocalContext.current
    val state by Core.linkState.collectAsStateWithLifecycle()
    val err by Core.linkError.collectAsStateWithLifecycle()
    val peers by Core.peers.collectAsStateWithLifecycle()
    val connected by Core.connected.collectAsStateWithLifecycle()
    val status by Core.myStatus.collectAsStateWithLifecycle()
    val running = state == LinkState.RUNNING

    fun launchService() {
        try { Core.linkError.value = null; LinkService.start(ctx) }
        catch (e: Exception) { Core.linkError.value = "Could not start: ${e.message}" }
    }
    val enableBt = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Perms.btEnabled(ctx)) launchService()
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (!Perms.hasBt(ctx)) Core.toast("Bluetooth permission is required to find nearby devices.")
        else if (!Perms.btEnabled(ctx)) enableBt.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        else launchService()
    }
    fun onToggle() {
        if (running) { LinkService.stop(ctx); return }
        if (!Perms.hasBt(ctx)) { permLauncher.launch(Perms.startRequest()); return }
        if (!Perms.btEnabled(ctx)) { enableBt.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)); return }
        launchService()
    }

    val pulse = rememberInfiniteTransition(label = "pulse")
    val a by pulse.animateFloat(0.35f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "a")

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Glass {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(84.dp).alpha(if (running) a else 0.6f).clip(CircleShape)
                            .background(Brush.radialGradient(listOf(if (running) N.Ok else N.Bad, Color.Transparent)))
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(if (running) "NOVA LINK is on" else "NOVA LINK is off", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Muted(
                        if (running) "Looking for trusted devices and reconnecting automatically."
                        else "Turn on to be found by, and reconnect to, your paired phones."
                    )
                    Spacer(Modifier.height(12.dp))
                    GradientButton(if (running) "Turn off" else "Turn on", { onToggle() },
                        Modifier.fillMaxWidth(), danger = running)
                    if (err != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(err!!, color = N.Bad, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Muted("Range depends on the phones, obstacles and radio conditions. No distance is guaranteed.")
                }
            }
        }
        item { Text("Trusted devices", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
        if (peers.isEmpty()) {
            item {
                Glass {
                    Text("No trusted devices yet", fontWeight = FontWeight.SemiBold)
                    Muted("Open Nearby on both phones to pair them. Pairing needs both people to confirm the same code.")
                    Spacer(Modifier.height(10.dp))
                    GradientButton("Go to Nearby", onNearby, ghost = true)
                }
            }
        } else {
            items(peers, key = { it.fp }) { p ->
                val on = connected.contains(p.fp)
                Glass(Modifier.clickable { onChat(p.fp) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Avatar(p.name)
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(p.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Dot(on)
                            }
                            if (p.status.isNotBlank()) Muted("Status: ${p.status}")
                            Muted(
                                if (on) "Connected" else if (p.lastSeen > 0)
                                    "Not connected · last seen " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(p.lastSeen))
                                else "Not connected"
                            )
                        }
                    }
                }
            }
        }
        item { Muted("My status: $status") }
    }
}

@Composable
fun NearbyScreen() {
    val state by Core.linkState.collectAsStateWithLifecycle()
    val nearby by Core.nearby.collectAsStateWithLifecycle()
    val connecting by Core.connecting.collectAsStateWithLifecycle()
    val connected by Core.connected.collectAsStateWithLifecycle()
    val peers by Core.peers.collectAsStateWithLifecycle()
    val pairableUntil by Core.pairableUntil.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val running = state == LinkState.RUNNING
    val pairable = now < pairableUntil

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle("Nearby devices", "Phones running NOVA LINK within Bluetooth range") }
        if (!running) item {
            Glass { Text("NOVA LINK is off", fontWeight = FontWeight.SemiBold); Muted("Turn it on from the Home screen to search.") }
        }
        item {
            Glass {
                Text("Pair a new phone", fontWeight = FontWeight.SemiBold)
                Muted("1. On the phone that will RECEIVE the request, tap “Allow pairing”.\n2. On the other phone, tap Pair next to it.\n3. Both phones show a 6-digit code. Confirm only if they match.")
                Spacer(Modifier.height(10.dp))
                if (pairable) {
                    Muted("Allowing pairing for another ${((pairableUntil - now) / 1000).coerceAtLeast(0)} s")
                    Spacer(Modifier.height(6.dp))
                    GradientButton("Stop allowing pairing", { Core.pairableUntil.value = 0 }, ghost = true)
                } else {
                    GradientButton("Allow pairing for 2 minutes", { Core.pairableUntil.value = System.currentTimeMillis() + 120_000 }, enabled = running)
                }
            }
        }
        if (running && nearby.isEmpty()) item { Muted("Searching… no NOVA LINK devices found yet.") }
        items(nearby, key = { it.id }) { d ->
            val trusted = peers.firstOrNull { it.fp.startsWith(d.id) }
            val isConn = trusted != null && connected.contains(trusted.fp)
            val busy = connecting.contains(d.id)
            val signal = when { d.rssi >= -60 -> "strong"; d.rssi >= -80 -> "medium"; else -> "weak" }
            Glass {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Avatar(trusted?.name ?: "?")
                    Column(Modifier.weight(1f)) {
                        Text(trusted?.name ?: "New NOVA LINK device", fontWeight = FontWeight.SemiBold)
                        Muted("ID ${d.id.take(6).uppercase()} · signal $signal (${d.rssi} dBm)")
                        if (trusted != null) Muted(if (isConn) "Trusted · connected" else "Trusted")
                    }
                    when {
                        isConn -> Text("Connected", color = N.Ok, fontSize = 13.sp)
                        busy -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        trusted != null -> GradientButton("Connect", { Core.link?.connect(d.id) }, ghost = true)
                        else -> GradientButton("Pair", { Core.link?.pair(d.id) })
                    }
                }
            }
        }
    }
}

@Composable
fun PairingScreen(req: com.novalink.app.data.PairingRequest) {
    Box(Modifier.fillMaxSize().background(N.Bg).statusBarsPadding().navigationBarsPadding().padding(20.dp)) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Avatar(req.peerName, 72)
            Spacer(Modifier.height(12.dp))
            Text("Pair with ${req.peerName}?", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Muted("Both phones must show the same code. If they differ, tap Cancel: someone may be intercepting the connection.")
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).background(N.Card2)
                    .border(1.dp, N.Cyan, androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).padding(horizontal = 28.dp, vertical = 16.dp)
            ) {
                Text(req.code.chunked(3).joinToString(" "), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = N.Cyan, letterSpacing = 4.sp)
            }
            Spacer(Modifier.height(16.dp))
            Muted(
                when {
                    req.localConfirmed && req.peerConfirmed -> "Finishing…"
                    req.localConfirmed -> "You confirmed. Waiting for ${req.peerName}…"
                    req.peerConfirmed -> "${req.peerName} confirmed. Waiting for you."
                    else -> "Waiting for both phones to confirm."
                }
            )
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GradientButton("Cancel", { Core.answerPairing(false) }, Modifier.weight(1f), ghost = true)
                GradientButton("Codes match", { Core.answerPairing(true) }, Modifier.weight(1f), enabled = !req.localConfirmed)
            }
        }
    }
}
