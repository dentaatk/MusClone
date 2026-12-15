package com.ruangakun.app.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class RemoteUpdate(
    val versionCode: Int, val versionName: String, val pesan: String,
    val apkUrl: String, val pengumuman: String, val teksTombol: String,
)

// Cek jalur update cepat Cloudflare. Gagal = null, aplikasi tetap jalan biasa.
fun fetchRemoteUpdate(): RemoteUpdate? = try {
    val c = URL("https://update.gmblh.online/musclone.json").openConnection() as HttpURLConnection
    c.connectTimeout = 5000; c.readTimeout = 5000
    val text = c.inputStream.bufferedReader().readText(); c.disconnect()
    val j = JSONObject(text); val k = j.optJSONObject("konfigurasi") ?: JSONObject()
    RemoteUpdate(
        j.optInt("versionCode", 0), j.optString("versionName"), j.optString("pesan"),
        j.optString("apkUrl"), k.optString("pengumuman"),
        k.optString("teksTombolUpdate").ifBlank { "Download update" },
    )
} catch (e: Exception) { null }
