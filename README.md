# Jejak — pencatat olahraga ala Strava (Android)

Rekam lari, jalan, dan sepeda dengan GPS, lihat statistiknya, lalu bagikan hasilnya
sebagai gambar overlay (rute + jarak + pace + waktu) di atas foto atau sebagai
stiker transparan untuk Instagram Story. Semua data tersimpan di HP (offline-first).

## Fitur MVP
- Rekam GPS di foreground service: tetap jalan walau layar mati, notifikasi live.
- Filter GPS (akurasi buruk, lompatan tak wajar), jeda manual & jeda otomatis.
- Statistik: jarak, waktu bergerak, pace/kecepatan rata-rata & terbaik, elevasi naik,
  kalori, split per km, grafik kecepatan & elevasi.
- Peta vektor gratis (MapLibre + OpenFreeMap), mode gelap otomatis.
- Editor share 1080×1920: 3 gaya (Minimal, Bold, Kartu), 3 warna,
  latar transparan / polos / foto galeri / kamera.
  Bagikan ke aplikasi apa pun, simpan ke galeri, atau langsung ke Instagram Story.
- Ekspor GPX (bisa diimpor ke Strava, Garmin, Komoot).
- Splash + intro animasi (rute tergambar, wordmark "jejak." tertulis), sapaan beranimasi,
  dan pengaturan awal 3 langkah saat pertama install (sambutan, profil, izin).

## Desain
- Warna utama emerald `#059669`, tinta `#0E1A16` untuk tombol & pil statistik,
  latar kertas `#F5F7F2`. Pendamping: amber (kalori, streak), biru kabut (waktu),
  coral (tombol selesai).
- Font: Poppins (UI & angka), Raleway (judul), Kaushan Script (wordmark "jejak.", sapaan,
  judul aktivitas; bergradasi emerald→biru), Caveat (catatan tulisan tangan, mis. "tercepat!").
  Dibundel di `res/font/`, lisensi SIL OFL. Komponen: `ScriptText`, `Wordmark`, `HandNote`
  di `ui/components/BrandText.kt`.
- Motif garis kontur topografi (`ui/components/Topo.kt`) di kartu beranda dan latar share.
- Komponen bersama ada di `ui/components/` (PillTabs, InkButton, StatPill, StatTile, dll).

## Referensi pembanding
| Aplikasi | Yang ditiru |
|---|---|
| Strava | Alur rekam → ringkasan → share, stiker overlay transparan, split per km |
| Nike Run Club | Angka besar saat merekam, tombol tahan-untuk-selesai |
| Relive / Strava share | Template share bervariasi, rasio 9:16 Story |
| Garmin Connect / Komoot | Grafik kecepatan & elevasi, jeda otomatis |
| OpenTracks (open source) | Pola foreground service GPS, filter akurasi, ekspor GPX |
| FitoTrack (open source) | Struktur data latihan, estimasi kalori |

## Stack & alasannya
| Bagian | Pilihan | Kenapa |
|---|---|---|
| Bahasa/UI | Kotlin + Jetpack Compose + Material 3 | Native: paling ringan & cepat, UI modern |
| GPS | Fused Location Provider + Foreground Service (`location`) | Andal di background, hemat baterai |
| Data | Room (SQLite) + DataStore | Offline, cepat, tanpa server |
| Peta | MapLibre + OpenFreeMap | Gratis, tanpa API key |
| Gambar share | `android.graphics.Canvas` | Hasil piksel-presisi 1080×1920 di semua HP |
| DI | Container manual | Tanpa code-gen, startup lebih cepat |

## Struktur kode (`app/src/main/java/com/mecut/track`)
- `domain/` — rumus murni: jarak haversine, statistik, split, format angka.
- `tracking/` — `TrackingSession` (logika rekam, bisa di-unit-test),
  `TrackingService` (GPS + notifikasi), `TrackingManager` (penghubung ke UI).
- `data/` — database Room dan pengaturan.
- `ui/` — layar Rekam, Riwayat, Detail, Share, Pengaturan.
- `ui/share/ShareRenderer.kt` — pembuat gambar overlay.

## Menjalankan
Butuh JDK 17+ (dipakai: Temurin 21 via scoop) dan Android SDK 36.

```powershell
$env:JAVA_HOME = "$env:USERPROFILE\scoop\apps\temurin21-jdk\current"
.\gradlew testDebugUnitTest      # unit test logika
.\gradlew installDebug           # pasang ke emulator/HP yang terhubung
```

Laptop 16 GB: jangan build sambil emulator baru booting. `gradle.properties`
sudah dibatasi (heap 1,5 GB, 2 worker, Kotlin in-process). Jalankan emulator dengan
AVD ringan `Lite_API33` (720×1600, RAM 2 GB, data 2 GB). Selalu cold boot (`-no-snapshot`):
memulihkan snapshot di laptop ini sering macet di layar hitam. Jalankan `adb shell sync`
sebelum mematikan emulator supaya data aplikasi tidak hilang.

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd Lite_API33 -no-boot-anim -no-snapshot -no-audio
```

### Simulasi lari di emulator
Tekan MULAI di aplikasi, lalu:

```powershell
powershell -File tools\simulate_route.ps1            # ~1,1 km keliling Monas, ~4:10 /km
powershell -File tools\simulate_route.ps1 -Laps 3 -SpeedMps 3
```

## Build rilis
```powershell
.\gradlew assembleRelease   # hasil di appuild\outputspk
elease```
- `app-arm64-v8a-release.apk` (~15 MB): untuk hampir semua HP Android sekarang.
- `app-armeabi-v7a-release.apk`: HP lama 32-bit. `app-x86_64-release.apk`: emulator.
- `app-universal-release.apk` (~50 MB): jalan di semua perangkat, kalau ragu.

Ditandatangani dengan `keystore/jejak-release.jks`; sandinya ada di `keystore.properties`.
Keduanya tidak masuk git. **Simpan cadangannya** (mis. di password manager / drive pribadi):
tanpa kunci yang sama, update tidak bisa dipasang di atas versi lama dan pengguna harus
uninstall dulu (datanya hilang). Untuk update, naikkan `versionCode` di `app/build.gradle.kts`.

## Instagram Story langsung
Tombol "Story IG" memakai intent resmi Instagram yang mensyaratkan Facebook App ID.
Isi `FB_APP_ID` di `app/build.gradle.kts` setelah membuat app di developers.facebook.com.
Tanpa itu, pakai tombol Bagikan atau Simpan lalu tambahkan dari galeri sebagai stiker
(PNG transparan tetap transparan).

## Langkah berikutnya (di luar MVP)
- Akun & sinkron cloud (mis. Supabase), feed teman, kudos.
- Audio cue per km, segmen/rekor pribadi, integrasi Health Connect.
- Baseline Profile & ABI split untuk APK rilis yang lebih kecil.
