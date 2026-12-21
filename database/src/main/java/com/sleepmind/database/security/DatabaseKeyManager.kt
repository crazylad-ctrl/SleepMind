package com.sleepmind.database.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Generates and protects the SQLCipher database passphrase using Android Keystore AES-256-GCM.
 */
class DatabaseKeyManager(private val context: Context) {

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "sleepmind_db_master_key_v1"
        private const val PREFS_NAME = "sleepmind_secure_key_store"
        private const val KEY_WRAPPED_PASS = "wrapped_db_passphrase"
        private const val KEY_IV = "wrapped_db_iv"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }

    fun getOrCreateDatabasePassphrase(): ByteArray {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val wrapped = prefs.getString(KEY_WRAPPED_PASS, null)
        val ivStr = prefs.getString(KEY_IV, null)
        val masterKey = getOrCreateMasterKey()

        if (wrapped != null && ivStr != null) {
            return runCatching {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                val iv = Base64.decode(ivStr, Base64.NO_WRAP)
                cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(128, iv))
                cipher.doFinal(Base64.decode(wrapped, Base64.NO_WRAP))
            }.getOrElse {
                generateAndStorePassphrase(prefs, masterKey)
            }
        }
        return generateAndStorePassphrase(prefs, masterKey)
    }

    private fun generateAndStorePassphrase(
        prefs: android.content.SharedPreferences,
        masterKey: SecretKey
    ): ByteArray {
        val rawPass = ByteArray(32)
        SecureRandom().nextBytes(rawPass)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val encrypted = cipher.doFinal(rawPass)
        prefs.edit()
            .putString(KEY_WRAPPED_PASS, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .apply()
        return rawPass
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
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
}
