package com.rvazidnazm.notesai

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rvazidnazm.notesai.ai.GroqClient
import com.rvazidnazm.notesai.data.TextSize
import com.rvazidnazm.notesai.data.ThemeMode
import com.rvazidnazm.notesai.databinding.ActivitySettingsBinding
import com.rvazidnazm.notesai.ui.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }

        buildThemeChips()
        buildSizeChips()

        binding.groqKeyInput.setText(nota.secrets.groqKey().orEmpty())

        binding.saveKey.setOnClickListener {
            val key = binding.groqKeyInput.text.toString().trim()
            if (key.isEmpty()) {
                Toast.makeText(this, R.string.settings_key_empty, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            nota.secrets.saveGroqKey(key)
            Toast.makeText(this, R.string.settings_key_saved, Toast.LENGTH_SHORT).show()
        }

        binding.clearKey.setOnClickListener {
            nota.secrets.clear()
            binding.groqKeyInput.setText("")
            Toast.makeText(this, R.string.settings_key_cleared, Toast.LENGTH_SHORT).show()
        }

        binding.testKey.setOnClickListener {
            val key = nota.secrets.groqKey()
            if (key == null) {
                Toast.makeText(this, R.string.settings_key_empty, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            binding.testKey.isEnabled = false
            lifecycleScope.launch {
                val error = withContext(Dispatchers.IO) { GroqClient(key).testKey() }
                binding.testKey.isEnabled = true
                Toast.makeText(
                    this@SettingsActivity,
                    error ?: getString(R.string.settings_key_ok),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }

        binding.clearData.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_clear_data)
                .setMessage(R.string.settings_clear_data_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.yes_delete) { _, _ ->
                    lifecycleScope.launch {
                        nota.repo.clearAll()
                        Toast.makeText(this@SettingsActivity, R.string.settings_data_cleared, Toast.LENGTH_SHORT).show()
                        finish()
                    }
                }
                .show()
        }

        showStorageInfo()
    }

    private fun buildThemeChips() {
        val options = listOf(
            ThemeMode.LIGHT to R.string.settings_theme_light,
            ThemeMode.DARK to R.string.settings_theme_dark,
            ThemeMode.SYSTEM to R.string.settings_theme_system,
        )
        options.forEach { (value, label) ->
            binding.themeChips.addView(
                Chip(this).apply {
                    text = getString(label)
                    isCheckable = true
                    isChecked = nota.settings.theme == value
                    setOnClickListener {
                        nota.settings.theme = value
                        nota.settings.applyTheme()
                        recreate()
                    }
                },
            )
        }
    }

    private fun buildSizeChips() {
        val options = listOf(
            TextSize.SM to R.string.settings_size_small,
            TextSize.MD to R.string.settings_size_medium,
            TextSize.LG to R.string.settings_size_large,
        )
        options.forEach { (value, label) ->
            binding.sizeChips.addView(
                Chip(this).apply {
                    text = getString(label)
                    isCheckable = true
                    isChecked = nota.settings.editorTextSize == value
                    setOnClickListener { nota.settings.editorTextSize = value }
                },
            )
        }
    }

    private fun showStorageInfo() {
        lifecycleScope.launch {
            val counts = nota.repo.counts()
            binding.storageInfo.text = getString(
                R.string.settings_storage_info,
                counts.all,
                counts.archived,
                counts.trash,
            ) + "\n" + Fmt.plural(nota.repo.allTags().size, getString(R.string.settings_tags_word))
        }
    }
}
