package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.KategoriSampah

interface KategoriRepository {
    /**
     * Daftar kategori sampah beserta harga hari ini.
     * @param bankSampahId jika diisi, harga mengikuti Bank Sampah tersebut.
     */
    suspend fun getKategori(bankSampahId: String? = null): List<KategoriSampah>

    /**
     * Simpan harga hari ini untuk satu Bank Sampah (kategoriId → harga per kg).
     * Dummy: disimpan sebagai harga dasar sehingga semua halaman ikut berubah.
     */
    suspend fun simpanHarga(bankSampahId: String, harga: Map<String, Long>)
}
