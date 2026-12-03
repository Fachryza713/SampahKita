package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.HasilSetoran
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.data.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface TiketRepository {
    /** Tiket milik nasabah, terbaru dulu (real-time). */
    fun tiketSaya(nasabahId: String): Flow<List<TiketSetor>>

    /** Tiket MENUNGGU (belum kedaluwarsa) yang terakhir dibuat, atau null. */
    fun tiketAktif(nasabahId: String): Flow<TiketSetor?> =
        tiketSaya(nasabahId).map { list -> list.firstOrNull { it.status == StatusTiket.MENUNGGU } }

    /**
     * Kode `SK-yyyyMMdd-XXXX`, berlaku 24 jam, status MENUNGGU.
     * @param kategori katalog bank tujuan, untuk nama item dan estimasi total.
     */
    suspend fun buatTiket(
        nasabah: User,
        bankSampahId: String,
        items: List<ItemSetor>,
        kategori: List<KategoriSampah>,
    ): TiketSetor

    suspend fun batalkan(tiketId: String)

    /** Petugas: cari tiket berdasarkan kode QR (tidak peka huruf besar/kecil). null jika tidak ada. */
    suspend fun cariByKode(kode: String): TiketSetor?

    /**
     * Petugas: konfirmasi setoran dengan berat aktual (kategoriId → kg) dalam satu transaksi:
     * tiket SELESAI, saldo & total kg nasabah bertambah, transaksi SETOR dan notifikasi dibuat.
     * @throws OperasiGagalException jika tiket sudah dipakai/dibatalkan/kedaluwarsa.
     */
    suspend fun konfirmasiSetoran(tiketId: String, beratAktual: Map<String, Double>, petugas: User): HasilSetoran
}
