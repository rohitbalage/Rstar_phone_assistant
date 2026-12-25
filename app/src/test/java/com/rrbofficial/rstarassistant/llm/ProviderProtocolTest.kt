package com.rrbofficial.rstarassistant.llm

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ProviderProtocolTest {
    @Test fun endpointsAndQuestionOnly() {
        val question = "What is the Moon?"
        for (provider in LlmProvider.entries) {
            val request = ProviderProtocol.build(provider, provider.suggestedModel, question, null)
            assertTrue(request.endpoint.startsWith("https://"))
            assertTrue(request.body.toString().contains(question))
            assertFalse(request.body.toString().contains("User-approved device snapshot"))
        }
        val openAi = ProviderProtocol.build(LlmProvider.OPENAI, "gpt-test", question, null)
        assertEquals("https://api.openai.com/v1/responses", openAi.endpoint)
        assertFalse(openAi.body.getBoolean("store"))
        assertEquals("https://api.anthropic.com/v1/messages",
            ProviderProtocol.build(LlmProvider.CLAUDE, "claude-test", question, null).endpoint)
        assertEquals("https://generativelanguage.googleapis.com/v1beta/models/gemini-test:generateContent",
            ProviderProtocol.build(LlmProvider.GEMINI, "gemini-test", question, null).endpoint)
    }

    @Test fun sendsOnlyApprovedSnapshot() {
        val snapshot = JSONObject().put("battery", JSONObject().put("charge_percent", 74))
        for (provider in LlmProvider.entries) {
            val serialized = ProviderProtocol.build(provider, provider.suggestedModel, "Explain", snapshot).body.toString()
            assertTrue(serialized.contains("User-approved device snapshot"))
            assertTrue(serialized.contains("charge_percent"))
            assertFalse(serialized.contains("serial_number"))
        }
    }

    @Test fun rejectsHostAndPathInjectionInModel() {
        listOf("../other", "model?key=x", "https://evil.example/model", "x y", "").forEach {
            assertThrows(IllegalArgumentException::class.java) {
                ProviderProtocol.build(LlmProvider.GEMINI, it, "Test", null)
            }
        }
    }

    @Test fun openAiTextAndRefusal() {
        val response = JSONObject("""{"output":[{"type":"reasoning","summary":[]},{"type":"message","content":[{"type":"output_text","text":"Answer"},{"type":"refusal","refusal":"Cannot do that"}]}]}""")
        assertEquals("Answer\nCannot do that", ProviderProtocol.parse(LlmProvider.OPENAI, response))
    }

    @Test fun claudeTextSkipsThinking() {
        val response = JSONObject("""{"content":[{"type":"thinking","thinking":"private"},{"type":"text","text":"Answer"}]}""")
        assertEquals("Answer", ProviderProtocol.parse(LlmProvider.CLAUDE, response))
    }

    @Test fun geminiTextSkipsThoughts() {
        val response = JSONObject("""{"candidates":[{"content":{"parts":[{"text":"not final","thought":true},{"text":"Answer"}]}}]}""")
        assertEquals("Answer", ProviderProtocol.parse(LlmProvider.GEMINI, response))
    }

    @Test fun noTextIsAnError() {
        for (provider in LlmProvider.entries)
            assertThrows(IllegalStateException::class.java) { ProviderProtocol.parse(provider, JSONObject()) }
    }

    @Test fun configToStringNeverShowsKey() {
        val config = AiConfig(LlmProvider.OPENAI, "gpt-test", "private-test-token")
        assertFalse(config.toString().contains("private-test-token"))
    }
}
