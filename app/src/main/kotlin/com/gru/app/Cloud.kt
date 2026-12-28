package com.gru.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import com.gru.app.core.model.CloudConfig
import com.gru.app.core.model.CloudProvider
import com.gru.app.core.modelmanager.CloudStore
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val KEYSTORE = "AndroidKeyStore"
private const val ALIAS = "gru-cloud-key"
private const val TRANSFORM = "AES/GCM/NoPadding"
private const val TAG_BITS = 128
private const val STORED_PARTS = 3

/**
 * The cloud key, encrypted with a key that never leaves the Android keystore. These preferences are in neither the
 * system backup nor the app's own backup. Anything that cannot be read counts as no key.
 */
class CloudKeyStore(
    context: Context,
) : CloudStore {
    private val kept = context.getSharedPreferences("cloud", Context.MODE_PRIVATE)

    @Volatile private var cached: CloudConfig? = load()

    override fun read(): CloudConfig? = cached

    override fun write(config: CloudConfig): Boolean =
        try {
            val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, secret()) }
            val sealed = cipher.doFinal(config.key.toByteArray())
            kept.edit {
                putString("provider", config.provider.name)
                putString("model", config.model)
                putString("key", encode(sealed))
                putString("iv", encode(cipher.iv))
                putBoolean("enabled", config.enabled)
            }
            cached = config
            true
        } catch (_: GeneralSecurityException) {
            false
        }

    override fun clear() {
        cached = null
        kept.edit { clear() }
    }

    private fun load(): CloudConfig? {
        val provider = CloudProvider.entries.firstOrNull { it.name == kept.getString("provider", null) }
        val model = kept.getString("model", null)
        val sealed = kept.getString("key", null)
        val iv = kept.getString("iv", null)
        val stored = listOfNotNull(model, sealed, iv)
        if (provider == null || stored.size < STORED_PARTS) return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(TAG_BITS, decode(stored[2])))
            CloudConfig(provider, stored[0], String(cipher.doFinal(decode(stored[1]))), kept.getBoolean("enabled", false))
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec =
            KeyGenParameterSpec
                .Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply { init(spec) }.generateKey()
    }

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(text: String) = Base64.decode(text, Base64.NO_WRAP)
}

/** Whether the network says it can reach the internet. A wrong yes only costs a failed request and a fallback. */
fun isOnline(context: Context): Boolean {
    val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val network = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
    return network.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
