package com.ruangakun.app.ui

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ruangakun.app.MainActivity
import com.ruangakun.app.R
import com.ruangakun.app.data.Account
import com.ruangakun.app.data.ProxyPoolEntry
import com.ruangakun.app.data.countryLabel
import androidx.compose.ui.res.painterResource

// Palet modern tetap (bukan dynamic color) supaya kontras teks selalu
// terbaca jelas, termasuk di HP jadul dan mode gelap/terang.
private val LightColors = lightColorScheme(
    primary = Color(0xFF0B7A6E), onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEEE7), onPrimaryContainer = Color(0xFF00332C),
    secondary = Color(0xFF4F46E5), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E7FF), onSecondaryContainer = Color(0xFF1E1B4B),
    tertiary = Color(0xFFD97706), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7), onTertiaryContainer = Color(0xFF451A03),
    background = Color(0xFFF3F6FB), onBackground = Color(0xFF17201E),
    surface = Color.White, onSurface = Color(0xFF17201E),
    surfaceVariant = Color(0xFFE4EAF2), onSurfaceVariant = Color(0xFF3E4B48),
    outline = Color(0xFF8FA3A0), outlineVariant = Color(0xFFC9D6D3),
    error = Color(0xFFB3261E), onError = Color.White,
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF5FD3C0), onPrimary = Color(0xFF00332C),
    primaryContainer = Color(0xFF00554A), onPrimaryContainer = Color(0xFFCDEEE7),
    secondary = Color(0xFFB7BDFB), onSecondary = Color(0xFF1E1B4B),
    secondaryContainer = Color(0xFF2E2A6B), onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = Color(0xFFFBBF24), onTertiary = Color(0xFF451A03),
    tertiaryContainer = Color(0xFF5B3A08), onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF0B101E), onBackground = Color(0xFFE6EFED),
    surface = Color(0xFF151D2E), onSurface = Color(0xFFE6EFED),
    surfaceVariant = Color(0xFF22304A), onSurfaceVariant = Color(0xFFC3D2CF),
    outline = Color(0xFF71898A), outlineVariant = Color(0xFF33474D),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
)
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) DarkColors else LightColors
    MaterialTheme(colorScheme = colors, shapes = AppShapes, content = content)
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
    val palettes = listOf(
        listOf(Color(0xFF6366F1), Color(0xFF8B5CF6)),
        listOf(Color(0xFF0D9488), Color(0xFF22C55E)),
        listOf(Color(0xFFF43F5E), Color(0xFFF97316)),
        listOf(Color(0xFF0284C7), Color(0xFF06B6D4)),
        listOf(Color(0xFFD97706), Color(0xFFFACC15)),
    )
    val colors = palettes[Math.floorMod(name.hashCode(), palettes.size)]
    Box(
        Modifier.size(52.dp).clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.take(1).uppercase(), color = Color.White,
            fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium,
        )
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

@Composable
private fun StatusChip(label: String, bg: Color, fg: Color) {
    Surface(color = bg, contentColor = fg, shape = RoundedCornerShape(50)) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(fg))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun HeroCard(app: MainActivity) {
    val proxyOn = app.accounts.count { app.proxyOf(it.id).enabled }
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF0B7A6E), Color(0xFF2563EB), Color(0xFF7C3AED)),
                ),
            )
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column {
                Text(
                    "Semua akun Muse, satu tempat",
                    color = Color.White, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    "Ketuk akun untuk membuka. Proxy tiap akun bisa diatur sendiri.",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    "${app.accounts.size}" to "Akun",
                    "$proxyOn" to "Proxy nyala",
                    "${app.pool.size}" to "Di kolam",
                ).forEach { (value, label) ->
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(value, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(app: MainActivity) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Account?>(null) }
    var deleting by remember { mutableStateOf<Account?>(null) }
    var proxySetting by remember { mutableStateOf<Account?>(null) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                title = {
                    Column {
                        Text("MusClone", fontWeight = FontWeight.Bold)
                        Text(
                            "${app.accounts.size} akun · ${app.pool.size} proxy di kolam",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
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
                shape = RoundedCornerShape(20.dp),
                text = { Text("Tambah akun") },
                icon = { Icon(Icons.Filled.Add, null) },
                onClick = { adding = true },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            SharedBanner(app)
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { HeroCard(app) }
                if (app.accounts.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
                        ) {
                            Text(
                                "Belum ada akun. Ketuk \"Tambah akun\" untuk mulai.",
                                Modifier.padding(20.dp),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                } else {
                    item { SectionTitle("Akun saya") }
                    items(app.accounts, key = { it.id }) { account ->
                        var menu by remember { mutableStateOf(false) }
                        ElevatedCard(
                            onClick = { app.open(account.id) },
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.border(
                                1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp),
                            ),
                        ) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                leadingContent = { Avatar(account.name) },
                                headlineContent = {
                                    Text(
                                        account.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                supportingContent = {
                                    val proxy = app.proxyOf(account.id)
                                    val (label, bg, fg) = when {
                                        proxy.enabled -> Triple(
                                            "Proxy nyala · ${proxy.host}:${proxy.port}",
                                            MaterialTheme.colorScheme.primaryContainer,
                                            MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        proxy.host.isNotBlank() -> Triple(
                                            "Proxy mati · ${proxy.host}:${proxy.port}",
                                            MaterialTheme.colorScheme.secondaryContainer,
                                            MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                        else -> Triple(
                                            "Tanpa proxy",
                                            MaterialTheme.colorScheme.surfaceVariant,
                                            MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Box(Modifier.padding(top = 6.dp)) { StatusChip(label, bg, fg) }
                                },
                                trailingContent = {
                                    Box {
                                        IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "Opsi akun") }
                                        DropdownMenu(menu, { menu = false }) {
                                            DropdownMenuItem({ Text("Setting proxy") }, { menu = false; proxySetting = account })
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

    if (adding) AddAccountDialog(app, { adding = false }) { name, proxy ->
        adding = false
        app.addAccount(name, proxy)
    }
    proxySetting?.let { account ->
        ProxySettingsDialog(app, account) { proxySetting = null }
    }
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


private fun poolEntryLabel(entry: ProxyPoolEntry): String {
    val parts = mutableListOf("${entry.host}:${entry.port}")
    if (entry.countryCode.isNotBlank()) parts += countryLabel(entry.countryCode)
    parts += when {
        entry.speedMs == null -> "belum dites"
        entry.speedMs < 0 -> "gagal"
        else -> "${entry.speedMs} ms"
    }
    if (entry.exitIp.isNotBlank()) parts += "IP ${entry.exitIp}"
    return parts.joinToString(" · ")
}

private fun poolEntryKey(entry: ProxyPoolEntry) = "${entry.host}:${entry.port}:${entry.username}"

@Composable
private fun ProxyChoiceRow(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick, enabled = enabled)
        Text(
            label,
            Modifier.weight(1f),
            color = if (enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
        )
    }
}

/** Daftar proxy kolam yang bisa dipilih; tinggi dibatasi supaya dialog tetap rapi. */
@Composable
private fun PoolPickList(app: MainActivity, selectedKey: String?, onPick: (ProxyPoolEntry) -> Unit) {
    if (app.pool.isEmpty()) {
        Text(
            "Kolam proxy masih kosong. Isi dulu lewat tombol globe di beranda.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Column(
        Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        app.pool.forEach { entry ->
            val selected = poolEntryKey(entry) == selectedKey
            Surface(
                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().clickable { onPick(entry) },
            ) {
                Text(
                    poolEntryLabel(entry),
                    Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Buat akun baru: nama + ditanya proxy mau dipasang atau tidak. */
@Composable
private fun AddAccountDialog(
    app: MainActivity,
    onDismiss: () -> Unit,
    onSave: (String, com.ruangakun.app.data.ProxySettings?) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    // 0 = tanpa proxy, 1 = tercepat dari kolam, 2 = pilih dari kolam
    var choice by rememberSaveable { mutableStateOf(0) }
    var pickedKey by rememberSaveable { mutableStateOf<String?>(null) }
    val fastest = app.fastestPoolEntry()
    val picked = app.pool.firstOrNull { poolEntryKey(it) == pickedKey }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Tambah akun") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    name, { name = it.take(30) },
                    Modifier.fillMaxWidth(),
                    label = { Text("Nama akun") },
                    singleLine = true,
                )
                Text("Proxy untuk akun ini?", style = MaterialTheme.typography.titleSmall)
                ProxyChoiceRow("Tanpa proxy", choice == 0) { choice = 0 }
                ProxyChoiceRow(
                    if (fastest == null) "Ambil tercepat dari kolam (kolam kosong)"
                    else "Ambil tercepat dari kolam · ${poolEntryLabel(fastest)}",
                    choice == 1,
                    enabled = fastest != null,
                ) { choice = 1 }
                ProxyChoiceRow("Pilih dari kolam", choice == 2, enabled = app.pool.isNotEmpty()) { choice = 2 }
                if (choice == 2) PoolPickList(app, pickedKey) { pickedKey = poolEntryKey(it) }
            }
        },
        confirmButton = {
            TextButton(
                {
                    val proxy = when (choice) {
                        1 -> fastest?.toSettings()
                        2 -> picked?.toSettings()
                        else -> null
                    }
                    onSave(name, proxy)
                },
                enabled = name.isNotBlank() && (choice != 2 || picked != null),
            ) { Text("Buat akun") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Batal") } },
    )
}

/** Setting proxy satu akun dari menu titik tiga. */
@Composable
private fun ProxySettingsDialog(app: MainActivity, account: Account, onDismiss: () -> Unit) {
    val current = app.proxyOf(account.id)
    var showPick by rememberSaveable { mutableStateOf(false) }
    var importText by rememberSaveable { mutableStateOf("") }
    val currentKey = if (current.host.isBlank()) null
    else "${current.host}:${current.port}:${current.username}"

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Setting proxy · ${account.name}") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    when {
                        current.enabled -> "Proxy nyala · ${current.host}:${current.port}"
                        current.host.isNotBlank() -> "Proxy mati · ${current.host}:${current.port}"
                        else -> "Belum ada proxy terpasang"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Proxy nyala", Modifier.weight(1f))
                    Switch(
                        checked = current.enabled,
                        onCheckedChange = { app.setProxyEnabled(account.id, it) },
                        enabled = current.host.isNotBlank(),
                    )
                }
                HorizontalDivider()
                Button(
                    {
                        app.fastestPoolEntry()?.let { app.assignPoolProxy(account.id, it) }
                    },
                    Modifier.fillMaxWidth(),
                    enabled = app.pool.isNotEmpty(),
                ) { Text("Ambil tercepat dari kolam") }
                OutlinedButton({ showPick = !showPick }, Modifier.fillMaxWidth()) {
                    Text(if (showPick) "Tutup pilihan kolam" else "Pilih dari kolam")
                }
                if (showPick) {
                    PoolPickList(app, currentKey) { app.assignPoolProxy(account.id, it) }
                }
                HorizontalDivider()
                Text("Impor tempel untuk akun ini", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    importText, { importText = it },
                    Modifier.fillMaxWidth().height(90.dp),
                    label = { Text("host:port:username:password") },
                )
                Button(
                    {
                        if (app.importProxyForAccount(account.id, importText)) importText = ""
                    },
                    Modifier.fillMaxWidth(),
                    enabled = importText.isNotBlank(),
                ) { Text("Impor & pasang") }
                if (current.host.isNotBlank()) {
                    HorizontalDivider()
                    OutlinedButton(
                        { app.removeAccountProxy(account.id) },
                        Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) { Text("Lepas proxy dari akun") }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Tutup") } },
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
                navigationIcon = {
                    IconButton({ app.open(null) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Daftar akun") }
                },
                title = {
                    Row(
                        Modifier.clickable { switching = true }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Avatar(account.name)
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    account.name, Modifier.weight(1f, fill = false),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Icon(Icons.Filled.ArrowDropDown, "Ganti akun")
                            }
                            val proxy = app.proxyOf(account.id)
                            Text(
                                if (proxy.enabled) "Proxy nyala · ${proxy.host}:${proxy.port}" else "Tanpa proxy aktif",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (proxy.enabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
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
            Column(Modifier.navigationBarsPadding()) {
                Text(
                    "Ganti akun", Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                )
                LazyColumn(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                items(app.accounts, key = { it.id }) {
                    ListItem(
                        modifier = Modifier.clickable { switching = false; app.open(it.id) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = { Avatar(it.name) },
                        headlineContent = { Text(it.name) },
                        trailingContent = {
                            if (it.id == account.id) StatusChip(
                                "Aktif",
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        },
                    )
                }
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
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
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Proxy di kolam dipakai tombol globe di layar akun. " +
                            "Akun yang belum punya proxy mengambil yang tercepat hasil tes.",
                        Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            app.poolMessage?.let { message ->
                item { Text(message, color = MaterialTheme.colorScheme.primary) }
            }
            if (app.poolBusy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }

            item { SectionTitle("Webshare") }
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

            item { SectionTitle("Impor tempel") }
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
                OutlinedButton(
                    app::testAccountRoute,
                    Modifier.fillMaxWidth(),
                    enabled = !app.poolBusy,
                ) { Text("Tes jalur akun") }
            }
            item { SectionTitle("Isi kolam · ${app.pool.size} proxy") }
            items(app.pool, key = { "${it.host}:${it.port}:${it.username}" }) { entry ->
                ElevatedCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = {
                            Box(
                                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_globe), null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        },
                        headlineContent = {
                            Text(
                                "${entry.host}:${entry.port}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold,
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
            text = { Text("${app.pool.size} proxy di kolam akan dihapus. Proxy yang sudah terpasang di akun ikut dihapus dan dimatikan. API key tidak ikut terhapus.") },
            confirmButton = {
                TextButton({ confirmingDelete = false; app.deleteAllPool() }) { Text("Hapus semua") }
            },
            dismissButton = { TextButton({ confirmingDelete = false }) { Text("Batal") } },
        )
    }
}
