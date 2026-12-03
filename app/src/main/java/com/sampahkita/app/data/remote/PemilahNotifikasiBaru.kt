package com.sampahkita.app.data.remote

import java.time.Instant

/**
 * Memilah dokumen notifikasi yang benar-benar baru dari rangkaian snapshot listener, untuk
 * pop-up sistem. Logika dipisah dari Firestore agar bisa diuji.
 *
 * - Snapshot sampai yang pertama dari server (bukan cache) = keadaan awal: semuanya dianggap
 *   lama, termasuk yang masuk saat aplikasi ditutup/offline.
 * - Setelah itu, dokumen dengan id yang belum pernah terlihat dianggap baru, kecuali:
 *   - tulisan HP ini sendiri yang belum terkirim (mis. notifikasi "Password diubah");
 *   - dokumen yang lebih tua dari keadaan awal: muncul di jendela `limit` karena dokumen
 *     lain dihapus, bukan karena baru dibuat. Waktu yang dibandingkan sama-sama waktu server,
 *     jadi tidak terpengaruh jam HP yang meleset.
 */
class PemilahNotifikasiBaru {

    /** Ringkasan satu dokumen di snapshot. */
    data class Dokumen(
        val id: String,
        /** createdAt; null jika serverTimestamp belum dikonfirmasi server. */
        val dibuat: Instant?,
        /** true jika tulisan HP ini yang belum terkirim. */
        val tulisanLokal: Boolean,
    )

    private var siap = false
    private var batas: Instant? = null
    private val dikenal = HashSet<String>()

    /** @return id dokumen baru di [dokumen], urutan sama dengan masukan. */
    fun pilah(dokumen: List<Dokumen>, dariCache: Boolean): List<String> {
        if (!siap) {
            dokumen.forEach { dikenal += it.id }
            dokumen.mapNotNull { it.dibuat }.maxOrNull()?.let { t -> batas = maxOf(batas ?: t, t) }
            if (!dariCache) siap = true
            return emptyList()
        }
        return dokumen.filter { d ->
            dikenal.add(d.id) && !d.tulisanLokal && d.dibuat != null && batas.let { it == null || d.dibuat > it }
        }.map { it.id }
    }
}
