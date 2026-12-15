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
) {
    val host = FrameLayout(activity)

    private val live = LinkedHashMap<String, WebView>(16, 0.75f, true)
    private val busy = mutableSetOf<String>()
    private val io = Executors.newSingleThreadExecutor()
    private val downloads = mutableMapOf<String, Downloads.Session>()
    var webTheme: String = "asli"
        set(value) { field = value; live.values.forEach(::applyWebTheme) }

    /** Gambar tema kecil (data URI) disiapkan sekali per tema. */
    private var themeDataUri: Pair<String, String>? = null
    private fun themeImageDataUri(theme: String): String? {
        themeDataUri?.takeIf { it.first == theme }?.let { return it.second }
        val resId = when (theme) {
            "anime" -> com.ruangakun.app.R.drawable.bg_anime
            "modern" -> com.ruangakun.app.R.drawable.bg_modern
            "classic" -> com.ruangakun.app.R.drawable.bg_classic
            "gelap" -> com.ruangakun.app.R.drawable.bg_gelap
            "terang" -> com.ruangakun.app.R.drawable.bg_terang
            else -> com.ruangakun.app.R.drawable.bg_gaming
        }
        val uri = runCatching {
            val bmp = android.graphics.BitmapFactory.decodeResource(activity.resources, resId)
            val small = android.graphics.Bitmap.createScaledBitmap(bmp, 360, 640, true)
            val out = java.io.ByteArrayOutputStream()
            small.compress(android.graphics.Bitmap.CompressFormat.JPEG, 58, out)
            "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }.getOrNull() ?: return null
        themeDataUri = theme to uri
        return uri
    }

    /**
     * Tema di dalam WebView: gambar tema jadi latar halaman Muse dengan
     * overlay gelap, panel dibuat semi-transparan. Hanya latar yang diubah —
     * layout, teks, dan tombol Muse tidak disentuh. Kalau gagal, halaman
     * tetap normal seperti aslinya.
     */
    private fun applyWebTheme(view: WebView) {
        val theme = when (webTheme) {
            "anime", "modern", "classic", "gelap", "terang", "gaming" -> webTheme
            "biru" -> "modern"; "ungu" -> "gelap"; "hijau" -> "gaming"
            else -> "gaming"
        }
        val accent = when (theme) {
            "anime" -> "#f472b6"; "modern" -> "#38bdf8"; "classic" -> "#f59e0b"
            "gelap" -> "#a3a3a3"; "terang" -> "#22c55e"; else -> "#22d3ee"
        }
        val img = themeImageDataUri(theme)
        // Latar halaman 80% transparan (overlay gelap cuma 20%) supaya
        // gambar tema kelihatan; panel di atasnya opasitas 80% biar teks
        // Muse tetap terbaca. Tanpa garis bingkai aksen.
        val bg = if (img != null)
            "linear-gradient(rgba(6,8,16,.20),rgba(6,8,16,.20)),url(\"$img\") center/cover fixed"
            else "linear-gradient(160deg,#0b1026,#17112b)"
        val css = """
            html,body{background:$bg!important;background-attachment:fixed!important}
            body>div,#__next,#root,main,header,nav,aside,section,article,footer{
              background-color:transparent!important;background-image:none!important}
            body div:not([role="button"]){background-color:transparent!important}
            form,textarea,input,[contenteditable="true"]{
              background-color:rgba(10,12,22,.45)!important;color:#fff!important;
              border:none!important;outline:none!important}
            ::selection{background:${accent}55}
            *{scrollbar-color:$accent transparent}
        """.trimIndent()
        runCatching {
            view.evaluateJavascript(
                "(function(){try{var s=document.getElementById('ruang-theme');" +
                "if(!s){s=document.createElement('style');s.id='ruang-theme';" +
                "(document.head||document.documentElement).appendChild(s);}" +
                "s.textContent=" + JSONObject.quote(css) + ";}catch(e){}})()", null)
        }
    }
    private var currentId: String? = null

    fun show(id: String) {
        val changed = currentId != id
        currentId = id
        val view = live[id] ?: create(id)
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
        view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        view.settings.javaScriptEnabled = true
        view.settings.domStorageEnabled = true
        view.settings.allowFileAccess = false
        view.settings.allowContentAccess = false

        WebViewCompat.addWebMessageListener(view, WebScripts.BRIDGE, BRIDGE_ORIGINS) { _, message, _, isMainFrame, _ ->
            if (isMainFrame) message.data?.let { onMessage(id, it) }
        }
        WebViewCompat.addDocumentStartJavaScript(view, WebScripts.DOCUMENT_START, BRIDGE_ORIGINS)

        view.webViewClient = object : WebViewClient() {
            override fun onPageFinished(v: WebView, url: String?) { applyWebTheme(v); v.postDelayed({ applyWebTheme(v) }, 900); v.postDelayed({ applyWebTheme(v) }, 2500) }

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

            // Kamera/mikrofon halaman: beri hanya yang izin Android-nya sudah diberikan.
            override fun onPermissionRequest(request: PermissionRequest) {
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
                    Downloads.enqueue(activity, cookies, url, userAgent, disposition, mime) { ok, info ->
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
