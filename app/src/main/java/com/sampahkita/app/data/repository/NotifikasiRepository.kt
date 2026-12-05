package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.Notifikasi
import kotlinx.coroutines.flow.Flow

/** Jumlah notifikasi per halaman di halaman Notifikasi; bertambah saat di-scroll ke bawah. */
const val BATAS_NOTIFIKASI = 50

/** Badge cukup tahu "lebih dari 9", jadi hitungan belum dibaca berhenti di 10 dokumen. */
const val BATAS_HITUNG_BELUM_DIBACA = 10

/** Subkoleksi `users/{uid}/notifikasi`. */
interface NotifikasiRepository {
    /** Notifikasi milik [uid], terbaru dulu, maksimal [batas] (real-time). */
    fun notifikasi(uid: String, batas: Int = BATAS_NOTIFIKASI): Flow<List<Notifikasi>>

    /** Jumlah notifikasi belum dibaca (real-time), maksimal [BATAS_HITUNG_BELUM_DIBACA]. */
    fun jumlahBelumDibaca(uid: String): Flow<Int>

    /**
     * Notifikasi yang masuk SETELAH listener aktif, satu per satu, untuk pop-up sistem Android.
     * Yang sudah ada saat listener mulai dan yang ditulis HP ini sendiri tidak dipancarkan.
     */
    fun notifikasiBaru(uid: String): Flow<Notifikasi>

    /**
     * Tandai satu notifikasi dibaca. Tidak menunggu server: penulisan diantre, jadi tetap
     * tersimpan walau layar langsung ditutup atau HP sedang offline.
     */
    fun tandaiDibaca(uid: String, id: String)

    /** Tandai semua notifikasi yang belum dibaca dalam satu WriteBatch. */
    suspend fun tandaiSemuaDibaca(uid: String)

    /** Hapus satu notifikasi. Tidak menunggu server (lihat [tandaiDibaca]). */
    fun hapus(uid: String, id: String)
}
