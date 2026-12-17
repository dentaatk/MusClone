package com.ruangakun.app.web

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.HttpAuthHandler
import android.webkit.PermissionRequest
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import java.util.concurrent.Executors

private const val HOME_URL = "https://muse.ai"
private const val MAX_LIVE = 5
private val BRIDGE_ORIGINS = setOf("https://muse.ai", "https://*.muse.ai")
private val IN_APP_DOMAINS = listOf("muse.ai", "meta.com", "facebook.com", "instagram.com")

private fun Uri.isUnder(domains: List<String>): Boolean {
    val h = host ?: return false
    return scheme == "https" && domains.any { h == it || h.endsWith(".$it") }
}

/**
 * Satu WebView per akun, masing-masing dengan profil sendiri (cookie dan
 * storage terpisah), semuanya dalam satu proses. Maksimal MAX_LIVE tetap
 * hidup; yang paling lama tidak dipakai ditutup (login tetap tersimpan).
 */
class SessionManager(
    private val activity: ComponentActivity,
    private val onReplyDone: (accountId: String) -> Unit,
    private val onChooseFile: (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams) -> Boolean,
    private val proxyOf: (String) -> com.ruangakun.app.data.ProxySettings =
        { com.ruangakun.app.data.ProxySettings() },
) {
    val host = FrameLayout(activity)

    private val live = LinkedHashMap<String, WebView>(16, 0.75f, true)
    private val busy = mutableSetOf<String>()
    private val io = Executors.newSingleThreadExecutor()
    private val downloads = mutableMapOf<String, Downloads.Session>()
    /** Tema aplikasi (kartu slide dll). WebView dibiarkan biasa seperti
     *  aslinya Muse — tanpa CSS transparan/tema, biar tulisan terbaca. */
    var webTheme: String = "asli"

    private var currentId: String? = null

    /** Akun latar yang sedang generate (untuk peringatan pindah akun). */
    fun busyBackgroundIds(exceptId: String?): List<String> =
        busy.filter { it != exceptId && live.containsKey(it) }

    fun show(id: String) {
        val changed = currentId != id
        currentId = id
        val view = live[id] ?: create(id)
        // Proxy berlaku per proses mengikuti akun aktif. Akun latar
        // di-pause supaya tidak mengirim request lewat proxy akun aktif
        // atau IP asli secara diam-diam; hanya akun tampil yang jalan.
        live.forEach { (otherId, other) ->
            if (other === view) runCatching { other.onResume() }
            else runCatching { other.onPause() }
        }
        live.values.forEach { it.visibility = if (it === view) View.VISIBLE else View.INVISIBLE }
        if (changed) {
            view.alpha = 0f
            view.animate().alpha(1f).setDuration(180).start()
            view.requestFocus()
        }
        trim()
    }

    fun goBack(): Boolean {
        val view = live[currentId ?: return false] ?: return false
        if (!view.canGoBack()) return false
        view.goBack()
        return true
    }

    fun reload() {
        live[currentId ?: return]?.reload()
    }

    fun flush() {
        live.values.forEach { WebViewCompat.getProfile(it).cookieManager.flush() }
    }

    /**
     * Cookie login akun ini dalam format header "a=1; b=2" (siap tempel
     * ke impor cookie MusGosip). Profil diambil dari WebView yang hidup,
     * atau dari profil tersimpan kalau akun belum dibuka sesi ini.
     * Null kalau belum ada cookie (belum login).
     */
    fun cookieFor(id: String): String? {
        val profile = live[id]?.let { WebViewCompat.getProfile(it) }
            ?: runCatching { ProfileStore.getInstance().getOrCreateProfile(id) }.getOrNull()
            ?: return null
        val manager = profile.cookieManager
        manager.flush()
        val urls = listOf(
            HOME_URL, "https://www.muse.ai",
            "https://meta.com", "https://www.meta.com",
            "https://facebook.com", "https://www.facebook.com",
            "https://instagram.com", "https://www.instagram.com",
        )
        // Satu nama cookie cukup sekali; yang pertama (muse.ai) menang.
        val pairs = LinkedHashMap<String, String>()
        for (url in urls) {
            val header = runCatching { manager.getCookie(url) }.getOrNull() ?: continue
            for (part in header.split(';')) {
                val pair = part.trim()
                val eq = pair.indexOf('=')
                if (eq > 0) pairs.putIfAbsent(pair.substring(0, eq).trim(), pair)
            }
        }
        return pairs.values.joinToString("; ").ifBlank { null }
    }

    /** Logout dan buang data akun. Mengembalikan false kalau profil baru bisa dihapus nanti. */
    fun delete(id: String): Boolean {
        live[id]?.let { view ->
            val profile = WebViewCompat.getProfile(view)
            profile.cookieManager.removeAllCookies(null)
            profile.cookieManager.flush()
            profile.webStorage.deleteAllData()
            view.clearCache(true)
        }
        close(id)
        if (currentId == id) currentId = null
        return deleteProfile(id)
    }

    fun deleteProfile(id: String): Boolean =
        runCatching { ProfileStore.getInstance().deleteProfile(id) }.isSuccess

    fun destroy() {
        live.keys.toList().forEach(::close)
        io.shutdown()
    }

    private fun close(id: String) {
        busy.remove(id)
        val view = live.remove(id) ?: return
        host.removeView(view)
        view.destroy()
    }

    private fun trim() {
        while (live.size > MAX_LIVE) {
            val others = live.keys.filter { it != currentId }
            close(others.firstOrNull { it !in busy } ?: others.first())
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "RequiresFeature")
    private fun create(id: String): WebView {
        val view = WebView(activity)
        // Profil harus dipasang sebelum WebView dipakai untuk apa pun.
        WebViewCompat.setProfile(view, id)
        view.setBackgroundColor(android.graphics.Color.WHITE)
        view.settings.javaScriptEnabled = true
        view.settings.domStorageEnabled = true
        view.settings.allowFileAccess = false
        view.settings.allowContentAccess = false

        WebViewCompat.addWebMessageListener(view, WebScripts.BRIDGE, BRIDGE_ORIGINS) { _, message, _, isMainFrame, _ ->
            if (isMainFrame) message.data?.let { onMessage(id, it) }
        }
        WebViewCompat.addDocumentStartJavaScript(view, WebScripts.DOCUMENT_START, BRIDGE_ORIGINS)

        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                val url = request.url
                if (url.scheme == "https") {
                    // Redirect (alur login) tetap di dalam; link luar yang diketuk ke browser.
                    val external = request.isForMainFrame && request.hasGesture() &&
                        !request.isRedirect && !url.isUnder(IN_APP_DOMAINS)
                    if (external) openExternal(url)
                    return external
                }
                if (request.hasGesture() && url.scheme in listOf("http", "mailto", "tel")) openExternal(url)
                return true
            }

            override fun onReceivedHttpAuthRequest(
                v: WebView,
                handler: HttpAuthHandler,
                host: String,
                realm: String,
            ) {
                // Auth proxy diurus relay lokal (LocalProxyRelay), jadi
                // tantangan auth yang sampai ke sini adalah auth situs
                // tujuan. Jangan pernah menjawabnya dengan kredensial
                // proxy — itu membocorkan password proxy ke situs.
                handler.cancel()
            }

            override fun onRenderProcessGone(v: WebView, detail: RenderProcessGoneDetail): Boolean {
                val wasCurrent = currentId == id
                close(id)
                if (wasCurrent) {
                    currentId = null
                    host.post { show(id) }
                }
                return true
            }
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                v: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams,
            ) = onChooseFile(callback, params)

            // Kamera/mikrofon: hanya origin muse.ai, dan hanya yang
            // izin Android-nya sudah diberikan. Situs lain ditolak.
            override fun onPermissionRequest(request: PermissionRequest) {
                val origin = request.origin
                val host = origin?.host.orEmpty()
                val trusted = origin?.scheme == "https" &&
                    (host == "muse.ai" || host.endsWith(".muse.ai"))
                if (!trusted) {
                    request.deny()
                    return
                }
                val granted = request.resources.filter { resource ->
                    val permission = when (resource) {
                        PermissionRequest.RESOURCE_VIDEO_CAPTURE -> Manifest.permission.CAMERA
                        PermissionRequest.RESOURCE_AUDIO_CAPTURE -> Manifest.permission.RECORD_AUDIO
                        else -> null
                    }
                    permission != null &&
                        ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED
                }.toTypedArray()
                if (granted.isEmpty()) request.deny() else request.grant(granted)
            }

            override fun onPermissionRequestCanceled(request: PermissionRequest) {
                runCatching { request.deny() }
            }
        }
        view.setDownloadListener { url, userAgent, disposition, mime, _ ->
            when {
                url.startsWith("blob:") || url.startsWith("data:") ->
                    view.evaluateJavascript(
                        "window.__ruangFetch && window.__ruangFetch(${JSONObject.quote(url)})", null,
                    )
                url.startsWith("https://") || url.startsWith("http://") -> {
                    val cookies = WebViewCompat.getProfile(view).cookieManager
                    toast("Download dimulai")
                    Downloads.enqueue(
                        activity, cookies, url, userAgent, disposition, mime,
                        proxy = proxyOf(id),
                    ) { ok, info ->
                        activity.runOnUiThread {
                            toast(if (ok) "Selesai: $info" else "Download gagal")
                        }
                    }
                }
                else -> toast("Jenis link ini tidak didukung")
            }
        }

        host.addView(
            view,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        live[id] = view
        view.loadUrl(HOME_URL)
        return view
    }

    private fun onMessage(id: String, raw: String) {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return
        when (json.optString("type")) {
            "busy" -> busy.add(id)
            "done" -> {
                busy.remove(id)
                onReplyDone(id)
            }
            "error" -> toast(json.optString("message", "Download gagal"))
            "file-start" -> {
                val app = activity.applicationContext
                val fileId = json.optString("id")
                io.execute {
                    val session = Downloads.begin(
                        app, json.optString("name"), json.optString("mime"))
                    if (session == null) {
                        activity.runOnUiThread { toast("Download gagal") }
                    } else {
                        downloads[fileId] = session
                        activity.runOnUiThread { toast("Download dimulai: ${session.name}") }
                    }
                }
            }
            "file-chunk" -> {
                val fileId = json.optString("id")
                val data = json.optString("data")
                io.execute {
                    runCatching {
                        downloads[fileId]?.write(Base64.decode(data, Base64.DEFAULT))
                    }.onFailure { downloads.remove(fileId)?.abort() }
                }
            }
            "file-end" -> {
                val fileId = json.optString("id")
                io.execute {
                    val session = downloads.remove(fileId)
                    val ok = session?.finish() == true
                    val name = session?.name ?: "file"
                    val folder = session?.folder ?: "Download"
                    activity.runOnUiThread {
                        toast(if (ok) "Selesai: $name di $folder" else "Download gagal")
                    }
                }
            }
            "file-abort" -> {
                val fileId = json.optString("id")
                io.execute { downloads.remove(fileId)?.abort() }
                toast(json.optString("message", "Download gagal"))
            }
        }
    }

    private fun openExternal(url: Uri) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, url))
        } catch (_: ActivityNotFoundException) {
            toast("Tidak ada aplikasi untuk membuka link ini")
        }
    }

    private fun toast(text: String) = Toast.makeText(activity, text, Toast.LENGTH_SHORT).show()

    companion object {
        fun isSupported(): Boolean = listOf(
            WebViewFeature.MULTI_PROFILE,
            WebViewFeature.WEB_MESSAGE_LISTENER,
            WebViewFeature.DOCUMENT_START_SCRIPT,
        ).all(WebViewFeature::isFeatureSupported)
    }
}
