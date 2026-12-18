package com.vault.passmanager.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.lambdapioneer.argon2kt.Argon2Kt
import com.lambdapioneer.argon2kt.Argon2Mode
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class DerivedKeys(
    val encryptionKey: ByteArray,
    val authKey: ByteArray,
)

data class EncryptedPayload(
    val ciphertextB64: String,
    val nonceB64: String,
)

object CryptoManager {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val BIOMETRIC_KEY_ALIAS = "vault_biometric_master_wrap"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_NONCE_BYTES = 12
    private const val GCM_TAG_BITS = 128

    // Standardized KDF parameters matching backend & web
    private const val ARGON2_ITERATIONS = 3
    private const val ARGON2_MEMORY_KIB = 65536
    private const val ARGON2_PARALLELISM = 1
    private const val ARGON2_HASH_LEN = 64

    private val secureRandom = SecureRandom()

    fun generateSalt(): ByteArray {
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        return salt
    }

    fun deriveKeys(masterPassword: String, salt: ByteArray): DerivedKeys {
        val argon2 = Argon2Kt()
        val result = argon2.hash(
            mode = Argon2Mode.ARGON2_ID,
            password = masterPassword.toByteArray(Charsets.UTF_8),
            salt = salt,
            tCostInIterations = ARGON2_ITERATIONS,
            mCostInKibibyte = ARGON2_MEMORY_KIB,
            parallelism = ARGON2_PARALLELISM,
            hashLengthInBytes = ARGON2_HASH_LEN,
        )
        val raw = result.rawHashAsByteArray()
        return DerivedKeys(
            encryptionKey = raw.copyOfRange(0, 32),
            authKey = raw.copyOfRange(32, 64),
        )
    }

    fun encrypt(encryptionKey: ByteArray, plaintext: String): EncryptedPayload {
        val nonce = ByteArray(GCM_NONCE_BYTES)
        secureRandom.nextBytes(nonce)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        val keySpec = SecretKeySpec(encryptionKey, "AES")
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, nonce))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return EncryptedPayload(
            ciphertextB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
            nonceB64 = Base64.encodeToString(nonce, Base64.NO_WRAP),
        )
    }

    fun decrypt(encryptionKey: ByteArray, ciphertextB64: String, nonceB64: String): String {
        val ciphertext = Base64.decode(ciphertextB64, Base64.DEFAULT)
        val nonce = Base64.decode(nonceB64, Base64.DEFAULT)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        val keySpec = SecretKeySpec(encryptionKey, "AES")
        cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, nonce))
        val plaintext = cipher.doFinal(ciphertext)
        return String(plaintext, Charsets.UTF_8)
    }

    fun ensureBiometricKeyExists() {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        if (keyStore.containsAlias(BIOMETRIC_KEY_ALIAS)) return

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            BIOMETRIC_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
            .build()
        keyGenerator.init(spec)
        keyGenerator.generateKey()
    }

    private fun getBiometricSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        return keyStore.getKey(BIOMETRIC_KEY_ALIAS, null) as SecretKey
    }

    fun getBiometricEncryptCipher(): Cipher {
        ensureBiometricKeyExists()
        return Cipher.getInstance(AES_GCM_TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, getBiometricSecretKey())
        }
    }

    fun getBiometricDecryptCipher(ivB64: String): Cipher {
        val iv = Base64.decode(ivB64, Base64.DEFAULT)
        return Cipher.getInstance(AES_GCM_TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, getBiometricSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        }
    }

    fun wrapKeyWithBiometricCipher(cipher: Cipher, encryptionKey: ByteArray): Pair<String, String> {
        val wrapped = cipher.doFinal(encryptionKey)
        val ivB64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val wrappedB64 = Base64.encodeToString(wrapped, Base64.NO_WRAP)
        return wrappedB64 to ivB64
    }

    fun unwrapKeyWithBiometricCipher(cipher: Cipher, wrappedB64: String): ByteArray {
        val wrapped = Base64.decode(wrappedB64, Base64.DEFAULT)
        return cipher.doFinal(wrapped)
    }
}
