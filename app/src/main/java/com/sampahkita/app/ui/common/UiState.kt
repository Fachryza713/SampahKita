package com.sampahkita.app.ui.common

import android.util.Log
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Kondisi data satu layar. */
@Immutable
sealed interface UiState<out T> {
    // Data sedang dimuat: tampilkan skeleton.
    data object Loading : UiState<Nothing>
    // Data berhasil dimuat.
    data class Success<out T>(val data: T) : UiState<T>
    // Berhasil dimuat tetapi kosong.
    data object Empty : UiState<Nothing>
    // Gagal dimuat: tampilkan [pesan] dan tombol "Coba lagi".
    data class Error(val pesan: String) : UiState<Nothing>
}

// Ambil datanya jika sukses, selain itu null.
fun <T> UiState<T>.dataOrNull(): T? = (this as? UiState.Success)?.data

// Ubah isi data tanpa mengubah statusnya (loading/kosong/error tetap sama).
inline fun <T, R> UiState<T>.map(ubah: (T) -> R): UiState<R> = when (this) {
    is UiState.Success -> UiState.Success(ubah(data))
    UiState.Loading -> UiState.Loading
    UiState.Empty -> UiState.Empty
    is UiState.Error -> this
}

/**
 * Data dari repository → [UiState]: [kosong] menentukan kapan Empty, exception jadi Error.
 * Loading tidak dipancarkan di sini; pakai sebagai nilai awal `stateIn`. Saat offline, listener
 * Firestore tetap mengirim data dari cache sehingga layar tetap berisi.
 */
fun <T> Flow<T>.asUiState(kosong: (T) -> Boolean = { false }): Flow<UiState<T>> =
    map<T, UiState<T>> { if (kosong(it)) UiState.Empty else UiState.Success(it) }
        .catch { e ->
            Log.w("UiState", "Gagal memuat data", e)
            emit(UiState.Error(e.toPesanIndonesia()))
        }
