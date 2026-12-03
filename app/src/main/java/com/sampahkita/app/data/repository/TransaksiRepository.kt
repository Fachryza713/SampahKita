package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.Transaksi
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Jumlah transaksi per halaman riwayat. */
const val BATAS_HALAMAN = 50

interface TransaksiRepository {
    /** Riwayat milik [userId], terbaru dulu, maksimal [batas] transaksi (real-time). */
    fun riwayat(userId: String, batas: Int = BATAS_HALAMAN): Flow<List<Transaksi>>

    /** Petugas: setoran di satu unit pada [tanggal], untuk statistik harian. */
    fun setoranUnit(bankSampahId: String, tanggal: LocalDate): Flow<List<Transaksi>>

    /**
     * Satu transaksi milik [userId] untuk dibuka dari notifikasi: menurut id dokumennya
     * ([transaksiId]), atau setoran menurut tiket asalnya ([tiketId]). null jika tidak ada.
     */
    suspend fun cariTransaksi(userId: String, transaksiId: String?, tiketId: String?): Transaksi?
}
