package com.ruangakun.app.ui

import android.os.Build
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ruangakun.app.MainActivity
import com.ruangakun.app.R
import com.ruangakun.app.data.Account
import com.ruangakun.app.data.countryLabel
import androidx.compose.ui.res.painterResource

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun AppRoot(app: MainActivity) = AppTheme {
    Surface(Modifier.fillMaxSize()) {
        val current = app.accounts.firstOrNull { it.id == app.currentId }
        when {
            app.locked -> Message("Aplikasi terkunci", "Buka kunci", app::unlock)
            app.sessions == null -> Message(
                "WebView di HP ini belum mendukung banyak profil. Perbarui \"Android System WebView\" dan Chrome dari Play Store, lalu buka lagi.",
            )
            app.showPool -> PoolScreen(app)
            current == null -> HomeScreen(app)
            else -> SessionScreen(app, current)
        }
    }
}

@Composable
private fun Message(text: String, button: String? = null, onClick: () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        if (button != null) Button(onClick, Modifier.padding(top = 24.dp)) { Text(button) }
    }
}

@Composable
private fun Avatar(name: String) {
    val palette = listOf(0xFF6750A4, 0xFF00695C, 0xFFB3261E, 0xFF1565C0, 0xFF8D5000)
    Box(
        Modifier.size(44.dp).clip(CircleShape)
            .background(Color(palette[Math.floorMod(name.hashCode(), palette.size)])),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SharedBanner(app: MainActivity) {
    if (app.sharedFiles.isEmpty()) return
    Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${app.sharedFiles.size} file siap. Buka akun, lalu ketuk tombol lampiran.", Modifier.weight(1f))
            TextButton(app::clearShared) { Text("Batal") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(app: MainActivity) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Account?>(null) }
    var deleting by remember { mutableStateOf<Account?>(null) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("MusClone") },
                actions = {
                    IconButton({ app.togglePoolScreen(true) }) {
                        Icon(painterResource(R.drawable.ic_globe), "Kolam Proxy")
                    }
                    IconToggleButton(checked = app.lockEnabled, onCheckedChange = { app.toggleLock() }) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = if (app.lockEnabled) "Matikan kunci aplikasi" else "Aktifkan kunci aplikasi",
                        )
                    }
                },
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text("Tambah akun") },
                icon = { Icon(Icons.Filled.Add, null) },
                onClick = { adding = true },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            SharedBanner(app)
            if (app.accounts.isEmpty()) {
                Message("Belum ada akun. Ketuk \"Tambah akun\" untuk mulai.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(app.accounts, key = { it.id }) { account ->
                        var menu by remember { mutableStateOf(false) }
                        ElevatedCard(onClick = { app.open(account.id) }) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                leadingContent = { Avatar(account.name) },
                                headlineContent = { Text(account.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = {
                                    val proxy = app.proxyOf(account.id)
                                    Text(
                                        when {
                                            proxy.enabled -> "Proxy nyala · ${proxy.host}:${proxy.port}"
                                            proxy.host.isNotBlank() -> "Proxy mati"
                                            else -> "Tanpa proxy"
                                        },
                                    )
                                },
                                trailingContent = {
                                    Box {
                                        IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "Opsi akun") }
                                        DropdownMenu(menu, { menu = false }) {
                                            DropdownMenuItem({ Text("Ubah nama") }, { menu = false; renaming = account })
                                            DropdownMenuItem({ Text("Hapus") }, { menu = false; deleting = account })
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (adding) NameDialog("Tambah akun", "", { adding = false }) { adding = false; app.addAccount(it) }
    renaming?.let { account ->
        NameDialog("Ubah nama", account.name, { renaming = null }) {
            renaming = null
            app.renameAccount(account.id, it)
        }
    }
    deleting?.let { account ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Hapus ${account.name}?") },
            text = { Text("Sesi login akun ini ikut dihapus dan tidak bisa dibatalkan.") },
            confirmButton = { TextButton({ deleting = null; app.deleteAccount(account.id) }) { Text("Hapus") } },
            dismissButton = { TextButton({ deleting = null }) { Text("Batal") } },
        )
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(name, { name = it.take(30) }, label = { Text("Nama akun") }, singleLine = true)
        },
        confirmButton = { TextButton({ onSave(name) }, enabled = name.isNotBlank()) { Text("Simpan") } },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionScreen(app: MainActivity, account: Account) {
    val sessions = app.sessions ?: return
    var switching by remember { mutableStateOf(false) }

    BackHandler { if (!sessions.goBack()) app.open(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton({ app.open(null) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Daftar akun") }
                },
                title = {
                    Row(Modifier.clickable { switching = true }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(account.name, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Icon(Icons.Filled.ArrowDropDown, "Ganti akun")
                    }
                },
                actions = {
                    val proxyOn = app.proxyOf(account.id).enabled
                    IconButton({ app.toggleProxy(account.id) }) {
                        Icon(
                            painterResource(R.drawable.ic_globe),
                            if (proxyOn) "Matikan proxy" else "Nyalakan proxy",
                            tint = if (proxyOn) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                        )
                    }
                    IconButton(sessions::reload) { Icon(Icons.Filled.Refresh, "Muat ulang") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding()) {
            SharedBanner(app)
            AndroidView(
                modifier = Modifier.fillMaxWidth().weight(1f),
                factory = {
                    sessions.host.also { (it.parent as? ViewGroup)?.removeView(it) }
                },
                update = { sessions.show(account.id) },
            )
        }
    }

    if (switching) {
        ModalBottomSheet({ switching = false }) {
            LazyColumn(Modifier.navigationBarsPadding()) {
                items(app.accounts, key = { it.id }) {
                    ListItem(
                        modifier = Modifier.clickable { switching = false; app.open(it.id) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = { Avatar(it.name) },
                        headlineContent = { Text(it.name) },
                        trailingContent = { if (it.id == account.id) Text("Aktif") },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PoolScreen(app: MainActivity) {
    var keyText by rememberSaveable { mutableStateOf("") }
    var importText by rememberSaveable { mutableStateOf("") }
    var usOnly by rememberSaveable { mutableStateOf(true) }
    var confirmingDelete by remember { mutableStateOf(false) }

    BackHandler { app.togglePoolScreen(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton({ app.togglePoolScreen(false) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali")
                    }
                },
                title = { Text("Kolam Proxy") },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Proxy di kolam dipakai tombol globe di layar akun. " +
                        "Akun yang belum punya proxy mengambil yang tercepat hasil tes.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            app.poolMessage?.let { message ->
                item { Text(message, color = MaterialTheme.colorScheme.primary) }
            }
            if (app.poolBusy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }

            item { Text("Webshare", style = MaterialTheme.typography.titleMedium) }
            items(app.webshareKeys) { key ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "API key …" + key.takeLast(4),
                        Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton({ app.removeWebshareKey(key) }) { Text("Hapus") }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        keyText, { keyText = it },
                        Modifier.weight(1f),
                        label = { Text("API key Webshare") },
                        singleLine = true,
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        { app.addWebshareKey(keyText); keyText = "" },
                        enabled = keyText.isNotBlank(),
                    ) { Text("Tambah") }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Amerika saja", Modifier.weight(1f))
                    Switch(usOnly, { usOnly = it })
                }
            }
            item {
                Button(
                    { app.fetchWebshare(usOnly) },
                    Modifier.fillMaxWidth(),
                    enabled = !app.poolBusy && app.webshareKeys.isNotEmpty(),
                ) { Text("Ambil proxy dari Webshare") }
            }

            item { Text("Impor tempel", style = MaterialTheme.typography.titleMedium) }
            item {
                Text(
                    "Satu proxy per baris, dari provider apa pun: " +
                        "host:port:username:password atau username:password@host:port.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            item {
                OutlinedTextField(
                    importText, { importText = it },
                    Modifier.fillMaxWidth().height(140.dp),
                    label = { Text("Tempel daftar proxy") },
                )
            }
            item {
                Button(
                    { if (app.importPool(importText) > 0) importText = "" },
                    Modifier.fillMaxWidth(),
                    enabled = importText.isNotBlank(),
                ) { Text("Impor ke kolam") }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        app::testPool,
                        Modifier.weight(1f),
                        enabled = !app.poolBusy && app.pool.isNotEmpty(),
                    ) { Text("Tes kecepatan") }
                    OutlinedButton(
                        { confirmingDelete = true },
                        Modifier.weight(1f),
                        enabled = app.pool.isNotEmpty(),
                    ) { Text("Hapus semua") }
                }
            }
            item {
                Text(
                    "Isi kolam: ${app.pool.size} proxy",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            items(app.pool, key = { "${it.host}:${it.port}:${it.username}" }) { entry ->
                ElevatedCard {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = {
                            Text(
                                "${entry.host}:${entry.port}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        supportingContent = {
                            val parts = mutableListOf<String>()
                            if (entry.countryCode.isNotBlank()) parts += countryLabel(entry.countryCode)
                            parts += entry.source
                            parts += when {
                                entry.speedMs == null -> "belum dites"
                                entry.speedMs < 0 -> "gagal"
                                else -> "${entry.speedMs} ms"
                            }
                            if (entry.exitIp.isNotBlank()) {
                                parts += "IP ${entry.exitIp}" +
                                    if (entry.exitCity.isNotBlank()) " · ${entry.exitCity}" else ""
                            }
                            Text(parts.joinToString(" · "))
                        },
                    )
                }
            }
        }
    }

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text("Hapus semua proxy kolam?") },
            text = { Text("${app.pool.size} proxy di kolam akan dihapus. Proxy yang sudah terpasang di akun dan API key tidak ikut terhapus.") },
            confirmButton = {
                TextButton({ confirmingDelete = false; app.deleteAllPool() }) { Text("Hapus semua") }
            },
            dismissButton = { TextButton({ confirmingDelete = false }) { Text("Batal") } },
        )
    }
}
