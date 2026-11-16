# Nota Native Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Membangun aplikasi catatan Android native "notesai" (Kotlin + XML Views + Markdown) dengan paritas fitur Nota versi web, Groq sebagai satu-satunya provider AI.

**Architecture:** Satu modul `app`. Data di `SQLiteOpenHelper` + query manual. Dua Activity layar utama (daftar, editor) + satu Activity setelan. Markdown disimpan sebagai teks; preview/PDF dirender Markwon. Jaringan hanya OkHttp ke Groq. Tidak ada Compose, Room, KSP, Navigation, Hilt.

**Tech Stack:** Kotlin (compiler bawaan AGP 9.4.1), XML Views, Material Components 1.14, RecyclerView 1.4.0, Markwon 4.6.2, OkHttp 5.5.1, security-crypto 1.1.0, kotlinx-coroutines 1.11.0, SQLiteOpenHelper, PdfDocument, org.json.

**Spec:** `docs/superpowers/specs/2026-11-16-nota-native-design.md`

## Global Constraints

- minSdk 24, targetSdk 37, compileSdk 37, AGP 9.4.1, Gradle 9.6, Kotlin bawaan AGP (JANGAN tambah plugin `org.jetbrains.kotlin.android`; sudah terbukti `ProbeKotlin.kt` terkompilasi).
- Build: `$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat :app:assembleDebug`.
- Versi dependency persis: recyclerview 1.4.0, lifecycle-runtime-ktx 2.11.0, activity-ktx 1.13.0, documentfile 1.1.0, coroutines-android 1.11.0, markwon core/html/image/linkify/ext-strikethrough/ext-tables/ext-tasklist 4.6.2, okhttp 5.5.1, security-crypto 1.1.0.
- Semua UI string dan komentar bahasa Indonesia. Nama kelas/fungsi bahasa Inggris.
- Tidak menambah dependency di luar daftar itu tanpa alasan yang dicatat.
- Tidak ada API key Groq di dalam kode/APK; hanya dari input user ke EncryptedSharedPreferences.
- Setiap task selesai hanya bila `:app:assembleDebug` hijau dan tes unit task itu hijau.
- Repo belum di-git; Task 1 menginisialisasi dan commit per task.

## Review Focus

1. Mengetik lalu langsung menekan back/rotate: tidak boleh ada kehilangan karakter (flush autosave di `onPause`).
2. Autosave yang tertunda tidak boleh menimpa isi yang lebih baru (generasi counter).
3. API key salah / kuota Groq habis / koneksi putus saat streaming: pesan Indonesia jelas, tombol berhenti "streaming", tidak crash.
4. Restore backup ZIP di perangkat lain: gambar harus tetap tampil (path relatif `images/…`).
5. Catatan dengan banyak baris/emoji: cuplikan daftar dan `plainText` tidak boleh kosong atau memuat sintaks markdown.

---

### Task 1: Fondasi project, dependency, tema, layar kosong

**Files:**
- Modify: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/res/values/colors.xml`, `app/src/main/res/values/strings.xml`
- Create: `app/src/main/java/com/rvazidnazm/notesai/MainActivity.kt`
- Create: `app/src/main/res/layout/activity_main.xml`
- Delete: `app/src/main/java/com/rvazidnazm/notesai/ProbeKotlin.kt`

**Interfaces:**
- Produces: package root `com.rvazidnazm.notesai`; tema `Theme.Notesai` berbasis `Theme.Material3.DayNight.NoActionBar`; `android:name` Application belum ada (dibuat Task 2 → ubah manifest di sana).

- [ ] **Step 1:** Tambah entri versi + library di `libs.versions.toml` sesuai Global Constraints; tambah `buildFeatures { viewBinding = true }` dan dependency di `app/build.gradle.kts`.
- [ ] **Step 2:** Ganti tema menjadi Material 3 NoActionBar, warna brand hangat (primary `#E8582B`, surface `#FBF6F0`), tambah `values-night` surface gelap `#0E0F12`.
- [ ] **Step 3:** Buat `MainActivity` minimal (extends `AppCompatActivity`, `setContentView` layout kosong berisi `FrameLayout` + `FloatingActionButton` ber-id `fabNew`), daftarkan sebagai launcher di manifest, hapus `ProbeKotlin.kt`.
- [ ] **Step 4:** `git init`, tambah `.gitignore` standar Android bila belum ada, commit.
- [ ] **Step 5:** Build. Expected: `BUILD SUCCESSFUL`.

### Task 2: Lapisan data (SQLite, settings, secret)

**Files:**
- Create: `app/src/main/java/com/rvazidnazm/notesai/data/Note.kt`, `data/NotaDb.kt`, `data/NoteRepository.kt`, `data/SettingsStore.kt`, `data/SecretStore.kt`
- Create: `app/src/test/java/com/rvazidnazm/notesai/data/SortTest.kt`
- Modify: `AndroidManifest.xml` (daftar `NotaApp` application class), `build.gradle.kts` bila perlu.

**Interfaces:**
- Produces:
  - `data class Note(val id: Long, val uuid: String, val title: String, val content: String, val plainText: String, val tags: List<String>, val isPinned: Boolean, val isArchived: Boolean, val isTrashed: Boolean, val createdAt: Long, val updatedAt: Long, val trashedAt: Long?)`
  - `enum class SortMode { UPDATED_DESC, UPDATED_ASC, CREATED_DESC, TITLE_ASC }`
  - `object Sort { fun comparator(mode: SortMode): Comparator<Note> }`
  - `class NoteRepository(context: Context)` dengan `suspend fun list(query: String, filter: Filter, sort: SortMode): List<Note>`, `suspend fun get(uuid: String): Note?`, `suspend fun upsert(note: Note): Note`, `suspend fun create(): Note`, `suspend fun duplicate(uuid: String): Note?`, `suspend fun delete(uuid: String)`, `suspend fun emptyTrash(): Int`, `suspend fun counts(): Counts`, `suspend fun allTags(): List<String>`
  - `enum class Filter { ALL, ARCHIVED, TRASH }`; `data class Counts(val all: Int, val archived: Int, val trash: Int)`
  - `class SettingsStore(context: Context)` dengan `var theme: ThemeMode`, `var editorTextSize: TextSize`, `var sort: SortMode` (enum disimpan sebagai string)
  - `class SecretStore(context: Context)` dengan `fun saveGroqKey(key: String)`, `fun groqKey(): String?`, `fun clear()`

- [ ] **Step 1:** Tulis `SortTest` yang gagal: pin selalu di atas, `UPDATED_DESC` urut `updatedAt` turun, `TITLE_ASC` memakai `plainText` bila `title` kosong (case-insensitive).
- [ ] **Step 2:** Jalankan `./gradlew.bat :app:testDebugUnitTest` — Expected: FAIL (kelas belum ada).
- [ ] **Step 3:** Implementasi tabel `notes` sesuai skema spec (uuid unik, index `updatedAt`), DAO berbasis query manual dengan `LOWER()` pada pencarian, dan kelas-kelas di atas.
- [ ] **Step 4:** Tes hijau. Build hijau. Commit.

### Task 3: Daftar catatan (search, filter, sort, aksi)

**Files:**
- Create: `app/src/main/java/com/rvazidnazm/notesai/ui/NoteAdapter.kt`, `ui/Fmt.kt`, `res/layout/item_note.xml`, `res/menu/menu_sort.xml`
- Modify: `MainActivity.kt`, `res/layout/activity_main.xml`, `strings.xml`

**Interfaces:**
- Consumes: `NoteRepository.list/get/create/duplicate/counts`, `SortMode`, `Filter`.
- Produces: `MainActivity` membuka `EditorActivity` lewat `EditorActivity.intent(context, uuid: String?)` (didefinisikan di Task 4). `Fmt.snippet(text: String, max: Int = 110): String`, `Fmt.relative(now: Long, then: Long): String`, `Fmt.displayTitle(note: Note): String`.

- [ ] **Step 1:** Tulis tes gagal `FmtTest`: `snippet` membuang sintaks markdown (`**`, `#`, `- [ ]`, `>`) dan memotong di 110 karakter dengan `…`; `relative` menghasilkan "baru saja", "x menit lalu", "kemarin", lalu tanggal.
- [ ] **Step 2:** Tes gagal → implementasi `Fmt` → tes hijau.
- [ ] **Step 3:** Layout daftar: `SearchView`/EditText cari, `ChipGroup` (Semua/Disetel/Diarsip/Sampah), toolbar menu urut, RecyclerView, FAB.
- [ ] **Step 4:** `MainActivity` memuat data via `lifecycleScope` + `Dispatchers.IO`, debounce pencarian 250 ms, long-press bottom sheet (pin/arsip/sampah/duplikat/hapus permanen khusus trash).
- [ ] **Step 5:** Build + tes hijau. Commit.

### Task 4: Editor + autosave aman

**Files:**
- Create: `app/src/main/java/com/rvazidnazm/notesai/EditorActivity.kt`, `res/layout/activity_editor.xml`, `res/menu/menu_editor.xml`
- Create: `app/src/test/java/com/rvazidnazm/notesai/data/AutosaveTest.kt`

**Interfaces:**
- Produces:
  - `companion object { fun intent(context: Context, uuid: String?): Intent }`
  - `class Autosave(val save: (String) -> Unit, val delayMs: Long = 400, val main: (Long, () -> Unit) -> Unit, val cancel: (Long) -> Unit)` dengan `fun schedule(content: String)`, `fun flush()`, `fun bumpGeneration(): Int`, `val generation: Int` — hanya simpan bila generasi masih sama.
  - `Markdown.toPlainText(md: String): String` (dipakai editor dan impor).

- [ ] **Step 1:** Tulis `AutosaveTest` gagal: dua `schedule` beruntun hanya menyimpan yang terakhir; `flush` langsung menyimpan; perubahan generasi membatalkan simpan lama; `flush` saat kosong tidak memanggil `save`.
- [ ] **Step 2:** Gagal → implementasi `Autosave` + `Markdown.toPlainText` (buang `**`, `*`, `~~`, `<u>`, `<mark>`, heading, marker list, fence code, link → teks, gambar → alt) → hijau.
- [ ] **Step 3:** Layout editor: `EditText` judul (`titleInput`), `EditText` isi (`bodyInput`, `inputType=textMultiLine|textNoSuggestions`), toolbar container, tombol preview, tombol AI.
- [ ] **Step 4:** `EditorActivity`: load catatan (atau `create()` bila uuid null), `Autosave` di `onTextChanged`, `flush` di `onPause` + back, `bumpGeneration` saat `uuid` berganti, simpan `title`/`plainText`/`tags` bersama isi.
- [ ] **Step 5:** Build + semua tes hijau. Commit.

### Task 5: Toolbar markdown + pratinjau Markwon

**Files:**
- Create: `app/src/main/java/com/rvazidnazm/notesai/util/MarkdownInserts.kt`, `util/MarkwonFactory.kt`, `res/layout/activity_preview.xml`, `PreviewActivity.kt`
- Create: `app/src/test/java/com/rvazidnazm/notesai/util/MarkdownInsertsTest.kt`
- Modify: `activity_editor.xml`, `EditorActivity.kt`

**Interfaces:**
- Produces:
  - `object MarkdownInserts { fun wrap(sel: String, left: String, right: String = left): Pair<String, Int>; fun prefixLine(line: String, prefix: String): Pair<String, Int>; fun link(sel: String, url: String): String }` — `Int` kedua = offset caret.
  - `object MarkwonFactory { fun create(context: Context): Markwon }` dengan plugin html, tables, tasklist, strikethrough, linkify, image (`ContentUriImageLoader` + `file://` loader), dan span factory untuk `<mark>` (background) dan `<u>` (underline).

- [ ] **Step 1:** Tulis `MarkdownInsertsTest` gagal: `wrap("kata","**")` → `("**kata**", +2)`; seleksi kosong → sisip `****` dengan caret di tengah; `prefixLine` menambah `# ` hanya di awal baris aktif.
- [ ] **Step 2:** Implementasi → hijau.
- [ ] **Step 3:** Toolbar scroll horizontal: bold, italic, strike, underline (`<u>`), highlight (`<mark>`), H1/H2/H3, bullet, ordered, checklist, quote, code, link, gambar, align kiri/tengah/kanan (bungkus paragraf `<p align>`).
- [ ] **Step 4:** `PreviewActivity` menampilkan `MarkwonFactory.create().toTextView(...)`; tombol kembali.
- [ ] **Step 5:** Cek align: bila blok `<p align>` tidak ter-render stabil di Markwon, hapus tombolnya dan catat di README (bukan diam-diam).
- [ ] **Step 6:** Build + tes hijau. Commit.

### Task 6: Tag editor + filter tag

**Files:**
- Create: `app/src/main/java/com/rvazidnazm/notesai/util/Tags.kt`, `ui/TagInputView.kt`, `res/layout/view_tag_input.xml`
- Create: `app/src/test/java/com/rvazidnazm/notesai/util/TagsTest.kt`
- Modify: `EditorActivity.kt`, `MainActivity.kt` (drawer/chip tag), `NoteRepository.kt`

**Interfaces:**
- Produces: `object Tags { fun normalize(raw: String): String?; fun parse(csv: String): List<String>; fun toCsv(tags: List<String>): String; fun ancestors(tag: String): List<String>; fun leaf(tag: String): String }`
- `TagInputView` (extends `LinearLayout`) dengan `var tags: List<String>` dan `fun setOnTagsChanged(l: (List<String>) -> Unit)`.

- [ ] **Step 1:** `TagsTest` gagal: `normalize("#Kerja/ Proyek ")` → `"kerja/proyek"`; `"a//b"` → `"a/b"`; `"#"` → null; `parse("a/b, c")` → `["a/b","c"]`; `toCsv` round-trip.
- [ ] **Step 2:** Implementasi → hijau.
- [ ] **Step 3:** `TagInputView` chip + hapus + input tambah; pasang di editor; perubahan tag ikut tersimpan (tidak mengubah `updatedAt` bila tidak ada perubahan isi — `ponytail:` catat bila disederhanakan).
- [ ] **Step 4:** Filter tag di daftar: seluruh tag unik (leaf) tampil di chip/drawer, klik memfilter.
- [ ] **Step 5:** Build + tes hijau. Commit.

### Task 7: Groq (streaming SSE, prompt, sheet AI, uji key)

**Files:**
- Create: `app/src/main/java/com/rvazidnazm/notesai/ai/GroqClient.kt`, `ai/Prompts.kt`, `ai/GroqModels.kt`, `ui/AiSheet.kt`, `res/layout/sheet_ai.xml`
- Create: `app/src/test/java/com/rvazidnazm/notesai/ai/SseTest.kt`
- Modify: `EditorActivity.kt`, `SettingsActivity` (Task 9) untuk tombol uji.

**Interfaces:**
- Produces:
  - `data class GroqModel(val id: String, val label: String)`, `val GROQ_MODELS: List<GroqModel>` (gpt-oss-120b, gpt-oss-20b, llama-3.3-70b-versatile)
  - `object Sse { fun parseLine(line: String): String? }` — kembalikan delta teks, `null` untuk `[DONE]`/keep-alive/JSON rusak.
  - `class GroqClient(private val apiKey: String)` dengan `fun stream(model: String, system: String, prompt: String): Flow<String>` (OkHttp, `stream: true`)
  - `enum class AiAction { PARAPHRASE, EXPAND, SUMMARIZE, CUSTOM }`, `Prompts.system(action: AiAction): String`, `Prompts.user(noteTitle: String, noteText: String, selection: String?, custom: String?): String`
  - `fun GroqClient.testKey(): String?` mengembalikan null bila OK, selain itu pesan error Indonesia.

- [ ] **Step 1:** `SseTest` gagal: baris `data: {"choices":[{"delta":{"content":"halo"}}]}` → `"halo"`; `data: [DONE]` → null; baris kosong → null; JSON rusak → null; delta tanpa content → null.
- [ ] **Step 2:** Implementasi `Sse` + `GroqClient` (timeout 60 s, `Accept: text/event-stream`, baca `source()` baris demi baris, batal lewat `Flow` cancellation) → hijau.
- [ ] **Step 3:** `AiSheet` (`BottomSheetDialog`): pilih aksi, model, prompt khusus, area hasil streaming, tombol Batal/Sisipkan; error 401/429/5xx/timeout → pesan Indonesia (401 key ditolak, 429 kuota, 5xx provider bermasalah, IOException koneksi).
- [ ] **Step 4:** Sisipkan hasil: ganti seleksi bila ada, selain itu tambah di akhir.
- [ ] **Step 5:** Tanpa API key: tombol AI membuka sheet dengan CTA "Isi API key Groq" → ke setelan. Build + tes hijau. Commit.

### Task 8: Export PDF

**Files:**
- Create: `app/src/main/java/com/rvazidnazm/notesai/pdf/PdfExporter.kt`
- Modify: `EditorActivity.kt` (menu overflow → export), `res/menu/menu_editor.xml`

**Interfaces:**
- Produces: `object PdfExporter { fun export(activity: Activity, title: String, tags: List<String>, markdown: String, launcher: ActivityResultLauncher<String>) }`; internal `fun paginate(textView: TextView, pageWidth: Int, pageHeight: Int): List<Pair<Int, Int>>` (rentang baris per halaman).

- [ ] **Step 1:** Tes JVM `PdfExporterTest.paginate`: 100 baris dengan tinggi baris 16 px di halaman 160 px → 4 halaman, tanpa baris terpotong/hilang.
- [ ] **Step 2:** Implementasi: render `TextView` dengan Markwon, ukur A4 (595×842 pt), gambar per halaman ke `PdfDocument`, tulis ke `contentResolver` dari `ACTION_CREATE_DOCUMENT` (`application/pdf`), nama file dari judul.
- [ ] **Step 3:** Build + tes hijau. Commit.

### Task 9: Setelan, tema satu sumber, backup ZIP, hapus data

**Files:**
- Create: `app/src/main/java/com/rvazidnazm/notesai/SettingsActivity.kt`, `data/BackupManager.kt`, `res/layout/activity_settings.xml`
- Create: `app/src/test/java/com/rvazidnazm/notesai/data/BackupTest.kt`
- Modify: `MainActivity.kt` (menu setelan), `EditorActivity.kt` (menu), `Libs`/manifest bila perlu.

**Interfaces:**
- Produces: `object BackupManager { fun export(db: NotaDb, settings: SettingsStore, imagesDir: File, out: OutputStream); fun import(db: NotaDb, imagesDir: File, input: InputStream): ImportResult }`, `data class ImportResult(val imported: Int, val skipped: Int)`.
- `SettingsStore.applyTheme(activity: Activity)` dipanggil di `onCreate` setiap Activity sebelum `setContentView`.

- [ ] **Step 1:** `BackupTest` gagal: ekspor 2 catatan + 1 gambar → impor ke DB kosong → 2 catatan, gambar ada di `imagesDir`, markdown memakai path relatif `images/…`; impor file yang sama dua kali → `skipped=2`; JSON tanpa `app:"nota"` → `IllegalArgumentException`.
- [ ] **Step 2:** Implementasi `BackupManager` (ZIP: `notes.json` + `images/`) → hijau.
- [ ] **Step 3:** `SettingsActivity`: tema (terang/gelap/sistem), ukuran teks (3), urutan (4), API key Groq (simpan/hapus/uji), model Groq, backup ekspor/impor via SAF, info penyimpanan (jumlah catatan/sampah/arsip + `StatFs`), hapus semua data dengan dialog konfirmasi.
- [ ] **Step 4:** Pastikan tema tidak reset: baca setelan sebelum `setContentView`, `AppCompatDelegate.setDefaultNightMode`; tidak ada state tema kedua.
- [ ] **Step 5:** Build + tes hijau. Commit.

### Task 10: Verifikasi akhir

**Files:**
- Create: `README.md`, `docs/superpowers/notes/manual-check.md`

- [ ] **Step 1:** Jalankan semua tes: `./gradlew.bat :app:testDebugUnitTest` — Expected: semua PASS.
- [ ] **Step 2:** `./gradlew.bat :app:assembleDebug` — Expected: BUILD SUCCESSFUL; catat path APK.
- [ ] **Step 3:** Tulis `manual-check.md`: skenario build di emulator (buat/ketik/tutup/buka, rotate saat mengetik, ganti tema → restart, ekspor PDF, ekspor/impor ZIP, streaming Groq dengan key asli). Tandai mana yang belum dijalankan.
- [ ] **Step 4:** Commit + laporan: fitur jadi, fitur dibuang (align bila rapuh), bug web yang tidak mungkin muncul, dan sisa risiko (Groq live belum diuji tanpa key).
