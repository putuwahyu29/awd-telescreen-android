<div align="center">
  <img src="branding/telescreen-logo.svg" width="112" alt="Logo TeleScreen">

  <h1>TeleScreen</h1>

  <p>
    <strong>Pemutar streaming video bergaya YouTube untuk video di chat dan channel Telegram Anda sendiri.</strong><br>
    Satu APK untuk <strong>Android TV</strong> dan <strong>HP Android</strong>.
  </p>

  <p>
    <a href="https://github.com/putuwahyu29/awd-telescreen-android/actions/workflows/android-ci.yml"><img src="https://github.com/putuwahyu29/awd-telescreen-android/actions/workflows/android-ci.yml/badge.svg" alt="Android CI"></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-yellow.svg?style=flat-square" alt="Lisensi MIT"></a>
    <img src="https://img.shields.io/badge/Version-1.0.0-0ea5e9?style=flat-square" alt="Versi 1.0.0">
    <img src="https://img.shields.io/badge/API-26%2B-3ddc84?style=flat-square&logo=android&logoColor=white" alt="Android API 26+">
    <img src="https://img.shields.io/badge/Kotlin-2.2.10-7f52ff?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.2.10">
    <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285f4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
  </p>

  <p>
    <a href="README.md">English</a> · <strong>Bahasa Indonesia</strong>
  </p>
</div>

---

**TeleScreen** mengubah channel, grup, dan chat Telegram Anda sendiri menjadi pustaka video ala YouTube yang langsung bisa di-streaming — tanpa menunggu unduhan selesai. Pilih sumbernya terlebih dahulu, lalu jelajahi video dari sumber tersebut lengkap dengan pencarian, lanjutkan menonton, tonton nanti, favorit, riwayat, dan antrean putar Berikutnya.

Satu APK universal (`com.awd.telescreen`) mendukung **Android TV**, **tablet**, dan **HP Android** (ARM 64-bit dan 32-bit) dengan **Android 8.0 (API 26)** ke atas.

> [!IMPORTANT]
> TeleScreen adalah **aplikasi pihak ketiga tidak resmi** dan **tidak berafiliasi dengan Telegram**. Aplikasi ini memakai akun Telegram serta `api_id`/`api_hash` milik Anda sendiri. Tidak ada kredensial yang dibundel, dan tidak ada rekomendasi server, jumlah views, maupun likes karena Telegram tidak menyediakan data tersebut ke aplikasi ini.

## Tangkapan Layar

<table align="center">
  <tr>
    <td align="center"><img src="docs/screenshots/home.webp" width="190" alt="Beranda dengan filter sumber"><br><sub>Beranda &amp; Filter Sumber</sub></td>
    <td align="center"><img src="docs/screenshots/library.webp" width="190" alt="Pustaka berisi favorit, tonton nanti, dan riwayat"><br><sub>Pustaka</sub></td>
    <td align="center"><img src="docs/screenshots/downloads.webp" width="190" alt="Manajer unduhan offline"><br><sub>Unduhan &amp; Offline</sub></td>
    <td align="center"><img src="docs/screenshots/settings.webp" width="190" alt="Pengaturan bahasa, tema, pemutaran, dan cache"><br><sub>Pengaturan &amp; Cache</sub></td>
  </tr>
</table>

<sub>Nama chat dan avatar pada tangkapan layar beranda sengaja diburamkan demi privasi.</sub>

## Fitur

### Pengalaman Inti
- **Beranda berbasis sumber** — filter berdasarkan *Channel*, *Grup*, *Chat*, atau *Favorit*, pilih satu sumber, dan hanya video dari sumber itu yang ditampilkan. Video dari semua chat tidak dicampur secara bawaan.
- **Login fleksibel** — kode QR (paling praktis di Android TV) atau nomor HP + kode verifikasi + kata sandi verifikasi dua langkah (2FA).
- **Kredensial milik sendiri** — memakai `api_id` / `api_hash` milik pengguna yang disimpan lokal di perangkat (`api_hash` dienkripsi AES-GCM via Android Keystore).
- **Streaming offset instan** — streaming langsung lewat TDLib sehingga pemutaran dimulai sebelum unduhan selesai; seek jauh mengarahkan ulang jendela unduhan, lengkap dengan indikator buffering dan persentase terunduh.
- **Pencarian global & dalam chat** — cari video di semua chat atau dalam satu sumber, lengkap dengan pengurutan dan filter (hanya streaming, resolusi minimum, belum ditonton).

### Pemutar Video
- **Antrean & autoplay** — putar otomatis ke video berikutnya dengan tombol sebelumnya/berikutnya serta dukungan tombol media remote.
- **Kontrol pemutaran lengkap** — seek ±10 detik, kecepatan putar, pilihan trek audio/subtitle (diingat per video), subtitle eksternal `.srt`, rasio aspek fit/zoom/stretch, dan timer tidur (15 / 30 / 45 / 60 menit / akhir video).
- **Kenyamanan di HP** — picture-in-picture (PiP), kunci layar sentuh, gesture kecerahan/volume, ketuk dua kali untuk seek, dan layar penuh landscape.
- **Peringatan penyimpanan** — memberi tahu jika ruang penyimpanan menipis sebelum memutar atau mengunduh video besar.

### Pustaka & Media Lain
- **Koleksi terpisah** — Favorit video, Tonton nanti, Riwayat tontonan, Lanjutkan menonton (posisi tersimpan, otomatis ditandai ditonton setelah >90%), dan Favorit chat.
- **Chat tersembunyi berkunci PIN** — chat yang disembunyikan dikecualikan dari beranda, pencarian, pustaka, dan lanjutkan menonton sampai dibuka dengan PIN aplikasi.
- **Foto & audio** — penampil foto fullscreen dengan zoom dan pemutar audio sederhana.
- **Aksi cepat** — simpan/teruskan ke Pesan Tersimpan, salin tautan pesan, dan buka file terunduh penuh di pemutar eksternal.

### Unduhan, Jaringan & Akun
- **Manajer unduhan offline** — pantau progres, batalkan, unduh ulang, dan hapus video offline.
- **Batas cache otomatis** — atur batas ukuran cache dengan pembersihan otomatis maupun pembersihan manual.
- **Dukungan proxy** — tambah, aktifkan/nonaktifkan, dan hapus proxy MTProto serta SOCKS5.
- **Info akun** — ringkasan profil, daftar sesi aktif Telegram, dan statistik tontonan sederhana.

### Tampilan Adaptif & Personalisasi
- **Satu APK, semua layar** — rail lebar, margin overscan, dan fokus D-pad di Android TV; navigasi bawah & feed 1 kolom di HP portrait; rail ringkas & grid multi-kolom di tablet maupun landscape.
- **Tema & bahasa** — tema gelap / terang / sistem di HP (TV selalu gelap sinematik), ukuran poster dapat diatur, mode hemat data, serta bahasa **Bahasa Indonesia / English**.

## Perbandingan Fitur

Berdasarkan fitur yang terdokumentasi publik untuk TeleTV (`glongzh`), TGTV/TelegramVideoTV (`aravindbuilds`), Tellygram (`bling0390`), dan TMPlayer (`dracu-lah`) per Desember 2026. (`✓` = ada, `—` = tidak ada/tidak terdokumentasi, `sebagian` = terbatas.)

| Fitur | TeleScreen | TeleTV | TGTV | Tellygram | TMPlayer |
|---|:---:|:---:|:---:|:---:|:---:|
| TV + HP satu APK | ✓ | TV | TV | TV | ✓ |
| Login QR | ✓ | ✓ | ✓ | ✓ | ✓ |
| Login nomor HP + 2FA | ✓ | sebagian | ✓ | sebagian | ✓ |
| `api_id`/`api_hash` milik pengguna | ✓ | ✓ | sebagian | — | sebagian |
| Streaming seek offset | ✓ | ✓ | ✓ | ✓ | ✓ |
| Lanjutkan menonton | ✓ | ✓ | ✓ | ✓ | ✓ |
| Antrean + autoplay berikutnya | ✓ | — | — | — | sebagian |
| Foto fullscreen | ✓ | ✓ | — | ✓ | sebagian |
| Pemutar audio | ✓ | — | — | — | sebagian |
| Favorit video + watchlist + riwayat | ✓ | sebagian | — | sebagian | sebagian |
| Chat tersembunyi + PIN | ✓ | — | — | — | — |
| Urut & filter video | ✓ | — | — | sebagian | sebagian |
| Pencarian global + dalam chat | ✓ | sebagian | — | sebagian | ✓ |
| Unduhan offline + manajer | ✓ | — | — | — | sebagian |
| Batas cache otomatis | ✓ | — | — | — | sebagian |
| Subtitle eksternal `.srt` | ✓ | — | — | — | — |
| Pilihan trek + ingat pilihan | ✓ | sebagian | — | sebagian | ✓ |
| Timer tidur | ✓ | — | — | — | — |
| PiP + gesture + kunci layar (HP) | ✓ | — | — | — | sebagian |
| Proxy MTProto / SOCKS5 | ✓ | — | — | — | — |
| Sesi aktif + statistik tontonan | ✓ | — | — | — | — |
| Tema terang/gelap + ukuran poster | ✓ | — | — | sebagian | ✓ |
| Mode hemat data (kualitas alternatif) | ✓ | — | — | — | — |
| Bahasa Indonesia & English | ✓ | — | — | — | sebagian |

## Syarat

- **OS:** Android 8.0 (API 26) atau lebih baru (batas minimum TDLib).
- **Arsitektur:** `arm64-v8a` atau `armeabi-v7a` (HP, tablet, dan Android TV box).
- **Ukuran APK:** ~48,2 MB (46,0 MiB), sebagian besar pustaka native TDLib.
- **Akun:** akun Telegram aktif beserta `api_id` dan `api_hash` gratis milik Anda sendiri.

## Instalasi

Unduh `TeleScreen-v1.0.0.apk` dari [Rilis GitHub](https://github.com/putuwahyu29/awd-telescreen-android/releases/latest) (lengkap dengan file checksum `.sha256` bila ingin memverifikasi integritas file).

### HP / Tablet Android
1. Buka file APK yang sudah diunduh.
2. Izinkan *Instal aplikasi tidak dikenal* untuk browser atau file manager bila diminta.
3. Ketuk **Instal**.

### Android TV
Pilih salah satu cara berikut:
- **Flashdisk USB:** salin APK ke flashdisk, buka melalui file manager TV, izinkan sumber tidak dikenal, lalu instal.
- **Aplikasi transfer:** gunakan *Send files to TV* atau *Downloader*.
- **ADB:**
  ```bash
  adb connect <ip-tv>:5555
  adb install TeleScreen-v1.0.0.apk
  ```

Setelah terinstal, TeleScreen muncul di baris aplikasi Android TV (leanback) dengan banner sendiri serta di laci aplikasi HP.

> [!NOTE]
> Karena APK didistribusikan langsung lewat GitHub (bukan Google Play), Android mungkin meminta izin sumber tidak dikenal dan Play Protect dapat menampilkan peringatan. Hal ini normal untuk instalasi di luar Play Store.

## Mulai Cepat

### 1. Buat `api_id` dan `api_hash` Telegram (sekali saja)
1. Buka [my.telegram.org](https://my.telegram.org) di browser.
2. Masuk menggunakan nomor HP Telegram Anda (kode dikirim ke aplikasi Telegram).
3. Pilih **API development tools**.
4. Isi *App title* (mis. `TeleScreen`) dan *Short name* (mis. `telescreen`), pilih platform, lalu buat aplikasi.
5. Simpan **App api_id** (angka) dan **App api_hash** (32 karakter). Jangan pernah bagikan `api_hash` Anda.

### 2. Masuk & tonton
1. Buka TeleScreen, masukkan `api_id` dan `api_hash`, lalu ketuk **Simpan & lanjut**.
2. Masuk ke Telegram lewat salah satu metode:
   - **Kode QR (paling mudah di TV):** di HP buka *Telegram → Pengaturan → Perangkat → Hubungkan Perangkat Desktop*, lalu pindai QR di layar TV.
   - **Nomor HP:** masukkan nomor format internasional (mis. `+6281234567890`), kode verifikasi, dan kata sandi 2FA bila aktif.
3. Di **Beranda**, filter *Channel / Grup / Chat / Favorit*, pilih satu sumber, lalu pilih video untuk mulai streaming.

## Keamanan & Privasi

- **Kredensial lokal:** `api_id`, `api_hash`, dan sesi TDLib hanya tersimpan di perangkat Anda dan hanya berkomunikasi langsung dengan Telegram (atau proxy pilihan Anda).
- **Penyimpanan terenkripsi:** `api_hash` dienkripsi AES-GCM memakai Android Keystore, serta `awd_telescreen_prefs.xml` dan `tdlib/` dikecualikan dari backup cloud Android dan transfer perangkat.
- **Tanpa pelacakan:** tidak ada analytics, iklan, maupun telemetri pihak ketiga, dan `usesCleartextTraffic="false"`.
- **Chat tersembunyi:** disembunyikan dari daftar, pencarian, pustaka, dan lanjutkan menonton hingga dibuka dengan PIN aplikasi. *(Catatan: PIN aplikasi saat ini menggunakan SHA-256 satu kali dengan salt statis dan ditujukan sebagai pengaman privasi ringan, bukan proteksi kriptografi tingkat tinggi.)*

Lihat [SECURITY.md](SECURITY.md) untuk melaporkan kerentanan keamanan secara privat.

## Keterbatasan yang Jujur

- **Format video & codec:** pemutaran bergantung pada decoder perangkat. Beberapa codec (mis. profil HEVC 10-bit tertentu, AV1 di perangkat lama, audio DTS) bisa gagal diputar — unduh penuh lalu coba buka di pemutar eksternal.
- **Video tanpa `supports_streaming`:** dokumen video besar biasanya menaruh metadata (`moov` atom) di akhir file sehingga buffering awal dan seek terasa lebih lambat.
- **Cache penyimpanan:** video yang diputar/diunduh tersimpan di perangkat hingga batas cache membersihkan otomatis atau dibersihkan manual (*Pengaturan → Cache*).
- **Satu jendela unduhan:** TDLib hanya mengunduh satu rentang kontigu per file; seek jauh berulang kali di koneksi lambat membutuhkan waktu untuk memindahkan jendela unduhan.
- **Chat terproteksi:** konten yang dilindungi Telegram dapat menolak diteruskan ke Pesan Tersimpan atau tidak menyediakan tautan pesan.
- **Login pertama** membutuhkan koneksi internet (dan aplikasi Telegram di HP untuk login QR).

## Teknologi & Struktur Proyek

| Lapisan | Teknologi |
|---|---|
| Bahasa | Kotlin 2.2.10 |
| UI | Jetpack Compose, Material 3 |
| Pemutar Media | AndroidX Media3 / ExoPlayer 1.11.2 |
| Klien Telegram | TDLib via `io.github.tdlib-android:core` 0.1.7 |
| Generator QR | ZXing Core 3.5.4 |
| Packaging | `minSdk 26`, `targetSdk/compileSdk 36`, `.so` sejajar 16 KB |

```text
app/src/main/java/com/awd/telescreen/
├── MainActivity.kt          # Entry point, deteksi TV, hook PiP, edge-to-edge
├── data/                    # Models, Prefs (Keystore AES-GCM), CredentialsGate, LoginFlow
├── player/                  # TdDataSource (DataSource streaming offset TDLib untuk Media3)
├── td/                      # TdManager (lifecycle TDLib, auth, chat, unduhan, proxy)
├── ui/                      # Layar Compose, layout responsif, tema, string ID/EN
└── util/                    # Helper format & jendela streaming
```

## Build & Pengujian

Prasyarat: **JDK 17** dan **Android SDK 36**.

```bash
# Jalankan unit test
./gradlew :app:testDebugUnitTest --no-daemon

# Jalankan Android Lint
./gradlew :app:lintDebug --no-daemon

# Build APK debug
./gradlew :app:assembleDebug --no-daemon

# Build APK release (jatuh ke debug keystore bila env signing kosong)
./gradlew :app:assembleRelease --no-daemon
```

Build rilis resmi bertanda tangan (dipakai GitHub Actions pada tag `v*`) membutuhkan environment variable / secrets berikut:
- `ANDROID_KEYSTORE_PATH` (atau `ANDROID_KEYSTORE_BASE64` di CI)
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Kode streaming, UI, dan arsitektur aplikasi ditulis orisinal untuk proyek ini; aplikasi open-source serupa hanya dipelajari polanya tanpa menyalin kode berlisensi GPL.

## Roadmap

- [ ] Dukungan multi-akun Telegram
- [ ] Dukungan Chromecast
- [ ] Subtitle online (OpenSubtitles — butuh API key pengguna)
- [ ] Unduhan terjadwal / khusus Wi-Fi & notifikasi unduhan selesai
- [ ] Profil terpisah / mode anak

## Kontribusi & Lisensi

Laporan bug, saran fitur, dan pull request sangat diterima!
- [CONTRIBUTING.md](CONTRIBUTING.md) — panduan kontribusi & checklist PR
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) — standar komunitas (Contributor Covenant v2.1)
- [SECURITY.md](SECURITY.md) — pelaporan kerentanan keamanan secara privat
- [CHANGELOG.md](CHANGELOG.md) — riwayat perubahan rilis
- [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) — atribusi pustaka pihak ketiga

Dirilis di bawah [Lisensi MIT](LICENSE) · Hak Cipta © 2026 Agus Wahyu Dupayana ([@putuwahyu29](https://github.com/putuwahyu29)).
