package com.ruangakun.app.web

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import com.ruangakun.app.data.ProxySettings
import java.io.File
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL
import java.net.URLDecoder

object Downloads {

    private fun cleanMime(mime: String?, name: String): String {
        var type = mime?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        if (!type.contains('/') || type == "application/octet-stream") {
            type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                name.substringAfterLast('.', "").lowercase()) ?: type
        }
        if (name.endsWith(".mp4", true) && !type.startsWith("video/")) type = "video/mp4"
        if (name.endsWith(".jpg", true) || name.endsWith(".jpeg", true)) {
            if (!type.startsWith("image/")) type = "image/jpeg"
        }
        if (name.endsWith(".png", true) && !type.startsWith("image/")) type = "image/png"
        return type.ifBlank { "application/octet-stream" }
    }

    private fun cleanName(raw: String, type: String): String {
        var name = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
        name = name.substringBefore('?').substringAfterLast('/')
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().trim('.').take(120)
        if (name.isBlank() || name == "download") {
            name = "musclone-" + System.currentTimeMillis()
        }
        if (!name.contains('.')) {
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(type)
                ?: when {
                    type.startsWith("video/") -> "mp4"
                    type.startsWith("image/") -> "jpg"
                    type.startsWith("audio/") -> "mp3"
                    else -> null
                }
            if (ext != null) name += ".$ext"
        }
        return name
    }

    private fun notifyDone(context: Context, name: String, folder: String) {
        runCatching {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(
                    NotificationChannel("download", "Download", NotificationManager.IMPORTANCE_DEFAULT))
            }
            val n = android.app.Notification.Builder(context, "download")
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Download selesai")
                .setContentText("$name tersimpan di $folder")
                .setAutoCancel(true)
                .build()
            nm.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), n)
        }
    }

    /**
     * Download http/https ditulis sendiri per potongan ke MediaStore.
     * DownloadManager + folder publik lama di Android 11 (scoped storage)
     * sering gagal diam-diam, jadi tidak dipakai lagi. Cookie profil akun
     * tetap dibawa supaya file yang butuh login bisa diambil.
     */
    fun enqueue(
        context: Context,
        cookies: CookieManager,
        url: String,
        userAgent: String,
        disposition: String?,
        mime: String?,
        proxy: ProxySettings = ProxySettings(),
        done: (Boolean, String) -> Unit,
    ) {
        val app = context.applicationContext
        Thread {
            var session: Session? = null
            val ok = runCatching {
                // Proxy akun nyala: download WAJIB lewat relay lokal yang
                // meneruskan ke upstream akun (auth diurus relay), supaya
                // cookie login tidak jalan lewat IP asli. Relay/upstream
                // tidak siap = download gagal, tidak pernah direct.
                val javaProxy: Proxy? = if (proxy.enabled) {
                    require(proxy.host.isNotBlank() && proxy.port in 1..65535) {
                        "Proxy akun tidak valid"
                    }
                    LocalProxyRelay.upstream = proxy
                    val relayPort = LocalProxyRelay.ensureStarted()
                    require(relayPort > 0) { "Relay proxy gagal dibuka" }
                    Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", relayPort))
                } else {
                    null
                }
                var current = url
                var conn: HttpURLConnection? = null
                var hops = 0
                while (hops++ < 6) {
                    val target = URL(current)
                    conn = (if (javaProxy != null) target.openConnection(javaProxy)
                            else target.openConnection()) as HttpURLConnection
                    conn!!.apply {
                        instanceFollowRedirects = false
                        connectTimeout = 30_000
                        readTimeout = 60_000
                        setRequestProperty("User-Agent", userAgent)
                        cookies.getCookie(current)?.let { setRequestProperty("Cookie", it) }
                    }
                    val code = conn!!.responseCode
                    if (code in 300..399) {
                        val loc = conn!!.getHeaderField("Location") ?: break
                        current = URL(URL(current), loc).toString()
                        conn!!.disconnect()
                        continue
                    }
                    break
                }
                val c = requireNotNull(conn)
                require(c.responseCode in 200..299) { "HTTP ${c.responseCode}" }
                val disp = disposition ?: c.getHeaderField("Content-Disposition")
                val type = cleanMime(mime ?: c.contentType, URLUtil.guessFileName(current, disp, mime))
                val name = cleanName(URLUtil.guessFileName(current, disp, type), type)
                session = begin(app, name, type) ?: error("MediaStore menolak file")
                c.inputStream.use { input ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        session!!.write(buf.copyOf(read))
                    }
                }
                session!!.finish()
            }.getOrDefault(false)
            if (!ok) session?.abort()
            val s = session
            if (ok && s != null) notifyDone(app, s.name, s.folder)
            done(ok, if (s != null) "${s.name} di ${s.folder}" else "file")
        }.start()
    }

    /** Sesi simpan streaming: file ditulis per potongan ke MediaStore,
     *  jadi file sebesar apa pun tidak ditahan semua di RAM. */
    class Session internal constructor(
        private val context: Context,
        val name: String,
        private val type: String,
        val folder: String,
        private val uri: Uri?,
        private val file: File?,
    ) {
        private val out = if (uri != null) {
            requireNotNull(context.contentResolver.openOutputStream(uri, "w"))
        } else {
            requireNotNull(file).outputStream()
        }
        private var bytes = 0L

        fun write(chunk: ByteArray) {
            out.write(chunk)
            bytes += chunk.size
        }

        fun finish(): Boolean {
            // Tutup dulu, lalu lepas IS_PENDING. Tiap langkah sendiri-sendiri:
            // kalau scan gagal, file tetap harus kelihatan di galeri/Download.
            val closed = runCatching { out.flush(); out.close() }.isSuccess
            uri?.let { u ->
                runCatching {
                    context.contentResolver.update(u, ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }, null, null)
                }
            }
            val path = file?.absolutePath ?: run {
                val top = folder.substringBefore('/')
                Environment.getExternalStoragePublicDirectory(top).absolutePath +
                    "/" + folder.substringAfter('/', "") + "/" + name
            }
            runCatching {
                MediaScannerConnection.scanFile(context, arrayOf(path), arrayOf(type), null)
            }
            return closed && bytes > 0
        }

        fun abort() {
            runCatching { out.close() }
            uri?.let { u -> runCatching { context.contentResolver.delete(u, null, null) } }
            file?.let { runCatching { it.delete() } }
        }
    }

    fun begin(context: Context, rawName: String, mime: String): Session? {
        val type = cleanMime(mime, rawName)
        val name = cleanName(rawName, type)
        val primary = when {
            type.startsWith("video/") ->
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI to
                    (Environment.DIRECTORY_MOVIES + "/" + Environment.DIRECTORY_DOWNLOADS)
            type.startsWith("image/") ->
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI to
                    (Environment.DIRECTORY_PICTURES + "/" + Environment.DIRECTORY_DOWNLOADS)
            type.startsWith("audio/") ->
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to
                    (Environment.DIRECTORY_MUSIC + "/" + Environment.DIRECTORY_DOWNLOADS)
            else -> MediaStore.Downloads.EXTERNAL_CONTENT_URI to Environment.DIRECTORY_DOWNLOADS
        }
        // Coba koleksi sesuai tipe, lalu koleksi Download umum. Di sebagian
        // HP (Oppo/Android 11) insert koleksi media bisa ditolak diam-diam.
        val attempts = listOf(
            primary,
            MediaStore.Downloads.EXTERNAL_CONTENT_URI to Environment.DIRECTORY_DOWNLOADS,
        ).distinct()
        for ((collection, relPath) in attempts) {
            val session = runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, type)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = requireNotNull(context.contentResolver.insert(collection, values))
                try {
                    Session(context, name, type, relPath, uri, null)
                } catch (e: Exception) {
                    context.contentResolver.delete(uri, null, null)
                    throw e
                }
            }.getOrNull()
            if (session != null) return session
        }
        // Cadangan terakhir: folder aplikasi di penyimpanan eksternal,
        // tetap masuk penyimpanan HP dan bisa dibuka dari file manager.
        return runCatching {
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "")
            dir.mkdirs()
            var file = File(dir, name)
            var i = 1
            while (file.exists()) {
                val base = name.substringBeforeLast('.', name)
                val ext = name.substringAfterLast('.', "")
                file = File(dir, if (ext.isEmpty()) "$base ($i)" else "$base ($i).$ext")
                i++
            }
            Session(context, file.name, type, "Download/MusClone", null, file)
        }.getOrNull()
    }
}
