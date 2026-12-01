package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.TiketSetor
import kotlinx.coroutines.flow.Flow

interface TiketRepository {
    /** Tiket berstatus MENUNGGU yang terakhir dibuat, atau null. */
    val tiketAktif: Flow<TiketSetor?>

    suspend fun buatTiket(nasabahId: String, bankSampahId: String, items: List<ItemSetor>): TiketSetor

    suspend fun batalkan(tiketId: String)

    /** Cari tiket berdasarkan kode QR (tidak peka huruf besar/kecil). */
    suspend fun cariByKode(kode: String): TiketSetor?

    /** Tandai tiket SELESAI dengan berat aktual hasil timbangan (kategoriId → kg). */
    suspend fun selesaikan(tiketId: String, beratAktual: Map<String, Double>): TiketSetor?
}
