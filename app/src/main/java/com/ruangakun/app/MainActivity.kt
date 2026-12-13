package com.ruangakun.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.MediaStore
import android.view.WindowManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.fragment.app.FragmentActivity
import com.ruangakun.app.data.Account
import com.ruangakun.app.data.AccountStore
import com.ruangakun.app.data.ProxyPoolEntry
import com.ruangakun.app.data.ProxySettings
import com.ruangakun.app.data.parseProxyPool
import com.ruangakun.app.ui.AppRoot
import com.ruangakun.app.web.ProxyManager
import com.ruangakun.app.web.ProxyTools
import com.ruangakun.app.web.SessionManager
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.BufferedReader
import java.io.StringReader
import java.util.concurrent.Executors
import java.io.File

private const val EXTRA_ACCOUNT = "account_id"
private const val STATE_ACCOUNT = "current_account"
private const val LOCK_AFTER_MS = 15_000L
private const val LOCK_AFTER_PICKER_MS = 120_000L
private const val AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

class MainActivity : FragmentActivity() {
    private lateinit var store: AccountStore
    var sessions: SessionManager? = null
        private set

    var accounts by mutableStateOf(listOf<Account>())
        private set
    var currentId by mutableStateOf<String?>(null)
        private set
    var locked by mutableStateOf(false)
        private set
    var lockEnabled by mutableStateOf(false)
        private set
    var themeName by mutableStateOf("hijau")
        private set
    var sharedFiles by mutableStateOf(listOf<Uri>())
        private set
    var proxies by mutableStateOf(mapOf<String, ProxySettings>())
        private set
    var pool by mutableStateOf(listOf<ProxyPoolEntry>())
        private set
    var webshareKeys by mutableStateOf(listOf<String>())
        private set
    var showPool by mutableStateOf(false)
        private set
    var showSettings by mutableStateOf(false)
        private set
    var showVpn by mutableStateOf(false)
        private set
    var poolBusy by mutableStateOf(false)
        private set
    var poolMessage by mutableStateOf<String?>(null)
        private set
    var proxyQuota by mutableStateOf<String?>(null)
        private set
    var webTheme by mutableStateOf("asli")
        private set
    var vpnOn by mutableStateOf(false)
        private set
    var vpnSaved by mutableStateOf(false)
        private set
    var vpnMessage by mutableStateOf<String?>(null)
        private set

    private var resumed = false
    private var stoppedAt = 0L
    private var pickerOpen = false
    private var prompting = false
    private var autoPrompt = true
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var cameraUri: Uri? = null

    private val filePicker =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            var uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            if (uris == null && result.resultCode == RESULT_OK) {
                // Kamera menulis ke cameraUri dan tidak mengembalikan data.
                val photo = cameraUri
                if (photo != null && hasContent(photo)) uris = arrayOf(photo)
            }
            pickerOpen = false
            fileCallback?.onReceiveValue(uris)
            fileCallback = null
        }

    private val vpnBackend by lazy { GoBackend(applicationContext) }
    private val vpnTunnel = object : Tunnel {
        override fun getName() = "musclone"
        override fun onStateChange(newState: Tunnel.State) {
            runOnUiThread { vpnOn = newState == Tunnel.State.UP }
        }
    }
    private val vpnPermission =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) startVpn()
            else { vpnOn = false; vpnMessage = "Izin VPN ditolak" }
        }

    private val appPermissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    private val io = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        store = AccountStore(this)
        accounts = store.load()
        proxies = store.loadProxies()
        pool = store.loadPool()
        webshareKeys = store.webshareKeys
        lockEnabled = store.lockEnabled
        themeName = store.themeName
        webTheme = store.webTheme
        vpnSaved = store.vpnConfig.isNotBlank()
        locked = lockEnabled
        applySecureFlag()
        Notifications.createChannel(this)

        if (SessionManager.isSupported()) {
            sessions = SessionManager(this, ::onReplyDone, ::chooseFile).also { manager -> manager.webTheme = webTheme
                store.pendingDeletion = store.pendingDeletion.filterNot(manager::deleteProfile).toSet()
            }
        }
        currentId = savedInstanceState?.getString(STATE_ACCOUNT)?.takeIf { id -> accounts.any { it.id == id } }
        if (savedInstanceState == null) handle(intent)
        applyAccountProxy(reloadIfChanged = false)
        updateShortcuts()
        setContent { AppRoot(this) }

        if (savedInstanceState == null) requestAppPermissions()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    override fun onStart() {
        super.onStart()
        if (lockEnabled && stoppedAt != 0L) {
            val limit = if (pickerOpen) LOCK_AFTER_PICKER_MS else LOCK_AFTER_MS
            if (SystemClock.elapsedRealtime() - stoppedAt > limit) {
                locked = true
                autoPrompt = true
            }
        }
        stoppedAt = 0L
        pickerOpen = false
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        currentId?.let { Notifications.cancel(this, it) }
        // Sekali saja per penguncian, supaya membatalkan prompt tidak berulang terus.
        if (locked && autoPrompt) {
            autoPrompt = false
            unlock()
        }
    }

    override fun onPause() {
        resumed = false
        sessions?.flush()
        super.onPause()
    }

    override fun onStop() {
        stoppedAt = SystemClock.elapsedRealtime()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_ACCOUNT, currentId)
    }

    override fun onDestroy() {
        sessions?.destroy()
        super.onDestroy()
    }

    // --- Akun ---

    fun open(id: String?) {
        currentId = id?.takeIf { wanted -> accounts.any { it.id == wanted } }
        applyAccountProxy(reloadIfChanged = true)
        currentId?.let {
            Notifications.cancel(this, it)
            ShortcutManagerCompat.reportShortcutUsed(this, it)
        }
    }

    fun addAccount(name: String) = addAccount(name, null)

    /** Buat akun baru, sekalian pasang proxy pilihan pengguna (null = tanpa proxy). */
    fun addAccount(name: String, proxy: ProxySettings?) {
        val account = store.newAccount(name.trim().take(30))
        update(accounts + account)
        if (proxy != null && proxy.host.isNotBlank()) {
            proxies = proxies + (account.id to proxy)
            store.saveProxies(proxies)
        }
        open(account.id)
    }

    /** Proxy tercepat hasil tes di kolam; belum ada yang hidup -> entri pertama. */
    fun fastestPoolEntry(): ProxyPoolEntry? =
        pool.filter { (it.speedMs ?: -1L) >= 0 }.minByOrNull { it.speedMs ?: Long.MAX_VALUE }
            ?: pool.firstOrNull()

    /** Pasang/ganti proxy satu akun dari entri kolam, langsung nyala. */
    fun assignPoolProxy(id: String, entry: ProxyPoolEntry) = setAccountProxy(id, entry.toSettings())

    /** Lepas proxy dari akun (status kembali tanpa proxy). */
    fun removeAccountProxy(id: String) = setAccountProxy(id, ProxySettings())

    /** Nyalakan/matikan proxy akun yang sudah terpasang. */
    fun setProxyEnabled(id: String, enabled: Boolean) {
        val current = proxyOf(id)
        if (current.host.isBlank()) {
            if (enabled) toast("Akun ini belum punya proxy. Pilih dari kolam atau impor tempel dulu.")
            return
        }
        setAccountProxy(id, current.copy(enabled = enabled))
    }

    fun setAccountProxy(id: String, settings: ProxySettings) {
        proxies = proxies + (id to settings)
        store.saveProxies(proxies)
        if (currentId == id) applyAccountProxy(reloadIfChanged = true)
        toast(
            when {
                settings.host.isBlank() -> "Proxy dilepas dari akun"
                settings.enabled -> "Proxy nyala: ${settings.host}:${settings.port}"
                else -> "Proxy mati"
            },
        )
    }

    /**
     * Impor tempel langsung untuk satu akun: baris pertama yang valid
     * dipasang ke akun (nyala), semua baris valid ikut masuk kolam.
     */
    fun importProxyForAccount(id: String, text: String): Boolean {
        val entries = parseProxyPool(text)
        if (entries.isEmpty()) {
            toast("Tidak ada baris proxy yang valid.")
            return false
        }
        pool = (pool + entries).distinctBy { "${it.host}:${it.port}:${it.username}" }
        store.savePool(pool)
        assignPoolProxy(id, entries.first())
        return true
    }

    fun renameAccount(id: String, name: String) =
        update(accounts.map { if (it.id == id) it.copy(name = name.trim().take(30)) else it })

    fun deleteAccount(id: String) {
        if (currentId == id) currentId = null
        update(accounts.filterNot { it.id == id })
        Notifications.cancel(this, id)
        ShortcutManagerCompat.removeLongLivedShortcuts(this, listOf(id))
        if (sessions?.delete(id) == false) store.pendingDeletion = store.pendingDeletion + id
        if (id in proxies) {
            proxies = proxies - id
            store.saveProxies(proxies)
        }
    }

    // --- Proxy per akun + kolam ---

    fun proxyOf(id: String): ProxySettings = proxies[id] ?: ProxySettings()

    private fun applyAccountProxy(reloadIfChanged: Boolean) {
        val settings = currentId?.let { proxyOf(it) } ?: ProxySettings()
        val changed = !ProxyManager.isRouteApplied(settings)
        if (settings.enabled && !ProxyManager.isSupported()) {
            toast("WebView di HP ini belum mendukung proxy. Akun dibuka tanpa proxy.")
        }
        ProxyManager.apply(settings) {
            if (reloadIfChanged && changed && currentId != null) sessions?.reload()
        }
    }

    /** Tombol globe: nyala/mati proxy akun; belum punya proxy -> ambil tercepat dari kolam. */
    fun toggleProxy(id: String) {
        val current = proxyOf(id)
        val next = when {
            current.enabled -> current.copy(enabled = false)
            current.host.isNotBlank() && current.port in 1..65535 -> current.copy(enabled = true)
            else -> {
                val fastest = fastestPoolEntry()
                if (fastest == null) {
                    toast("Kolam proxy masih kosong. Isi dulu di Kolam Proxy.")
                    return
                }
                fastest.toSettings()
            }
        }
        proxies = proxies + (id to next)
        store.saveProxies(proxies)
        if (currentId == id) applyAccountProxy(reloadIfChanged = true)
        toast(if (next.enabled) "Proxy nyala: ${next.host}:${next.port}" else "Proxy mati")
    }

    fun setTheme(name: String) { themeName = name; store.themeName = name }

    fun applyWebTheme(name: String) {
        webTheme = name; store.webTheme = name; sessions?.webTheme = name
    }

    /** Config WireGuard milik user sendiri; VPN hanya untuk aplikasi ini. */
    private fun scopedVpnConfig(raw: String): Config {
        val lines = raw.lines().toMutableList()
        var inInterface = false; var inserted = false
        for (i in lines.indices) {
            val t = lines[i].trim()
            if (t.startsWith("[")) inInterface = t.equals("[Interface]", true)
            else if (inInterface && t.startsWith("IncludedApplications", true)) {
                lines[i] = "IncludedApplications = $packageName"; inserted = true
            }
        }
        if (!inserted) {
            val idx = lines.indexOfFirst { it.trim().equals("[Interface]", true) }
            require(idx >= 0) { "Bagian [Interface] tidak ada" }
            lines.add(idx + 1, "IncludedApplications = $packageName")
        }
        return Config.parse(BufferedReader(StringReader(lines.joinToString("\n"))))
    }

    fun saveVpnConfig(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty()) { vpnMessage = "Config kosong"; return }
        runCatching { scopedVpnConfig(clean) }
            .onSuccess {
                store.vpnConfig = clean; vpnSaved = true
                vpnMessage = "Config VPN tersimpan. Nyalakan tombolnya."
            }
            .onFailure { vpnMessage = "Config tidak valid: ${it.message}" }
    }

    fun toggleVpn(on: Boolean) {
        if (!on) {
            io.execute { runCatching { vpnBackend.setState(vpnTunnel, Tunnel.State.DOWN, null) } }
            vpnOn = false; vpnMessage = "VPN mati"; return
        }
        if (store.vpnConfig.isBlank()) {
            vpnMessage = "Tempel config WireGuard dulu, lalu Simpan"; return
        }
        val prepare = VpnService.prepare(this)
        if (prepare != null) vpnPermission.launch(prepare) else startVpn()
    }

    private fun startVpn() {
        val raw = store.vpnConfig
        vpnMessage = "Menyalakan VPN…"
        io.execute {
            runCatching { vpnBackend.setState(vpnTunnel, Tunnel.State.UP, scopedVpnConfig(raw)) }
                .onSuccess { runOnUiThread { vpnOn = true; vpnMessage = "VPN nyala, khusus MusClone" } }
                .onFailure { e -> runOnUiThread { vpnOn = false; vpnMessage = "VPN gagal: ${e.message}" } }
        }
    }

    fun togglePoolScreen(show: Boolean) {
        showPool = show; if (show) { showSettings = false; showVpn = false }
        if (show) poolMessage = null
    }

    fun toggleSettings(show: Boolean) {
        showSettings = show; if (show) { showPool = false; showVpn = false }
    }

    fun toggleVpnScreen(show: Boolean) {
        showVpn = show; if (show) { showPool = false; showSettings = false }
    }

    fun addWebshareKey(key: String) {
        val clean = key.trim()
        if (clean.isEmpty() || clean in webshareKeys) return
        webshareKeys = webshareKeys + clean
        store.webshareKeys = webshareKeys
    }

    fun removeWebshareKey(key: String) {
        webshareKeys = webshareKeys - key
        store.webshareKeys = webshareKeys
    }

    /** Baca sisa kuota bandwidth Webshare dari API key tersimpan. */
    fun refreshProxyQuota() {
        val keys = webshareKeys
        io.execute {
            val text = runCatching { ProxyTools.fetchWebshareQuotas(keys) }.getOrNull()
            runOnUiThread { proxyQuota = text ?: "Kuota proxy: belum terbaca" }
        }
    }

    fun fetchWebshare(usOnly: Boolean) {
        if (poolBusy) return
        if (webshareKeys.isEmpty()) {
            poolMessage = "Tambahkan API key Webshare dulu."
            return
        }
        poolBusy = true
        poolMessage = "Mengambil proxy dari Webshare..."
        val keys = webshareKeys
        io.execute {
            val result = runCatching { ProxyTools.fetchWebsharePoolFromKeys(keys, usOnly) }
            runOnUiThread {
                poolBusy = false
                result.onSuccess { fetched ->
                    val kept = pool.filter { it.source != "webshare" }
                    pool = (kept + fetched.entries)
                        .distinctBy { "${it.host}:${it.port}:${it.username}" }
                    store.savePool(pool)
                    poolMessage = buildString {
                        append("${fetched.entries.size} proxy Webshare masuk kolam.")
                        if (fetched.failures.isNotEmpty()) {
                            append(" Gagal: ")
                            append(fetched.failures.joinToString("; "))
                        }
                    }
                }.onFailure { poolMessage = it.message ?: "Gagal mengambil proxy Webshare." }
            }
        }
    }

    fun importPool(text: String): Int {
        val entries = parseProxyPool(text)
        if (entries.isEmpty()) {
            poolMessage = "Tidak ada baris proxy yang valid."
            return 0
        }
        val before = pool.size
        pool = (pool + entries).distinctBy { "${it.host}:${it.port}:${it.username}" }
        store.savePool(pool)
        poolMessage = "${pool.size - before} proxy baru masuk kolam."
        return pool.size - before
    }

    fun testPool() {
        if (poolBusy || pool.isEmpty()) return
        poolBusy = true
        poolMessage = "Mengetes ${pool.size} proxy..."
        val snapshot = pool
        io.execute {
            val tested = runCatching { ProxyTools.testPoolSpeed(snapshot) }.getOrDefault(snapshot)
            runOnUiThread {
                poolBusy = false
                pool = tested.sortedWith(
                    compareBy<ProxyPoolEntry> { if ((it.speedMs ?: -1L) < 0) 1 else 0 }
                        .thenBy { it.speedMs ?: Long.MAX_VALUE },
                )
                store.savePool(pool)
                val alive = pool.count { (it.speedMs ?: -1L) >= 0 }
                poolMessage = "$alive dari ${pool.size} proxy hidup."
            }
        }
    }

    fun testAccountRoute() {
        if (poolBusy) return
        val settings = currentId?.let { proxies[it] }
        if (settings == null) {
            poolMessage = "Buka akun dulu, lalu tes jalurnya di sini."
            return
        }
        poolBusy = true
        poolMessage = "Mengetes jalur akun ke auth.muse.ai..."
        io.execute {
            val result = runCatching { ProxyTools.testAccountRoute(settings) }
                .getOrDefault("Jalur akun gagal dites.")
            runOnUiThread { poolBusy = false; poolMessage = result }
        }
    }

    fun deleteAllPool() {
        pool = emptyList()
        store.savePool(pool)
        // Proxy yang sudah nempel di akun ikut dihapus dan dimatikan,
        // supaya yang sudah dihapus dari kolam tidak tetap dipakai akun.
        if (proxies.isNotEmpty()) {
            proxies = proxies.mapValues { ProxySettings() }
            store.saveProxies(proxies)
            applyAccountProxy(reloadIfChanged = true)
        }
        poolMessage = "Semua proxy kolam dihapus, proxy akun ikut dimatikan."
    }

    private fun requestAppPermissions() {
        val wanted = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
        )
        if (Build.VERSION.SDK_INT >= 33) {
            wanted += Manifest.permission.POST_NOTIFICATIONS
            wanted += Manifest.permission.READ_MEDIA_IMAGES
            wanted += Manifest.permission.READ_MEDIA_VIDEO
            wanted += Manifest.permission.READ_MEDIA_AUDIO
        } else {
            wanted += Manifest.permission.READ_EXTERNAL_STORAGE
        }
        appPermissions.launch(wanted.toTypedArray())
    }

    private fun update(next: List<Account>) {
        accounts = next
        store.save(next)
        updateShortcuts()
    }

    private fun updateShortcuts() {
        val max = ShortcutManagerCompat.getMaxShortcutCountPerActivity(this).coerceAtMost(4)
        val shortcuts = accounts.take(max).map {
            ShortcutInfoCompat.Builder(this, it.id)
                .setShortLabel(it.name)
                .setIcon(IconCompat.createWithResource(this, R.mipmap.ic_launcher))
                .setIntent(openIntent(this, it.id))
                .build()
        }
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(this, shortcuts) }
    }

    private fun onReplyDone(id: String) {
        if (resumed && !locked && currentId == id) return
        accounts.firstOrNull { it.id == id }?.let { Notifications.replyDone(this, it) }
    }

    // --- Intent masuk: pintasan, notifikasi, dan "Bagikan" ---

    private fun handle(intent: Intent) {
        intent.getStringExtra(EXTRA_ACCOUNT)?.let(::open)
        val incoming = when (intent.action) {
            Intent.ACTION_SEND ->
                listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> return
        }
        // Hanya content:// milik aplikasi lain; jangan sampai file internal ikut terkirim.
        val files = incoming.filter { it.scheme == "content" && it.authority != "$packageName.files" }
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
        if (files.isNotEmpty()) {
            sharedFiles = files
            currentId = null
        } else if (!text.isNullOrBlank()) {
            getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("Dibagikan", text))
            currentId = null
            toast("Teks disalin. Pilih akun, lalu tempel.")
        }
    }

    fun clearShared() {
        sharedFiles = emptyList()
    }

    // --- Upload ---

    private fun chooseFile(callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams): Boolean {
        fileCallback?.onReceiveValue(null)
        fileCallback = null
        if (sharedFiles.isNotEmpty()) {
            val many = params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
            callback.onReceiveValue((if (many) sharedFiles else sharedFiles.take(1)).toTypedArray())
            clearShared()
            return true
        }
        val pick = params.createIntent().apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            if (params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
        }
        val chooser = Intent.createChooser(pick, "Lampirkan")
        cameraIntent()?.let { chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(it)) }
        return try {
            fileCallback = callback
            pickerOpen = true
            filePicker.launch(chooser)
            true
        } catch (_: ActivityNotFoundException) {
            fileCallback = null
            false
        }
    }

    private fun cameraIntent(): Intent? = runCatching {
        val dir = File(cacheDir, "camera").apply { mkdirs() }
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }
            ?.forEach { it.delete() }
        val uri = FileProvider.getUriForFile(
            this, "$packageName.files", File(dir, "foto-${System.currentTimeMillis()}.jpg"),
        )
        cameraUri = uri
        Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            .putExtra(MediaStore.EXTRA_OUTPUT, uri)
            .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .apply { clipData = ClipData.newRawUri("foto", uri) }
    }.getOrNull()

    private fun hasContent(uri: Uri): Boolean = runCatching {
        contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize > 0 } ?: false
    }.getOrDefault(false)

    // --- Kunci aplikasi ---

    private fun canAuthenticate() =
        BiometricManager.from(this).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

    fun toggleLock() {
        if (!canAuthenticate()) {
            toast("Aktifkan dulu kunci layar HP")
            return
        }
        authenticate { setLock(!lockEnabled) }
    }

    fun unlock() {
        if (!canAuthenticate()) {
            // Kunci layar HP sudah dimatikan; jangan sampai pengguna terkunci permanen.
            setLock(false)
            locked = false
            return
        }
        authenticate { locked = false }
    }

    private fun setLock(enabled: Boolean) {
        lockEnabled = enabled
        store.lockEnabled = enabled
        applySecureFlag()
    }

    private fun applySecureFlag() {
        if (lockEnabled) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private fun authenticate(onSuccess: () -> Unit) {
        if (prompting) return
        prompting = true
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    prompting = false
                    pickerOpen = false
                    stoppedAt = 0L
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    prompting = false
                    pickerOpen = false
                }
            },
        )
        // PIN di Android 10 membuka activity lain; jangan hitung sebagai keluar aplikasi.
        pickerOpen = true
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
.setTitle("Buka MusClone")
                .setAllowedAuthenticators(AUTHENTICATORS)
                .build(),
        )
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    companion object {
        fun openIntent(context: Context, accountId: String): Intent =
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .putExtra(EXTRA_ACCOUNT, accountId)
    }
}
