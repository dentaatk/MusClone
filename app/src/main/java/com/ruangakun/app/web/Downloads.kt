package com.ruangakun.app.web

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil

object Downloads {
    /** Download https biasa lewat DownloadManager, memakai cookie profil akun. */
    fun enqueue(
        context: Context,
        cookies: CookieManager,
        url: String,
        userAgent: String,
        disposition: String?,
        mime: String?,
    ): Boolean = runCatching {
        val name = URLUtil.guessFileName(url, disposition, mime)
        val type = mime?.takeIf { it.isNotBlank() }
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                name.substringAfterLast('.', "").lowercase())
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(name)
            .setMimeType(type)
            .addRequestHeader("User-Agent", userAgent)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
        cookies.getCookie(url)?.let { request.addRequestHeader("Cookie", it) }
        context.getSystemService(DownloadManager::class.java).enqueue(request)
    }.isSuccess

    /** Sesi simpan streaming: file ditulis per potongan ke MediaStore,
     *  jadi file sebesar apa pun tidak ditahan semua di RAM. */
    class Session internal constructor(
        private val context: Context,
        val name: String,
        private val type: String,
        private val relPath: String,
        private val uri: Uri,
    ) {
        private val out = requireNotNull(context.contentResolver.openOutputStream(uri))

        fun write(bytes: ByteArray) = out.write(bytes)

        fun finish(): Boolean = runCatching {
            out.close()
            context.contentResolver.update(uri, ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }, null, null)
            val path = Environment.getExternalStoragePublicDirectory(
                relPath.substringBefore('/')).absolutePath + "/" +
                relPath.substringAfter('/', "") + "/" + name
            MediaScannerConnection.scanFile(context, arrayOf(path), arrayOf(type), null)
        }.isSuccess

        fun abort() {
            runCatching { out.close() }
            runCatching { context.contentResolver.delete(uri, null, null) }
        }
    }

    fun begin(context: Context, rawName: String, mime: String): Session? = runCatching {
        var name = rawName.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().take(120)
        if (name.isBlank()) name = "download"
        var type = mime.takeIf { it.isNotBlank() && it != "application/octet-stream" }
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                name.substringAfterLast('.', "").lowercase())
            ?: "application/octet-stream"
        if (!name.contains('.')) {
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(type)
                ?: if (type.startsWith("video/")) "mp4" else null
            if (ext != null) name += ".$ext"
        }
        if (name.endsWith(".mp4", true) && !type.startsWith("video/")) type = "video/mp4"
        val (collection, relPath) = when {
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
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, type)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = requireNotNull(context.contentResolver.insert(collection, values))
        try {
            Session(context, name, type, relPath, uri)
        } catch (e: Exception) {
            context.contentResolver.delete(uri, null, null)
            throw e
        }
    }.getOrNull()
}
