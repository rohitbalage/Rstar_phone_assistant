package com.rrbofficial.rstarassistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.rrbofficial.rstarassistant.llm.AiConfig
import com.rrbofficial.rstarassistant.llm.LlmProvider
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Optional user-owned credentials. Nothing is shipped in the APK.
 * The default is process-memory only; opt-in persistent keys use Android Keystore AES-GCM.
 * All app components share one process; the wake listener never reads credentials.
 */
class AiCredentialStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("ai_config", Context.MODE_PRIVATE)

    fun selectedProvider(): LlmProvider = runCatching {
        LlmProvider.valueOf(prefs.getString("selected_provider", LlmProvider.OPENAI.name)!!)
    }.getOrDefault(LlmProvider.OPENAI)

    fun select(provider: LlmProvider) {
        prefs.edit().putString("selected_provider", provider.name).apply()
    }

    fun model(provider: LlmProvider): String =
        prefs.getString("model_${provider.name}", provider.suggestedModel) ?: provider.suggestedModel

    fun persisted(provider: LlmProvider): Boolean = prefs.contains(blobName(provider))

    @Synchronized
    fun hasKey(provider: LlmProvider): Boolean = synchronized(LOCK) {
        sessionKeys.containsKey(provider) || persisted(provider)
    }

    fun save(provider: LlmProvider, model: String, enteredKey: String, remember: Boolean) = synchronized(LOCK) {
        require(MODEL_PATTERN.matches(model)) { "Use an exact model ID, without spaces or slashes." }
        val key = if (enteredKey.isNotBlank()) enteredKey.trim() else loadKey(provider)
        require(!key.isNullOrBlank() && key.length <= 2048 && key.none { it.isWhitespace() || it.isISOControl() }) {
            "Enter a valid provider API key."
        }
        val editor = prefs.edit().putString("model_${provider.name}", model).putString("selected_provider", provider.name)
        if (remember) {
            val encoded = encrypt(provider, key)
            check(editor.putString(blobName(provider), encoded).commit()) { "Could not save configuration." }
            sessionKeys.remove(provider)
        } else {
            check(editor.remove(blobName(provider)).commit()) { "Could not save configuration." }
            sessionKeys[provider] = key
        }
    }

    fun clear(provider: LlmProvider) = synchronized(LOCK) {
        sessionKeys.remove(provider)
        check(prefs.edit().remove(blobName(provider)).commit()) { "Could not remove saved key." }
    }

    fun config(provider: LlmProvider): AiConfig = synchronized(LOCK) {
        val key = loadKey(provider) ?: throw IllegalStateException("Configure this provider's API key first.")
        AiConfig(provider, model(provider), key)
    }

    private fun loadKey(provider: LlmProvider): String? {
        sessionKeys[provider]?.let { return it }
        val blob = prefs.getString(blobName(provider), null) ?: return null
        return try {
            val parts = blob.split(':', limit = 2)
            require(parts.size == 2)
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val encrypted = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, iv))
            cipher.updateAAD(provider.name.toByteArray(Charsets.UTF_8))
            cipher.doFinal(encrypted).toString(Charsets.UTF_8)
        } catch (_: Exception) {
            throw IllegalStateException("Saved key cannot be decrypted. Remove it and enter a new key.")
        }
    }

    private fun encrypt(provider: LlmProvider, key: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secret())
        cipher.updateAAD(provider.name.toByteArray(Charsets.UTF_8))
        val encrypted = cipher.doFinal(key.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build())
        }.generateKey()
    }

    private fun blobName(provider: LlmProvider) = "key_${provider.name}"

    companion object {
        private const val ALIAS = "rstar_ai_credentials_v1"
        private val LOCK = Any()
        private val sessionKeys = mutableMapOf<LlmProvider, String>()
        val MODEL_PATTERN = Regex("[A-Za-z0-9._-]{1,128}")
    }
}
