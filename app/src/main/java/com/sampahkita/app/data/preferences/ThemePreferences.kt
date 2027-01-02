package com.sampahkita.app.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

// Menyimpan pilihan tema di HP (DataStore), jadi tetap sama saat aplikasi dibuka lagi.
class ThemePreferences(private val context: Context) {

    // Tema tersimpan. File rusak atau belum ada: pakai nilai bawaan, aplikasi tidak berhenti.
    val themeMode: Flow<ThemeMode> = context.pengaturanDataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs ->
            prefs[KEY_THEME_MODE]
                ?.let { nama -> ThemeMode.entries.firstOrNull { it.name == nama } }
                ?: ThemeMode.SISTEM
        }

    // Simpan pilihan tema yang baru.
    suspend fun setThemeMode(mode: ThemeMode) {
        context.pengaturanDataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    // Nama kunci penyimpanan di DataStore.
    private companion object {
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    }
}
