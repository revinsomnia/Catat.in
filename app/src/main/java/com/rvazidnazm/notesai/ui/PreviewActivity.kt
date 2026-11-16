package com.rvazidnazm.notesai.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.method.LinkMovementMethod
import androidx.appcompat.app.AppCompatActivity
import com.rvazidnazm.notesai.databinding.ActivityPreviewBinding
import com.rvazidnazm.notesai.util.MarkwonFactory

class PreviewActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityPreviewBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }

        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        binding.toolbar.title = title.ifBlank { getString(com.rvazidnazm.notesai.R.string.preview) }

        val markwon = MarkwonFactory.create(this)
        binding.previewText.text = MarkwonFactory.render(
            markwon,
            intent.getStringExtra(EXTRA_CONTENT).orEmpty(),
            this,
        )
        binding.previewText.movementMethod = LinkMovementMethod.getInstance()
    }

    companion object {
        const val EXTRA_CONTENT = "content"
        const val EXTRA_TITLE = "title"

        fun intent(context: Context, title: String, content: String): Intent =
            Intent(context, PreviewActivity::class.java)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_CONTENT, content)
    }
}
