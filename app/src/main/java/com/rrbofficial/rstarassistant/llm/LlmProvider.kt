package com.rrbofficial.rstarassistant.llm

enum class LlmProvider(val displayName: String, val suggestedModel: String, val keyUrl: String) {
    OPENAI("OpenAI", "gpt-6.1-terra", "https://platform.openai.com/api-keys"),
    CLAUDE("Claude (Anthropic)", "claude-haiku-5-5", "https://platform.claude.com/settings/keys"),
    GEMINI("Google Gemini", "gemini-3.5-flash-lite", "https://aistudio.google.com/apikey");

    override fun toString() = displayName
}

data class AiConfig(val provider: LlmProvider, val model: String, val apiKey: String) {
    // Never include the key in diagnostic strings.
    override fun toString() = "AiConfig(provider=$provider, model=$model, apiKey=[redacted])"
}
