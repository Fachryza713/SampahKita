package com.sampahkita.app.data.fake

import com.sampahkita.app.data.model.Notifikasi
import com.sampahkita.app.data.model.TipeNotifikasi
import com.sampahkita.app.data.repository.BATAS_HITUNG_BELUM_DIBACA
import com.sampahkita.app.data.repository.NotifikasiRepository
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Notifikasi di memori: uid → daftar (hilang saat aplikasi ditutup). */
class FakeNotifikasiRepository(
    private val sekarang: () -> LocalDateTime = { LocalDateTime.now() },
) : NotifikasiRepository {

    private val semua = MutableStateFlow<Map<String, List<Notifikasi>>>(emptyMap())
    private var nomorUrut = 0

    override fun notifikasi(uid: String, batas: Int): Flow<List<Notifikasi>> = semua.map { map ->
        map[uid].orEmpty().sortedByDescending { it.dibuat }.take(batas)
    }

    override fun jumlahBelumDibaca(uid: String): Flow<Int> = semua.map { map ->
        map[uid].orEmpty().count { !it.dibaca }.coerceAtMost(BATAS_HITUNG_BELUM_DIBACA)
    }

    override fun notifikasiBaru(uid: String): Flow<Notifikasi> = flow {
        var dikenal: Set<String>? = null
        semua.collect { map ->
            val list = map[uid].orEmpty()
            val lama = dikenal
            if (lama != null) list.filter { it.id !in lama }.forEach { emit(it) }
            dikenal = lama.orEmpty() + list.map { it.id }
        }
    }

    override fun tandaiDibaca(uid: String, id: String) = ubah(uid) { list ->
        list.map { if (it.id == id) it.copy(dibaca = true) else it }
    }

    override suspend fun tandaiSemuaDibaca(uid: String) = ubah(uid) { list -> list.map { it.copy(dibaca = true) } }

    override fun hapus(uid: String, id: String) = ubah(uid) { list -> list.filterNot { it.id == id } }

    /** Dipakai repository palsu lain untuk meniru notifikasi yang ditulis ke Firestore. */
    fun tambah(uid: String, judul: String, isi: String, tipe: TipeNotifikasi, refId: String? = null) {
        nomorUrut += 1
        val notif = Notifikasi(
            id = "n-$nomorUrut",
            judul = judul,
            isi = isi,
            tipe = tipe,
            refId = refId,
            dibaca = false,
            dibuat = sekarang().format(FORMAT_WAKTU),
        )
        // Di depan: urutan stabil tetap "terbaru dulu" untuk notifikasi di menit yang sama.
        ubah(uid) { listOf(notif) + it }
    }

    // Ganti daftar notifikasi milik satu pengguna.
    private fun ubah(uid: String, ubah: (List<Notifikasi>) -> List<Notifikasi>) {
        semua.update { map -> map + (uid to ubah(map[uid].orEmpty())) }
    }

    // Format waktu yang dipakai semua data: "2026-11-18 10:15".
    private companion object {
        val FORMAT_WAKTU: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    }
}
