package com.oneftunnel.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Persistensi profil (SharedPreferences, JSON array) — pengganti database asli. */
object ProfileStore {
    private const val PREF = "profiles"
    private const val KEY = "list"

    fun load(ctx: Context): MutableList<TunnelProfile> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return mutableListOf()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }.toMutableList()
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    fun save(ctx: Context, list: List<TunnelProfile>) {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
    }

    fun find(ctx: Context, id: String?): TunnelProfile? =
        load(ctx).firstOrNull { it.id == id }

    fun toJson(p: TunnelProfile) = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("protocol", p.protocol.name)
        put("host", p.host)
        put("port", p.port)
        put("username", p.username ?: "")
        put("password", p.password ?: "")
        put("uuid", p.uuid ?: "")
        put("sni", p.sni ?: "")
        put("payload", p.payload ?: "")
        put("wsPath", p.wsPath ?: "")
        put("tls", p.tls)
    }

    fun fromJson(o: JSONObject) = TunnelProfile(
        id = o.optString("id"),
        name = o.optString("name"),
        protocol = runCatching { Protocol.valueOf(o.optString("protocol")) }
            .getOrDefault(Protocol.SSH),
        host = o.optString("host"),
        port = o.optInt("port", 22),
        username = o.optString("username").ifEmpty { null },
        password = o.optString("password").ifEmpty { null },
        uuid = o.optString("uuid").ifEmpty { null },
        sni = o.optString("sni").ifEmpty { null },
        payload = o.optString("payload").ifEmpty { null },
        wsPath = o.optString("wsPath").ifEmpty { null },
        tls = o.optBoolean("tls", false)
    )

    fun newId(): String = "p" + System.currentTimeMillis().toString(36) + (0..999).random()
}
