package com.rvazidnazm.notesai.ui

import android.content.Context
import android.text.InputType
import android.util.AttributeSet
import android.view.Gravity
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.rvazidnazm.notesai.R
import com.rvazidnazm.notesai.util.Tags

/** Deretan chip tag + kolom tambah tag. Urutan tag dipertahankan sesuai input. */
class TagInputView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    private val chips = ChipGroup(context).apply {
        isSingleLine = false
        chipSpacingVertical = 6
        chipSpacingHorizontal = 6
    }

    private val input = EditText(context).apply {
        hint = context.getString(R.string.tag_hint)
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        imeOptions = EditorInfo.IME_ACTION_DONE
        maxLines = 1
        textSize = 13f
        setBackgroundResource(R.drawable.bg_field)
        setPadding(28, 10, 28, 10)
    }

    private var changeListener: ((List<String>) -> Unit)? = null

    var tags: List<String> = emptyList()
        set(value) {
            if (field == value) return
            field = value
            render()
            changeListener?.invoke(value)
        }

    init {
        orientation = VERTICAL
        gravity = Gravity.START
        addView(chips)
        addView(input, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                commit()
                true
            } else {
                false
            }
        }

        // Ketikan yang belum ditekan "Done" tetap disimpan: saat fokus pindah, Enter ditekan,
        // atau activity dijeda.
        input.setOnFocusChangeListener { _, hasFocus -> if (!hasFocus) commit() }
        input.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_ENTER) {
                commit()
                true
            } else {
                false
            }
        }
    }

    /** Simpan teks tag yang masih di kolom input (dipanggil sebelum activity dijeda). */
    fun commitPending() = commit()

    fun setOnTagsChanged(listener: (List<String>) -> Unit) {
        changeListener = listener
    }

    private fun commit() {
        val raw = input.text.toString()
        if (raw.isBlank()) return
        val merged = (tags + Tags.parse(raw)).distinct()
        input.setText("")
        if (merged != tags) tags = merged
    }

    private fun render() {
        chips.removeAllViews()
        for (tag in tags) {
            val chip = Chip(context).apply {
                text = tag
                isCloseIconVisible = true
                setOnCloseIconClickListener { tags = tags - tag }
            }
            chips.addView(chip)
        }
    }
}
