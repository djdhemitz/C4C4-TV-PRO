# C4C4-TV Pro — Free Unlimited IPTV Player

**C4C4-TV Pro** adalah aplikasi pemutar IPTV modern berbasis **Kotlin, Jetpack Compose, Room SQLite, dan Jetpack Media3 (ExoPlayer)** dengan antarmuka gelap minimalis ala **TiviMate**. Dirancang agar ringan, responsif, dan stabil di **HP Android, Tablet, Set-Top Box (STB), Android TV, dan Google TV**.

---

## 1. Fitur Utama

| Kategori | Kemampuan |
| --- | --- |
| **Playlist Unlimited** | Tambah, simpan, aktif/nonaktifkan, perbarui, dan hapus playlist tanpa batas jumlah. |
| **Protokol Playlist** | **M3U / M3U8 URL**, **File M3U Lokal (SAF)**, **Xtream Codes API** (`player_api.php`), dan **Stalker / Ministra Portal (MAC Address)**. |
| **Format Video & Stream** | **HLS (`.m3u8`, `.m3u`)**, **MPEG-DASH (`.mpd`)**, **MPEG-TS (`.ts`)**, **RTSP (`rtsp://`)**, **SmoothStreaming (`.ism`)**, **MP4 / MKV**, lengkap dengan header kustom (`User-Agent`, `Referer`) dan DRM `#KODIPROP` (**ClearKey** & **Widevine**). |
| **Integrasi EPG** | Parser **XMLTV** streaming hemat RAM (mendukung `.xml` dan kompresi `.xml.gz`), auto-deteksi `url-tvg` dari M3U dan `xmltv.php` dari Xtream, lengkap dengan Grid Timeline horizontal ala TiviMate & pengaturan Offset Waktu (`-12j` s/d `+12j`). |
| **Dukungan Catch-Up TV** | Putar ulang acara lampau langsung dari Panduan EPG atau tab **Catch-Up** untuk skema **Xtream Codes (`timeshift`)**, **Flussonic**, **`catchup-source` template (`append`/`default`)**, dan **`shift` (`?utc=...`)** dengan seekbar maju/mundur & tombol cepat kembali ke **LIVE**. |
| **Antarmuka Adaptif** | Layout 3-panel ala TiviMate (Kategori • Daftar Saluran + Progress EPG • Live PiP Preview + Info EPG) untuk **Android TV / STB / Landscape**, dan layout ringkas ergonomi sentuh untuk **HP Portrait**. |
| **Optimasi Performa STB** | Profil Buffer jaringan (`Low Latency`, `Balanced`, `High Stability`), pemilihan Decoder (`Auto`, `Hardware`, `Software`), pemilihan trek Audio & Subtitle/CC, dan kontrol penuh **D-Pad Remote**. |

---

## 2. Arsitektur Proyek

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Entry point edge-to-edge & mode layar penuh imersif
├── data/
│   ├── local/
│   │   ├── Entities.kt              # Room entities: Playlist, Channel, EpgSource, EpgProgram
│   │   ├── Daos.kt                  # Query reaktif Flow & batch insert cepat
│   │   └── C4C4Database.kt          # SQLite database lokal (tanpa login wajib)
│   ├── prefs/
│   │   └── PlayerSettingsRepository.kt # DataStore pengaturan player & EPG offset
│   ├── remote/
│   │   ├── M3uParser.kt             # Streaming M3U/M3U8 parser + KODIPROP & EXTVLCOPT
│   │   ├── XtreamCodesClient.kt     # Klien Xtream Codes API & auto-XMLTV
│   │   ├── StalkerPortalClient.kt   # Handshake MAC Stalker/Ministra & create_link
│   │   ├── XmltvEpgParser.kt        # Streaming XmlPullParser (.xml & .xml.gz)
│   │   └── CatchUpUrlBuilder.kt     # Generator URL arsip Catch-Up / Timeshift
│   └── IptvRepository.kt            # Orkestrasi sinkronisasi playlist, EPG, & favorit
├── player/
│   └── IptvPlayerController.kt      # Media3 ExoPlayer multi-format, DRM & telemetri
└── ui/
    ├── theme/                       # Palet Dark Obsidian & tipografi Space Grotesk / Plus Jakarta / JetBrains Mono
    ├── components/TvUiComponents.kt # TV Focus Ring D-Pad, LiveVideoSurface, Logo & Badges
    ├── screens/
    │   ├── LiveTvScreen.kt          # TiviMate 3-Pane (TV/STB) & Portrait (HP)
    │   ├── FullscreenPlayerOverlay.kt # OSD Layar Penuh, Drawer Saluran & D-Pad Zap
    │   ├── EpgGuideScreen.kt        # Grid Timeline EPG Horizontal & Detail Acara
    │   ├── CatchUpScreen.kt         # Hub Arsip Catch-Up TV
    │   ├── PlaylistsScreen.kt       # Manajemen Playlist Unlimited & Modal 4-Protokol
    │   └── SettingsScreen.kt        # Konfigurasi Buffer, Decoder, EPG & Diagnostik
    ├── MainViewModel.kt             # StateFlow MVVM reaktif
    └── C4C4TvApp.kt                 # Navigasi adaptif (NavigationRail / NavigationBar)
```

---

## 3. Panduan Build di GitHub (CI/CD Otomatis)

Repositori ini sudah dilengkapi workflow **`.github/workflows/android-build.yml`** sehingga siap langsung di-build di GitHub Actions.

### A. Build Otomatis Debug APK (Tanpa Setup Tambahan)
1. Push seluruh kode proyek ini ke repositori GitHub Anda (`branch: main` atau `master`).
2. Buka tab **Actions** di GitHub -> pilih workflow **Build C4C4-TV Pro APK**.
3. Setelah proses selesai, unduh file APK dari bagian **Artifacts -> `C4C4-TV-Pro-debug-apk`**.

### B. Build Signed Release APK via GitHub Secrets (Opsional untuk Produksi)
1. Buat keystore release secara lokal:
   ```bash
   keytool -genkey -v -keystore my-upload-key.jks \
     -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
2. Konversi keystore ke Base64:
   ```bash
   base64 -w 0 my-upload-key.jks
   ```
3. Tambahkan **Repository Secrets** di GitHub (*Settings -> Secrets and variables -> Actions*):
   - `RELEASE_KEYSTORE_BASE64`: hasil encode Base64 keystore Anda
   - `STORE_PASSWORD`: password keystore
   - `KEY_PASSWORD`: password key alias `upload`
4. Push tag versi (misal `git tag v1.0.0 && git push origin v1.0.0`) untuk mempublikasikan Release APK secara otomatis di halaman **GitHub Releases**.

### C. Build Lokal dengan Gradle
Pastikan **JDK 17** dan **Android SDK (API 36)** telah terpasang:
```bash
# Jalankan unit test parser & catch-up
gradle :app:testDebugUnitTest

# Build Debug APK
gradle :app:assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

---

## 4. Panduan Instalasi di Berbagai Perangkat

### A. HP / Tablet Android (Android 7.0+ / API 24+)
1. Unduh file `app-debug.apk` atau `app-release.apk`.
2. Buka file APK melalui File Manager dan izinkan **Instal aplikasi dari sumber tidak dikenal** jika diminta.
3. Buka **C4C4-TV Pro** dari layar beranda.

### B. STB Android (HG680P, B860H, Mi Box, X96, dll.), Android TV & Google TV
Aplikasi sudah dilengkapi deklarasi `LEANBACK_LAUNCHER` dan banner widescreen sehingga langsung muncul di launcher utama TV:
1. Salin APK ke flashdisk USB, atau kirim via aplikasi **Send Files to TV**, atau instal via **ADB**:
   ```bash
   adb connect <IP_STB_ATAU_TV>:5555
   adb install -r app-debug.apk
   ```
2. Buka **C4C4-TV Pro** dari baris aplikasi Android TV / Google TV Anda.

---

## 5. Konfigurasi Playlist, EPG & Catch-Up

### Menambahkan Playlist
Buka menu **Playlist -> Tambah**, lalu pilih salah satu metode:
1. **M3U / M3U8 URL**: Masukkan tautan `.m3u` / `.m3u8`. Jika file M3U memiliki tag `#EXTM3U url-tvg="..."`, sumber EPG akan otomatis didaftarkan.
2. **File Lokal**: Pilih file `.m3u` / `.m3u8` dari penyimpanan perangkat menggunakan Android File Picker (tanpa izin penyimpanan luas).
3. **Xtream Codes API**: Masukkan `Server URL` (contoh `http://server.com:8080`), `Username`, `Password`, dan pilih format output `.ts` atau `.m3u8`. URL EPG `xmltv.php` akan dikonfigurasi otomatis.
4. **Stalker Portal (MAC)**: Masukkan URL portal (contoh `http://portal.com:8080/c/`) dan alamat MAC (contoh `00:1A:79:XX:XX:XX`).

### Konfigurasi EPG & Catch-Up
- Buka tab **EPG** -> ketuk **Sync** untuk mengunduh jadwal dari sumber XMLTV (`.xml` atau `.xml.gz`).
- Jika jam jadwal bergeser, atur **Offset Waktu EPG** di menu **Pengaturan**.
- Saluran yang mendukung arsip ditandai dengan ikon jam hijau (**↺**). Ketuk acara yang sudah lewat di **Panduan EPG** atau buka tab **Catch-Up** untuk memutar ulang siaran dengan kontrol seekbar.

### Kontrol Remote Control (STB / Android TV)
- **OK / Enter**: Putar saluran, ketuk lagi untuk masuk **Layar Penuh**, atau tampilkan/sembunyikan OSD.
- **Atas / Bawah (CH+ / CH-)**: Ganti saluran cepat (Zapping) saat mode layar penuh.
- **Kiri**: Buka daftar saluran slide-over (Live TV) atau mundur 15 detik (Catch-Up).
- **Kanan**: Maju 15 detik (Catch-Up).
- **Back**: Tutup panel overlay atau keluar dari layar penuh.

### Tips Optimasi STB RAM 1GB–2GB
- Gunakan profil buffer **Stabil (STB / Jaringan Lemah)** di **Pengaturan** jika koneksi Wi-Fi tidak stabil.
- Jika layar hitam tetapi suara keluar pada stream tertentu, ubah **Mode Video Decoder** ke **Software** atau **Otomatis**.
- Bersihkan cache EPG secara berkala melalui tombol **Bersihkan Cache Database EPG** jika menggunakan file XMLTV sangat besar.
