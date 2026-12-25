package com.rrbofficial.rstarassistant.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rrbofficial.rstarassistant.data.AiCredentialStore
import com.rrbofficial.rstarassistant.databinding.ActivityAiSettingsBinding
import com.rrbofficial.rstarassistant.llm.LlmProvider

class AiSettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAiSettingsBinding
    private lateinit var store: AiCredentialStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        binding = ActivityAiSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyRstarInsets(binding.root)
        binding.toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
        binding.toolbar.setNavigationOnClickListener { finish() }
        store = AiCredentialStore(this)
        binding.providerSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, LlmProvider.entries)
        binding.providerSpinner.setSelection(store.selectedProvider().ordinal)
        binding.providerSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                loadProvider()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        binding.saveButton.setOnClickListener {
            val key = binding.keyInput.text?.toString().orEmpty()
            try {
                store.save(provider(), binding.modelInput.text?.toString()?.trim().orEmpty(),
                    key, binding.rememberKey.isChecked)
                binding.keyInput.text?.clear()
                loadProvider()
                toast("Provider configuration saved. Test with Ask Rstar.")
            } catch (error: IllegalArgumentException) {
                toast(error.message ?: "Invalid configuration.")
            } catch (error: IllegalStateException) {
                toast(error.message?.takeIf { it.startsWith("Saved key") || it.startsWith("Could not") } ?: "Unable to save configuration.")
            } catch (_: Exception) {
                toast("Unable to securely save the key on this device.")
            }
        }
        binding.removeButton.setOnClickListener {
            val chosen = provider()
            MaterialAlertDialogBuilder(this).setTitle("Remove key?")
                .setMessage("Remove the locally configured key for ${chosen.displayName}? To revoke the key itself, use the provider's account dashboard.")
                .setNegativeButton("Cancel", null).setPositiveButton("Remove") { _, _ ->
                    try { store.clear(chosen); loadProvider(); toast("Key removed.") }
                    catch (_: Exception) { toast("Could not remove the stored key.") }
                }.show()
        }
        binding.getKeyButton.setOnClickListener {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(provider().keyUrl))) }
            catch (_: Exception) { toast("Open the provider's API dashboard in your browser.") }
        }
        loadProvider()
    }

    private fun provider() = LlmProvider.entries[binding.providerSpinner.selectedItemPosition.coerceIn(0, LlmProvider.entries.lastIndex)]
    private fun loadProvider() {
        val choice = provider()
        binding.modelInput.setText(store.model(choice))
        binding.keyInput.text?.clear()
        binding.rememberKey.isChecked = store.persisted(choice)
        binding.keyStatus.text = when {
            store.persisted(choice) -> "Encrypted local key saved. Leave blank to keep it."
            store.hasKey(choice) -> "Key held in memory. Leave blank to keep it."
            else -> "No API key configured."
        }
        binding.removeButton.isEnabled = store.hasKey(choice)
    }
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
