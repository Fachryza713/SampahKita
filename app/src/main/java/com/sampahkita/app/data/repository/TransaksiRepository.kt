package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.Transaksi
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** Jumlah transaksi per halaman riwayat. */
const val BATAS_HALAMAN = 50

// Riwayat transaksi untuk Buku Tabungan, beranda, dan rekap.
interface TransaksiRepository {
    /** Riwayat milik [userId], terbaru dulu, maksimal [batas] transaksi (real-time). */
    fun riwayat(userId: String, batas: Int = BATAS_HALAMAN): Flow<List<Transaksi>>

    /**
     * Setoran milik [userId] di semua Bank Sampah, terbaru dulu (real-time). Tanggal [mulai] dan
     * [selesai] sama-sama dihitung penuh menurut zona waktu HP.
     */
    fun setoranNasabah(userId: String, mulai: LocalDate, selesai: LocalDate): Flow<List<Transaksi>>

    /**
     * Petugas: setoran di satu unit, terlama dulu (real-time), untuk statistik harian dan rekap.
     * Tanggal [mulai] dan [selesai] sama-sama dihitung penuh menurut zona waktu HP.
     */
    fun setoranUnit(bankSampahId: String, mulai: LocalDate, selesai: LocalDate = mulai): Flow<List<Transaksi>>

    /**
     * Satu transaksi milik [userId] untuk dibuka dari notifikasi: menurut id dokumennya
     * ([transaksiId]), atau setoran menurut tiket asalnya ([tiketId]). null jika tidak ada.
     */
    suspend fun cariTransaksi(userId: String, transaksiId: String?, tiketId: String?): Transaksi?
}
