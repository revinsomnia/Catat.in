# Nota (Android native)

Aplikasi catatan lokal (offline-first) untuk Android: Kotlin, XML Views, Material 3, SQLite, Markdown.
Versi native ini memakai Groq sebagai satu-satunya penyedia AI.

## Fitur

- Catatan: buat, sunting, duplikat, setel (pin), arsip, sampah, hapus permanen, kosongkan sampah.
- Judul otomatis memakai baris pertama isi bila judul kosong.
- Pencarian isi/judul/tag, 4 urutan (terbaru/terlama diubah, terbaru dibuat, judul A–Z).
- Tag hierarki (`kerja/proyek`) dengan chip editor dan filter tag di daftar.
- Editor Markdown: toolbar format (tebal, miring, coret, garis bawah, highlight, H1–H3, daftar, checklist,
  kutipan, kode, tautan, gambar), perataan blok, pratinjau Markwon.
- Autosave 400 ms, disimpan juga saat aplikasi dijeda atau activity ditutup.
- Bantuan AI Groq (parafrase, kembangkan, ringkas, kustom) dengan streaming dan sisip hasil.
- Ekspor PDF A4, backup ZIP (`notes.json` + `images/`) dengan impor yang melewati duplikat.
- Setelan: tema terang/gelap/sistem, ukuran teks editor, urutan daftar, model Groq, API key Groq
  (disimpan terenkripsi di `EncryptedSharedPreferences`), hapus semua data.

## Build

Prasyarat: JDK dari Android Studio (`jbr`), Android SDK 37.

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Tes

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:testDebugUnitTest
```

43 tes unit (parser Markdown, autosave, tag, SSE Groq, paginasi PDF, backup ZIP).

## Struktur

- `data/` — `NotaDb` (SQLiteOpenHelper), `NoteRepository`, `Autosave`, `SettingsStore`,
  `SecretStore` (API key), `BackupManager`.
- `ui/` — `MainActivity` (daftar), `EditorActivity`, `PreviewActivity`, `AiSheet`, `FormatBar`,
  `TagInputView`, `NoteAdapter`.
- `util/` — `Markdown` (ke teks polos), `MarkdownInserts`, `InlineMarks` (peta `<u>`, `<mark>`,
  `<p align>` ke span), `MarkwonFactory`, `Tags`, `Images`.
- `ai/` — `GroqClient` (SSE streaming), `Sse`, `Prompts`, `GroqModels`.
- `pdf/` — `PdfExporter`.

## Catatan keputusan

- Gambar disimpan di `filesDir/images/` dan dirujuk relatif (`images/…`) di markdown, supaya backup
  ZIP tetap valid setelah dipulihkan di perangkat lain.
- Perataan blok memakai `<p align="…">` yang dipetakan ke `AlignmentSpan` (Markwon tidak mendukungnya).
- Preferensi (tema, urutan, ukuran teks) **tidak** ikut backup karena bersifat perangkat.
- Tidak ada API key di dalam APK; key hanya dari input pengguna.
