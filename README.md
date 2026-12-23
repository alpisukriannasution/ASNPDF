<div align="center">

<img src="docs/icon.png" width="128" alt="Ikon ASN PDF">

# ASN PDF

Alat PDF untuk Android yang bekerja sepenuhnya offline: buka, edit halaman, gabung, kompres, dan atur metadata langsung di perangkat.

![Platform](https://img.shields.io/badge/Platform-Android-27272A)
![Kotlin](https://img.shields.io/badge/Kotlin-1.9.10-27272A)
![Min SDK](https://img.shields.io/badge/Min%20SDK-API%2026%2B-27272A)
![Versi](https://img.shields.io/badge/Versi-1.5.1%20Final-27272A)
![Lisensi](https://img.shields.io/badge/Lisensi-Apache%202.0-27272A)

</div>

## Tentang Aplikasi

Banyak layanan PDF mengharuskan berkas diunggah ke server, padahal dokumen sering berisi data pribadi. ASN PDF memproses semuanya di perangkat: tanpa izin internet, akun, iklan, atau analitik.

Ditujukan bagi siapa saja yang perlu merapikan dokumen dengan cepat dan privat. Antarmuka berbahasa Indonesia dengan tema gelap, splash screen vektor, efek masked reveal saat dibuka, dan animasi pudar yang ringan.

## Fitur Utama

- 📄 **Mode Edit**: pilih halaman, urutkan dengan tahan lalu geser, putar, ekstrak, hapus, dan urungkan.
- 📖 **Mode Baca**: cubit untuk zoom 1×–3×, geser, lempar, dan ketuk dua kali untuk 1× / 2×.
- 🔗 **Gabung PDF**: satukan PDF dan gambar (JPG, PNG, WebP) dengan urutan bebas.
- 🗜️ **Kompres PDF**: mode Normal (tingkat kompresi) atau Ukuran Target (KB/MB).
- 🏷️ **Pengaturan Metadata**: lihat, ubah, atau hapus properti dokumen, termasuk XMP dan PieceInfo.
- 🔐 **PDF berkata sandi**: kata sandi diminta sebelum berkas dibuka di editor.
- 📥 **Buka dengan / Bagikan**: PDF dari aplikasi lain langsung terbuka di editor.
- 🛡️ **Berkas asli aman**: hasil selalu disimpan ke lokasi yang Anda pilih; `allowBackup` dimatikan dan berkas sementara dibersihkan otomatis.

## Tech Stack & Arsitektur

| Kategori | Teknologi |
| --- | --- |
| Bahasa | Kotlin 1.9.10 |
| UI | Jetpack Compose (Material 3, BOM 2024.06.00), Navigation Compose, font Poppins |
| Arsitektur | Satu Activity; lapisan `ui`, `domain`, `data`, `util`; `ViewModel` untuk navigasi, Editor, dan Gabung |
| PDF | PdfBox-Android 2.0.27.0, `PdfRenderer` |
| Asynchronous | Kotlin Coroutines |
| Dependency Injection | Tidak dipakai |
| Jaringan & basis data | Tidak ada (aplikasi offline) |
| Pengujian | JUnit 4, Robolectric |

| SDK | Nilai |
| --- | --- |
| Min SDK | 26 (Android 8.0) |
| Target SDK / Compile SDK | 36 |
| Application ID | `com.asnproject.asnpdf` |
| Versi | 1.5.1 Final (`versionCode 8`) |

## Memulai

**Prasyarat**: Android Studio Meerkat (2024.3.1) atau lebih baru, JDK 17, Android SDK 36, Gradle 8.11.1, AGP 8.9.1.

1. Clone atau unduh repositori ini, lalu buka di Android Studio.
2. Tidak perlu API key. `local.properties` cukup berisi lokasi SDK (dibuat otomatis oleh Android Studio).
3. Proyek tidak menyertakan Gradle Wrapper. Pasang Gradle 8.11.1 atau buat dengan `gradle wrapper --gradle-version 8.11.1`.
4. Jalankan:

```bash
gradle testDebugUnitTest
gradle assembleDebug      # app/build/outputs/apk/debug/
gradle assembleRelease    # app/build/outputs/apk/release/
```

<details>
<summary>Penandatanganan rilis dan GitHub Actions</summary>

Penandatanganan bersifat opsional; tanpa konfigurasi, APK rilis tidak bertanda tangan. Isi properti Gradle `asnKeystore`, `asnKeystorePassword`, `asnKeyAlias`, `asnKeyPassword`, atau variabel lingkungan `ASN_KEYSTORE`, `ASN_KEYSTORE_PASSWORD`, `ASN_KEY_ALIAS`, `ASN_KEY_PASSWORD`. Jangan memasukkan keystore ke repositori.

- `android-debug.yml`: uji unit dan APK debug pada push ke `main`/`master` atau manual.
- `android-release.yml`: manual; memakai secret `ASN_KEYSTORE_BASE64`, `ASN_KEYSTORE_PASSWORD`, `ASN_KEY_ALIAS`, `ASN_KEY_PASSWORD` bila tersedia.

</details>

## Struktur Proyek

<details>
<summary>Lihat Struktur Proyek</summary>

```
app/src/main/java/com/asnproject/asnpdf/
├── AsnPdfApplication.kt   inisialisasi PdfBox dan pembersihan cache
├── data/                  info dan format ukuran berkas
├── domain/operations/     editor halaman, penggabung, kompresor, metadata
├── util/                  render PDF, penulisan keluaran, cache, pemeriksaan memori
└── ui/
    ├── components/        komponen dan dialog bersama
    ├── navigation/        rute dan transisi layar
    ├── screens/           layar, mode baca, drag-and-drop
    └── theme/             warna (gelap), tipografi, bentuk, gerak
```

</details>

## Lisensi & Atribusi

Berlisensi [Apache License 2.0](LICENSE). ASN PDF dikembangkan oleh Alpi Sukrian Nasution (ASN Project), bagian dari ASN Suite, sebagai *custom build* dari [PDF Toolkit](https://github.com/Karna14314/Pdf_Tools). Rincian ada di [NOTICE.md](NOTICE.md). Font Poppins: [SIL OFL 1.1](licenses/Poppins-OFL.txt).
