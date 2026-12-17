package com.ruangakun.app.web

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import android.util.Base64
import com.ruangakun.app.data.ProxySettings
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors

/**
 * Relay proxy lokal: jembatan antara WebView dan proxy upstream akun aktif.
 *
 * Kenapa perlu: WebView di sebagian HP (termasuk HP pengguna) tidak
 * menjawab tantangan auth proxy pada CONNECT, sehingga proxy berpassword
 * (WaroengProxy, Webshare, dll) selalu gagal ERR_TUNNEL_CONNECTION_FAILED
 * meski onReceivedHttpAuthRequest sudah proceed. Jadi WebView diarahkan
 * ke relay ini di 127.0.0.1 TANPA auth, dan relay yang membuka koneksi
 * ke proxy upstream sambil mengirim Proxy-Authorization Basic sendiri.
 *
 * Relay hidup selama aplikasi hidup di port acak loopback. Upstream
 * mengikuti akun aktif: ganti akun cukup mengganti [upstream], server
 * tidak perlu restart. Bila proxy akun mati, WebView tidak diarahkan
 * ke sini sama sekali (ProxyManager membersihkan override).
 */
object LocalProxyRelay {
    private var appContext: Context? = null

    /** Simpan context untuk cek pemilik koneksi masuk. */
    fun init(context: Context) { appContext = context.applicationContext }

    /** Proxy upstream akun aktif; null = tidak ada proxy yang dipakai. */
    @Volatile
    var upstream: ProxySettings? = null

    @Volatile
    private var server: ServerSocket? = null

    private val workers = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "proxy-relay").apply { isDaemon = true }
    }

    /**
     * Pastikan server relay jalan; kembalikan port loopback-nya,
     * atau 0 kalau gagal dibuka (pemanggil jatuh ke jalur langsung).
     */
    @Synchronized
    fun ensureStarted(): Int {
        server?.let { if (!it.isClosed) return it.localPort }
        return runCatching {
            val socket = ServerSocket(0, 128, InetAddress.getByName("127.0.0.1"))
            server = socket
            Thread({ acceptLoop(socket) }, "proxy-relay-accept").apply {
                isDaemon = true
                start()
            }
            socket.localPort
        }.getOrDefault(0)
    }

    private fun acceptLoop(socket: ServerSocket) {
        while (!socket.isClosed) {
            val client = runCatching { socket.accept() }.getOrNull() ?: break
            workers.execute { runCatching { handle(client) } }
        }
    }

    /**
     * Tolak klien dari aplikasi lain: relay ini hanya untuk WebView dan
     * download MusClone sendiri. Pemilik koneksi dicek lewat
     * getConnectionOwnerUid; UID dikenal dan bukan milik kita = tolak.
     * UID tidak terbaca (-1) dibiarkan supaya WebView tidak ikut mati
     * di HP yang tidak melaporkan pemilik koneksi loopback.
     */
    private fun isOwnProcess(client: Socket): Boolean {
        if (Build.VERSION.SDK_INT < 29) return true
        val cm = appContext?.getSystemService(ConnectivityManager::class.java) ?: return true
        val uid = runCatching {
            cm.getConnectionOwnerUid(
                6, // IPPROTO_TCP
                InetSocketAddress("127.0.0.1", client.localPort),
                InetSocketAddress(client.inetAddress, client.port),
            )
        }.getOrDefault(-1)
        return uid < 0 || uid == Process.myUid()
    }

    private fun handle(client: Socket) {
        client.use { local ->
            local.tcpNoDelay = true
            if (!isOwnProcess(local)) {
                respond(local, "403 Forbidden")
                return
            }
            local.soTimeout = CONNECT_TIMEOUT_MS
            val header = readHeader(local.getInputStream()) ?: return
            local.soTimeout = 0
            val requestLine = header.lineSequence().firstOrNull().orEmpty()
            val parts = requestLine.split(' ')
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val target = parts[1]

            // Snapshot upstream saat koneksi dibuka; koneksi yang sudah
            // jalan tetap memakai upstream lama sampai selesai.
            val up = upstream
            if (up == null || up.host.isBlank() || up.port !in 1..65535) {
                respond(local, "502 Bad Gateway")
                return
            }

            var remote = Socket()
            try {
                val auth = authHeader(up)
                if (method == "CONNECT") {
                    // Tiru persis tes kolam yang terbukti jalan di
                    // WaroengProxy: tanpa Proxy-Connection, baca jawaban
                    // per baris (gateway residential kadang menjawab
                    // tanpa CRLF penutup rapi), timeout baca jelas.
                    var status = connectUpstream(remote, up, target, auth)
                    if (status.contains(" 407")) {
                        // Tantangan auth: coba sekali lagi koneksi baru
                        // dengan auth yang sama (sesi sticky kadang baru
                        // aktif setelah CONNECT pertama).
                        runCatching { remote.close() }
                        remote = Socket()
                        status = connectUpstream(remote, up, target, auth)
                    }
                    if (!status.contains(" 200")) {
                        respond(local, "502 Bad Gateway")
                        return
                    }
                    remote.soTimeout = 0
                    respond(local, "200 Connection Established")
                } else {
                    remote.tcpNoDelay = true
                    remote.connect(InetSocketAddress(up.host, up.port), CONNECT_TIMEOUT_MS)
                    remote.soTimeout = CONNECT_TIMEOUT_MS
                    // Request HTTP biasa: teruskan apa adanya ke upstream
                    // (target sudah bentuk absolut dari WebView), sisipkan
                    // auth proxy, buang Proxy-Authorization bawaan klien.
                    val forwarded = buildString {
                        header.lineSequence()
                            .filterNot { it.startsWith("Proxy-Authorization:", ignoreCase = true) }
                            .forEach { append(it).append("\r\n") }
                        if (auth.isNotEmpty()) append(auth.trimStart()).append("\r\n")
                        append("\r\n")
                    }
                    remote.getOutputStream().write(forwarded.toByteArray(Charsets.US_ASCII))
                    remote.getOutputStream().flush()
                }
                remote.soTimeout = 0
                pipeBothWays(local, remote)
            } finally {
                runCatching { remote.close() }
            }
        }
    }

    /** CONNECT ke upstream persis format tes kolam; kembalikan baris status. */
    private fun connectUpstream(remote: Socket, up: ProxySettings, target: String, auth: String): String {
        remote.tcpNoDelay = true
        remote.connect(InetSocketAddress(up.host, up.port), CONNECT_TIMEOUT_MS)
        remote.soTimeout = CONNECT_TIMEOUT_MS
        val request = "CONNECT $target HTTP/1.1\r\n" +
            "Host: $target$auth\r\n\r\n"
        remote.getOutputStream().write(request.toByteArray(Charsets.US_ASCII))
        remote.getOutputStream().flush()
        val status = readLineRaw(remote) ?: return ""
        var header = readLineRaw(remote)
        while (!header.isNullOrEmpty()) header = readLineRaw(remote)
        return status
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

    private fun authHeader(up: ProxySettings): String =
        if (up.username.isNotEmpty()) {
            val raw = "${up.username}:${up.password}".toByteArray(Charsets.UTF_8)
            "\r\nProxy-Authorization: Basic " + Base64.encodeToString(raw, Base64.NO_WRAP)
        } else {
            ""
        }

    private fun respond(client: Socket, status: String) {
        runCatching {
            client.getOutputStream().write(
                "HTTP/1.1 $status\r\nContent-Length: 0\r\n\r\n".toByteArray(Charsets.US_ASCII),
            )
            client.getOutputStream().flush()
        }
    }

    /**
     * Baca header HTTP sampai baris kosong, byte-per-byte supaya byte
     * berikutnya (TLS/body) tidak ikut tertelan buffer. Mengembalikan
     * header tanpa CRLF penutup, atau null kalau koneksi tertutup.
     */
    private fun readHeader(input: InputStream): String? {
        val bytes = ArrayList<Byte>(512)
        var matched = 0 // progres mencocokkan "\r\n\r\n"
        val terminator = byteArrayOf('\r'.code.toByte(), '\n'.code.toByte(), '\r'.code.toByte(), '\n'.code.toByte())
        while (bytes.size <= MAX_HEADER_BYTES) {
            val b = input.read()
            if (b < 0) return null
            bytes.add(b.toByte())
            matched = when {
                b.toByte() == terminator[matched] -> matched + 1
                b.toByte() == terminator[0] -> 1
                else -> 0
            }
            if (matched == terminator.size) {
                return String(bytes.toByteArray(), Charsets.US_ASCII).trimEnd('\r', '\n')
            }
        }
        return null
    }

    /** Teruskan byte dua arah sampai salah satu sisi menutup. */
    private fun pipeBothWays(a: Socket, b: Socket) {
        val upstreamThread = Thread {
            runCatching { copy(a.getInputStream(), b.getOutputStream()) }
            runCatching { b.shutdownOutput() }
        }.apply { isDaemon = true; start() }
        runCatching { copy(b.getInputStream(), a.getOutputStream()) }
        runCatching { a.shutdownOutput() }
        runCatching { upstreamThread.join(2_000) }
    }

    private fun copy(input: InputStream, output: OutputStream) {
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
            output.flush()
        }
    }

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val MAX_HEADER_BYTES = 64 * 1024
}
