package com.cyberai.app.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface LocalTextCipher {
    fun encrypt(plaintext: String): String
    fun decrypt(stored: String): String
}

object NoOpTextCipher : LocalTextCipher {
    override fun encrypt(plaintext: String): String = plaintext
    override fun decrypt(stored: String): String = stored
}

class AndroidKeystoreTextCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) : LocalTextCipher {
    private val random = SecureRandom()

    override fun encrypt(plaintext: String): String {
        if (plaintext.isEmpty()) return plaintext
        val secretKey = getOrCreateKey() ?: return plaintext
        return runCatching {
            val iv = ByteArray(GCM_IV_BYTES).also { random.nextBytes(it) }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
            PREFIX_V1 + Base64.getEncoder().encodeToString(combined)
        }.getOrDefault(plaintext)
    }

    override fun decrypt(stored: String): String {
        if (!stored.startsWith(PREFIX_V1)) return stored
        val secretKey = getOrCreateKey() ?: return ""
        return runCatching {
            val combined = Base64.getDecoder().decode(stored.removePrefix(PREFIX_V1))
            if (combined.size <= GCM_IV_BYTES) return@runCatching ""
            val iv = combined.copyOfRange(0, GCM_IV_BYTES)
            val encrypted = combined.copyOfRange(GCM_IV_BYTES, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrDefault("")
    }

    @Synchronized
    private fun getOrCreateKey(): SecretKey? {
        return runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(keyAlias, null) as? SecretKey
            if (existing != null) return@runCatching existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        }.getOrNull()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val DEFAULT_KEY_ALIAS = "cyberai_local_aes_gcm_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val PREFIX_V1 = "enc_v1:"
        const val GCM_IV_BYTES = 12
        const val GCM_TAG_BITS = 128
    }
}
