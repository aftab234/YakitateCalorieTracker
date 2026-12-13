package com.aftab234.yakitate.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.aftab234.yakitate.data.vision.ProviderConfig
import com.aftab234.yakitate.data.vision.VisionProviderType
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
private data class StoredProviderSettings(
    val configs: List<StoredProviderConfig>
)

@Serializable
private data class StoredProviderConfig(
    val type: String,
    val enabled: Boolean,
    val encryptedApiKey: String,
    val model: String,
    val accountId: String,
    val priority: Int
)

/**
 * Encrypts BYOK vision API keys with an AndroidKeyStore-backed AES-256-GCM key.
 * Keys never touch git or plain-text preferences.
 */
class SecureKeyStore(context: Context) {

    private val prefs = context.getSharedPreferences("yakitate_secure_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun loadProviderConfigs(): List<ProviderConfig> {
        val raw = prefs.getString(PREF_PROVIDERS_JSON, null)
        if (raw.isNullOrBlank()) {
            return defaultProviderConfigs()
        }
        return runCatching {
            val stored = json.decodeFromString<StoredProviderSettings>(raw)
            val byType = stored.configs.associateBy { it.type }
            VisionProviderType.entries.mapIndexed { idx, type ->
                val item = byType[type.name]
                if (item == null) {
                    ProviderConfig(
                        type = type,
                        enabled = false,
                        apiKey = "",
                        model = type.defaultModel,
                        accountId = "",
                        priority = idx
                    )
                } else {
                    ProviderConfig(
                        type = type,
                        enabled = item.enabled,
                        apiKey = decrypt(item.encryptedApiKey),
                        model = item.model.ifBlank { type.defaultModel },
                        accountId = item.accountId,
                        priority = item.priority
                    )
                }
            }.sortedBy { it.priority }
        }.getOrElse { defaultProviderConfigs() }
    }

    fun saveProviderConfigs(configs: List<ProviderConfig>) {
        val stored = StoredProviderSettings(
            configs = configs.mapIndexed { idx, cfg ->
                StoredProviderConfig(
                    type = cfg.type.name,
                    enabled = cfg.enabled,
                    encryptedApiKey = encrypt(cfg.apiKey),
                    model = cfg.model.ifBlank { cfg.type.defaultModel },
                    accountId = cfg.accountId,
                    priority = idx
                )
            }
        )
        prefs.edit().putString(PREF_PROVIDERS_JSON, json.encodeToString(stored)).apply()
    }

    private fun defaultProviderConfigs(): List<ProviderConfig> {
        return VisionProviderType.entries.mapIndexed { idx, type ->
            ProviderConfig(
                type = type,
                enabled = false,
                apiKey = "",
                model = type.defaultModel,
                accountId = "",
                priority = idx
            )
        }
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + cipherBytes.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        if (encoded.isEmpty()) return ""
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            val ivLen = combined[0].toInt() and 0xFF
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrDefault("")
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "yakitate_byok_master_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREF_PROVIDERS_JSON = "providers_json_v1"
    }
}
