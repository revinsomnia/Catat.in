package com.rvazidnazm.catatin.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.rvazidnazm.catatin.data.Note
import com.rvazidnazm.catatin.data.displayTitle
import com.rvazidnazm.catatin.databinding.ItemNoteBinding

class NoteAdapter(
    private val onClick: (Note) -> Unit,
    private val onLongClick: (Note) -> Unit,
) : ListAdapter<Note, NoteAdapter.Holder>(DIFF) {

    class Holder(val binding: ItemNoteBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemNoteBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val note = getItem(position)
        val binding = holder.binding
        binding.noteTitle.text = note.displayTitle()
        binding.noteSnippet.text = Fmt.snippet(note.plainText).ifBlank { "Belum ada isi." }
        binding.noteTime.text = Fmt.relative(System.currentTimeMillis(), note.updatedAt)
        binding.noteTags.text = note.tags.joinToString("  ") { "#$it" }
        binding.pinIcon.visibility = if (note.isPinned) android.view.View.VISIBLE else android.view.View.GONE
        binding.root.setOnClickListener { onClick(note) }
        binding.root.setOnLongClickListener {
            onLongClick(note)
            true
        }
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<Note>() {
            override fun areItemsTheSame(oldItem: Note, newItem: Note) = oldItem.uuid == newItem.uuid
            override fun areContentsTheSame(oldItem: Note, newItem: Note) = oldItem == newItem
        }
    }
}
