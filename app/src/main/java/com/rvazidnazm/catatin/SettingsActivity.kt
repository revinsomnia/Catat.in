package com.rvazidnazm.catatin

import android.os.Bundle
import android.text.InputType
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rvazidnazm.catatin.ai.GROQ_MODELS
import com.rvazidnazm.catatin.ai.GroqClient
import com.rvazidnazm.catatin.data.BackupManager
import com.rvazidnazm.catatin.data.SortMode
import com.rvazidnazm.catatin.data.TextSize
import com.rvazidnazm.catatin.data.ThemeMode
import com.rvazidnazm.catatin.databinding.ActivitySettingsBinding
import com.rvazidnazm.catatin.ui.Fmt
import com.rvazidnazm.catatin.util.Images
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private var keyVisible = false

    private val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val error = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        BackupManager.export(catat.repo.db, Images.dir(this@SettingsActivity), out)
                    }
                }.exceptionOrNull()
            }
            Toast.makeText(
                this@SettingsActivity,
                if (error == null) getString(R.string.settings_backup_done) else getString(R.string.ai_failed, error.message.orEmpty()),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openInputStream(uri)?.use { input ->
                        BackupManager.import(catat.repo.db, Images.dir(this@SettingsActivity), input)
                    }
                }
            }
            outcome.onSuccess { result ->
                if (result == null) {
                    Toast.makeText(this@SettingsActivity, R.string.settings_backup_failed, Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(
                        this@SettingsActivity,
                        getString(R.string.settings_backup_restored, result.imported, result.skipped),
                        Toast.LENGTH_LONG,
                    ).show()
                    showStorageInfo()
                }
            }.onFailure { error ->
                Toast.makeText(
                    this@SettingsActivity,
                    getString(R.string.ai_failed, error.message.orEmpty()),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }

        buildThemeChips()
        buildSizeChips()
        buildSortChips()
        buildModelChips(GROQ_MODELS)

        binding.groqKeyInput.setText(catat.secrets.groqKey().orEmpty())
        binding.toggleKey.setOnClickListener { toggleKeyVisibility() }
        loadDynamicModels()

        binding.saveKey.setOnClickListener {
            val key = binding.groqKeyInput.text.toString().trim()
            if (key.isEmpty()) {
                Toast.makeText(this, R.string.settings_key_empty, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            catat.secrets.saveGroqKey(key)
            Toast.makeText(this, R.string.settings_key_saved, Toast.LENGTH_SHORT).show()
            loadDynamicModels()
        }

        binding.clearKey.setOnClickListener {
            catat.secrets.clear()
            binding.groqKeyInput.setText("")
            Toast.makeText(this, R.string.settings_key_cleared, Toast.LENGTH_SHORT).show()
        }

        binding.testKey.setOnClickListener {
            val key = catat.secrets.groqKey()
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

        binding.exportBackup.setOnClickListener {
            exportLauncher.launch("catatin-backup.zip")
        }

        binding.importBackup.setOnClickListener {
            importLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
        }

        binding.clearData.setOnClickListener {            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_clear_data)
                .setMessage(R.string.settings_clear_data_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.yes_delete) { _, _ ->
                    lifecycleScope.launch {
                        catat.repo.clearAll()
                        Toast.makeText(this@SettingsActivity, R.string.settings_data_cleared, Toast.LENGTH_SHORT).show()
                        finish()
                    }
                }
                .show()
        }

        showStorageInfo()
    }

    private fun toggleKeyVisibility() {
        keyVisible = !keyVisible
        binding.groqKeyInput.inputType = if (keyVisible) {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        } else {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        binding.groqKeyInput.setSelection(binding.groqKeyInput.text.length)
        binding.toggleKey.setImageResource(
            if (keyVisible) R.drawable.ic_visibility else R.drawable.ic_visibility_off,
        )
        binding.toggleKey.contentDescription = getString(
            if (keyVisible) R.string.settings_hide_key else R.string.settings_show_key,
        )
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
                    isChecked = catat.settings.theme == value
                    setOnClickListener {
                        catat.settings.theme = value
                        catat.settings.applyTheme()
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
                    isChecked = catat.settings.editorTextSize == value
                    setOnClickListener { catat.settings.editorTextSize = value }
                },
            )
        }
    }

    private fun buildSortChips() {
        val options = listOf(
            SortMode.UPDATED_DESC to R.string.sort_updated_desc,
            SortMode.UPDATED_ASC to R.string.sort_updated_asc,
            SortMode.CREATED_DESC to R.string.sort_created_desc,
            SortMode.TITLE_ASC to R.string.sort_title_asc,
        )
        options.forEach { (value, label) ->
            binding.sortChips.addView(
                Chip(this).apply {
                    text = getString(label)
                    isCheckable = true
                    isChecked = catat.settings.sort == value
                    setOnClickListener { catat.settings.sort = value }
                },
            )
        }
    }

    private fun loadDynamicModels() {
        val key = catat.secrets.groqKey() ?: return
        lifecycleScope.launch {
            val models = withContext(Dispatchers.IO) {
                GroqClient(key).fetchModels()
            }
            buildModelChips(models)
        }
    }

    private fun buildModelChips(models: List<com.rvazidnazm.catatin.ai.GroqModel>) {
        binding.modelChips.removeAllViews()
        models.forEach { groqModel ->
            binding.modelChips.addView(
                Chip(this).apply {
                    text = groqModel.label
                    isCheckable = true
                    isChecked = catat.settings.groqModel == groqModel.id
                    setOnClickListener { catat.settings.groqModel = groqModel.id }
                },
            )
        }
    }

    private fun showStorageInfo() {
        lifecycleScope.launch {
            val counts = catat.repo.counts()
            binding.storageInfo.text = getString(
                R.string.settings_storage_info,
                counts.all,
                counts.archived,
                counts.trash,
            ) + "\n" + Fmt.plural(catat.repo.allTags().size, getString(R.string.settings_tags_word))
        }
    }
}
