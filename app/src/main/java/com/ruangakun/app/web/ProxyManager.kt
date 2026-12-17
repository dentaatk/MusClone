package com.ruangakun.app.web

import android.os.Handler
import android.os.Looper
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.ruangakun.app.data.ProxySettings
import java.util.concurrent.Executors

/**
 * Proxy mengikuti akun yang sedang aktif. ProxyController berlaku per
 * proses (satu proxy untuk semua WebView), jadi setiap kali pengguna
 * berpindah akun, proxy akun tujuan yang diterapkan di sini. [active]
 * selalu berisi pengaturan akun aktif terakhir yang diterapkan.
 *
 * WebView TIDAK diarahkan langsung ke proxy upstream: WebView sebagian
 * HP tidak menjawab auth proxy CONNECT (ERR_TUNNEL_CONNECTION_FAILED
 * terus). WebView diarahkan ke relay lokal 127.0.0.1 tanpa auth, dan
 * [LocalProxyRelay] yang meneruskan ke upstream dengan kredensial akun.
 *
 * Kredensial proxy tidak pernah ditulis di kode; pengguna mengisinya
 * sendiri di dialog pengaturan dan tersimpan di SharedPreferences privat.
 */
object ProxyManager {
    @Volatile
    var active: ProxySettings = ProxySettings()
        private set

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun isSupported(): Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)

    /** Jalur efektif: "host:port" kalau proxy benar-benar dipakai, kosong kalau langsung. */
    private fun route(settings: ProxySettings): String =
        if (settings.enabled && settings.host.isNotBlank() && settings.port in 1..65535) {
            "${settings.host}:${settings.port}"
        } else {
            ""
        }

    /**
     * Rule ProxyConfig HANYA host:port relay lokal. Format
     * user:pass@host TIDAK didukung addProxyRule — ia melempar
     * IllegalArgumentException dan aplikasi crash saat akun berproxy
     * dibuka (kejadian 2026-12-13). Auth upstream diurus relay.
     */
    private fun proxyRule(relayPort: Int): String = "127.0.0.1:$relayPort"

    /**
     * Identitas jalur termasuk kredensial. Provider seperti WaroengProxy
     * memakai endpoint yang sama untuk semua sesi, bedanya di username;
     * membandingkan host:port saja membuat ganti sesi dianggap jalur sama
     * sehingga kredensial aktif tidak diperbarui dan WebView tidak dimuat
     * ulang. Password cukup hash-nya, tidak perlu nilai aslinya.
     */
    private fun identity(settings: ProxySettings): String {
        val effective = route(settings)
        return if (effective.isEmpty()) "" else
            "$effective|${settings.username}|${settings.password.hashCode()}"
    }

    /** True kalau jalur efektif [settings] sama dengan yang sedang diterapkan. */
    fun isRouteApplied(settings: ProxySettings): Boolean = identity(settings) == identity(active)

    /**
     * Terapkan jalur akun aktif. Hasil dilaporkan jujur lewat [onResult]:
     * false = proxy diminta tapi GAGAL dipasang. Dalam keadaan gagal,
     * WebView TIDAK dibiarkan direct diam-diam: override diarahkan ke
     * relay tanpa upstream (semua koneksi ditolak 502) dan pemanggil
     * wajib menutup akun + memperingatkan pengguna.
     */
    fun apply(settings: ProxySettings, onResult: (Boolean) -> Unit = {}) {
        val effective = route(settings)
        val wantsProxy = settings.enabled
        fun done(ok: Boolean) = mainHandler.post { onResult(ok) }
        if (wantsProxy && effective.isEmpty()) {
            // Proxy nyala tapi host/port tidak valid: gagal, jangan direct.
            active = settings.copy(enabled = false)
            LocalProxyRelay.upstream = null
            blockDirect()
            done(false)
            return
        }
        if (!isSupported()) {
            // WebView tidak bisa dipaksa proxy: proxy nyala = gagal.
            active = if (wantsProxy) settings.copy(enabled = false) else settings
            LocalProxyRelay.upstream = null
            done(!wantsProxy)
            return
        }
        val onMain = Runnable { done(true) }
        runCatching {
            val controller = ProxyController.getInstance()
            LocalProxyRelay.upstream = if (effective.isNotEmpty()) settings else null
            val relayPort = if (effective.isNotEmpty()) LocalProxyRelay.ensureStarted() else 0
            when {
                effective.isNotEmpty() && relayPort > 0 -> {
                    active = settings
                    val config = ProxyConfig.Builder()
                        .addProxyRule(proxyRule(relayPort))
                        .build()
                    controller.setProxyOverride(config, executor, onMain)
                }
                effective.isNotEmpty() -> {
                    // Relay gagal dibuka: gagal tertutup, bukan direct.
                    active = settings.copy(enabled = false)
                    LocalProxyRelay.upstream = null
                    blockDirect()
                    done(false)
                }
                else -> {
                    active = settings
                    controller.clearProxyOverride(executor, onMain)
                }
            }
        }.onFailure {
            active = settings.copy(enabled = false)
            LocalProxyRelay.upstream = null
            if (wantsProxy) blockDirect()
            done(!wantsProxy)
        }
    }

    /**
     * Kunci jalur: arahkan WebView ke relay tanpa upstream sehingga
     * koneksi ditolak (502), bukan bocor direct pakai IP asli.
     * Kalau relay pun tidak bisa dibuka, override lama dibiarkan;
     * pemanggil menutup akun sebagai pengaman terakhir.
     */
    private fun blockDirect() {
        if (!isSupported()) return
        val port = LocalProxyRelay.ensureStarted()
        if (port <= 0) return
        LocalProxyRelay.upstream = null
        runCatching {
            val config = ProxyConfig.Builder().addProxyRule(proxyRule(port)).build()
            ProxyController.getInstance().setProxyOverride(config, executor, Runnable {})
        }
    }
}
