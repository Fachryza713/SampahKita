package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.KategoriSampah
import kotlinx.coroutines.flow.Flow

interface KategoriRepository {
    /**
     * Daftar kategori beserta harga hari ini di [bankSampahId] (real-time).
     * @param bankSampahId null = hanya nama & ikon (harga 0), untuk label.
     */
    fun kategori(bankSampahId: String?): Flow<List<KategoriSampah>>

    /** Petugas: ubah harga satu kategori di satu Bank Sampah. */
    suspend fun updateHarga(bankSampahId: String, kategoriId: String, harga: Long) =
        simpanHarga(bankSampahId, mapOf(kategoriId to harga))

    /** Petugas: ubah beberapa harga sekaligus (kategoriId → harga per kg). */
    suspend fun simpanHarga(bankSampahId: String, harga: Map<String, Long>)
}
