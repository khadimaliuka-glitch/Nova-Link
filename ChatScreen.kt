package com.novalink.app.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.novalink.app.Core
import com.novalink.app.data.ChatMessage
import com.novalink.app.data.MsgKind
import com.novalink.app.data.MsgState
import java.text.DateFormat
import java.util.Date

@Composable
fun ChatScreen(fp: String, onBack: () -> Unit) {
    val peers by Core.peers.collectAsStateWithLifecycle()
    val allMsgs by Core.messages.collectAsStateWithLifecycle()
    val connected by Core.connected.collectAsStateWithLifecycle()
    val showTime by Core.showTime.collectAsStateWithLifecycle()
    val peer = peers.firstOrNull { it.fp == fp }
    if (peer == null) { LaunchedEffect(Unit) { onBack() }; return }

    DisposableEffect(fp) {
        Core.currentChat = fp
        onDispose { if (Core.currentChat == fp) Core.currentChat = null }
    }
    val msgs = allMsgs[fp].orEmpty()
    val isConn = connected.contains(fp)
    val listState = rememberLazyListState()
    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) listState.animateScrollToItem(msgs.size - 1) }
    var text by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().background(N.Card).padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Avatar(peer.name, 38)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(peer.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Dot(isConn)
                    Muted(if (isConn) "Connected" else "Not connected")
                }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Menu") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Clear conversation") }, onClick = { menu = false; Core.clearChat(fp) })
                    DropdownMenuItem(text = { Text("Remove trusted device") }, onClick = { menu = false; confirmRemove = true })
                }
            }
        }
        if (peer.status.isNotBlank()) {
            Muted("Status: ${peer.status}", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), state = listState,
            contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (msgs.isEmpty()) item {
                Muted(
                    if (isConn) "No messages yet." else "No messages yet. Messages you write are queued and sent when this device is back in range.",
                    Modifier.padding(24.dp)
                )
            }
            items(msgs, key = { it.id }) { Bubble(it, showTime) }
        }
        if (!isConn && msgs.isNotEmpty()) Muted("Not connected: new messages wait in the queue.", Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        Row(Modifier.fillMaxWidth().background(N.Card).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(2000) },
                modifier = Modifier.weight(1f), placeholder = { Text("Message") },
                maxLines = 4, shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = N.Cyan, unfocusedBorderColor = N.Line)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = { Core.sendText(fp, text); text = "" },
                enabled = text.isNotBlank(),
                modifier = Modifier.size(46.dp).clip(CircleShape).background(if (text.isNotBlank()) N.Blue else N.Card2)
            ) { Icon(Icons.AutoMirrored.Filled.Send, "Send", tint = Color.White) }
        }
        Spacer(Modifier.navigationBarsPadding())
    }

    if (confirmRemove) AlertDialog(
        onDismissRequest = { confirmRemove = false },
        title = { Text("Remove ${peer.name}?") },
        text = { Text("This deletes the trust and the conversation. You will need to pair again.") },
        confirmButton = { TextButton({ confirmRemove = false; Core.removePeer(fp) }) { Text("Remove", color = N.Bad) } },
        dismissButton = { TextButton({ confirmRemove = false }) { Text("Cancel") } }
    )
}

@Composable
private fun Bubble(m: ChatMessage, showTime: Boolean) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val me = m.outgoing
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (me) Alignment.End else Alignment.Start) {
        Column(
            Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp))
                .background(if (me) N.Blue else N.Card2).padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (m.kind == MsgKind.TEXT) {
                Text(m.text, color = Color.White)
            } else {
                Text("Shared location", fontWeight = FontWeight.SemiBold, color = Color.White)
                Text("%.5f, %.5f".format(m.lat, m.lon), color = Color.White)
                if (m.acc > 0) Text("Accuracy about ${m.acc.toInt()} m", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton({
                        val uri = Uri.parse("geo:${m.lat},${m.lon}?q=${m.lat},${m.lon}")
                        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        catch (_: ActivityNotFoundException) { Core.toast("No maps app installed. Coordinates were shown above.") }
                    }) { Text("Open in maps", color = N.Cyan) }
                    TextButton({ clip.setText(AnnotatedString("%.5f, %.5f".format(m.lat, m.lon))); Core.toast("Copied") }) { Text("Copy", color = N.Cyan) }
                }
            }
            val label = when (m.state) {
                MsgState.QUEUED -> "Waiting for connection"
                MsgState.SENT -> "Sent"
                MsgState.DELIVERED -> "Delivered"
                MsgState.RECEIVED -> ""
            }
            val time = if (showTime) DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(m.ts)) else ""
            val meta = listOf(time, if (me) label else "").filter { it.isNotEmpty() }.joinToString(" · ")
            if (meta.isNotEmpty()) Text(meta, fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
        }
    }
}
