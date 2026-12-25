package com.rrbofficial.rstarassistant.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rrbofficial.rstarassistant.data.AiCredentialStore
import com.rrbofficial.rstarassistant.databinding.ActivityAssistantChatBinding
import com.rrbofficial.rstarassistant.device.DeviceCategory
import com.rrbofficial.rstarassistant.device.DeviceContextCollector
import com.rrbofficial.rstarassistant.llm.LlmProvider
import kotlinx.coroutines.launch

class AssistantChatActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAssistantChatBinding
    private lateinit var store: AiCredentialStore
    private val viewModel: AiChatViewModel by viewModels()
    private val categoryViews = mutableMapOf<DeviceCategory, MaterialCheckBox>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityAssistantChatBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyRstarInsets(binding.root)
        binding.toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
        binding.toolbar.setNavigationOnClickListener { finish() }
        store = AiCredentialStore(this)
        binding.providerSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, LlmProvider.entries)
        binding.providerSpinner.setSelection(viewModel.state.value.provider.ordinal)
        binding.providerSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val chosen = LlmProvider.entries[position]
                if (chosen != viewModel.state.value.provider) viewModel.selectProvider(chosen)
                showProviderStatus()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        DeviceCategory.entries.forEach { category ->
            val check = MaterialCheckBox(this).apply {
                text = category.title
                isSaveEnabled = false
                setOnCheckedChangeListener { _, value -> viewModel.setCategory(category, value) }
            }
            categoryViews[category] = check
            binding.categoryContainer.addView(check, LinearLayout.LayoutParams(-1, -2))
        }
        binding.questionInput.doAfterTextChanged { viewModel.setQuestion(it?.toString().orEmpty()) }
        binding.configureButton.setOnClickListener {
            startActivity(Intent(this, AiSettingsActivity::class.java))
        }
        if (savedInstanceState == null) intent.getStringExtra("question")?.let { viewModel.setQuestion(it) }
        binding.sendButton.setOnClickListener { prepareSend() }
        binding.cancelButton.setOnClickListener { viewModel.cancel() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { render(it) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Settings may have changed the selected provider during this same activity session.
        if (!viewModel.state.value.busy) {
            val chosen = store.selectedProvider()
            if (chosen != viewModel.state.value.provider) viewModel.selectProvider(chosen)
        }
        showProviderStatus()
    }

    private fun showProviderStatus() {
        val chosen = viewModel.state.value.provider
        binding.providerStatus.text = "${store.model(chosen)} · " +
            if (store.hasKey(chosen)) "API key configured" else "API key required"
    }

    private fun prepareSend() {
        val state = viewModel.state.value
        val question = state.question.trim()
        if (state.busy) return
        if (question.isEmpty()) { toast("Enter a question."); return }
        if (!store.hasKey(state.provider)) { toast("Configure the selected AI provider first."); return }
        if (state.selectedCategories.isEmpty()) {
            viewModel.ask(state.provider, question, null)
            return
        }
        // The exact reviewed object, not a later or broader snapshot, is sent to the provider.
        val reviewed = DeviceContextCollector(this).collect(state.selectedCategories)
        val details = TextView(this).apply {
            text = "Send the question and this snapshot to ${state.provider.displayName}?\n\n${reviewed.toString(2)}"
            setTextIsSelectable(true)
            setPadding(dp(20), dp(10), dp(20), dp(10))
        }
        val scroll = ScrollView(this).apply { addView(details) }
        MaterialAlertDialogBuilder(this)
            .setTitle("Approve device information")
            .setView(scroll)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Send") { _, _ ->
                viewModel.ask(state.provider, question, reviewed)
            }.show()
    }

    private fun render(state: AiChatState) {
        if (binding.providerSpinner.selectedItemPosition != state.provider.ordinal)
            binding.providerSpinner.setSelection(state.provider.ordinal)
        if (binding.questionInput.text?.toString() != state.question)
            binding.questionInput.setText(state.question)
        categoryViews.forEach { (category, view) ->
            val value = category in state.selectedCategories
            if (view.isChecked != value) view.isChecked = value
            view.isEnabled = !state.busy
        }
        binding.questionInput.isEnabled = !state.busy
        binding.providerSpinner.isEnabled = !state.busy
        binding.configureButton.isEnabled = !state.busy
        binding.sendButton.isEnabled = !state.busy
        binding.cancelButton.isVisible = state.busy
        binding.progress.isVisible = state.busy
        binding.statusText.text = state.status
        binding.answerText.text = state.answer
        showProviderStatus()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
