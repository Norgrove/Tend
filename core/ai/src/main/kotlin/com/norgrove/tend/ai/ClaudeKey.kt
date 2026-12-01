package com.norgrove.tend.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Jake's Claude API key, encrypted with a key that never leaves the Android Keystore. It's
 * never exported, backed up or shown again once saved. Also holds whether Claude is on.
 */
@Singleton
class ClaudeKey @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("claude", Context.MODE_PRIVATE)
    private val _on = MutableStateFlow(prefs.getBoolean(ON, false) && hasKey())
    /** Claude is on only with a key saved and the switch on. Off is the default. */
    val on: StateFlow<Boolean> = _on

    fun hasKey(): Boolean = prefs.contains(KEY)

    fun setOn(on: Boolean) {
        prefs.edit().putBoolean(ON, on).apply()
        _on.value = on && hasKey()
    }

    fun save(apiKey: String) {
        val k = apiKey.trim()
        if (k.isEmpty()) return
        val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, secret()) }
        val bytes = cipher.iv + cipher.doFinal(k.toByteArray(Charsets.UTF_8))
        prefs.edit().putString(KEY, Base64.encodeToString(bytes, Base64.NO_WRAP)).apply()
        _on.value = prefs.getBoolean(ON, false)
    }

    fun read(): String? = runCatching {
        val bytes = Base64.decode(prefs.getString(KEY, null) ?: return null, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, bytes, 0, 12)) }
        String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
    }.getOrNull()

    /** The month's limit in millionths of a dollar. $2 by default: about five times the expected use. */
    fun limitMicros(): Long = prefs.getLong(LIMIT, 2_000_000L)

    fun setLimitMicros(micros: Long) = prefs.edit().putLong(LIMIT, micros).apply()

    fun forget() {
        prefs.edit().remove(KEY).putBoolean(ON, false).apply()
        _on.value = false
    }

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
        }.generateKey()
    }

    private companion object {
        const val KEY = "api_key"
        const val ON = "on"
        const val LIMIT = "limit_micros"
        const val ALIAS = "tend-claude"
        const val TRANSFORM = "AES/GCM/NoPadding"
    }
}
