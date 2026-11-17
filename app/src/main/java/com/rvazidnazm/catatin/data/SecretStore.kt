package com.rvazidnazm.catatin.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** API key Groq, dienkripsi dengan Android Keystore lewat EncryptedSharedPreferences. */
class SecretStore(private val context: Context) {

    private val prefs by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        val newPrefs = EncryptedSharedPreferences.create(
            context,
            "catatin_secret",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
        // Salin API key dari penyimpanan lama "nota_secret" sekali saja.
        runCatching {
            val oldFile = java.io.File(context.applicationInfo.dataDir, "shared_prefs/nota_secret.xml")
            if (oldFile.exists() && newPrefs.getString(KEY_GROQ, null) == null) {
                val oldPrefs = EncryptedSharedPreferences.create(
                    context,
                    "nota_secret",
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
                )
                oldPrefs.getString(KEY_GROQ, null)?.let { newPrefs.edit().putString(KEY_GROQ, it).apply() }
            }
        }
        newPrefs
    }

    fun saveGroqKey(key: String) {
        prefs.edit().putString(KEY_GROQ, key.trim()).apply()
    }

    fun groqKey(): String? = prefs.getString(KEY_GROQ, null)?.takeIf { it.isNotBlank() }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_GROQ = "groq"
    }
}
