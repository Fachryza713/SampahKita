package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.KategoriSampah
import kotlinx.coroutines.flow.Flow

// Sumber data kategori sampah dan harganya.
interface KategoriRepository {
    /**
     * Daftar kategori beserta harga hari ini di [bankSampahId] (real-time).
     * @param bankSampahId null = hanya nama & ikon (harga 0), untuk label.
     */
    fun kategori(bankSampahId: String?): Flow<List<KategoriSampah>>

    /** Petugas: ubah beberapa harga sekaligus (kategoriId → harga per satuan). */
    suspend fun simpanHarga(bankSampahId: String, harga: Map<String, Long>)
}
