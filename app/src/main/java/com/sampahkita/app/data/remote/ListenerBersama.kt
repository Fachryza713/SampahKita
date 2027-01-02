package com.sampahkita.app.data.remote

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

/** Lama listener tetap hidup setelah kolektor terakhir pergi (sama dengan `stateIn` di ViewModel). */
private const val JEDA_BERHENTI_MS = 5_000L

/**
 * Satu [sumber] (mis. snapshot listener Firestore) yang dipakai bersama oleh semua kolektor,
 * untuk data yang jarang berubah dan dibaca banyak layar (kategori, daftar Bank Sampah).
 *
 * - Listener dipasang saat kolektor pertama datang dan dilepas [JEDA_BERHENTI_MS] setelah
 *   kolektor terakhir pergi; berpindah layar tidak memasang listener baru.
 * - Kolektor yang datang saat listener hidup langsung menerima nilai terakhir.
 * - Error tidak disimpan: kolektor yang sedang aktif menerima exception-nya, lalu kolektor
 *   berikutnya (mis. tombol "Coba lagi") memasang listener baru.
 */
class ListenerBersama<T>(
    private val scope: CoroutineScope,
    private val sumber: () -> Flow<T>,
) {
    // Satu listener yang sedang berjalan beserta hasil terakhirnya.
    private class Bagian<T>(val job: Job, val hasil: SharedFlow<Result<T>>)

    // Pengunci supaya dua layar yang dibuka bersamaan tidak memasang dua listener.
    private val kunci = Any()
    private var aktif: Bagian<T>? = null

    // Dipakai tiap layar: ikut listener yang sudah ada. Jika listener error, dilepas supaya bisa dicoba lagi.
    fun asFlow(): Flow<T> = flow {
        val bagian = ambil()
        bagian.hasil.collect { hasil ->
            hasil.onFailure { e ->
                lepas(bagian)
                throw e
            }
            emit(hasil.getOrThrow())
        }
    }

    // Pakai listener yang aktif, atau buat baru jika belum ada.
    private fun ambil(): Bagian<T> = synchronized(kunci) {
        aktif ?: buat().also { aktif = it }
    }

    // Pasang listener baru dan bagikan hasilnya ke semua layar.
    private fun buat(): Bagian<T> {
        // Job sendiri per listener, agar coroutine berbaginya bisa dihentikan setelah error.
        val job = SupervisorJob(scope.coroutineContext[Job])
        val hasil = sumber()
            .map { Result.success(it) }
            .catch { emit(Result.failure(it)) }
            .shareIn(
                scope = CoroutineScope(scope.coroutineContext + job),
                started = SharingStarted.WhileSubscribed(JEDA_BERHENTI_MS, replayExpirationMillis = 0),
                replay = 1,
            )
        return Bagian(job, hasil)
    }

    // Hentikan listener yang error supaya percobaan berikutnya memasang yang baru.
    private fun lepas(bagian: Bagian<T>) {
        synchronized(kunci) { if (aktif === bagian) aktif = null }
        bagian.job.cancel()
    }
}
