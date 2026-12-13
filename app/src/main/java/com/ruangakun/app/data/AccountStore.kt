package com.ruangakun.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** id dipakai sebagai nama profil WebView dan tidak pernah dipakai ulang. */
data class Account(val id: String, val name: String)

/** Limit mingguan akun: persen terpakai + teks reset, terbaca dari halaman Usage. */
data class UsageInfo(val percentUsed: Int, val resetText: String = "", val atMs: Long = 0L)

/**
 * Proxy milik satu akun. Semua field mulai kosong; pengguna yang mengisinya.
 * ProxyController Android berlaku per proses, jadi proxy yang dipakai adalah
 * proxy akun yang sedang aktif (mengikuti akun yang dibuka).
 */
data class ProxySettings(
    val enabled: Boolean = false,
    val host: String = "",
    val port: Int = 0,
    val username: String = "",
    val password: String = "",
)

/**
 * Satu entri kolam proxy: daftar proxy cadangan (mis. dari Webshare) yang
 * ditempel pengguna sendiri di aplikasi, lalu disebar ke akun-akun.
 * Kolam mulai kosong; tidak ada kredensial yang ditanam di kode.
 */
data class ProxyPoolEntry(
    val host: String,
    val port: Int,
    val username: String = "",
    val password: String = "",
    /** Kode negara (mis. "US", "SG"); dari Webshare atau parameter -cc-XX- di username. */
    val countryCode: String = "",
    /** "webshare", "manual" (impor tempel), atau "api:<nama sumber>". */
    val source: String = "manual",
    /** Hasil tes kecepatan terakhir (ms); null = belum dites, -1 = gagal/timeout. */
    val speedMs: Long? = null,
    /** IP keluar hasil tes terakhir; kosong = belum/gagal terbaca. */
    val exitIp: String = "",
    /** Kota IP keluar hasil tes terakhir; kosong = belum/gagal terbaca. */
    val exitCity: String = "",
) {
    fun toSettings() = ProxySettings(enabled = true, host = host, port = port, username = username, password = password)
}

/**
 * Urai daftar proxy yang ditempel pengguna, satu per baris. Format yang
 * diterima: `host:port:username:password`, `host:port`, dan
 * `username:password@host:port`. Baris kosong/tidak valid dilewati,
 * duplikat (host+port+username sama) dibuang.
 */
fun parseProxyPool(text: String): List<ProxyPoolEntry> {
    val result = mutableListOf<ProxyPoolEntry>()
    val seen = mutableSetOf<String>()
    text.lines().forEach { rawLine ->
        val line = rawLine.trim()
        if (line.isEmpty()) return@forEach
        val entry = parseProxyLine(line) ?: return@forEach
        if (seen.add("${entry.host}:${entry.port}:${entry.username}")) result += entry
    }
    return result
}

/** Negara dari parameter username WaroengProxy: -cc-SG- = Singapura. */
fun countryFromUsername(username: String): String =
    Regex("""(?:^|-)cc-([A-Za-z]{2})(?:-|$)""").find(username)?.groupValues?.get(1)?.uppercase() ?: ""

fun countryLabel(code: String): String = when (code.uppercase()) {
    "SG" -> "Singapura"; "US" -> "Amerika"; "ID" -> "Indonesia"
    "MY" -> "Malaysia"; "JP" -> "Jepang"; "GB" -> "Inggris"
    "DE" -> "Jerman"; "NL" -> "Belanda"; "AU" -> "Australia"
    else -> code.uppercase()
}

private fun parseProxyLine(rawLine: String): ProxyPoolEntry? {
    var username = ""
    var password = ""
    // Buang skema http://, https://, socks5:// di depan bila ada.
    var hostPort = rawLine.replace(Regex("^(?i)(https?|socks5h?)://"), "")
    val line = hostPort
    if ('@' in line) {
        // username:password@host:port — password boleh mengandung ':'.
        val at = line.lastIndexOf('@')
        val credentials = line.substring(0, at)
        hostPort = line.substring(at + 1)
        val colon = credentials.indexOf(':')
        if (colon < 0) return null
        username = credentials.substring(0, colon).trim()
        password = credentials.substring(colon + 1).trim()
        if (username.isEmpty()) return null
    }
    val parts = hostPort.split(':').map { it.trim() }
    val host: String
    val port: Int
    when {
        parts.size == 2 -> {
            host = parts[0]
            port = parts[1].toIntOrNull() ?: return null
        }
        // host:port:username:password — password boleh mengandung ':'.
        parts.size >= 4 && username.isEmpty() -> {
            host = parts[0]
            port = parts[1].toIntOrNull() ?: return null
            username = parts[2]
            password = parts.drop(3).joinToString(":")
            if (username.isEmpty()) return null
        }
        else -> return null
    }
    if (host.isEmpty() || host.any { it.isWhitespace() || it == '/' }) return null
    if (port !in 1..65535) return null
    return ProxyPoolEntry(host, port, username, password, countryFromUsername(username), "manual")
}

class AccountStore(context: Context) {
    private val prefs = context.getSharedPreferences("accounts", Context.MODE_PRIVATE)

    fun load(): List<Account> {
        val array = JSONArray(prefs.getString(KEY_LIST, "[]"))
        return List(array.length()) { i ->
            val o = array.getJSONObject(i)
            Account(o.getString("id"), o.getString("name"))
        }
    }

    fun save(accounts: List<Account>) {
        val array = JSONArray()
        accounts.forEach { array.put(JSONObject().put("id", it.id).put("name", it.name)) }
        prefs.edit().putString(KEY_LIST, array.toString()).apply()
    }

    fun newAccount(name: String) = Account("acc-" + UUID.randomUUID(), name)

    var themeName: String
        get() = prefs.getString(KEY_THEME, "hijau") ?: "hijau"
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    var lockEnabled: Boolean
        get() = prefs.getBoolean(KEY_LOCK, false)
        set(value) = prefs.edit().putBoolean(KEY_LOCK, value).apply()


    // --- Proxy per akun, kolam, dan API key Webshare ---

    fun loadProxies(): Map<String, ProxySettings> {
        val o = runCatching { JSONObject(prefs.getString(KEY_PROXIES, "{}")) }.getOrDefault(JSONObject())
        return o.keys().asSequence().associateWith { id ->
            val v = o.optJSONObject(id) ?: JSONObject()
            ProxySettings(v.optBoolean("enabled"), v.optString("host"), v.optInt("port"),
                v.optString("username"), v.optString("password"))
        }
    }

    fun saveProxies(map: Map<String, ProxySettings>) {
        val o = JSONObject()
        map.forEach { (id, v) -> o.put(id, JSONObject().put("enabled", v.enabled).put("host", v.host)
            .put("port", v.port).put("username", v.username).put("password", v.password)) }
        prefs.edit().putString(KEY_PROXIES, o.toString()).apply()
    }

    fun loadPool(): List<ProxyPoolEntry> {
        val a = runCatching { JSONArray(prefs.getString(KEY_POOL, "[]")) }.getOrDefault(JSONArray())
        return List(a.length()) { i -> val v = a.getJSONObject(i)
            ProxyPoolEntry(v.optString("host"), v.optInt("port"), v.optString("username"),
                v.optString("password"), v.optString("country"), v.optString("source", "manual"),
                if (v.has("speed")) v.optLong("speed") else null, v.optString("exitIp"), v.optString("exitCity")) }
    }

    fun savePool(pool: List<ProxyPoolEntry>) {
        val a = JSONArray()
        pool.forEach { v -> a.put(JSONObject().put("host", v.host).put("port", v.port)
            .put("username", v.username).put("password", v.password).put("country", v.countryCode)
            .put("source", v.source).apply { v.speedMs?.let { put("speed", it) } }
            .put("exitIp", v.exitIp).put("exitCity", v.exitCity)) }
        prefs.edit().putString(KEY_POOL, a.toString()).apply()
    }

    var webshareKeys: List<String>
        get() = prefs.getString(KEY_KEYS, "").orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() }
        set(value) = prefs.edit().putString(KEY_KEYS, value.joinToString("\n")).apply()

    /** Sisa limit mingguan terbaca dari halaman Usage akun (% terpakai). */
    fun loadUsage(): Map<String, UsageInfo> {
        val o = runCatching { JSONObject(prefs.getString(KEY_USAGE, "{}")) }.getOrDefault(JSONObject())
        return o.keys().asSequence().associateWith { id ->
            val v = o.optJSONObject(id) ?: JSONObject()
            UsageInfo(v.optInt("pct", -1), v.optString("reset"), v.optLong("at"))
        }.filterValues { it.percentUsed in 0..100 }
    }

    fun saveUsage(map: Map<String, UsageInfo>) {
        val o = JSONObject()
        map.forEach { (id, v) -> o.put(id, JSONObject().put("pct", v.percentUsed)
            .put("reset", v.resetText).put("at", v.atMs)) }
        prefs.edit().putString(KEY_USAGE, o.toString()).apply()
    }

    /** Profil yang menunggu dihapus saat aplikasi dibuka berikutnya. */
    var pendingDeletion: Set<String>
        get() = prefs.getStringSet(KEY_DELETE, emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet(KEY_DELETE, value).apply()

    private companion object {
        const val KEY_LIST = "list"
        const val KEY_LOCK = "lock"
        const val KEY_THEME = "theme"
        const val KEY_DELETE = "pending_deletion"
        const val KEY_PROXIES = "proxies"
        const val KEY_POOL = "pool"
        const val KEY_KEYS = "webshare_keys"
        const val KEY_USAGE = "usage"
    }
}
