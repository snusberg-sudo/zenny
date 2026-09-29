package com.faceentry.zenny.data.remote

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Keeps the access token encrypted at rest. The AES key is generated inside the Android
 * Keystore and never leaves it; only the ciphertext (IV + GCM output) is written to
 * private SharedPreferences.
 *
 * A token that can't be decrypted (key wiped, restored onto another device) is treated as
 * "signed out" rather than as an error.
 */
class KeystoreTokenStore(context: Context) : TokenStore {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override suspend fun accessToken(): String? = withContext(Dispatchers.IO) {
        val stored = prefs.getString(KEY_TOKEN, null) ?: return@withContext null
        try {
            decrypt(Base64.decode(stored, Base64.NO_WRAP))
        } catch (e: GeneralSecurityException) {
            ZennyLog.d(LOG_TAG, "Stored token unreadable, treating as signed out: ${e::class.simpleName}")
            prefs.edit().remove(KEY_TOKEN).apply()
            null
        } catch (e: IllegalArgumentException) {
            prefs.edit().remove(KEY_TOKEN).apply()
            null
        }
    }

    override suspend fun save(access: String) = withContext(Dispatchers.IO) {
        val encoded = Base64.encodeToString(encrypt(access), Base64.NO_WRAP)
        // commit(), not apply(): the token must be on disk before sign-in reports success.
        prefs.edit().putString(KEY_TOKEN, encoded).commit()
        Unit
    }

    override suspend fun clear() = withContext(Dispatchers.IO) {
        prefs.edit().remove(KEY_TOKEN).commit()
        Unit
    }

    private fun encrypt(plain: String): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, secretKey()) }
        return cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
    }

    private fun decrypt(blob: ByteArray): String {
        require(blob.size > IV_SIZE) { "Token blob too short" }
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, blob, 0, IV_SIZE))
        }
        return String(cipher.doFinal(blob, IV_SIZE, blob.size - IV_SIZE), Charsets.UTF_8)
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val LOG_TAG = "TokenStore"
        const val PREFS_NAME = "zenny_auth"
        const val KEY_TOKEN = "access_token"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "zenny_token_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val TAG_BITS = 128
    }
}
