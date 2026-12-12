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

    fun apply(settings: ProxySettings, onApplied: () -> Unit = {}) {
        active = settings
        if (!isSupported()) {
            onApplied()
            return
        }
        // Listener setProxyOverride jalan di executor, jadi pindahkan
        // ke main thread karena onApplied menyentuh WebView.
        val onMain = Runnable { mainHandler.post { onApplied() } }
        // Defensif: kegagalan proxy tidak boleh menjatuhkan aplikasi.
        // Rule tidak valid / WebView bermasalah -> jalur langsung saja.
        runCatching {
            val controller = ProxyController.getInstance()
            val effective = route(settings)
            // Upstream relay selalu mengikuti akun aktif, termasuk saat
            // proxy dimatikan (null) supaya koneksi baru tidak bocor ke
            // proxy akun sebelumnya.
            LocalProxyRelay.upstream = if (effective.isNotEmpty()) settings else null
            val relayPort = if (effective.isNotEmpty()) LocalProxyRelay.ensureStarted() else 0
            if (effective.isNotEmpty() && relayPort > 0) {
                val config = ProxyConfig.Builder()
                    .addProxyRule(proxyRule(relayPort))
                    .build()
                controller.setProxyOverride(config, executor, onMain)
            } else {
                // Proxy mati, atau relay gagal dibuka: jalur langsung.
                if (effective.isNotEmpty()) {
                    LocalProxyRelay.upstream = null
                    active = settings.copy(enabled = false)
                }
                controller.clearProxyOverride(executor, onMain)
            }
        }.onFailure {
            LocalProxyRelay.upstream = null
            active = settings.copy(enabled = false)
            runCatching {
                ProxyController.getInstance().clearProxyOverride(executor, onMain)
            }.onFailure { mainHandler.post { onApplied() } }
        }
    }
}
