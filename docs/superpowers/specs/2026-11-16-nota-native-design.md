# Nota Native (notesai) — Design

Tanggal: 2026-11-16
Status: menunggu persetujuan

## Intent

Aplikasi catatan lokal-first "Nota" (web: React + Tiptap + Dexie, `C:\Users\Reva\Documents\project\Notes with AI`)
dibangun ulang sebagai aplikasi Android native di `C:\Users\Reva\AndroidStudioProjects\notesai`.

Kenapa: pemilik ingin aplikasi Android asli (bukan WebView/Capacitor), tampilan boleh berbeda,
fitur dan perilaku harus tetap berjalan normal, dan AI hanya lewat Groq.

Kesempatan sekaligus memperbaiki bug yang sudah teridentifikasi di versi web:
tema yang reset, urutan catatan dua sumber, judul tak bisa diedit, autosave tanpa debounce,
dan race saat berpindah catatan.

## Goals

- Satu APK offline-first; data tidak keluar perangkat kecuali dikirim ke Groq saat user meminta.
- Paritas fitur inti dengan versi web (lihat tabel).
- Groq satu-satunya provider AI.
- Tidak ada bug versi web yang terbawa.
- Satu runnable check per logika non-trivial (lihat Verifikasi).

## Non-goals

- Sinkronisasi cloud, akun, multi-device.
- WYSIWYG / rich text WYSIWYG.
- Migrasi otomatis dua arah dengan app web (app web tidak punya ekspor; native tidak mengimpor data web).
- Tablet-specific layout, widget, wear, iOS.

## Anti-goals

- Menanam API key Groq di dalam APK (bisa dicuri siapa pun yang punya APK).
- Menyalin 1:1 struktur React (state global, CustomEvent, dsb) ke Android.
- Menambah library untuk hal yang bisa dilakukan API platform (Room/KSP, Navigation, dsb).

## Constraints

- Template sudah ada: AGP 9.4.1, Gradle 9.6, Kotlin DSL, minSdk 24, compileSdk 37, dependency
  appcompat + material + core-ktx + JUnit/Espresso. JDK di PATH 1.8; build lewat JBR Android Studio
  (`C:\Program Files\Android\Android Studio\jbr`).
- AndroidX + Google Maven tersedia; artefak yang dipakai sudah diverifikasi ada:
  compose-bom 2026.09.00 (tidak dipakai), room 2.8.5 (tidak dipakai), datastore 1.3.0 (tidak dipakai),
  security-crypto 1.1.0, Markwon 4.6.2, OkHttp 5.5.1, lifecycle 2.11.0.
- UI copy dan komentar dalam bahasa Indonesia.

## Approaches

1. **Kotlin + XML Views + Markwon (dipilih).** Material 3 theme, RecyclerView, EditText editor,
   Markwon untuk preview/PDF. Markwon memang berbasis TextView → integrasi native, tanpa compiler plugin.
2. Kotlin + Compose + Markdown. Lebih modern, tapi butuh compose compiler plugin yang harus klop
   dengan Kotlin 2.4.x/AGP 9.4.1, dan Markwon butuh `AndroidView` wrapper untuk preview.
   Risiko toolchain lebih tinggi tanpa manfaat fungsional.
3. Rich text WYSIWYG (library Compose pihak ketiga). Sudah ditolak saat brainstorming: library mentah,
   bug IME/seleksi, underline/align tidak lengkap.

Pilihan 1: jalur paling pendek ke APK yang berfungsi, memakai dependency yang sudah ada di template
dan menambah paling sedikit library baru. Semua yang dijanjikan bisa dikerjakan dengan jalur ini.

## Keputusan (usulan pembuat, bisa dikoreksi)

- **Bahasa/stack**: Kotlin, XML Views, Material 3, ViewBinding. Tanpa Compose, tanpa Navigation,
  tanpa Hilt, tanpa Room/KSP.
- **Penyimpanan**: `SQLiteOpenHelper` + query manual (API platform, tanpa codegen). Satu tabel `notes`,
  satu tabel `settings` (key-value).
- **Editor**: Markdown di `EditText` + toolbar sisip sintaks. Preview dan PDF memakai Markwon
  (ekstensi: html, tables, tasklist, strikethrough, linkify).
  - Bold `**`, italic `*`, strike `~~`, heading `#`, list `-`/`1.`, checklist `- [ ]`,
    quote `>`, code inline/fence, link `[]()`, gambar `![]()`.
  - Underline `<u>…</u>`, highlight `<mark>…</mark>` — dirender Markwon HTML.
  - Align per blok lewat `<p align="center">…</p>`; **dicoba**, kalau renderer tidak stabil
    fitur dibuang dan dilaporkan (bukan hilang diam-diam).
  - Gambar dari galeri: file dikopi ke `filesDir/images`, disisipkan `![](file:///…)`.
- **Autosave**: debounce 400 ms + flush saat `onPause`/pindah catatan/tutup app. Satu sumber tulis,
  tidak ada tulis per ketikan.
- **Judul**: kolom `title` eksplisit, `EditText` di atas editor, bisa diedit. Tampilan daftar memakai
  `title` bila ada, jika kosong baris pertama isi.
- **AI**: Groq saja. `POST https://api.groq.com/openai/v1/chat/completions`, `stream: true`,
  dibaca baris `data:` lewat OkHttp streaming. Model yang ditawarkan: `openai/gpt-oss-120b`,
  `openai/gpt-oss-20b`, `llama-3.3-70b-versatile` (mengikuti daftar versi web; bisa diubah di kode).
  Aksi: parafrase, kembangkan, ringkas, prompt khusus. Hasil streaming tampil di bottom sheet,
  tombol "Sisipkan" mengganti seleksi atau menambah di akhir.
- **API key**: `EncryptedSharedPreferences` (Keystore-backed). Tidak pernah ditulis ke log,
  tidak ke backup otomatis (`allowBackup` untuk key di-exclude).
- **Setelan**: SharedPreferences biasa. Tema (terang/gelap/sistem), ukuran teks editor (3 pilihan),
  urutan catatan (4 mode). Satu sumber: semua layar membaca setelan yang sama.
- **PDF**: `PdfDocument` A4. Layout `TextView` yang sudah dirender Markwon, digambar per halaman
  ke Canvas. Simpan lewat `ACTION_CREATE_DOCUMENT`.
- **Backup**: satu file ZIP lewat SAF berisi `notes.json` (skema versi 1: `app`, `version`,
  `exportedAt`, `notes`, `settings`) + folder `images/`. Path gambar di markdown disimpan relatif
  (`images/<file>`), bukan absolut — supaya restore di HP lain tidak memutus gambar.
  Impor: `OpenDocument`, validasi manual via `org.json`, duplikat `uuid` dilewati, gambar
  diekstrak ke `filesDir/images`.
  **Satu arah saja (native → native).** Backup native tidak bisa diimpor app web, karena `content`
  di sana harus JSON Tiptap. Tidak ada converter Tiptap→Markdown: app web memang tidak punya UI
  ekspor (hanya skema), jadi tidak ada data nyata untuk diuji dan converter itu kode mati.
- **Tag bisa diedit** (chip di layar editor, normalisasi `a/b`, trim, dedupe, buang segmen kosong).
  Ini menutup celah versi web yang hanya bisa menampilkan tag hasil impor.
- **Ukuran rilis**: gate build = `assembleDebug`. Signing release diserahkan ke pemilik
  (keystore dibuat di Android Studio), bukan bagian pekerjaan ini.
- **Tema**: `AppCompatDelegate.setDefaultNightMode` + setelan tersimpan; tidak ada state tema ganda.
- **Navigasi**: satu `Activity`, tiga layar sebagai `Fragment`? Tidak — dipilih dua `Activity`:
  `MainActivity` (daftar + drawer tag + setelan) dan `EditorActivity` (editor). Alasan: back button
  dan state editor lebih sederhana daripada Fragment backstack manual.
- **Hapus permanen & trash**: `isTrashed` + `trashedAt`, "Kosongkan sampah" satu query.
- **Duplikat**: salin catatan dengan judul `(salinan)`.

## Paritas fitur

| Fitur versi web | Di app native |
|---|---|
| CRUD catatan, judul otomatis | Ya, judul eksplisit + fallback baris pertama |
| Tag hierarki `a/b` | Ya |
| Pin, arsip, trash, kosongkan trash, duplikat | Ya |
| Cari judul/isi/tag, 4 mode urutan | Ya (SQL LIKE + ORDER BY) |
| Autosave | Ya, debounce 400 ms |
| Bold, italic, strike, underline, highlight, H1–H3, list, checklist, quote, code, link | Ya |
| Align | Dicoba lewat HTML; bisa dibuang bila tidak stabil |
| Gambar URL & dari galeri | Ya (galeri: file lokal) |
| AI parafrase/kembangkan/ringkas/prompt khusus + streaming | Ya, Groq saja |
| Provider lain (OpenAI/Anthropic/Google) | Dihapus |
| Tema terang/gelap/sistem, ukuran teks | Ya |
| Export PDF | Ya |
| Backup export/import | Ya: ZIP (JSON + gambar), satu arah antar perangkat native |
| PWA install prompt | Tidak relevan (APK native) |
| Shortcut Ctrl+N/Ctrl+K | Diganti FAB dan tombol AI |

## Model data

```
notes(id INTEGER PK AUTOINCREMENT, uuid TEXT UNIQUE, title TEXT, content TEXT (markdown),
      plainText TEXT, tags TEXT (csv, disimpan dengan /), isPinned INT, isArchived INT,
      isTrashed INT, createdAt INT, updatedAt INT, trashedAt INT NULL)
settings(key TEXT PK, value TEXT)
index: updatedAt, uuid (unique), isTrashed/isArchived
```
`plainText` = markdown tanpa sintaks, dipakai untuk preview daftar dan pencarian.

## Layar

1. **Daftar (MainActivity)**: search bar, chip filter (Semua/Disetel/Diarsip/Sampah), menu urut,
   RecyclerView kartu catatan (judul, cuplikan, waktu relatif, tag), aksi long-press
   (pin/arsip/trash/duplikat/hapus), FAB catatan baru, drawer berisi tag + setelan + info penyimpanan.
2. **Editor (EditorActivity)**: field judul, toolbar format (scroll horizontal), EditText markdown,
   toggle pratinjau, tombol AI, menu overflow (PDF, gambar, info karakter).
3. **Setelan (dialog/activity)**: tema, ukuran teks, urutan, API key Groq (simpan/hapus/uji),
   model Groq, backup ekspor/impor, hapus semua data.

## Bug versi web yang tidak boleh muncul

| Bug | Pencegahan |
|---|---|
| Tema reset tiap buka | Satu nilai di SharedPreferences dibaca sebelum `setContentView` |
| Urutan catatan dua sumber | Hanya setelan tersimpan; menu daftar dan setelan menulis nilai yang sama |
| Judul tak bisa diedit | Field judul eksplisit di editor |
| Autosave tiap ketikan | Debounce 400 ms + flush saat keluar |
| Race pindah catatan | Flush sebelum pindah; hasil simpan diabaikan bila `uuid` sudah berubah |
| Key vault di IDB yang sama dengan ciphertext | `EncryptedSharedPreferences` (Keystore) |

## Verifikasi

- `./gradlew assembleDebug` (JAVA_HOME = JBR) harus hijau sebelum klaim selesai.
- Tes unit JVM (`app/src/test`): pembuat `plainText` dari markdown, normalisasi tag,
  parser baris SSE Groq, logika filter/urut, dan round-trip impor ZIP backup.
- Cek manual di emulator/HP: buat catatan → ketik → tutup app → buka lagi (isi ada),
  ganti tema → matikan app → buka (tema tetap), ekspor/impor ZIP, ekspor PDF.
- Jalur Groq live butuh API key pemilik; tanpa itu hanya parser SSE + penanganan error
  yang diverifikasi lewat fixture, dan itu yang dilaporkan apa adanya.
  Tombol "Uji key" di setelan jadi bukti jalur key.

## Yang diserahkan ke builder

- Nama kelas/file, struktur package (`data/`, `ui/`, `ai/`, `util/`).
- Ikon, warna Material 3, microcopy Indonesia.
- Apakah setelan dibuat dialog atau activity.
- Detail visual kartu catatan.
