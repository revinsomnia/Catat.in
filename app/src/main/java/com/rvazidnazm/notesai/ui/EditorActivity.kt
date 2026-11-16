package com.rvazidnazm.notesai.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rvazidnazm.notesai.R
import com.rvazidnazm.notesai.SettingsActivity
import com.rvazidnazm.notesai.data.Autosave
import com.rvazidnazm.notesai.data.Note
import com.rvazidnazm.notesai.databinding.ActivityEditorBinding
import com.rvazidnazm.notesai.nota
import com.rvazidnazm.notesai.pdf.PdfExporter
import com.rvazidnazm.notesai.util.Images
import com.rvazidnazm.notesai.util.Markdown
import com.rvazidnazm.notesai.util.MarkdownInserts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EditorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditorBinding
    private lateinit var autosave: Autosave
    private val handler = Handler(Looper.getMainLooper())

    private var note: Note? = null
    private var loading = true

    private val imagePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val name = withContext(Dispatchers.IO) { Images.copyFrom(this@EditorActivity, uri) }
            if (name == null) {
                Toast.makeText(this@EditorActivity, R.string.image_failed, Toast.LENGTH_SHORT).show()
            } else {
                insertAtCaret(Images.snippet(name))
            }
        }
    }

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
        binding = ActivityEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.bodyInput.setTextSize(
            android.util.TypedValue.COMPLEX_UNIT_SP,
            nota.settings.editorTextSize.sp,
        )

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

        FormatBar.attach(
            binding.formatBar,
            binding.bodyInput,
            onLink = { askLink() },
            onImage = { imagePicker.launch(arrayOf("image/*")) },
        )

        binding.tagsInput.setOnTagsChanged { if (!loading) schedule() }

        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_preview -> {
                    startActivity(
                        Intent(this, PreviewActivity::class.java)
                            .putExtra(PreviewActivity.EXTRA_CONTENT, binding.bodyInput.text.toString())
                            .putExtra(PreviewActivity.EXTRA_TITLE, binding.titleInput.text.toString()),
                    )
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
                R.id.action_image -> {
                    imagePicker.launch(arrayOf("image/*"))
                    true
                }
                R.id.action_delete -> {
                    confirmDelete()
                    true
                }
                else -> false
            }
        }

        load(intent.getStringExtra(EXTRA_UUID))
    }

    override fun onPause() {
        super.onPause()
        autosave.flush()
    }

    private fun load(uuid: String?) {
        lifecycleScope.launch {
            val loaded = if (uuid == null) {
                nota.repo.create()
            } else {
                nota.repo.get(uuid) ?: nota.repo.create()
            }
            note = loaded
            binding.titleInput.setText(loaded.title)
            binding.bodyInput.setText(loaded.content)
            binding.tagsInput.tags = loaded.tags
            autosave.bumpGeneration()
            loading = false
            updateCount()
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
        lifecycleScope.launch { nota.repo.upsert(updated) }
    }

    private fun updateCount() {
        binding.charCount.text = getString(R.string.editor_char_count, binding.bodyInput.text.length)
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
            .setTitle(R.string.confirm_delete_title)
            .setMessage(R.string.confirm_delete_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.yes_delete) { _, _ ->
                val uuid = note?.uuid ?: return@setPositiveButton
                lifecycleScope.launch {
                    nota.repo.delete(uuid)
                    finish()
                }
            }
            .show()
    }

    private fun toastBelumTersedia(label: Int) {
        Toast.makeText(this, getString(R.string.belum_tersedia, getString(label)), Toast.LENGTH_SHORT).show()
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
            groqKey = nota.secrets.groqKey(),
            model = nota.settings.groqModel,
            onInsert = { result -> replaceSelectionOrAppend(result) },
            onOpenSettings = { startActivity(Intent(this, SettingsActivity::class.java)) },
        ).show()
    }

    private fun replaceSelectionOrAppend(text: String) {
        val editor = binding.bodyInput
        val start = minOf(editor.selectionStart, editor.selectionEnd).coerceAtLeast(0)
        val end = maxOf(editor.selectionStart, editor.selectionEnd).coerceAtLeast(0)
        if (start != end) {
            editor.text.replace(start, end, text)
            editor.setSelection((start + text.length).coerceAtMost(editor.text.length))
        } else {
            val separator = if (editor.text.isBlank()) "" else "\n\n"
            val at = editor.text.length
            editor.text.append(separator + text)
            editor.setSelection(editor.text.length.coerceAtLeast(at))
        }
    }

    companion object {
        private const val EXTRA_UUID = "uuid"

        fun intent(context: Context, uuid: String?): Intent =
            Intent(context, EditorActivity::class.java).putExtra(EXTRA_UUID, uuid)
    }
}
