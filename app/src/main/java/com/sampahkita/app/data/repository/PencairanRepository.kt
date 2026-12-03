package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.ui.common.formatRupiah
import kotlinx.coroutines.flow.Flow

/** Isi notifikasi untuk petugas saat ada pengajuan pencairan baru. */
fun isiNotifPengajuan(namaNasabah: String, nominal: Long, namaBank: String): String =
    "$namaNasabah mengajukan pencairan ${formatRupiah(nominal)} di $namaBank."

interface PencairanRepository {
    /** Nasabah: semua pengajuan pencairan miliknya, terbaru dulu (real-time). */
    fun pengajuanSaya(nasabahId: String): Flow<List<Transaksi>>

    /**
     * Nasabah: buat transaksi PENCAIRAN berstatus menunggu validasi, sekaligus notifikasi ke
     * setiap petugas unit [bank] (`bankSampah/{id}.petugasIds`) dalam satu WriteBatch.
     * Cek nominal ≤ saldo − pengajuan menunggu dilakukan di HP sebelum memanggil ini.
     */
    suspend fun ajukan(nasabah: User, nominal: Long, bank: BankSampah)

    /** Petugas: semua pengajuan yang menunggu validasi, yang paling lama di atas (real-time). */
    fun daftarMenunggu(): Flow<List<Transaksi>>

    /**
     * Petugas: setujui dalam satu transaksi (saldo nasabah berkurang + notifikasi).
     * @throws OperasiGagalException jika sudah diproses atau saldo nasabah tidak mencukupi.
     */
    suspend fun setujui(transaksiId: String, petugas: User)

    /** Petugas: tolak dengan alasan; saldo tidak berubah. */
    suspend fun tolak(transaksiId: String, petugas: User, alasan: String)
}
