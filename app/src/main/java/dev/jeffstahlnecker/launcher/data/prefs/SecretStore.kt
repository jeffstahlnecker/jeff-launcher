package dev.jeffstahlnecker.launcher.data.prefs

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores optional briefing credentials (Bearer token or Basic Auth password) and the unified
 * Agent Island relay Bearer token encrypted via Android Keystore AES/GCM so secrets never land
 * in plaintext DataStore or backups.
 */
class SecretStore(context: Context) {

    private val prefs = context.getSharedPreferences("jeff_launcher_secrets", Context.MODE_PRIVATE)

    fun saveBriefingSecret(secret: String) = saveEncrypted(KEY_CIPHER, KEY_IV, secret)
    fun getBriefingSecret(): String = readDecrypted(KEY_CIPHER, KEY_IV)
    fun clearBriefingSecret() = clearEncrypted(KEY_CIPHER, KEY_IV)
    fun hasBriefingSecret(): Boolean = prefs.contains(KEY_CIPHER) && prefs.contains(KEY_IV)

    fun saveAgentRelaySecret(secret: String) = saveEncrypted(KEY_AGENT_RELAY_CIPHER, KEY_AGENT_RELAY_IV, secret)
    fun getAgentRelaySecret(): String = readDecrypted(KEY_AGENT_RELAY_CIPHER, KEY_AGENT_RELAY_IV)
    fun clearAgentRelaySecret() = clearEncrypted(KEY_AGENT_RELAY_CIPHER, KEY_AGENT_RELAY_IV)
    fun hasAgentRelaySecret(): Boolean =
        prefs.contains(KEY_AGENT_RELAY_CIPHER) && prefs.contains(KEY_AGENT_RELAY_IV)

    private fun saveEncrypted(cipherKey: String, ivKey: String, secret: String) {
        if (secret.isEmpty()) {
            clearEncrypted(cipherKey, ivKey)
            return
        }
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val encrypted = cipher.doFinal(secret.toByteArray(Charsets.UTF_8))
        val encodedCipher = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        val encodedIv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        prefs.edit()
            .putString(cipherKey, encodedCipher)
            .putString(ivKey, encodedIv)
            .apply()
    }

    private fun readDecrypted(cipherKey: String, ivKey: String): String {
        val encodedCipher = prefs.getString(cipherKey, null) ?: return ""
        val encodedIv = prefs.getString(ivKey, null) ?: return ""
        return runCatching {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(128, Base64.decode(encodedIv, Base64.NO_WRAP))
            cipher.init(Cipher.DECRYPT_MODE, key, spec)
            val plain = cipher.doFinal(Base64.decode(encodedCipher, Base64.NO_WRAP))
            String(plain, Charsets.UTF_8)
        }.getOrDefault("")
    }

    private fun clearEncrypted(cipherKey: String, ivKey: String) {
        prefs.edit()
            .remove(cipherKey)
            .remove(ivKey)
            .apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "jeff_launcher_briefing_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_CIPHER = "briefing_secret_cipher"
        private const val KEY_IV = "briefing_secret_iv"
        private const val KEY_AGENT_RELAY_CIPHER = "agent_relay_secret_cipher"
        private const val KEY_AGENT_RELAY_IV = "agent_relay_secret_iv"
    }
}
