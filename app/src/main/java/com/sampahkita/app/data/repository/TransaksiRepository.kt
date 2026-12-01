package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.Transaksi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

interface TransaksiRepository {
    /** Semua transaksi, urut dari yang terbaru; ikut berubah saat ada transaksi baru. */
    val riwayat: Flow<List<Transaksi>>

    suspend fun getRiwayat(): List<Transaksi> = riwayat.first()

    /** Riwayat milik satu nasabah saja, urut dari yang terbaru. */
    fun riwayatNasabah(nasabahId: String): Flow<List<Transaksi>> =
        riwayat.map { list -> list.filter { it.nasabahId == nasabahId } }

    /** Buat pengajuan pencairan baru berstatus MENUNGGU_VALIDASI. */
    suspend fun ajukanPencairan(
        nasabahId: String,
        nominal: Long,
        bankSampahId: String,
        keterangan: String,
    ): Transaksi

    /** Catat setoran yang sudah ditimbang petugas (status BERHASIL). */
    suspend fun catatSetoran(
        nasabahId: String,
        nominal: Long,
        rincian: List<ItemSetor>,
        bankSampahId: String,
        petugas: String,
        keterangan: String,
    ): Transaksi

    suspend fun setujuiPencairan(transaksiId: String, petugas: String): Transaksi?

    suspend fun tolakPencairan(transaksiId: String, petugas: String, alasan: String): Transaksi?
}
