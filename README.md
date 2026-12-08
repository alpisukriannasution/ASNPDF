# ASN PDF

Aplikasi Android untuk mengelola PDF, **sepenuhnya offline**. Semua proses berjalan di perangkat
dan tidak ada data yang dikirim ke mana pun.

| | |
| --- | --- |
| Pengembang | Alpi Sukrian Nasution · ASN Project |
| Suite | ASN Suite |
| Application ID | `com.asnproject.asnpdf` |
| Versi | 1.4.1 (Final) · `versionCode 6` |
| Antarmuka | Bahasa Indonesia · tema gelap · font Manrope |

> *Custom build* dari [PDF Toolkit (Pdf_Tools)](https://github.com/Karna14314/Pdf_Tools).
> Lihat [Lisensi dan atribusi](#lisensi-dan-atribusi).

## Fitur

**Buka PDF**: satu layar dengan dua mode.
- **Mode Edit**: halaman tampil sebagai thumbnail. Ketuk untuk memilih, tahan lalu geser untuk
  mengurutkan. Aksi untuk halaman terpilih: **Putar**, **Ekstrak** (simpan sebagai PDF baru), dan
  **Hapus**. Tersedia **Urungkan**; **Simpan** menulis hasilnya ke PDF baru. Berkas asli tidak
  pernah diubah.
- **Mode Baca**: cubit untuk zoom 1×–3× (titik fokus tetap di bawah jari), seret untuk menggeser ke
  segala arah, lempar untuk meluncur, dan ketuk dua kali untuk beralih 1× / 2×. Resolusi halaman
  meningkat otomatis saat zoom berhenti. Posisi dan zoom bertahan saat berpindah mode.
- PDF dengan kata sandi meminta kata sandi sebelum dibuka. PDF dari aplikasi lain (Buka dengan / Bagikan)
  langsung terbuka di editor.

**Gabung PDF**: gabungkan PDF dan gambar (JPG, PNG, WebP); urutkan dengan tahan lalu geser.

**Kompres PDF**: mode **Normal** (tingkat kompresi) atau **Ukuran Target** (KB/MB).

**Pengaturan Metadata**: lihat dan ubah judul, penulis, subjek, kata kunci, pembuat, dan pembuat
berkas. Bila semua kolom kosong saat disimpan, properti dokumen, tanggal, XMP, dan PieceInfo ikut
dibuang dari salinan baru.

Hasil selalu disimpan ke lokasi yang dipilih lewat pemilih berkas sistem.

## Antarmuka dan animasi

- Tanpa ripple. Sentuhan ditandai dengan pengecilan dan pemudaran halus yang kembali dengan pegas.
- Perpindahan halaman: masuk bergeser kanan ke kiri, kembali kiri ke kanan (hanya translasi).
  Ketukan ganda atau ketukan saat transisi diabaikan; konten berat disusun setelah transisi selesai.
- Kontrol segmen dan pengurutan (Gabung PDF, Mode Edit) digambar di fase draw tanpa rekomposisi
  per frame; peralihan Mode Edit/Baca memakai pemudaran singkat.

## Privasi

- Tanpa izin INTERNET, kamera, atau penyimpanan; tanpa akun, analitik, iklan, atau sinkronisasi.
- `allowBackup` dimatikan. Berkas sementara hanya di cache aplikasi dan dibersihkan otomatis.

## Struktur proyek

```
app/src/main/java/com/asnproject/asnpdf/
├── AsnPdfApplication.kt     inisialisasi PdfBox dan pembersihan cache
├── data/                    info dan format ukuran berkas
├── domain/operations/       PdfPageEditor, PdfMerger, PdfCompressor, PdfMetadataManager
├── util/                    PdfSession (render), OutputWriter, CacheManager, dll.
└── ui/                      MainActivity, navigasi, tema, komponen, layar
    └── screens/             Reader*.kt (zoom/geser), Reorder*.kt (drag-and-drop bersama)
```

## Teknologi

Kotlin, Jetpack Compose (Material 3), Navigation Compose, PdfBox-Android, `PdfRenderer`.
Kebutuhan build: JDK 17, Android SDK (compileSdk 36, minSdk 26), Gradle 8.11.1, AGP 8.9.1, Kotlin 1.9.10.

## Build

```bash
gradle testDebugUnitTest
gradle assembleDebug      # app/build/outputs/apk/debug/
gradle assembleRelease    # app/build/outputs/apk/release/
```

Proyek tidak menyertakan Gradle Wrapper; pasang Gradle 8.11.1 atau buat dengan
`gradle wrapper --gradle-version 8.11.1`.

**Penandatanganan rilis** bersifat opsional. Tanpa konfigurasi, APK rilis tidak bertanda tangan.
Untuk menandatangani, isi `asnKeystore`, `asnKeystorePassword`, `asnKeyAlias`, `asnKeyPassword`
(properti Gradle) atau variabel lingkungan `ASN_KEYSTORE`, `ASN_KEYSTORE_PASSWORD`,
`ASN_KEY_ALIAS`, `ASN_KEY_PASSWORD`. Jangan memasukkan keystore ke repositori.

GitHub Actions: `android-debug.yml` (uji unit + APK debug pada push ke `main`/`master` atau manual)
dan `android-release.yml` (manual; memakai secret `ASN_KEYSTORE_BASE64`, `ASN_KEYSTORE_PASSWORD`,
`ASN_KEY_ALIAS`, `ASN_KEY_PASSWORD` bila tersedia).

## Lisensi dan atribusi

Berlisensi **Apache License 2.0** ([LICENSE](LICENSE)).

- Proyek asal: PDF Toolkit, Copyright 2024-2025 PDF Toolkit Contributors
  (pemelihara: Narisetti Chaitanya Naidu, @Karna14314).
- Kustomisasi dan pengembangan baru: Copyright 2026 Alpi Sukrian Nasution.
- Komponen pihak ketiga dan daftar modifikasi: [NOTICE.md](NOTICE.md). Font Manrope: SIL OFL 1.1
  ([licenses/Manrope-OFL.txt](licenses/Manrope-OFL.txt)).
