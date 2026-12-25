package com.rrbofficial.rstarassistant.llm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Direct HTTPS requests only; no proxy, no app-wide secret, no automatic retry. */
class LlmGateway {
    suspend fun ask(config: AiConfig, question: String, approvedContext: JSONObject?): String =
        withContext(Dispatchers.IO) {
            val request = ProviderProtocol.build(config.provider, config.model, question, approvedContext)
            val bytes = request.body.toString().toByteArray(Charsets.UTF_8)
            val connection = URL(request.endpoint).openConnection() as HttpsURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.useCaches = false
                connection.connectTimeout = 15_000
                connection.readTimeout = 60_000
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("Accept", "application/json")
                when (config.provider) {
                    LlmProvider.OPENAI -> connection.setRequestProperty("Authorization", "Bearer ${config.apiKey}")
                    LlmProvider.CLAUDE -> {
                        connection.setRequestProperty("x-api-key", config.apiKey)
                        connection.setRequestProperty("anthropic-version", "2026-10-21")
                    }
                    LlmProvider.GEMINI -> connection.setRequestProperty("x-goog-api-key", config.apiKey)
                }
                currentCoroutineContext().ensureActive()
                connection.outputStream.use { it.write(bytes) }
                val status = connection.responseCode
                if (status !in 200..299) {
                    // Do not show raw response bodies: they may contain personal information.
                    throw IllegalStateException(when (status) {
                        HttpURLConnection.HTTP_UNAUTHORIZED, HttpURLConnection.HTTP_FORBIDDEN ->
                            "Provider rejected access (HTTP $status). Check your key and model permissions."
                        429 -> "Provider usage limit reached (HTTP 429). Check quota and billing."
                        400, 404 -> "Provider rejected the request (HTTP $status). Check the exact model ID."
                        else -> "Provider request failed (HTTP $status). Try again later."
                    })
                }
                val response = connection.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (out.size() + count > 2 * 1024 * 1024) throw IllegalStateException("Provider response exceeded the app limit.")
                        out.write(buffer, 0, count)
                    }
                    JSONObject(out.toString("UTF-8"))
                }
                ProviderProtocol.parse(config.provider, response)
            } finally {
                connection.disconnect()
            }
        }
}
