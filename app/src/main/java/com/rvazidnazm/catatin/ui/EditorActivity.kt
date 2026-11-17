package com.rvazidnazm.catatin.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.method.ArrowKeyMovementMethod
import android.text.method.ScrollingMovementMethod
import android.view.GestureDetector
import android.view.MotionEvent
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
import com.rvazidnazm.catatin.databinding.ActivityEditorBinding
import com.rvazidnazm.catatin.catat
import com.rvazidnazm.catatin.pdf.PdfExporter
import com.rvazidnazm.catatin.util.Images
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
        runCatching {
            contentResolver.openOutputStream(uri)?.use { out ->
                PdfExporter.export(
                    context = this,
                    title = binding.titleInput.text.toString(),
                    tags = binding.tagsInput.tags,
                    markdown = binding.bodyInput.text.toString(),
                    out = out,
                )
            }
        }.onSuccess {
            Toast.makeText(this, R.string.pdf_saved, Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, getString(R.string.pdf_failed, it.message.orEmpty()), Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        binding = ActivityEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.bodyInput.setTextSize(
            android.util.TypedValue.COMPLEX_UNIT_SP,
            catat.settings.editorTextSize.sp,
        )

        setupTouchToEdit(binding.titleInput)
        setupTouchToEdit(binding.bodyInput)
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
                    confirmDelete()
                    true
                }
                else -> false
            }
        }

        load(intent.getStringExtra(EXTRA_UUID), intent.getBooleanExtra(EXTRA_NEW, false))
    }

    override fun onPause() {
        // Tag yang baru diketik tapi belum di-Enter ikut tersimpan.
        binding.tagsInput.commitPending()
        super.onPause()
        autosave.flush()
    }

    private fun load(uuid: String?, newNote: Boolean) {
        lifecycleScope.launch {
            val loaded = if (uuid == null) {
                catat.repo.create()
            } else {
                catat.repo.get(uuid) ?: catat.repo.create()
            }
            note = loaded
            binding.titleInput.setText(loaded.title)
            binding.bodyInput.setText(Markdown.toPlainText(loaded.content))
            binding.tagsInput.tags = loaded.tags
            autosave.bumpGeneration()
            loading = false
            updateCount()
            if (newNote) {
                enterEditMode(binding.bodyInput, 0f, 0f)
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
        val current = note ?: return
        val updated = current.copy(
            title = binding.titleInput.text.toString(),
            content = content,
            plainText = Markdown.toPlainText(content),
            tags = binding.tagsInput.tags,
            updatedAt = System.currentTimeMillis(),
        )
        note = updated
        lifecycleScope.launch { catat.repo.upsert(updated) }
    }

    private fun updateCount() {
        binding.charCount.text = getString(R.string.editor_char_count, binding.bodyInput.text.length)
    }

    /**
     * Mode baca: keyboard tidak muncul saat catatan dibuka. Ketuk sekali tetap
     * mode baca (bisa menggulir), ketuk dua kali baru masuk mode edit.
     */
    private fun setupTouchToEdit(view: EditText) {
        val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (editMode) return false
                enterEditMode(view, e.x, e.y)
                return true
            }
        })
        view.setOnTouchListener { _, event ->
            if (editMode) return@setOnTouchListener false
            detector.onTouchEvent(event)
            // Biarkan view menangani gulir; tap tunggal tidak memicu edit
            // karena view belum fokus pada mode baca.
            false
        }
    }

    private fun setReadMode() {
        editMode = false
        binding.titleInput.clearFocus()
        binding.bodyInput.clearFocus()
        binding.titleInput.isFocusable = false
        binding.titleInput.isFocusableInTouchMode = false
        binding.bodyInput.isFocusable = false
        binding.bodyInput.isFocusableInTouchMode = false
        binding.bodyInput.movementMethod = ScrollingMovementMethod.getInstance()
        hideKeyboard()
    }

    private fun enterEditMode(view: EditText, x: Float, y: Float) {
        editMode = true
        binding.titleInput.isFocusable = true
        binding.titleInput.isFocusableInTouchMode = true
        binding.bodyInput.isFocusable = true
        binding.bodyInput.isFocusableInTouchMode = true
        binding.bodyInput.movementMethod = ArrowKeyMovementMethod.getInstance()
        view.requestFocus()
        val offset = view.getOffsetForPosition(x, y).coerceIn(0, view.text.length)
        view.setSelection(offset)
        view.post { showKeyboard(view) }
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
        val plainText = Markdown.toPlainText(text)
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
