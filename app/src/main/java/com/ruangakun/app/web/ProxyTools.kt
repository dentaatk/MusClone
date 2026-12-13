package com.ruangakun.app.web

import android.util.Base64
import com.ruangakun.app.data.ProxyPoolEntry
import com.ruangakun.app.data.ProxySettings
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Ambil kolam proxy otomatis via API Webshare + tes
 * kecepatan kolam. API key milik pengguna, hanya tersimpan di HP dan
 * hanya dikirim ke Webshare. Semua fungsi di sini
 * blocking — panggil dari background thread/coroutine IO.
 */
object ProxyTools {

    /**
     * GET daftar proxy Webshare (mode direct). Kalau [usOnly], hanya
     * country_code == "US" yang diambil. Proxy yang valid=false dibuang.
     * Melempar Exception dengan pesan Bahasa Indonesia kalau gagal.
     */
    fun fetchWebsharePool(apiKey: String, usOnly: Boolean): List<ProxyPoolEntry> {
        val key = apiKey.trim()
        require(key.isNotEmpty()) { "API key Webshare masih kosong" }
        val result = mutableListOf<ProxyPoolEntry>()
        var page = 1
        while (page <= 10) {
            val url = URL(
                "https://proxy.webshare.io/api/v2/proxy/list/" +
                    "?mode=direct&page=$page&page_size=100",
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Authorization", "Token $key")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code == 401 || code == 403) {
                conn.disconnect()
                throw IllegalStateException("API key Webshare ditolak (HTTP $code). Cek lagi key-nya di dashboard Webshare → API Keys.")
            }
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("Webshare menjawab HTTP $code. Coba lagi sebentar lagi.")
            }
            val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            conn.disconnect()
            val root = JSONObject(body)
            val results = root.optJSONArray("results") ?: break
            for (i in 0 until results.length()) {
                val o = results.optJSONObject(i) ?: continue
                if (!o.optBoolean("valid", true)) continue
                val country = o.optString("country_code").uppercase()
                if (usOnly && country != "US") continue
                val host = o.optString("proxy_address")
                val port = o.optInt("port", 0)
                if (host.isBlank() || port !in 1..65535) continue
                result += ProxyPoolEntry(
                    host = host,
                    port = port,
                    username = o.optString("username"),
                    password = o.optString("password"),
                    countryCode = country,
                    source = "webshare",
                )
            }
            if (root.isNull("next") || results.length() == 0) break
            page++
        }
        return result.distinctBy { "${it.host}:${it.port}:${it.username}" }
    }


    /** Hasil ambil Webshare dari banyak API key: entri gabungan + kegagalan per key. */
    data class WebshareFetchResult(
        val entries: List<ProxyPoolEntry>,
        val failures: List<String>,
    )

    /**
     * Ambil kolam dari SEMUA API key tersimpan lalu gabung dan dedupe
     * berdasarkan host:port. Satu key gagal tidak menggagalkan key lain;
     * kegagalannya dicatat di [WebshareFetchResult.failures].
     */
    fun fetchWebsharePoolFromKeys(apiKeys: List<String>, usOnly: Boolean): WebshareFetchResult {
        val keys = apiKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        require(keys.isNotEmpty()) { "Belum ada API key Webshare. Tambahkan dulu ya." }
        val merged = mutableListOf<ProxyPoolEntry>()
        val failures = mutableListOf<String>()
        keys.forEachIndexed { index, key ->
            runCatching { fetchWebsharePool(key, usOnly) }
                .onSuccess { merged += it }
                .onFailure { error ->
                    failures += "API key #${index + 1}: " +
                        (error.message ?: "gagal mengambil proxy dari Webshare.")
                }
        }
        return WebshareFetchResult(
            entries = merged.distinctBy { "${it.host}:${it.port}:${it.username}" },
            failures = failures,
        )
    }


    /**
     * Sisa kuota bandwidth Webshare satu API key, dibaca dari API resmi:
     * batas dari subscription/plan (bandwidth_limit GB, 0 = tanpa batas),
     * terpakai dari stats/aggregate (bandwidth_total byte).
     * Null kalau tidak terbaca — pemanggil menampilkan "belum terbaca",
     * tidak mengarang angka. Kredensial tidak pernah ikut ditampilkan.
     */
    fun fetchWebshareQuota(apiKey: String): String? = runCatching {
        val key = apiKey.trim(); if (key.isEmpty()) return null
        fun get(path: String): JSONObject {
            val conn = (URL("https://proxy.webshare.io/api/v2/$path")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 15_000; readTimeout = 20_000
                setRequestProperty("Authorization", "Token $key")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code !in 200..299) { conn.disconnect(); error("HTTP $code") }
            val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            conn.disconnect(); return JSONObject(body)
        }
        val plans = get("subscription/plan/").optJSONArray("results") ?: return null
        var limitGb = 0.0; var unlimited = false; var found = false
        for (i in 0 until plans.length()) {
            val plan = plans.optJSONObject(i) ?: continue
            if (plan.optString("status") != "active") continue
            found = true
            val limit = plan.optDouble("bandwidth_limit", -1.0)
            if (limit == 0.0) unlimited = true else if (limit > 0) limitGb += limit
        }
        if (!found) return null
        if (unlimited) return "tanpa batas"
        if (limitGb <= 0) return null
        val usedBytes = get("stats/aggregate/").optLong("bandwidth_total", -1L)
        if (usedBytes < 0) return null
        val usedGb = usedBytes / 1_000_000_000.0
        val leftGb = (limitGb - usedGb).coerceAtLeast(0.0)
        fun gb(v: Double) = if (v >= 10) String.format("%.0f", v) else String.format("%.2f", v)
        "sisa ${gb(leftGb)} dari ${gb(limitGb)} GB"
    }.getOrNull()

    /** Kuota semua key tersimpan, satu baris per key tanpa kredensial. */
    fun fetchWebshareQuotas(apiKeys: List<String>): String {
        val keys = apiKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (keys.isEmpty()) return "Kuota proxy: belum ada API key Webshare."
        return keys.mapIndexed { i, key ->
            val q = fetchWebshareQuota(key)
            "Kuota proxy" + (if (keys.size > 1) " #${i + 1}" else "") +
                ": " + (q ?: "belum terbaca")
        }.joinToString("\n")
    }

    /**
     * Tes kecepatan semua proxy kolam secara paralel (maks 6 bersamaan).
     * Yang diukur: waktu konek ke proxy + CONNECT ke ipapi.co:443
     * sampai proxy menjawab 200. Hasil dikembalikan sebagai salinan daftar
     * dengan speedMs + IP keluar/kota terisi (-1/kosong kalau gagal), urutan asli dipertahankan.
     */
    fun testPoolSpeed(pool: List<ProxyPoolEntry>): List<ProxyPoolEntry> {
        if (pool.isEmpty()) return pool
        val executor = Executors.newFixedThreadPool(minOf(6, pool.size))
        try {
            val futures = pool.map { entry -> executor.submit<TestResult> { testOne(entry) } }
            return pool.mapIndexed { index, entry ->
                val result = runCatching { futures[index].get(30, TimeUnit.SECONDS) }
                    .getOrDefault(TestResult(-1L))
                entry.copy(speedMs = result.ms, exitIp = result.exitIp, exitCity = result.exitCity)
            }
        } finally {
            executor.shutdownNow()
        }
    }

    /** Cek proxy akun: id akun -> hidup? Paralel, maks 6. */
    fun testAccountProxies(proxies: Map<String, ProxySettings>): Map<String, Boolean> {
        val active = proxies.filterValues { it.enabled && it.host.isNotBlank() && it.port in 1..65535 }
        if (active.isEmpty()) return emptyMap()
        val executor = Executors.newFixedThreadPool(minOf(6, active.size))
        try {
            val futures = active.mapValues { (_, s) ->
                executor.submit<TestResult> { testOne(ProxyPoolEntry(s.host, s.port, s.username, s.password)) }
            }
            return futures.mapValues { (_, f) ->
                runCatching { f.get(30, TimeUnit.SECONDS).ms }.getOrDefault(-1L) >= 0
            }
        } finally { executor.shutdownNow() }
    }

    /**
     * Diagnostik jalur akun: CONNECT auth.muse.ai:443 lewat proxy akun,
     * kembalikan pesan berisi kode respons upstream (tanpa kredensial).
     */
    fun testAccountRoute(settings: ProxySettings): String {
        if (!settings.enabled || settings.host.isBlank() || settings.port !in 1..65535) {
            return "Akun aktif belum memakai proxy."
        }
        val start = System.nanoTime()
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(settings.host, settings.port), 10_000)
                socket.soTimeout = 10_000
                val auth = if (settings.username.isNotEmpty()) {
                    val raw = "${settings.username}:${settings.password}".toByteArray(Charsets.UTF_8)
                    "\r\nProxy-Authorization: Basic " + Base64.encodeToString(raw, Base64.NO_WRAP)
                } else ""
                val request = "CONNECT auth.muse.ai:443 HTTP/1.1\r\n" +
                    "Host: auth.muse.ai:443$auth\r\n\r\n"
                socket.getOutputStream().write(request.toByteArray(Charsets.US_ASCII))
                socket.getOutputStream().flush()
                val status = readLineRaw(socket) ?: return "Jalur akun: proxy tidak menjawab."
                var header = readLineRaw(socket)
                while (!header.isNullOrEmpty()) header = readLineRaw(socket)
                val ms = (System.nanoTime() - start) / 1_000_000
                val code = status.split(' ').getOrNull(1) ?: "?"
                when (code) {
                    "200" -> "Jalur akun OK: proxy menjawab 200 ke auth.muse.ai (${ms} ms)."
                    "407" -> "Jalur akun ditolak: proxy menjawab 407 (login proxy/sesi ditolak). Generate ulang proxy-nya, ttl panjang."
                    else -> "Jalur akun gagal: proxy menjawab $code ke auth.muse.ai."
                }
            }
        } catch (e: Exception) {
            "Jalur akun gagal: ${e.javaClass.simpleName} saat menyambung proxy."
        }
    }

    private data class TestResult(val ms: Long, val exitIp: String = "", val exitCity: String = "")

    /**
     * CONNECT ke ipapi.co:443 lewat proxy (auth Basic bila ada), ukur
     * waktu sampai proxy menjawab 200, lalu lanjut TLS di tunnel yang
     * sama untuk membaca IP keluar + kota. Gagal baca IP tidak
     * menggagalkan tes kecepatan; IP/kota cukup kosong (tampil strip).
     */
    private fun testOne(entry: ProxyPoolEntry): TestResult {
        val start = System.nanoTime()
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(entry.host, entry.port), 8_000)
                socket.soTimeout = 8_000
                val auth = if (entry.username.isNotEmpty()) {
                    val raw = "${entry.username}:${entry.password}".toByteArray(Charsets.UTF_8)
                    "\r\nProxy-Authorization: Basic " +
                        Base64.encodeToString(raw, Base64.NO_WRAP)
                } else {
                    ""
                }
                val request = "CONNECT ipapi.co:443 HTTP/1.1\r\n" +
                    "Host: ipapi.co:443$auth\r\n\r\n"
                socket.getOutputStream().write(request.toByteArray(Charsets.US_ASCII))
                socket.getOutputStream().flush()
                // Baca header jawaban byte-per-byte supaya tidak menelan
                // byte TLS berikutnya ke buffer.
                val statusLine = readLineRaw(socket) ?: return TestResult(-1L)
                if (!statusLine.contains(" 200")) return TestResult(-1L)
                var header = readLineRaw(socket)
                while (!header.isNullOrEmpty()) header = readLineRaw(socket)
                val ms = (System.nanoTime() - start) / 1_000_000
                val (ip, city) = runCatching { fetchExitInfo(socket) }.getOrDefault("" to "")
                TestResult(ms, ip, city)
            }
        } catch (_: Exception) {
            TestResult(-1L)
        }
    }

    private fun readLineRaw(socket: Socket): String? {
        val input = socket.getInputStream()
        val bytes = mutableListOf<Byte>()
        while (true) {
            val b = input.read()
            if (b < 0) return if (bytes.isEmpty()) null else String(bytes.toByteArray(), Charsets.US_ASCII)
            if (b == '\n'.code) break
            if (b != '\r'.code) bytes.add(b.toByte())
            if (bytes.size > 8192) break
        }
        return String(bytes.toByteArray(), Charsets.US_ASCII)
    }

    /** GET ipapi.co/json di dalam tunnel CONNECT yang sudah terbuka. */
    private fun fetchExitInfo(socket: Socket): Pair<String, String> {
        val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
        val ssl = factory.createSocket(socket, "ipapi.co", 443, true) as SSLSocket
        ssl.soTimeout = 8_000
        ssl.startHandshake()
        val request = "GET /json/ HTTP/1.1\r\nHost: ipapi.co\r\n" +
            "Accept: application/json\r\nConnection: close\r\n\r\n"
        ssl.getOutputStream().write(request.toByteArray(Charsets.US_ASCII))
        ssl.getOutputStream().flush()
        val body = BufferedReader(InputStreamReader(ssl.getInputStream())).use { it.readText() }
        val jsonText = body.substring(body.indexOf('{'), body.lastIndexOf('}') + 1)
        val json = JSONObject(jsonText)
        return json.optString("ip") to json.optString("city")
    }
}
