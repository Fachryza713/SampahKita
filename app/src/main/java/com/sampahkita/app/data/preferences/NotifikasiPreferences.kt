package com.sampahkita.app.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

// Mengingat di HP (DataStore) apakah izin notifikasi sudah pernah ditanyakan.
class NotifikasiPreferences(private val context: Context) {

    /** true jika izin notifikasi (Android 13+) sudah pernah ditanyakan; hanya ditanya sekali. */
    val izinSudahDitanya: Flow<Boolean> = context.pengaturanDataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[KEY_IZIN_DITANYA] ?: false }

    // Catat bahwa izin sudah ditanyakan, supaya tidak ditanya lagi.
    suspend fun tandaiIzinSudahDitanya() {
        context.pengaturanDataStore.edit { it[KEY_IZIN_DITANYA] = true }
    }

    // Nama kunci penyimpanan di DataStore.
    private companion object {
        val KEY_IZIN_DITANYA = booleanPreferencesKey("izin_notifikasi_ditanya")
    }
}
