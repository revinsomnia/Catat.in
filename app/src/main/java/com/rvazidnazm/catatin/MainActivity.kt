package com.rvazidnazm.catatin

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rvazidnazm.catatin.data.Filter
import com.rvazidnazm.catatin.data.SortMode
import com.rvazidnazm.catatin.data.displayTitle
import com.rvazidnazm.catatin.databinding.ActivityMainBinding
import com.rvazidnazm.catatin.ui.EditorActivity
import com.rvazidnazm.catatin.ui.NoteAdapter
import com.rvazidnazm.catatin.util.Tags
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: NoteAdapter
    private var filter = Filter.ALL
    private var query = ""
    private var tagFilter: String? = null
    private val searchHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        adapter = NoteAdapter(
            onClick = { startActivity(EditorActivity.intent(this, it.uuid)) },
            onLongClick = { showActions(it) },
        )
        binding.notesList.layoutManager = LinearLayoutManager(this)
        binding.notesList.adapter = adapter

        binding.fabNew.setOnClickListener {
            // Catatan baru tidak dibuat di database sampai ada isi yang diketik.
            startActivity(EditorActivity.intent(this, null, newNote = true))
        }

        binding.searchInput.doAfterTextChanged { text ->
            searchHandler.removeCallbacksAndMessages(null)
            searchHandler.postDelayed({
                query = text?.toString().orEmpty()
                reload()
            }, 250)
        }

        buildFilterChips()

        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_sort -> {
                    showSortDialog()
                    true
                }
                R.id.action_settings -> {
                    startActivity(Intent(this, SettingsActivity::class.java))
                    true
                }
                R.id.action_empty_trash -> {
                    confirmEmptyTrash()
                    true
                }
                else -> false
            }
        }

        updateTrashMenu()
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun buildFilterChips() {
        binding.filterChips.removeAllViews()
        listOf(
            Filter.ALL to R.string.filter_all,
            Filter.FAVORITE to R.string.filter_favorite,
            Filter.ARCHIVED to R.string.filter_archived,
            Filter.TRASH to R.string.filter_trash,
        ).forEach { (value, label) ->
                val chip = Chip(this).apply {
                    text = getString(label)
                    isCheckable = true
                    isChecked = value == filter
                    setOnClickListener {
                        filter = value
                        tagFilter = null
                        updateTrashMenu()
                        reload()
                    }
                }
                binding.filterChips.addView(chip)
            }
    }

    private fun reload() {
        lifecycleScope.launch {
            val notes = catat.repo.list(query, filter, catat.settings.sort, tagFilter)
            adapter.submitList(notes)
            binding.emptyText.visibility = if (notes.isEmpty()) View.VISIBLE else View.GONE
            renderTagChips(catat.repo.allTags())
        }
    }

    private fun renderTagChips(tags: List<String>) {
        binding.tagChips.removeAllViews()
        binding.tagScroll.visibility = if (tags.isEmpty()) View.GONE else View.VISIBLE
        if (tags.isEmpty()) return

        binding.tagChips.addView(
            Chip(this).apply {
                text = getString(R.string.filter_all_tags)
                isCheckable = true
                isChecked = tagFilter == null
                setOnClickListener {
                    tagFilter = null
                    reload()
                }
            },
        )

        tags.forEach { tag ->
            binding.tagChips.addView(
                Chip(this).apply {
                    text = "#${Tags.leaf(tag)}"
                    isCheckable = true
                    isChecked = tagFilter == tag
                    setOnClickListener {
                        tagFilter = if (tagFilter == tag) null else tag
                        reload()
                    }
                },
            )
        }
    }

    private fun showSortDialog() {
        val modes = listOf(
            SortMode.UPDATED_DESC to R.string.sort_updated_desc,
            SortMode.UPDATED_ASC to R.string.sort_updated_asc,
            SortMode.CREATED_DESC to R.string.sort_created_desc,
            SortMode.TITLE_ASC to R.string.sort_title_asc,
        )
        val labels = modes.map { getString(it.second) }.toTypedArray()
        val checked = modes.indexOfFirst { it.first == catat.settings.sort }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.sort)
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                catat.settings.sort = modes[which].first
                dialog.dismiss()
                reload()
            }
            .show()
    }

    private fun showActions(note: com.rvazidnazm.catatin.data.Note) {
        val actions = mutableListOf<Pair<String, () -> Unit>>()
        actions += getString(R.string.action_pin) to {
            update(note.copy(isPinned = !note.isPinned))
        }
        actions += getString(R.string.action_archive) to {
            update(note.copy(isArchived = !note.isArchived, isPinned = false))
        }
        if (note.isTrashed) {
            actions += getString(R.string.action_restore) to {
                update(note.copy(isTrashed = false, trashedAt = null))
            }
            actions += getString(R.string.action_delete_permanent) to {
                confirmDelete(note.uuid)
            }
        } else {
            actions += getString(R.string.action_duplicate) to {
                lifecycleScope.launch {
                    catat.repo.duplicate(note.uuid)
                    reload()
                }
            }
            actions += getString(R.string.action_trash) to {
                update(note.copy(isTrashed = true, isPinned = false, trashedAt = System.currentTimeMillis()))
            }
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(note.displayTitle())
            .setItems(actions.map { it.first }.toTypedArray()) { _, which ->
                actions[which].second.invoke()
            }
            .show()
    }

    private fun update(note: com.rvazidnazm.catatin.data.Note) {
        lifecycleScope.launch {
            catat.repo.upsert(note.copy(updatedAt = System.currentTimeMillis()))
            reload()
        }
    }

    private fun confirmDelete(uuid: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.confirm_delete_title)
            .setMessage(R.string.confirm_delete_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.yes_delete) { _, _ ->
                lifecycleScope.launch {
                    catat.repo.delete(uuid)
                    reload()
                }
            }
            .show()
    }

    private fun updateTrashMenu() {
        val trash = filter == Filter.TRASH
        binding.toolbar.menu.findItem(R.id.action_sort)?.isVisible = !trash
        binding.toolbar.menu.findItem(R.id.action_empty_trash)?.isVisible = trash
    }

    private fun confirmEmptyTrash() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.confirm_empty_trash_title)
            .setMessage(R.string.confirm_empty_trash_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.yes_delete) { _, _ ->
                lifecycleScope.launch {
                    catat.repo.emptyTrash()
                    reload()
                }
            }
            .show()
    }
}
