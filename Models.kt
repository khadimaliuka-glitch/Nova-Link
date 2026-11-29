package com.novalink.app.data

import android.bluetooth.BluetoothDevice

enum class MsgState { QUEUED, SENT, DELIVERED, RECEIVED }
enum class MsgKind { TEXT, LOCATION }
enum class LinkState { STOPPED, RUNNING }

data class ChatMessage(
    val id: String,
    val peerFp: String,
    val outgoing: Boolean,
    val kind: MsgKind,
    val text: String,
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val acc: Float = 0f,
    val ts: Long,
    val state: MsgState
)

data class TrustedPeer(
    val fp: String,
    val name: String,
    val pubKey: String,
    val since: Long,
    val lastSeen: Long,
    val status: String,
    val statusTs: Long
)

data class NearbyDevice(
    val id: String,
    val device: BluetoothDevice,
    val rssi: Int,
    val lastSeen: Long
)

data class Fix(val lat: Double, val lon: Double, val acc: Float, val ts: Long)

data class PairingRequest(
    val peerName: String,
    val code: String,
    val localConfirmed: Boolean = false,
    val peerConfirmed: Boolean = false
)
