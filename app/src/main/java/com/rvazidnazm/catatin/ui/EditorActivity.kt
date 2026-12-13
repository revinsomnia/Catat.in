package com.rvazidnazm.catatin.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.method.ArrowKeyMovementMethod
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rvazidnazm.catatin.R
import com.rvazidnazm.catatin.SettingsActivity
import com.rvazidnazm.catatin.data.Autosave
import com.rvazidnazm.catatin.data.Note
import com.rvazidnazm.catatin.data.hasSavableContent
import com.rvazidnazm.catatin.databinding.ActivityEditorBinding
import com.rvazidnazm.catatin.catat
import com.rvazidnazm.catatin.pdf.PdfExporter
import com.rvazidnazm.catatin.util.Markdown
import com.rvazidnazm.catatin.util.MarkdownInserts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EditorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditorBinding
    private lateinit var autosave: Autosave
    private val handler = Handler(Looper.getMainLooper())

    private var note: Note? = null
    private var loading = true
    private var editMode = false

    private val pdfLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri == null) return@registerForActivityResult
        val title = binding.titleInput.text.toString()
        val tags = binding.tagsInput.tags
        val markdown = binding.bodyInput.text.toString()
        lifecycleScope.launch {
            val error = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        PdfExporter.export(context = this@EditorActivity, title = title, tags = tags, markdown = markdown, out = out)
                    }
                }.exceptionOrNull()
            }
            Toast.makeText(
                this@EditorActivity,
                if (error == null) getString(R.string.pdf_saved) else getString(R.string.pdf_failed, error.message.orEmpty()),
                if (error == null) Toast.LENGTH_SHORT else Toast.LENGTH_LONG,
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        binding = ActivityEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }
        val editorTextSize = catat.settings.editorTextSize.sp
        binding.bodyInput.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, editorTextSize)
        binding.readText.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, editorTextSize)

        setupTouchToEdit(binding.titleInput) { x, y ->
            enterEditMode(binding.titleInput, binding.titleInput.getOffsetForPosition(x, y))
        }
        setupTouchToEdit(binding.readText) { x, y ->
            enterEditMode(binding.bodyInput, binding.readText.getOffsetForPosition(x, y))
        }
        setReadMode()

        autosave = Autosave(
            save = { content -> persist(content) },
            main = { delay, block ->
                val runnable = Runnable(block)
                handler.postDelayed(runnable, delay)
                runnable
            },
            cancel = { handler.removeCallbacks(it as Runnable) },
        )

        binding.titleInput.doAfterTextChanged { schedule() }
        binding.bodyInput.doAfterTextChanged {
            schedule()
            updateCount()
        }

        binding.tagsInput.setOnTagsChanged { if (!loading) schedule() }

        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_undo -> {
                    binding.bodyInput.onTextContextMenuItem(android.R.id.undo)
                    true
                }
                R.id.action_redo -> {
                    binding.bodyInput.onTextContextMenuItem(android.R.id.redo)
                    true
                }
                R.id.action_ai -> {
                    openAiSheet()
                    true
                }
                R.id.action_pdf -> {
                    pdfLauncher.launch(pdfFileName())
                    true
                }
                R.id.action_delete -> {
                    if (note == null) finish() else confirmDelete()
                    true
                }
                else -> false
            }
        }

        load(
            intent.getStringExtra(EXTRA_UUID) ?: savedInstanceState?.getString(EXTRA_UUID),
            intent.getBooleanExtra(EXTRA_NEW, false),
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // Catatan baru belum punya UUID di intent; simpan supaya rotasi tidak
        // membuat catatan duplikat.
        note?.uuid?.let { outState.putString(EXTRA_UUID, it) }
    }

    override fun onPause() {
        // Tag yang baru diketik tapi belum di-Enter ikut tersimpan.
        binding.tagsInput.commitPending()
        super.onPause()
        autosave.flush()
    }

    private fun load(uuid: String?, newNote: Boolean) {
        lifecycleScope.launch {
            // Catatan baru (uuid null) belum ada di database sampai ada isinya.
            val loaded = uuid?.let { catat.repo.get(it) }
            note = loaded
            binding.titleInput.setText(loaded?.title.orEmpty())
            // Simpan isi mentah apa adanya; simbol markdown jangan dibuang saat dibuka.
            binding.bodyInput.setText(loaded?.content.orEmpty())
            binding.readText.text = loaded?.let { Markdown.toPlainText(it.content) }.orEmpty()
            binding.tagsInput.tags = loaded?.tags.orEmpty()
            autosave.bumpGeneration()
            loading = false
            updateCount()
            if (newNote || loaded == null) {
                enterEditMode(binding.bodyInput, 0)
            } else {
                setReadMode()
            }
        }
    }

    private fun schedule() {
        if (loading) return
        autosave.schedule(binding.bodyInput.text.toString())
    }

    private fun persist(content: String) {
        val title = binding.titleInput.text.toString()
        val tags = binding.tagsInput.tags
        val existing = note
        // Catatan baru yang masih kosong (spasi/baris kosong saja) tidak disimpan.
        if (existing == null && !hasSavableContent(title, content, tags)) return

        val updated = (existing ?: catat.repo.blank()).copy(
            title = title,
            content = content,
            plainText = Markdown.toPlainText(content),
            tags = tags,
            updatedAt = System.currentTimeMillis(),
        )
        note = updated
        // Scope aplikasi: simpan tetap jalan walau activity diputar/ditutup.
        catat.appScope.launch {
            val saved = catat.repo.upsert(updated)
            withContext(Dispatchers.Main.immediate) {
                if (note?.uuid == saved.uuid) note = saved
            }
        }
    }

    private fun updateCount() {
        binding.charCount.text = getString(R.string.editor_char_count, binding.bodyInput.text.length)
    }

    /**
     * Mode baca: keyboard tidak muncul saat catatan dibuka. Ketuk sekali tetap
     * mode baca (bisa menggulir), ketuk dua kali baru masuk mode edit.
     */
    private fun setupTouchToEdit(view: View, onDoubleTap: (Float, Float) -> Unit) {
        val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (editMode) return false
                onDoubleTap(e.x, e.y)
                return true
            }
        })
        view.setOnTouchListener { _, event ->
            if (editMode) return@setOnTouchListener false
            detector.onTouchEvent(event)
            // Konsumsi event supaya GestureDetector menerima ACTION_UP. ScrollView
            // tetap bisa merebut gesture saat pengguna mulai menggulir (drag).
            true
        }
    }

    /**
     * Isi catatan dibaca lewat ScrollView + TextView, bukan EditText, supaya
     * gulir memakai fling/scroll bawaan Android (ada momentum dan overscroll).
     * EditText hanya dipakai saat menulis.
     */
    private fun setReadMode() {
        editMode = false
        binding.titleInput.clearFocus()
        binding.bodyInput.clearFocus()
        binding.titleInput.isFocusable = false
        binding.titleInput.isFocusableInTouchMode = false
        binding.bodyInput.isFocusable = false
        binding.bodyInput.isFocusableInTouchMode = false
        binding.readText.text = Markdown.toPlainText(binding.bodyInput.text.toString())
        binding.readScroll.visibility = View.VISIBLE
        binding.bodyInput.visibility = View.GONE
        hideKeyboard()
    }

    private fun enterEditMode(view: EditText, offset: Int) {
        editMode = true
        binding.titleInput.isFocusable = true
        binding.titleInput.isFocusableInTouchMode = true
        binding.bodyInput.isFocusable = true
        binding.bodyInput.isFocusableInTouchMode = true
        binding.bodyInput.movementMethod = ArrowKeyMovementMethod.getInstance()
        binding.readScroll.visibility = View.GONE
        binding.bodyInput.visibility = View.VISIBLE
        view.requestFocus()
        val selection = offset.coerceIn(0, view.text.length)
        view.setSelection(selection)
        view.post {
            if (view === binding.bodyInput && view.text.length == selection) {
                view.setSelection(selection)
            }
            showKeyboard(view)
        }
    }

    private fun showKeyboard(view: EditText) {
        if (!view.isFocused) view.requestFocus()
        val imm = getSystemService(InputMethodManager::class.java)
        imm.showSoftInput(view, 0)
    }

    private fun hideKeyboard() {
        val imm = getSystemService(InputMethodManager::class.java)
        imm.hideSoftInputFromWindow(binding.root.windowToken, 0)
    }

    private fun askLink() {
        val input = EditText(this).apply {
            hint = getString(R.string.link_url_hint)
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            setText("https://")
            setSelection(text.length)
        }
        val container = android.widget.FrameLayout(this).apply {
            setPadding(48, 12, 48, 0)
            addView(input)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.link_insert)
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_save) { _, _ ->
                val url = input.text.toString().trim()
                if (url.isNotEmpty()) insertLink(url)
            }
            .show()
    }

    private fun insertLink(url: String) {
        val editor = binding.bodyInput
        val start = minOf(editor.selectionStart, editor.selectionEnd).coerceAtLeast(0)
        val end = maxOf(editor.selectionStart, editor.selectionEnd).coerceAtLeast(0)
        val selected = editor.text.substring(start, end)
        val link = MarkdownInserts.link(selected, url)
        editor.text.replace(start, end, link)
        editor.setSelection((start + link.length).coerceAtMost(editor.text.length))
    }

    private fun insertAtCaret(text: String) {
        val editor = binding.bodyInput
        val at = editor.selectionStart.coerceAtLeast(0).coerceAtMost(editor.text.length)
        editor.text.insert(at, text)
        editor.setSelection((at + text.length).coerceAtMost(editor.text.length))
    }

    private fun pdfFileName(): String {
        val raw = binding.titleInput.text.toString().ifBlank { getString(R.string.pdf_default_name) }
        val safe = raw.replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').take(40).ifBlank {
            getString(R.string.pdf_default_name)
        }
        return "$safe.pdf"
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.confirm_trash_title)
            .setMessage(R.string.confirm_trash_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.yes_trash) { _, _ ->
                val uuid = note?.uuid ?: return@setPositiveButton
                lifecycleScope.launch {
                    catat.repo.trash(uuid)
                    finish()
                }
            }
            .show()
    }

    private fun openAiSheet() {
        val editor = binding.bodyInput
        val start = minOf(editor.selectionStart, editor.selectionEnd).coerceAtLeast(0)
        val end = maxOf(editor.selectionStart, editor.selectionEnd).coerceAtLeast(0)
        val selected = if (start != end) editor.text.substring(start, end) else null

        AiSheet(
            activity = this,
            noteTitle = binding.titleInput.text.toString(),
            noteText = editor.text.toString(),
            selection = selected,
            groqKey = catat.secrets.groqKey(),
            model = catat.settings.groqModel,
            onInsert = { result -> replaceSelectionOrAppend(result) },
            onOpenSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
        ).show()
    }

    private fun replaceSelectionOrAppend(text: String) {
        // Hasil AI selalu teks biasa, tapi simbol yang ditulis sengaja tetap dipertahankan.
        val plainText = Markdown.stripAiMarkdown(text)
        val editor = binding.bodyInput
        val start = minOf(editor.selectionStart, editor.selectionEnd).coerceAtLeast(0)
        val end = maxOf(editor.selectionStart, editor.selectionEnd).coerceAtLeast(0)
        if (start != end) {
            editor.text.replace(start, end, plainText)
            editor.setSelection((start + plainText.length).coerceAtMost(editor.text.length))
        } else {
            val separator = if (editor.text.isBlank()) "" else "\n\n"
            val at = editor.text.length
            editor.text.append(separator + plainText)
            editor.setSelection(editor.text.length.coerceAtLeast(at))
        }
    }

    companion object {
        private const val EXTRA_UUID = "uuid"
        private const val EXTRA_NEW = "new_note"

        fun intent(context: Context, uuid: String?, newNote: Boolean = false): Intent =
            Intent(context, EditorActivity::class.java)
                .putExtra(EXTRA_UUID, uuid)
                .putExtra(EXTRA_NEW, newNote)
    }
}
