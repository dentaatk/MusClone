# MusClone

Aplikasi Android untuk membuka **beberapa akun Muse (muse.ai)** dalam satu aplikasi, dengan sesi login yang terpisah.

Kerangka aplikasinya native (Kotlin, Jetpack Compose, Material 3). Halaman chat tetap halaman web muse.ai yang ditampilkan lewat WebView.

> **Bukan aplikasi resmi.** Proyek ini tidak berafiliasi dengan, didukung, atau disetujui oleh Meta atau Muse. Nama dan merek tersebut milik pemiliknya. Pastikan pemakaian Anda sesuai dengan ketentuan layanan Muse. Risiko pemakaian ditanggung pengguna.

## Daftar isi

- [Fitur](#fitur)
- [Syarat](#syarat)
- [Pasang aplikasi](#pasang-aplikasi)
- [Cara pakai](#cara-pakai)
- [Build dari source](#build-dari-source)
- [Tanda tangan APK rilis](#tanda-tangan-apk-rilis)
- [Struktur proyek](#struktur-proyek)
- [Cara kerja](#cara-kerja)
- [Panduan pengembangan](#panduan-pengembangan)
- [Privasi dan keamanan](#privasi-dan-keamanan)
- [Batasan](#batasan)
- [Pemecahan masalah](#pemecahan-masalah)
- [Berkontribusi](#berkontribusi)
- [Lisensi](#lisensi)

## Fitur

- **Banyak akun, sesi terpisah.** Tiap akun punya profil WebView sendiri (cookie dan storage terpisah), tanpa batas slot tetap.
- **Pindah akun cepat** lewat panel bawah. Hingga 5 sesi dibiarkan hidup.
- **Upload** file, gambar, atau foto langsung dari kamera.
- **Download** ke folder Downloads, termasuk lampiran `blob:` dan `data:`.
- **Notifikasi** saat Muse selesai menjawab di akun yang tidak sedang dilihat.
- **Pintasan akun** di ikon aplikasi (maksimal 4).
- **Menerima "Bagikan"** dari aplikasi lain.
- **Kunci aplikasi** dengan sidik jari, wajah, atau PIN HP.
- **Enter = baris baru** di kolom chat.
- **Material 3**, warna dinamis (Android 12+), dan mode gelap.

## Syarat

| | |
|---|---|
| Android | 10 (API 29) atau lebih baru |
| WebView | Android System WebView atau Chrome versi baru yang mendukung multi-profil |
| Internet | Diperlukan |

Kalau WebView di HP belum mendukung, aplikasi menampilkan pesan untuk memperbaruinya.

## Pasang aplikasi

1. Buka halaman **Releases** repo ini dan unduh file APK terbaru. Kalau belum ada rilis, [build sendiri](#build-dari-source).
2. Buka file APK di HP. Kalau diminta, izinkan pemasangan dari sumber tersebut.
3. Pasang seperti biasa.

Pasang APK hanya dari sumber yang Anda percaya, karena Anda akan login dengan akun pribadi di dalamnya.

## Cara pakai

| Aksi | Caranya |
|---|---|
| Tambah akun | Ketuk **Tambah akun**, isi nama, lalu login di halaman Muse |
| Pindah akun | Ketuk nama akun di bagian atas, pilih akun lain |
| Ubah nama | Di daftar akun, ketuk **⋮ → Ubah nama** |
| Hapus akun | Di daftar akun, ketuk **⋮ → Hapus** (sesi login ikut dihapus) |
| Kunci aplikasi | Ketuk ikon gembok di daftar akun |
| Buka akun dari layar utama | Tahan ikon aplikasi, pilih nama akun |
| Bagikan file | Bagikan ke **Ruang Akun**, buka akun, lalu ketuk tombol lampiran |
| Bagikan teks | Bagikan ke **Ruang Akun**; teks disalin, lalu tempel di kolom chat |

Kunci aplikasi aktif lagi setelah aplikasi ditinggalkan lebih dari 15 detik (2 menit saat memilih file). Selama kunci aktif, screenshot dan pratinjau di daftar aplikasi terakhir diblokir.

## Build dari source

```bash
git clone https://github.com/USERNAME/REPO.git
cd REPO
```

Ganti `USERNAME/REPO` dengan alamat repo ini.

### Android Studio (disarankan)

1. Pasang [Android Studio](https://developer.android.com/studio) versi Ladybug (2024.2) atau lebih baru.
2. **Open** folder proyek, tunggu Gradle Sync selesai.
3. Pasang Android SDK 35 kalau diminta.
4. Colok HP dengan USB debugging aktif, lalu klik **Run ▶**.

### Terminal

Butuh JDK 17 dan Android SDK 35. Buat `local.properties` berisi lokasi SDK, misalnya `sdk.dir=/home/NAMA/Android/Sdk` (atau set variabel `ANDROID_HOME`).

```bash
# macOS / Linux
bash gradlew assembleDebug
bash gradlew installDebug      # build lalu pasang ke HP yang tercolok

# Windows (PowerShell)
.\gradlew.bat assembleDebug
```

Hasil: `app/build/outputs/apk/debug/app-debug.apk`

### GitHub Actions

Workflow **Build APK** (`.github/workflows/build-apk.yml`) jalan setiap push ke `main`, atau manual dari tab **Actions**. Unduh hasilnya dari artifact `apk`. Tanpa Secrets keystore, yang dibangun adalah APK debug.

## Tanda tangan APK rilis

Android hanya mengizinkan update menimpa aplikasi lama kalau tanda tangannya sama. Pakai satu keystore tetap untuk semua rilis.

1. Buat keystore (sekali saja):

   ```bash
   keytool -genkeypair -v -keystore app.keystore -alias ruang \
     -keyalg RSA -keysize 2048 -validity 10000
   ```

2. Untuk GitHub Actions, ubah ke base64:

   ```bash
   # Linux
   base64 -w0 app.keystore
   # macOS
   base64 -i app.keystore
   ```

   ```powershell
   # Windows PowerShell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\app.keystore"))
   ```

3. Isi di **Settings → Secrets and variables → Actions**:

   | Secret | Isi |
   |---|---|
   | `KEYSTORE_BASE64` | Hasil base64 |
   | `KEYSTORE_PASSWORD` | Password keystore |
   | `KEY_ALIAS` | `ruang` |
   | `KEY_PASSWORD` | Password key |

4. Untuk build rilis di laptop, set variabel `KEYSTORE_FILE` (path lengkap), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, dan `KEY_PASSWORD`, lalu jalankan `assembleRelease`. Tanpa variabel tersebut, APK rilis tidak ditandatangani dan tidak bisa dipasang.

**Jangan commit keystore atau password.** Simpan cadangannya di tempat aman; kalau hilang, pengguna harus uninstall untuk memasang versi baru.

## Struktur proyek

```
app/src/main/
├── AndroidManifest.xml
├── java/com/ruangakun/app/
│   ├── MainActivity.kt       # state aplikasi, intent, upload, kunci
│   ├── Notifications.kt      # notifikasi "selesai menjawab"
│   ├── data/AccountStore.kt  # daftar akun dan pengaturan
│   ├── ui/AppRoot.kt         # seluruh tampilan Compose
│   └── web/
│       ├── SessionManager.kt # WebView per akun, navigasi, bridge
│       ├── WebScripts.kt     # JavaScript yang disuntikkan ke muse.ai
│       └── Downloads.kt      # simpan file ke Downloads
└── res/                      # ikon, tema, string, FileProvider
```

## Cara kerja

- **Pemisahan akun.** Tiap akun punya ID unik yang dipakai sebagai nama profil di API Multi-Profile `androidx.webkit`. Semua berjalan dalam satu proses.
- **Sesi hidup.** `SessionManager` menyimpan hingga `MAX_LIVE` (5) WebView. Yang paling lama tidak dipakai ditutup, dengan mendahulukan yang tidak sedang menjawab. Login tetap tersimpan di profilnya.
- **Komunikasi web ke native.** Memakai `addWebMessageListener` yang dibatasi ke `muse.ai` dan subdomainnya, hanya dari frame utama. Pesannya JSON dengan `type`: `busy`, `done`, `file`, atau `error`.
- **Deteksi jawaban selesai.** Script mengecek tombol Stop tiap detik. Jawaban dianggap selesai kalau tombol yang tadinya ada hilang dalam dua pengecekan.
- **Hapus akun.** Data profil dibersihkan. Kalau profil masih dipakai proses, penghapusannya diselesaikan saat aplikasi dibuka lagi.
- **Link.** Link luar yang diketuk dibuka di browser. Redirect `https` (alur login) tetap di dalam aplikasi.

## Panduan pengembangan

**Teknologi:** Kotlin 2.0.21, Android Gradle Plugin 8.7.3, Gradle 8.11.1, Compose BOM 2024.12.01, `androidx.webkit` 1.12.1, `androidx.biometric` 1.1.0. `minSdk` 29, `targetSdk` 35.

| Ingin mengubah | Lokasi |
|---|---|
| Alamat awal | `HOME_URL` di `SessionManager.kt` |
| Jumlah sesi hidup | `MAX_LIVE` di `SessionManager.kt` |
| Domain yang tetap di dalam aplikasi | `IN_APP_DOMAINS` di `SessionManager.kt` |
| Domain yang boleh memakai bridge | `BRIDGE_ORIGINS` di `SessionManager.kt` |
| Deteksi tombol Stop, Enter, download | `WebScripts.kt` |
| Batas ukuran download `blob:` | `MAX` di `WebScripts.kt` |
| Jeda kunci otomatis | `LOCK_AFTER_MS` di `MainActivity.kt` |
| Nama aplikasi | `res/values/strings.xml`, dan teks judul di `AppRoot.kt` serta `MainActivity.kt` |
| Versi | `versionCode` dan `versionName` di `app/build.gradle.kts` |

Kalau membuat fork yang disebarkan sendiri, ganti juga `applicationId`.

**Debug halaman web:** tambahkan `WebView.setWebContentsDebuggingEnabled(true)` pada build debug, lalu buka `chrome://inspect` di Chrome laptop. Jangan aktifkan di build rilis.

**Ide pengembangan:** foreground service agar notifikasi lebih andal, cuplikan jawaban di notifikasi, urutkan akun, warna atau foto per akun, pindahkan teks ke `strings.xml` untuk multi-bahasa, dan tes otomatis (belum ada).

## Privasi dan keamanan

- Kode aplikasi tidak punya server sendiri, analitik, atau iklan. Halaman web yang dimuat tetap tunduk pada kebijakan privasi penyedianya.
- Cookie dan data login disimpan WebView di penyimpanan privat aplikasi.
- Backup Android dimatikan (`allowBackup="false"`).
- Bridge JavaScript hanya tersedia untuk origin muse.ai. Jangan longgarkan tanpa alasan kuat.
- Kunci aplikasi membatasi akses lewat layar, bukan enkripsi tambahan.

Menemukan celah keamanan? Laporkan secara privat ke pemilik repo, jangan di issue publik.

## Batasan

- Notifikasi hanya jalan selama Android belum mematikan aplikasi di latar belakang.
- Notifikasi, deteksi selesai, dan Enter = baris baru bergantung pada struktur halaman muse.ai. Bisa rusak kalau halamannya berubah.
- Perubahan alur login di muse.ai bisa membuat sesi keluar atau login gagal.
- Download `blob:`/`data:` lewat script dibatasi 40 MB.
- Makin banyak sesi hidup, makin besar pemakaian RAM.

## Pemecahan masalah

| Masalah | Solusi |
|---|---|
| "WebView belum mendukung banyak profil" | Perbarui Android System WebView dan Chrome |
| Update gagal dipasang | Tanda tangan APK berbeda; uninstall dulu (sesi login hilang) |
| Notifikasi tidak muncul | Cek izin notifikasi dan matikan pembatasan baterai untuk aplikasi ini |
| Gradle Sync gagal | Pastikan JDK 17 atau lebih baru, SDK 35, dan internet aktif |
| `SDK location not found` | Buat `local.properties` atau set `ANDROID_HOME` |

## Berkontribusi

1. Fork repo, buat branch dari `main`.
2. Lakukan perubahan, pastikan `assembleDebug` sukses.
3. Uji di HP:
   - Login dua akun, tutup paksa aplikasi, keduanya tetap login dan tidak tertukar
   - Hapus satu akun, akun lain tidak terpengaruh
   - Upload file dan foto kamera, download lampiran
   - Notifikasi saat pindah akun ketika jawaban masih berjalan
   - Kunci aplikasi, keyboard tidak menutupi kolom chat, tombol kembali
4. Buka pull request, jelaskan perubahan serta HP dan versi Android yang dipakai menguji.

Untuk melapor bug, sertakan model HP, versi Android, versi WebView, dan langkah mengulang masalahnya. Jangan sertakan cookie, token, atau data pribadi.

## Lisensi

[MIT](LICENSE)
