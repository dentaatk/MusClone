package com.ruangakun.app.web

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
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
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(name)
            .setMimeType(mime)
            .addRequestHeader("User-Agent", userAgent)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
        cookies.getCookie(url)?.let { request.addRequestHeader("Cookie", it) }
        context.getSystemService(DownloadManager::class.java).enqueue(request)
    }.isSuccess

    /** Simpan isi file ke folder Downloads lewat MediaStore. */
    fun save(context: Context, rawName: String, mime: String, bytes: ByteArray): Boolean {
        val type = mime.ifBlank { "application/octet-stream" }
        var name = rawName.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().take(120)
        if (name.isBlank()) name = "download"
        if (!name.contains('.')) {
            MimeTypeMap.getSingleton().getExtensionFromMimeType(type)?.let { name += ".$it" }
        }
        val resolver = context.contentResolver
        var target: Uri? = null
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, type)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = requireNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
            target = uri
            requireNotNull(resolver.openOutputStream(uri)).use { it.write(bytes) }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        }.onFailure {
            target?.let { resolver.delete(it, null, null) }
        }.isSuccess
    }
}
