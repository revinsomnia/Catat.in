package com.rvazidnazm.catatin.ui

import android.content.Context
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.rvazidnazm.catatin.R
import com.rvazidnazm.catatin.ai.AiAction
import com.rvazidnazm.catatin.ai.GROQ_MODELS
import com.rvazidnazm.catatin.ai.GroqClient
import com.rvazidnazm.catatin.ai.Prompts
import com.rvazidnazm.catatin.databinding.SheetAiBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Sheet bantuan AI: pilih aksi + model, streaming hasil Groq, lalu sisipkan ke editor.
 * Tanpa API key, sheet menampilkan ajakan ke Pengaturan.
 */
class AiSheet(
    private val activity: AppCompatActivity,
    private val noteTitle: String,
    private val noteText: String,
    private val selection: String?,
    private val groqKey: String?,
    private val model: String,
    private val onInsert: (String) -> Unit,
    private val onOpenSettings: () -> Unit,
) {

    private val dialog = BottomSheetDialog(activity)
    private val binding = SheetAiBinding.inflate(activity.layoutInflater)
    private val client = groqKey?.let { GroqClient(it) }

    private var action = AiAction.PARAPHRASE
    private var chosenModel = model
    private var job: Job? = null

    fun show() {
        dialog.setContentView(binding.root)
        buildActionChips()
        populateModelChips(GROQ_MODELS)

        if (client == null) {
            binding.resultText.setText(R.string.ai_need_key)
            binding.runButton.setText(R.string.ai_open_settings)
            binding.runButton.setOnClickListener {
                dialog.dismiss()
                onOpenSettings()
            }
            binding.insertButton.isEnabled = false
        } else {
            binding.runButton.setOnClickListener { if (job == null) run() else stop() }
            binding.insertButton.setOnClickListener {
                val result = binding.resultText.text.toString().trim()
                if (result.isNotEmpty()) {
                    onInsert(result)
                    dialog.dismiss()
                }
            }
            loadDynamicModels(client)
        }

        dialog.setOnDismissListener { stop() }
        dialog.show()
    }

    private fun buildActionChips() {
        val labels = listOf(
            AiAction.PARAPHRASE to R.string.ai_paraphrase,
            AiAction.EXPAND to R.string.ai_expand,
            AiAction.SUMMARIZE to R.string.ai_summarize,
            AiAction.CUSTOM to R.string.ai_custom,
        )
        labels.forEach { (value, label) ->
            binding.actionChips.addView(
                Chip(activity).apply {
                    text = activity.getString(label)
                    isCheckable = true
                    isChecked = value == action
                    setOnClickListener {
                        action = value
                        binding.customPrompt.visibility =
                            if (value == AiAction.CUSTOM) android.view.View.VISIBLE else android.view.View.GONE
                    }
                },
            )
        }
    }

    private fun loadDynamicModels(groqClient: GroqClient) {
        activity.lifecycleScope.launch {
            val dynamicModels = withContext(Dispatchers.IO) {
                groqClient.fetchModels()
            }
            populateModelChips(dynamicModels)
        }
    }

    private fun populateModelChips(models: List<com.rvazidnazm.catatin.ai.GroqModel>) {
        binding.modelChips.removeAllViews()
        if (chosenModel !in models.map { it.id }) {
            chosenModel = models.firstOrNull()?.id ?: GROQ_MODELS.first().id
        }
        models.forEach { groqModel ->
            binding.modelChips.addView(
                Chip(activity).apply {
                    text = groqModel.label
                    isCheckable = true
                    isChecked = groqModel.id == chosenModel
                    setOnClickListener { chosenModel = groqModel.id }
                },
            )
        }
    }

    private fun run() {
        val activeClient = client ?: return
        binding.resultText.text = ""
        binding.insertButton.isEnabled = false
        binding.runButton.setText(R.string.ai_stop)

        val prompt = Prompts.user(
            noteTitle = noteTitle,
            noteText = noteText,
            selection = selection,
            custom = binding.customPrompt.text?.toString(),
        )

        job = activity.lifecycleScope.launch {
            var received = false
            try {
                activeClient.stream(
                    model = chosenModel,
                    system = Prompts.system(action),
                    prompt = prompt,
                ).collect { delta ->
                    received = true
                    binding.resultText.append(delta)
                }
                if (!received) binding.resultText.setText(R.string.ai_empty)
            } catch (e: Exception) {
                binding.resultText.text =
                    if (e is com.rvazidnazm.catatin.ai.GroqException) {
                        e.message
                    } else {
                        activity.getString(R.string.ai_failed, e.message ?: "tidak diketahui")
                    }
            } finally {
                job = null
                binding.runButton.setText(R.string.ai_run)
                binding.insertButton.isEnabled = binding.resultText.text.isNotBlank()
            }
        }
    }

    private fun stop() {
        job?.cancel()
        job = null
        binding.runButton.setText(R.string.ai_run)
        binding.insertButton.isEnabled = binding.resultText.text.isNotBlank()
    }
}
