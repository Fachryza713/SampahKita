package com.sampahkita.app.domain

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.ZonedDateTime

/**
 * Waktu HP (jam + zona waktu HP): langsung dipancarkan, lalu setiap pergantian menit selama Flow
 * dikoleksi. Dipakai ViewModel agar badge Buka/Tutup berubah sendiri tanpa refresh.
 * Jika jam HP diubah manual, nilai baru terbaca paling lambat satu menit kemudian.
 */
fun tickerMenit(jam: () -> ZonedDateTime = { ZonedDateTime.now() }): Flow<ZonedDateTime> = flow {
    while (true) {
        val sekarang = jam()
        emit(sekarang)
        val lewatMs = sekarang.second * 1_000L + sekarang.nano / 1_000_000L
        // +50 ms agar bangun sedikit setelah pergantian menit, bukan sesaat sebelumnya.
        delay((60_000L - lewatMs + 50L).coerceIn(1_000L, 60_050L))
    }
}
