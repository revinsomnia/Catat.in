package com.rvazidnazm.catatin.data

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

enum class ThemeMode { LIGHT, DARK, SYSTEM }
enum class TextSize(val sp: Float) { SM(15f), MD(16f), LG(17.5f) }

class SettingsStore(context: Context) {

    private val prefs = run {
        val newPrefs = context.getSharedPreferences("catatin_settings", Context.MODE_PRIVATE)
        // Pindahkan pengaturan dari nama lama "nota_settings" agar tidak hilang.
        if (newPrefs.all.isEmpty()) {
            val old = context.getSharedPreferences("nota_settings", Context.MODE_PRIVATE).all
            if (old.isNotEmpty()) {
                val editor = newPrefs.edit()
                old.forEach { (key, value) -> if (value is String) editor.putString(key, value) }
                editor.apply()
            }
        }
        newPrefs
    }

    var theme: ThemeMode
        get() = runCatching { ThemeMode.valueOf(prefs.getString("theme", null) ?: "") }
            .getOrDefault(ThemeMode.SYSTEM)
        set(value) {
            prefs.edit().putString("theme", value.name).apply()
        }

    var editorTextSize: TextSize
        get() = runCatching { TextSize.valueOf(prefs.getString("textSize", null) ?: "") }
            .getOrDefault(TextSize.MD)
        set(value) {
            prefs.edit().putString("textSize", value.name).apply()
        }

    var sort: SortMode
        get() = runCatching { SortMode.valueOf(prefs.getString("sort", null) ?: "") }
            .getOrDefault(SortMode.UPDATED_DESC)
        set(value) {
            prefs.edit().putString("sort", value.name).apply()
        }

    var groqModel: String
        get() = prefs.getString("groqModel", null) ?: "openai/gpt-oss-120b"
        set(value) {
            prefs.edit().putString("groqModel", value).apply()
        }

    /** Satu-satunya tempat tema diterapkan; dipanggil sebelum setContentView. */
    fun applyTheme() {
        AppCompatDelegate.setDefaultNightMode(
            when (theme) {
                ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            },
        )
    }
}
