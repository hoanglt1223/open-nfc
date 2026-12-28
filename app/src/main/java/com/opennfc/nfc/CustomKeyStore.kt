package com.opennfc.nfc

import android.content.Context
import com.opennfc.core.Hex

/**
 * Persists user-imported MIFARE keys (a .dic/.keys text file, one 12-hex key per
 * line; '#' comments and blanks ignored). Lets users load large community
 * dictionaries (Proxmark/Flipper/MCT) without the app bundling GPL key files.
 */
class CustomKeyStore(context: Context) {
    private val prefs = context.getSharedPreferences("keys", Context.MODE_PRIVATE)

    fun keys(): List<ByteArray> =
        prefs.getString(KEY, "").orEmpty()
            .lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { runCatching { Hex.toBytes(it.trim()) }.getOrNull() }
            .filter { it.size == 6 }
            .toList()

    fun count(): Int = keys().size

    /** Parses a dictionary file's text, keeps valid 6-byte keys, returns how many were added. */
    fun import(text: String): Int {
        val parsed = text.lineSequence()
            .map { it.substringBefore('#').trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { runCatching { Hex.toBytes(it) }.getOrNull() }
            .filter { it.size == 6 }
            .map { Hex.toHex(it) }
            .toList()
        val existing = prefs.getString(KEY, "").orEmpty().lineSequence().filter { it.isNotBlank() }
        val merged = (existing + parsed).distinct()
        prefs.edit().putString(KEY, merged.joinToString("\n")).apply()
        return parsed.distinct().size
    }

    fun clear() = prefs.edit().remove(KEY).apply()

    companion object {
        private const val KEY = "custom_keys"
    }
}
