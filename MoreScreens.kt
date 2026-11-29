package com.novalink.app.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.novalink.app.Core
import com.novalink.app.crypto.Crypto
import com.novalink.app.data.MsgKind
import com.novalink.app.link.LinkService
import java.text.DateFormat
import java.util.Date

@Composable
fun LocationScreen() {
    val ctx = LocalContext.current
    val fix by Core.myFix.collectAsStateWithLifecycle()
    val gps by LocationHelper.active.collectAsStateWithLifecycle()
    val peers by Core.peers.collectAsStateWithLifecycle()
    val connected by Core.connected.collectAsStateWithLifecycle()
    val live by Core.liveTargets.collectAsStateWithLifecycle()
    val msgs by Core.messages.collectAsStateWithLifecycle()

    fun startGps() { LocationHelper.start(ctx)?.let { Core.toast(it) } }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startGps() else Core.toast("Location permission was denied.")
    }
    fun requestGps() {
        if (Perms.hasLocation(ctx)) startGps() else permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenTitle("Location sharing", "Sent only to connected trusted devices, encrypted")
        Glass {
            Text("My position", fontWeight = FontWeight.SemiBold)
            val f = fix
            if (f != null) {
                Text("%.5f, %.5f".format(f.lat, f.lon), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Muted("Accuracy about ${f.acc.toInt()} m · updated " + DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(f.ts)))
            } else Muted("No position yet. GPS works without internet but may need a clear view of the sky.")
            Spacer(Modifier.height(10.dp))
            if (gps) GradientButton("Stop reading location", { LocationHelper.stop(); Core.liveTargets.value = emptySet() }, danger = true)
            else GradientButton("Read my location", { requestGps() })
            Spacer(Modifier.height(6.dp))
            Muted("Location is read only while this app is open. Live sharing stops when you leave the app.")
        }
        Glass {
            Text("Share with", fontWeight = FontWeight.SemiBold)
            val online = peers.filter { connected.contains(it.fp) }
            if (online.isEmpty()) Muted("No trusted device is connected right now.")
            online.forEach { p ->
                Spacer(Modifier.height(8.dp))
                Text(p.name)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GradientButton("Send once", {
                        val f = fix
                        if (f == null) Core.toast("Read your location first.") else { Core.sendLocation(p.fp, f); Core.toast("Location sent") }
                    }, ghost = true)
                    Text("Live", color = N.Muted)
                    Switch(checked = live.contains(p.fp), onCheckedChange = { on ->
                        Core.liveTargets.value = if (on) live + p.fp else live - p.fp
                        if (on && !gps) requestGps()
                    })
                }
            }
        }
        Glass {
            Text("Received locations", fontWeight = FontWeight.SemiBold)
            val latest = peers.mapNotNull { p ->
                msgs[p.fp].orEmpty().lastOrNull { !it.outgoing && it.kind == MsgKind.LOCATION }?.let { p to it }
            }
            if (latest.isEmpty()) Muted("Nothing received yet.")
            latest.forEach { (p, m) ->
                Spacer(Modifier.height(8.dp))
                Text(p.name, fontWeight = FontWeight.SemiBold)
                Text("%.5f, %.5f".format(m.lat, m.lon))
                Muted(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(m.ts)) +
                    if (m.acc > 0) " · about ${m.acc.toInt()} m" else "")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusScreen() {
    val mine by Core.myStatus.collectAsStateWithLifecycle()
    val peers by Core.peers.collectAsStateWithLifecycle()
    var custom by remember { mutableStateOf("") }
    val presets = listOf("Available", "Busy", "On the move", "Need help", "Safe", "Offline soon")

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenTitle("Text status", "Shared with trusted devices when connected")
        Glass {
            Text("My status", fontWeight = FontWeight.SemiBold)
            Text(mine, fontSize = 18.sp, color = N.Cyan)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { s -> FilterChip(selected = mine == s, onClick = { Core.setMyStatus(s) }, label = { Text(s) }) }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(custom, { custom = it.take(80) }, Modifier.fillMaxWidth(), placeholder = { Text("Custom status") }, singleLine = true)
            Spacer(Modifier.height(8.dp))
            GradientButton("Set custom status", { Core.setMyStatus(custom); custom = "" }, enabled = custom.isNotBlank())
        }
        Glass {
            Text("Trusted devices", fontWeight = FontWeight.SemiBold)
            if (peers.isEmpty()) Muted("No trusted devices yet.")
            peers.forEach { p ->
                Spacer(Modifier.height(8.dp))
                Text(p.name)
                Muted(if (p.status.isBlank()) "No status received yet" else p.status +
                    " · " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(p.statusTs)))
            }
        }
    }
}

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val name by Core.myName.collectAsStateWithLifecycle()
    val notify by Core.notifyEnabled.collectAsStateWithLifecycle()
    val showTime by Core.showTime.collectAsStateWithLifecycle()
    var edit by remember(name) { mutableStateOf(name) }
    var confirmReset by remember { mutableStateOf(false) }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val fp = remember { try { Crypto.prettyFingerprint(Crypto.myFingerprint()) } catch (e: Exception) { "unavailable" } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenTitle("Settings")
        Glass {
            Text("Profile name", fontWeight = FontWeight.SemiBold)
            OutlinedTextField(edit, { edit = it.take(30) }, Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            GradientButton("Save name", { Core.setMyName(edit); Core.toast("Saved") }, enabled = edit.isNotBlank() && edit != name)
            Muted("Shown to devices you pair with.")
        }
        Glass {
            Text("Notifications", fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Trusted device and message alerts")
                    Muted("A reconnect alert appears only after a real, authenticated connection. At most one per minute.")
                }
                Switch(notify, { Core.setNotify(it) })
            }
            if (Build.VERSION.SDK_INT >= 33 && !Perms.has(ctx, Manifest.permission.POST_NOTIFICATIONS)) {
                Spacer(Modifier.height(8.dp))
                GradientButton("Allow notifications", { notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS) }, ghost = true)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Show message times", Modifier.weight(1f))
                Switch(showTime, { Core.setShowTime(it) })
            }
        }
        Glass {
            Text("Background and battery", fontWeight = FontWeight.SemiBold)
            Muted("While NOVA LINK is on, a foreground service with a visible notification keeps Bluetooth discovery running. Battery saver, Doze or phone-maker restrictions can still delay reconnection. NOVA LINK does not bypass any of them.")
            Spacer(Modifier.height(8.dp))
            GradientButton("Open battery optimization settings", {
                try { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                catch (_: Exception) { Core.toast("Could not open settings.") }
            }, ghost = true)
        }
        Glass {
            Text("Connection technology", fontWeight = FontWeight.SemiBold)
            Muted("Discovery: Bluetooth LE advertising and scanning. Messages: a Bluetooth LE L2CAP socket, encrypted end to end with AES-256-GCM (keys from ECDH P-256). Wi-Fi Direct is not included in this version. Range depends on the phones and surroundings; no distance is guaranteed.")
        }
        Glass {
            Text("My identity fingerprint", fontWeight = FontWeight.SemiBold)
            Text(fp, fontSize = 13.sp, color = N.Cyan)
            Muted("Stored in the Android Keystore. Changes if you reset.")
        }
        Glass {
            Text("Privacy", fontWeight = FontWeight.SemiBold)
            Muted("Messages, trusted devices and settings stay on this phone. Nothing is sent to any server.")
            Spacer(Modifier.height(8.dp))
            GradientButton("Reset identity and delete all data", { confirmReset = true }, danger = true)
        }
    }
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text("Delete everything?") },
        text = { Text("This removes all trusted devices and messages and creates a new identity. You will need to pair again.") },
        confirmButton = {
            TextButton({
                confirmReset = false
                LinkService.stop(ctx)
                Core.resetEverything()
            }) { Text("Delete", color = N.Bad) }
        },
        dismissButton = { TextButton({ confirmReset = false }) { Text("Cancel") } }
    )
}
