package com.ruangakun.app.ui

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.ui.layout.ContentScale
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Check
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
// Pilihan tema tersimpan: hijau (gelap WhatsApp), biru, ungu, terang.
private fun scheme(primary:Long,bg:Long,surf:Long,variant:Long,onSurf:Long,onVar:Long,container:Long) = darkColorScheme(
    primary=Color(primary), onPrimary=Color.White,
    primaryContainer=Color(container), onPrimaryContainer=Color(onSurf),
    secondary=Color(primary), onSecondary=Color.White,
    secondaryContainer=Color(variant), onSecondaryContainer=Color(onSurf),
    tertiary=Color(0xFFFBBF24), onTertiary=Color(0xFF451A03),
    tertiaryContainer=Color(variant), onTertiaryContainer=Color(onSurf),
    background=Color(bg), onBackground=Color(onSurf),
    surface=Color(surf), onSurface=Color(onSurf),
    surfaceVariant=Color(variant), onSurfaceVariant=Color(onVar),
    outline=Color(onVar), outlineVariant=Color(variant),
    error=Color(0xFFFFB4AB), onError=Color(0xFF690005),
)
private val ThemeGreen = scheme(0xFF25D366,0xFF0B141A,0xFF111B21,0xFF202C33,0xFFE9EDEF,0xFF8696A0,0xFF005C4B)
private val ThemeBlue = scheme(0xFF38BDF8,0xFF0A1120,0xFF0F1B2E,0xFF1C2F47,0xFFE6F0FA,0xFF93A9C4,0xFF0C4A6E)
private val ThemePurple = scheme(0xFFC084FC,0xFF150E24,0xFF1E1533,0xFF2E2150,0xFFF1EAFB,0xFFB3A6CC,0xFF581C87)
private val ThemeAnime = scheme(0xFFF472B6,0xFF1E1029,0xFF2A1738,0xFF3D2352,0xFFFFF1F7,0xFFD8B4D8,0xFF831843)
private val ThemeDark = scheme(0xFFA3A3A3,0xFF0A0A0A,0xFF141414,0xFF262626,0xFFF5F5F5,0xFFA3A3A3,0xFF404040)
private val ThemeNeon = scheme(0xFF22D3EE,0xFF050816,0xFF0B1026,0xFF17204A,0xFFE0F7FF,0xFF8AB6FF,0xFF701A75)
private val ThemePastel = lightColorScheme(
    primary=Color(0xFFDB2777), onPrimary=Color.White,
    primaryContainer=Color(0xFFFCE7F3), onPrimaryContainer=Color(0xFF500724),
    secondary=Color(0xFF7C3AED), onSecondary=Color.White,
    secondaryContainer=Color(0xFFEDE9FE), onSecondaryContainer=Color(0xFF2E1065),
    background=Color(0xFFFFF7FB), onBackground=Color(0xFF3B2430),
    surface=Color(0xFFFFFFFF), onSurface=Color(0xFF3B2430),
    surfaceVariant=Color(0xFFFCE7F3), onSurfaceVariant=Color(0xFF8A5A6E),
    outline=Color(0xFFF0ABCA), outlineVariant=Color(0xFFFCE7F3),
    error=Color(0xFFB3261E), onError=Color.White,
)
private val ThemeColorful = scheme(0xFFFACC15,0xFF17112B,0xFF221A3F,0xFF352A5E,0xFFFFFBEB,0xFFC4B5FD,0xFF9D174D)
private val ThemeLight = lightColorScheme(
    primary=Color(0xFF008069), onPrimary=Color.White,
    primaryContainer=Color(0xFFD9FDD3), onPrimaryContainer=Color(0xFF111B21),
    secondary=Color(0xFF008069), onSecondary=Color.White,
    secondaryContainer=Color(0xFFE7F6F0), onSecondaryContainer=Color(0xFF111B21),
    background=Color(0xFFFFFFFF), onBackground=Color(0xFF111B21),
    surface=Color(0xFFFFFFFF), onSurface=Color(0xFF111B21),
    surfaceVariant=Color(0xFFF0F2F5), onSurfaceVariant=Color(0xFF667781),
    outline=Color(0xFF8696A0), outlineVariant=Color(0xFFE9EDEF),
    error=Color(0xFFB3261E), onError=Color.White,
)
val ThemeOptions = listOf(
    "gaming" to "Gaming", "anime" to "Anime", "modern" to "Modern",
    "classic" to "Classic", "gelap" to "Gelap", "terang" to "Terang",
)
/** Tema lama dipetakan ke tema final supaya pilihan tersimpan tetap masuk akal. */
fun normalizeTheme(name: String) = when (name) {
    "gaming", "anime", "modern", "classic", "gelap", "terang" -> name
    "biru" -> "modern"; "ungu" -> "gelap"; "hijau" -> "gaming"
    else -> "gaming"
}
fun themeBackground(name: String) = when (normalizeTheme(name)) {
    "anime" -> R.drawable.bg_anime; "modern" -> R.drawable.bg_modern
    "classic" -> R.drawable.bg_classic; "gelap" -> R.drawable.bg_gelap
    "terang" -> R.drawable.bg_terang; else -> R.drawable.bg_gaming
}
private val ThemeGaming = scheme(0xFF22D3EE,0xFF070B1E,0xFF101736,0xFF1D2752,0xFFF0F9FF,0xFFA5F3FC,0xFF701A75)
private val ThemeModern = scheme(0xFF38BDF8,0xFF04101F,0xFF0A1E33,0xFF12314F,0xFFE0F2FE,0xFF7DD3FC,0xFF0C4A6E)
private val ThemeClassic = scheme(0xFFF59E0B,0xFF1C1208,0xFF2A1B0E,0xFF3D2812,0xFFFFF7E6,0xFFE8CDA4,0xFF78350F)
private val ThemeBright = lightColorScheme(
    primary=Color(0xFF16A34A), onPrimary=Color.White,
    primaryContainer=Color(0xFFDCFCE7), onPrimaryContainer=Color(0xFF14532D),
    secondary=Color(0xFFF59E0B), onSecondary=Color.White,
    secondaryContainer=Color(0xFFFEF3C7), onSecondaryContainer=Color(0xFF451A03),
    background=Color(0xFFF7FDF4), onBackground=Color(0xFF1A2E1A),
    surface=Color(0xFFFFFFFF), onSurface=Color(0xFF1A2E1A),
    surfaceVariant=Color(0xFFEAF6E3), onSurfaceVariant=Color(0xFF4D6B4D),
    outline=Color(0xFF86B386), outlineVariant=Color(0xFFD9EDD0),
    error=Color(0xFFB3261E), onError=Color.White,
)
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp), small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Blok teks di atas gambar tema: putih 50% + tulisan hitam.
 *  Khusus tema Terang dibalik: hitam 50% + tulisan putih. */
private data class TextBlockColors(val block: Color, val text: Color, val secondary: Color)
private val LocalTextBlock = staticCompositionLocalOf {
    TextBlockColors(Color.White.copy(alpha = 0.5f), Color.Black, Color.Black.copy(alpha = 0.72f))
}
private fun textBlockFor(theme: String) =
    if (normalizeTheme(theme) == "terang")
        TextBlockColors(Color.Black.copy(alpha = 0.5f), Color.White, Color.White.copy(alpha = 0.78f))
    else
        TextBlockColors(Color.White.copy(alpha = 0.5f), Color.Black, Color.Black.copy(alpha = 0.72f))

/** Permukaan blok 50% untuk teks yang duduk di atas gambar tema. */
@Composable
private fun TextBlock(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(18.dp),
    border: androidx.compose.foundation.BorderStroke? = null,
    content: @Composable () -> Unit,
) {
    val c = LocalTextBlock.current
    Surface(color = c.block, contentColor = c.text, shape = shape, border = border, modifier = modifier) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun blockTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = LocalTextBlock.current.block,
    unfocusedContainerColor = LocalTextBlock.current.block,
    disabledContainerColor = LocalTextBlock.current.block,
    focusedTextColor = LocalTextBlock.current.text,
    unfocusedTextColor = LocalTextBlock.current.text,
    focusedLabelColor = LocalTextBlock.current.text,
    unfocusedLabelColor = LocalTextBlock.current.secondary,
    cursorColor = LocalTextBlock.current.text,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = LocalTextBlock.current.secondary,
)

@Composable
private fun AppTheme(name: String, webName: String, content: @Composable () -> Unit) {
    val colors = when (normalizeTheme(name)) {
        "anime" -> ThemeAnime; "modern" -> ThemeModern; "classic" -> ThemeClassic
        "gelap" -> ThemeDark; "terang" -> ThemeBright; else -> ThemeGaming
    }
    CompositionLocalProvider(LocalTextBlock provides textBlockFor(name)) {
        MaterialTheme(colorScheme = colors, shapes = AppShapes, content = content)
    }
}

/** Latar gambar tema + lapisan gelap/terang tipis supaya teks tetap terbaca. */
@Composable
private fun ThemeBackdrop(app: MainActivity, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Image(
            painterResource(themeBackground(app.themeName)), null,
            Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
        )
        Box(
            Modifier.fillMaxSize().background(
                MaterialTheme.colorScheme.background.copy(
                    alpha = if (normalizeTheme(app.themeName) == "terang") 0.45f else 0.55f,
                ),
            ),
        )
        content()
    }
}

@Composable
fun AppRoot(app: MainActivity) = AppTheme(app.themeName, app.webTheme) {
    // Jalur update cepat Cloudflare: cek sekali saat aplikasi dibuka.
    var remote by remember { mutableStateOf<com.ruangakun.app.data.RemoteUpdate?>(null) }
    var tutup by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        remote = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.ruangakun.app.data.fetchRemoteUpdate()
        }
    }
    val r = remote
    if (r != null && !tutup && !app.locked && (r.versionCode > 35 || r.pengumuman.isNotBlank())) {
        AlertDialog(
            onDismissRequest = { tutup = true },
            title = { Text(if (r.versionCode > 35) "Update MusClone ${r.versionName}" else "Info") },
            text = { Text(listOf(r.pesan, r.pengumuman).filter { it.isNotBlank() }.joinToString("\n")) },
            confirmButton = {
                if (r.versionCode > 35 && r.apkUrl.isNotBlank()) Button(onClick = {
                    app.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(r.apkUrl)))
                    tutup = true
                }) { Text(r.teksTombol) }
            },
            dismissButton = { TextButton(onClick = { tutup = true }) { Text("Nanti") } },
        )
    }
    ThemeBackdrop(app) {
        val current = app.accounts.firstOrNull { it.id == app.currentId }
        when {
            app.locked -> Message("Aplikasi terkunci", "Buka kunci", app::unlock)
            app.sessions == null -> Message(
                "WebView di HP ini belum mendukung banyak profil. Perbarui \"Android System WebView\" dan Chrome dari Play Store, lalu buka lagi.",
            )
            app.showPool -> PoolScreen(app)
            app.showSettings -> SettingsScreen(app) { app.toggleSettings(false) }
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
        TextBlock(shape = RoundedCornerShape(20.dp)) {
            Text(text, Modifier.padding(20.dp), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium)
        }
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
        Modifier.size(52.dp).clip(CircleShape)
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
    TextBlock(Modifier.fillMaxWidth(), RoundedCornerShape(0.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${app.sharedFiles.size} file siap. Buka akun, lalu ketuk tombol lampiran.", Modifier.weight(1f))
            TextButton(app::clearShared, colors = ButtonDefaults.textButtonColors(contentColor = LocalTextBlock.current.text)) { Text("Batal", fontWeight = FontWeight.Bold) }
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

val ProxyGreen = Color(0xFF22C55E)

@Composable
private fun ProxyGlobe(enabled: Boolean, size: androidx.compose.ui.unit.Dp = 18.dp) {
    Icon(
        painterResource(R.drawable.ic_globe),
        contentDescription = if (enabled) "Proxy nyala" else "Proxy mati",
        tint = if (enabled) ProxyGreen else LocalTextBlock.current.secondary,
        modifier = Modifier.size(size),
    )
}

@Composable
private fun ProxyStatusRow(enabled: Boolean, hasProxy: Boolean, detail: String = "", small: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ProxyGlobe(enabled, if (small) 15.dp else 18.dp)
        Spacer(Modifier.width(6.dp))
        Text(
            when {
                enabled -> "Proxy nyala" + if (detail.isNotBlank()) " · $detail" else ""
                hasProxy -> "Proxy mati" + if (detail.isNotBlank()) " · $detail" else ""
                else -> "Tanpa proxy"
            },
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
            color = if (enabled) ProxyGreen else LocalTextBlock.current.secondary,
            fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun HeroCard(app: MainActivity) {
    val proxyOn = app.accounts.count { app.proxyOf(it.id).enabled }
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.tertiary),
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
private fun SectionTitle(text: String, plain: Boolean = false) {
    if (plain) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    TextBlock(Modifier.fillMaxWidth().padding(top = 6.dp), RoundedCornerShape(14.dp)) {
        Text(
            text, Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BottomTabs(app: MainActivity, selected: String, onSettings: () -> Unit) {
    val c = LocalTextBlock.current
    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = c.text, selectedTextColor = c.text,
        unselectedIconColor = c.secondary, unselectedTextColor = c.secondary,
        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
    )
    NavigationBar(containerColor = c.block, contentColor = c.text) {
        NavigationBarItem(selected == "akun",
            { app.toggleSettings(false); app.togglePoolScreen(false) },
            icon = { Icon(Icons.Filled.Person, null) }, label = { Text("Akun") }, colors = itemColors)
        NavigationBarItem(selected == "kolam",
            { app.toggleSettings(false); app.togglePoolScreen(true) },
            icon = { Icon(painterResource(R.drawable.ic_globe), null) }, label = { Text("Kolam") },
            colors = itemColors)
        NavigationBarItem(selected == "atur", onSettings,
            icon = { Icon(Icons.Filled.Settings, null) }, label = { Text("Pengaturan") }, colors = itemColors)
    }
}



/** RAM + CPU HP live. CPU dari /proc/stat; kalau Android menolak, jujur belum terbaca. */
@Composable
private fun PhoneLiveStrip(plain: Boolean = false) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var ramText by remember { mutableStateOf("RAM HP: membaca…") }
    var cpuText by remember { mutableStateOf("CPU HP: membaca…") }
    LaunchedEffect(Unit) {
        var prevTotal = -1L; var prevIdle = -1L
        while (true) {
            val am = context.getSystemService(android.content.Context.ACTIVITY_SERVICE)
                as android.app.ActivityManager
            val info = android.app.ActivityManager.MemoryInfo(); am.getMemoryInfo(info)
            fun gb(b: Long) = String.format("%.1f", b / 1_073_741_824.0)
            ramText = "RAM HP ${gb(info.totalMem - info.availMem)}/${gb(info.totalMem)} GB"
            val cpu = runCatching {
                val parts = java.io.File("/proc/stat").readLines().first()
                    .split(Regex("\\s+")).drop(1).map { it.toLong() }
                val idle = parts[3] + parts.getOrElse(4) { 0L }
                val total = parts.sum()
                val pct = if (prevTotal >= 0 && total > prevTotal)
                    (100.0 * (1.0 - (idle - prevIdle).toDouble() / (total - prevTotal))) else null
                prevTotal = total; prevIdle = idle; pct
            }.getOrNull()
            cpuText = if (cpu == null) "CPU HP: belum terbaca"
                else "CPU HP ${cpu.toInt().coerceIn(0, 100)}%"
            kotlinx.coroutines.delay(2000)
        }
    }
    if (plain) {
        Text("$ramText · $cpuText", style = MaterialTheme.typography.bodySmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    TextBlock(shape = RoundedCornerShape(12.dp)) {
        Text("$ramText · $cpuText", Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MonitorSection(app: MainActivity) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var ramUsed by remember { mutableStateOf(0L) }
    var ramTotal by remember { mutableStateOf(0L) }
    var storageFree by remember { mutableStateOf(0L) }
    var storageTotal by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            val am = context.getSystemService(android.content.Context.ACTIVITY_SERVICE)
                as android.app.ActivityManager
            val info = android.app.ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            ramTotal = info.totalMem; ramUsed = info.totalMem - info.availMem
            val stat = android.os.StatFs(android.os.Environment.getDataDirectory().path)
            storageTotal = stat.totalBytes; storageFree = stat.availableBytes
            kotlinx.coroutines.delay(5000)
        }
    }
    fun gb(bytes: Long) = String.format("%.1f GB", bytes / 1_073_741_824.0)
    TextBlock(Modifier.fillMaxWidth(), RoundedCornerShape(22.dp)) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("HP", plain = true)
        PhoneLiveStrip(plain = true)
        listOf(
            Triple("RAM", ramUsed, ramTotal),
            Triple("Storage", storageTotal - storageFree, storageTotal),
        ).forEach { (label, used, total) ->
            Column {
                Row {
                    Text(label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text("${gb(used)} / ${gb(total)}",
                        color = LocalTextBlock.current.secondary)
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { if (total > 0) used.toFloat() / total else 0f },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                )
            }
        }
        Text("Bebas: ${gb(storageFree)}",
            color = LocalTextBlock.current.secondary)
        LaunchedEffect(Unit) { app.refreshProxyQuota() }
        Text(app.proxyQuota ?: "Kuota proxy: membaca…", fontWeight = FontWeight.SemiBold)
        SectionTitle("Akun · ${app.accounts.size}", plain = true)
        if (app.accounts.isEmpty()) Text("Belum ada akun.",
            color = LocalTextBlock.current.secondary)
        app.accounts.forEach { account ->
            val proxy = app.proxyOf(account.id)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(account.name)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(account.name, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    ProxyStatusRow(proxy.enabled, proxy.host.isNotBlank(),
                        if (proxy.host.isNotBlank()) "${proxy.host}:${proxy.port}" else "")
                }
                TextButton({ app.open(account.id) }, colors = ButtonDefaults.textButtonColors(contentColor = LocalTextBlock.current.text)) { Text("Buka", fontWeight = FontWeight.Bold) }
            }
        }
        Button(app::testAccountRoute, Modifier.fillMaxWidth(), enabled = !app.poolBusy) {
            Text("Tes jalur")
        }
        app.poolMessage?.let { Text(it, fontWeight = FontWeight.SemiBold) }
        if (app.poolBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(app: MainActivity, onBack: () -> Unit) {
    BackHandler { onBack() }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = LocalTextBlock.current.block,
                    titleContentColor = LocalTextBlock.current.text,
                    navigationIconContentColor = LocalTextBlock.current.text,
                    actionIconContentColor = LocalTextBlock.current.text),
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } },
                title = { Text("Pengaturan", fontWeight = FontWeight.Bold) },
            )
        },
        bottomBar = { BottomTabs(app, "atur") { app.toggleSettings(true) } },
    ) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { MonitorSection(app) }
            item { SectionTitle("Keamanan") }
            item {
                TextBlock(Modifier.fillMaxWidth(), RoundedCornerShape(18.dp)) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Lock, null)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Kunci aplikasi", fontWeight = FontWeight.SemiBold)
                            Text(
                                if (app.lockEnabled) "Nyala. Minta sidik jari/PIN saat dibuka lagi."
                                else "Mati. Ketuk untuk menyalakan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalTextBlock.current.secondary,
                            )
                        }
                        Switch(
                            checked = app.lockEnabled,
                            onCheckedChange = { app.toggleLock() },
                        )
                    }
                }
            }
            item { SectionTitle("Tema") }
            items(ThemeOptions) { (key, label) ->
                val selected = normalizeTheme(app.themeName) == key
                TextBlock(
                    Modifier.fillMaxWidth().clickable { app.setTheme(key) },
                    RoundedCornerShape(18.dp),
                    border = if (selected) androidx.compose.foundation.BorderStroke(
                        2.dp, MaterialTheme.colorScheme.primary) else null,
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(themeBackground(key)), null,
                            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop)
                        Spacer(Modifier.width(14.dp))
                        Text(label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        if (selected) Icon(Icons.Filled.Check, "Dipakai",
                            tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(app: MainActivity) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Account?>(null) }
    var deleting by remember { mutableStateOf<Account?>(null) }
    var proxySetting by remember { mutableStateOf<Account?>(null) }
    var copyingCookie by remember { mutableStateOf<Account?>(null) }
    var query by rememberSaveable { mutableStateOf("") }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = LocalTextBlock.current.block,
                    titleContentColor = LocalTextBlock.current.text,
                    navigationIconContentColor = LocalTextBlock.current.text,
                    actionIconContentColor = LocalTextBlock.current.text),
                title = { Text("MusClone", fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineSmall) },
            )
        },
        bottomBar = { BottomTabs(app, "akun") { app.toggleSettings(true) } },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White, shape = RoundedCornerShape(18.dp),
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("+ Tambah akun", fontWeight = FontWeight.Bold) },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            SharedBanner(app)
            // Kotak cari membulat seperti WhatsApp
            TextBlock(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                RoundedCornerShape(50),
            ) {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Search, null, tint = LocalTextBlock.current.secondary)
                    Spacer(Modifier.width(10.dp))
                    BasicTextFieldSafe(query) { query = it }
                }
            }
            Box(Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) { PhoneLiveStrip() }
            val shown = app.accounts.filter { it.name.contains(query, ignoreCase = true) }
            if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    TextBlock(shape = RoundedCornerShape(18.dp)) {
                        Text(if (app.accounts.isEmpty())
                            "Belum ada akun. Ketuk +."
                            else "Tidak ada akun bernama \"$query\".",
                            Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            textAlign = TextAlign.Center)
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 150.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    gridItems(shown, key = { it.id }) { account ->
                        var menu by remember { mutableStateOf(false) }
                        val proxy = app.proxyOf(account.id)
                        val active = account.id == app.lastOpenedId
                        TextBlock(
                            Modifier.fillMaxWidth().clickable { app.open(account.id) },
                            RoundedCornerShape(22.dp),
                            border = if (active) androidx.compose.foundation.BorderStroke(
                                2.dp, MaterialTheme.colorScheme.primary) else null,
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box {
                                        Avatar(account.name)
                                        Box(
                                            Modifier.size(20.dp).align(Alignment.BottomEnd)
                                                .clip(CircleShape)
                                                .background(LocalTextBlock.current.block)
                                                .border(1.dp, LocalTextBlock.current.secondary, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) { ProxyGlobe(proxy.enabled, 15.dp) }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Box {
                                        IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "Opsi akun") }
                                        DropdownMenu(menu, { menu = false }) {
                                            DropdownMenuItem({ Text("Setting proxy") }, { menu = false; proxySetting = account })
                                            DropdownMenuItem({ Text("Salin cookie") }, { menu = false; copyingCookie = account })
                                            DropdownMenuItem({ Text("Ubah nama") }, { menu = false; renaming = account })
                                            DropdownMenuItem({ Text("Hapus") }, { menu = false; deleting = account })
                                        }
                                    }
                                }
                                Text(account.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold)
                                ProxyStatusRow(proxy.enabled, proxy.host.isNotBlank())
                                if (active) StatusChip(
                                    "AKTIF",
                                    MaterialTheme.colorScheme.primary,
                                    Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (adding) AddAccountDialog(app, { adding = false }) { name, proxy ->
        adding = false; app.addAccount(name, proxy)
    }
    proxySetting?.let { account -> ProxySettingsDialog(app, account) { proxySetting = null } }
    renaming?.let { account ->
        NameDialog("Ubah nama", account.name, { renaming = null }) {
            renaming = null; app.renameAccount(account.id, it)
        }
    }
    copyingCookie?.let { account ->
        AlertDialog(
            onDismissRequest = { copyingCookie = null },
            title = { Text("Salin cookie ${account.name}?") },
            text = { Text("Cookie ini kunci login akunmu. Siapa pun yang punya bisa masuk sebagai kamu. Tempel hanya ke aplikasi milikmu sendiri, jangan dikirim ke orang lain.") },
            confirmButton = { TextButton({ copyingCookie = null; app.copyCookie(account.id) }) { Text("Salin") } },
            dismissButton = { TextButton({ copyingCookie = null }) { Text("Batal") } },
        )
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
private fun BasicTextFieldSafe(value: String, onChange: (String) -> Unit) {
    androidx.compose.foundation.text.BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = LocalTextBlock.current.text),
        modifier = Modifier.fillMaxWidth().padding(vertical = 13.dp),
        decorationBox = { inner ->
            if (value.isEmpty()) Text("Cari akun",
                color = LocalTextBlock.current.secondary,
                style = MaterialTheme.typography.bodyLarge)
            inner()
        },
    )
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
            "Kolam proxy masih kosong. Isi dulu lewat tab Kolam di bawah.",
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
                ProxyStatusRow(current.enabled, current.host.isNotBlank(),
                    if (current.host.isNotBlank()) "${current.host}:${current.port}" else "")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProxyGlobe(current.enabled)
                    Spacer(Modifier.width(8.dp))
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

/** Deretan kartu akun yang bisa digeser di atas WebView; ketuk = pindah akun. */
@Composable
private fun AccountSlideCards(app: MainActivity, current: Account) {
    val state = rememberLazyListState()
    val activeIndex = app.accounts.indexOfFirst { it.id == current.id }
    LaunchedEffect(current.id) {
        if (activeIndex >= 0) state.animateScrollToItem(activeIndex)
    }
    LazyRow(
        state = state,
        modifier = Modifier.fillMaxWidth().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(app.accounts, key = { it.id }) { account ->
            val active = account.id == current.id
            val proxy = app.proxyOf(account.id)
            TextBlock(
                Modifier.width(84.dp).clickable { if (!active) app.open(account.id) },
                RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(
                    if (active) 2.dp else 1.dp,
                    if (active) MaterialTheme.colorScheme.primary
                    else LocalTextBlock.current.secondary,
                ),
            ) {
                Column(
                    Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    ProxyGlobe(proxy.enabled, 22.dp)
                    Text(
                        account.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    if (active) StatusChip("AKTIF", ProxyGreen, Color.White)
                    else Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionScreen(app: MainActivity, account: Account) {
    val sessions = app.sessions ?: return

    BackHandler { if (!sessions.goBack()) app.open(null) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AccountSlideCards(app, account) },
        bottomBar = {
            val c = LocalTextBlock.current
            val itemColors = NavigationBarItemDefaults.colors(
                selectedIconColor = c.text, selectedTextColor = c.text,
                unselectedIconColor = c.secondary, unselectedTextColor = c.secondary,
                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            )
            NavigationBar(containerColor = c.block, contentColor = c.text) {
                NavigationBarItem(false, { app.open(null) },
                    icon = { Icon(Icons.Filled.Person, null) }, label = { Text("Akun") },
                    colors = itemColors)
                val proxyWanted = app.proxyOf(account.id).enabled
                val proxyOn = proxyWanted && app.proxyRouteOk
                NavigationBarItem(proxyOn, { app.toggleProxy(account.id) },
                    icon = { ProxyGlobe(proxyOn, 24.dp) },
                    label = { Text(
                        when {
                            proxyOn -> "Proxy ON"
                            proxyWanted -> "Proxy GAGAL"
                            else -> "Proxy"
                        },
                        color = when {
                            proxyOn -> ProxyGreen
                            proxyWanted -> MaterialTheme.colorScheme.error
                            else -> Color.Unspecified
                        },
                        fontWeight = if (proxyWanted) FontWeight.Bold else FontWeight.Normal) },
                    colors = itemColors)
                NavigationBarItem(false, sessions::reload,
                    icon = { Icon(Icons.Filled.Refresh, null) }, label = { Text("Muat ulang") },
                    colors = itemColors)
                NavigationBarItem(false, { app.open(null); app.toggleSettings(true) },
                    icon = { Icon(Icons.Filled.Settings, null) }, label = { Text("Pengaturan") },
                    colors = itemColors)
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding()) {
            SharedBanner(app)
            // WebView full-bleed tanpa garis bingkai, tampilan biasa
            // seperti aslinya Muse (tanpa CSS tema/transparan).
            Box(Modifier.fillMaxWidth().weight(1f)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = {
                    sessions.host.also { (it.parent as? ViewGroup)?.removeView(it) }
                },
                update = { sessions.show(account.id) },
            )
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
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = LocalTextBlock.current.block,
                    titleContentColor = LocalTextBlock.current.text,
                    navigationIconContentColor = LocalTextBlock.current.text,
                    actionIconContentColor = LocalTextBlock.current.text,
                ),
                navigationIcon = {
                    IconButton({ app.togglePoolScreen(false) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali")
                    }
                },
                title = { Text("Kolam Proxy", fontWeight = FontWeight.Bold) },
            )
        },
        bottomBar = { BottomTabs(app, "kolam") { app.toggleSettings(true) } },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                TextBlock(Modifier.fillMaxWidth(), RoundedCornerShape(20.dp)) {
                    Text(
                        "Proxy di kolam dipakai tombol Proxy di bawah layar akun. " +
                            "Akun yang belum punya proxy mengambil yang tercepat hasil tes.",
                        Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            app.poolMessage?.let { message ->
                item { TextBlock(Modifier.fillMaxWidth(), RoundedCornerShape(14.dp)) {
                        Text(message, Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            fontWeight = FontWeight.SemiBold)
                    } }
            }
            if (app.poolBusy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }

            item { SectionTitle("Webshare") }
            item {
                LaunchedEffect(Unit) { app.refreshProxyQuota() }
                TextBlock(Modifier.fillMaxWidth(), RoundedCornerShape(14.dp)) {
                    Text(app.proxyQuota ?: "Kuota proxy: membaca…",
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        fontWeight = FontWeight.SemiBold)
                }
            }
            items(app.webshareKeys) { key ->
                TextBlock(Modifier.fillMaxWidth(), RoundedCornerShape(14.dp)) {
                Row(Modifier.padding(start = 14.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "API key …" + key.takeLast(4),
                        Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton({ app.removeWebshareKey(key) }, colors = ButtonDefaults.textButtonColors(contentColor = LocalTextBlock.current.text)) { Text("Hapus", fontWeight = FontWeight.Bold) }
                }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        keyText, { keyText = it },
                        Modifier.weight(1f),
                        label = { Text("API key Webshare") },
                        singleLine = true,
                        colors = blockTextFieldColors(),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        { app.addWebshareKey(keyText); keyText = "" },
                        enabled = keyText.isNotBlank(),
                    ) { Text("Tambah") }
                }
            }
            item {
                TextBlock(Modifier.fillMaxWidth(), RoundedCornerShape(14.dp)) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("Amerika saja", Modifier.weight(1f),
                            fontWeight = FontWeight.SemiBold)
                        Switch(usOnly, { usOnly = it })
                    }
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
                TextBlock(Modifier.fillMaxWidth(), RoundedCornerShape(14.dp)) {
                    Text(
                        "Satu proxy per baris, dari provider apa pun: " +
                            "host:port:username:password atau username:password@host:port.",
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            item {
                OutlinedTextField(
                    importText, { importText = it },
                    Modifier.fillMaxWidth().height(140.dp),
                    label = { Text("Tempel daftar proxy") },
                    colors = blockTextFieldColors(),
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
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = LocalTextBlock.current.block,
                            contentColor = LocalTextBlock.current.text),
                    ) { Text("Hapus semua") }
                }
            }
            item {
                OutlinedButton(
                    app::testAccountRoute,
                    Modifier.fillMaxWidth(),
                    enabled = !app.poolBusy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = LocalTextBlock.current.block,
                        contentColor = LocalTextBlock.current.text),
                ) { Text("Tes jalur") }
            }
            item { SectionTitle("Isi kolam · ${app.pool.size} proxy") }
            items(app.pool, key = { "${it.host}:${it.port}:${it.username}" }) { entry ->
                TextBlock(Modifier.fillMaxWidth(), RoundedCornerShape(20.dp)) {
                    ListItem(
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        leadingContent = {
                            Box(
                                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_globe), null,
                                    tint = LocalTextBlock.current.text,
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
