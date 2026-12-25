package com.rrbofficial.rstarassistant.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rrbofficial.rstarassistant.data.AiCredentialStore
import com.rrbofficial.rstarassistant.device.DeviceCategory
import com.rrbofficial.rstarassistant.llm.LlmGateway
import com.rrbofficial.rstarassistant.llm.LlmProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class AiChatState(
    val provider: LlmProvider,
    val question: String = "",
    val selectedCategories: Set<DeviceCategory> = emptySet(),
    val busy: Boolean = false,
    val status: String = "",
    val answer: String = ""
)

class AiChatViewModel(app: Application) : AndroidViewModel(app) {
    private val store = AiCredentialStore(app)
    private val gateway = LlmGateway()
    private val mutable = MutableStateFlow(AiChatState(store.selectedProvider()))
    val state = mutable.asStateFlow()
    private var task: Job? = null

    fun selectProvider(provider: LlmProvider) {
        if (mutable.value.busy) return
        store.select(provider)
        mutable.update { it.copy(provider = provider, status = "", answer = "") }
    }
    fun setQuestion(text: String) {
        if (!mutable.value.busy && mutable.value.question != text) mutable.update { it.copy(question = text) }
    }
    fun setCategory(category: DeviceCategory, selected: Boolean) {
        if (!mutable.value.busy) mutable.update {
            it.copy(selectedCategories = if (selected) it.selectedCategories + category else it.selectedCategories - category)
        }
    }

    fun ask(provider: LlmProvider, question: String, reviewedContext: JSONObject?) {
        if (mutable.value.busy || question.isBlank()) return
        mutable.update { it.copy(provider = provider, busy = true, status = "Waiting for ${provider.displayName}…", answer = "") }
        task = viewModelScope.launch {
            try {
                val config = withContext(Dispatchers.IO) { store.config(provider) }
                val answer = gateway.ask(config, question, reviewedContext)
                mutable.update { it.copy(answer = answer, status = "Response from ${provider.displayName} · ${config.model}") }
            } catch (cancelled: CancellationException) {
                mutable.update { it.copy(status = "Cancelled. The provider may already have processed the request.") }
                throw cancelled
            } catch (e: IllegalStateException) {
                val safe = e.message?.takeIf {
                    it.startsWith("Provider ") || it.startsWith("The provider returned") ||
                        it.startsWith("Configure this") || it.startsWith("Saved key cannot")
                }
                mutable.update { it.copy(status = safe ?: "The request could not be completed.") }
            } catch (_: Exception) {
                mutable.update { it.copy(status = "Request failed. Check your connection, API configuration and provider availability.") }
            } finally {
                // Require a fresh opt-in for device context on the next question.
                mutable.update { it.copy(busy = false, selectedCategories = emptySet()) }
            }
        }
    }

    fun cancel() {
        if (mutable.value.busy) {
            mutable.update { it.copy(status = "Cancelling…") }
            task?.cancel()
        }
    }
}
