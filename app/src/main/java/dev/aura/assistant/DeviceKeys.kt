package dev.aura.assistant

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class Provider(val label: String) { Router("OpenRouter"), Speech("Sarvam") }

class DeviceKeys(context: Context) {
    private val prefs = context.getSharedPreferences("provider_credentials", Context.MODE_PRIVATE)
    private val alias = "dev.aura.provider-key.v1"
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply { init(spec) }.generateKey()
    }

    fun has(provider: Provider) = prefs.contains(provider.name)

    fun save(provider: Provider, value: String) = store(provider.name, value)
    fun read(provider: Provider): String? = retrieve(provider.name)

    internal fun readPhoneNotes(): String? = retrieve("phone-notes-v1")
    internal fun savePhoneNotes(value: String) = store("phone-notes-v1", value)

    fun hasPairing() = prefs.contains("pc")
    fun savePairing(code: String) {
        require(validPairing(code))
        store("pc", code)
    }
    fun readPairing(): String? = retrieve("pc")
    fun unpair() { prefs.edit().remove("pc").apply() }

    private fun store(name: String, value: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(name.toByteArray())
        val bytes = cipher.doFinal(value.trim().toByteArray())
        prefs.edit().putString(name, Base64.encodeToString(cipher.iv + bytes, Base64.NO_WRAP)).apply()
    }

    private fun retrieve(name: String): String? {
        val encoded = prefs.getString(name, null) ?: return null
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
        cipher.updateAAD(name.toByteArray())
        return String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
    }

    fun remove(provider: Provider) { prefs.edit().remove(provider.name).apply() }
}
