package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.HasilSetoran
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.data.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

// Tiket setor: dibuat nasabah, dicari dan dikonfirmasi petugas.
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

    /**
     * Satu tiket milik [nasabahId] (real-time), mis. Drop-Off Pass yang menunggu dipindai; null jika
     * tidak ada di [tiketSaya]. Sengaja lewat query yang sama, bukan listener dokumen: listener dokumen
     * tiket yang baru dibuat ditolak Security Rules selama penulisannya belum sampai di server.
     * Offline tetap dikirim dari cache, sehingga QR masih bisa ditampilkan.
     */
    fun tiket(nasabahId: String, tiketId: String): Flow<TiketSetor?> =
        tiketSaya(nasabahId).map { list -> list.firstOrNull { it.id == tiketId } }.distinctUntilChanged()

    // Nasabah: batalkan tiket yang belum dipindai.
    suspend fun batalkan(tiketId: String)

    /** Petugas: cari tiket berdasarkan kode QR (tidak peka huruf besar/kecil). null jika tidak ada. */
    suspend fun cariByKode(kode: String): TiketSetor?

    /** Petugas: cari tiket berdasarkan id dokumen (dari QR). null jika tidak ada atau id tidak valid. */
    suspend fun cariById(tiketId: String): TiketSetor?

    /**
     * Petugas: konfirmasi setoran dengan jumlah aktual (kategoriId → jumlah dalam satuan item) dalam
     * satu transaksi: tiket SELESAI, saldo, total kg & total liter nasabah bertambah, transaksi SETOR
     * dan notifikasi dibuat.
     * @throws OperasiGagalException jika tiket sudah dipakai/dibatalkan/kedaluwarsa.
     */
    suspend fun konfirmasiSetoran(tiketId: String, beratAktual: Map<String, Double>, petugas: User): HasilSetoran
}
