package com.novalink.app.data

import android.content.Context
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

class Store(ctx: Context) {
    private val sp = ctx.getSharedPreferences("novalink", Context.MODE_PRIVATE)

    var name: String
        get() = sp.getString("name", null) ?: (Build.MODEL ?: "Android")
        set(v) { sp.edit().putString("name", v).apply() }
    var status: String
        get() = sp.getString("status", "Available") ?: "Available"
        set(v) { sp.edit().putString("status", v).apply() }
    var notify: Boolean
        get() = sp.getBoolean("notify", true)
        set(v) { sp.edit().putBoolean("notify", v).apply() }
    var showTime: Boolean
        get() = sp.getBoolean("showTime", true)
        set(v) { sp.edit().putBoolean("showTime", v).apply() }

    fun loadPeers(): List<TrustedPeer> = try {
        val a = JSONArray(sp.getString("peers", "[]"))
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            TrustedPeer(o.getString("fp"), o.getString("name"), o.getString("pub"),
                o.getLong("since"), o.optLong("last", 0), o.optString("status", ""), o.optLong("statusTs", 0))
        }
    } catch (e: Exception) { emptyList() }

    fun savePeers(list: List<TrustedPeer>) {
        val a = JSONArray()
        list.forEach {
            a.put(JSONObject().put("fp", it.fp).put("name", it.name).put("pub", it.pubKey)
                .put("since", it.since).put("last", it.lastSeen)
                .put("status", it.status).put("statusTs", it.statusTs))
        }
        sp.edit().putString("peers", a.toString()).apply()
    }

    fun loadMessages(fp: String): List<ChatMessage> = try {
        val a = JSONArray(sp.getString("msgs_$fp", "[]"))
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            ChatMessage(o.getString("id"), fp, o.getBoolean("out"),
                MsgKind.valueOf(o.getString("kind")), o.optString("text", ""),
                o.optDouble("lat", 0.0), o.optDouble("lon", 0.0), o.optDouble("acc", 0.0).toFloat(),
                o.getLong("ts"), MsgState.valueOf(o.getString("state")))
        }
    } catch (e: Exception) { emptyList() }

    fun saveMessages(fp: String, list: List<ChatMessage>) {
        val a = JSONArray()
        list.takeLast(500).forEach {
            a.put(JSONObject().put("id", it.id).put("out", it.outgoing).put("kind", it.kind.name)
                .put("text", it.text).put("lat", it.lat).put("lon", it.lon).put("acc", it.acc.toDouble())
                .put("ts", it.ts).put("state", it.state.name))
        }
        sp.edit().putString("msgs_$fp", a.toString()).apply()
    }

    fun deleteMessages(fp: String) { sp.edit().remove("msgs_$fp").apply() }
    fun clearAll() { sp.edit().clear().apply() }
}
