package com.sampahkita.app.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.sampahkita.app.data.dummy.DummyData
import com.sampahkita.app.data.remote.dto.BankSampahDto
import com.sampahkita.app.data.remote.dto.HargaDto
import com.sampahkita.app.data.remote.dto.KategoriDto
import kotlinx.coroutines.tasks.await

/**
 * Data awal Firestore: 6 kategori dan 4 Bank Sampah beserta harganya.
 * Nilainya diambil dari [DummyData] supaya sama persis dengan mode data palsu.
 */
object SeedData {

    val kategori: List<KategoriDto> = DummyData.kategori.mapIndexed { i, k ->
        KategoriDto(id = k.id, nama = k.nama, ikon = k.ikon, urutan = i + 1)
    }

    /** Koordinat perkiraan di sekitar Yogyakarta (alamat fiktif). */
    private val lokasi: Map<String, Pair<Double, Double>> = mapOf(
        "bs-01" to (-7.7569 to 110.3772), // Pogung, Sinduadi
        "bs-02" to (-7.7741 to 110.3878), // Karangmalang, Caturtunggal
        "bs-03" to (-7.8176 to 110.3612), // Pugeran, Suryodiningratan
        "bs-04" to (-7.7698 to 110.4102), // Seturan, Caturtunggal
    )

    val bankSampah: List<BankSampahDto> = DummyData.bankSampah.map { b ->
        val (buka, tutup) = pisahJam(b.jamBuka)
        val (lat, lng) = lokasi[b.id] ?: (0.0 to 0.0)
        BankSampahDto(
            id = b.id,
            nama = b.nama,
            alamat = b.alamat,
            lat = lat,
            lng = lng,
            jamBuka = buka,
            jamTutup = tutup,
            kontak = b.kontak,
        )
    }

    /** Harga semua kategori di satu Bank Sampah (harga dasar × faktor bank). */
    fun harga(bankId: String, updatedBy: String?): List<HargaDto> = DummyData.kategori.map { k ->
        HargaDto(id = k.id, hargaPerKg = DummyData.hargaDiBank(k.hargaPerKg, bankId), updatedBy = updatedBy)
    }

    /** "08.00–15.00" → ("08:00", "15:00"). */
    fun pisahJam(jam: String): Pair<String, String> {
        val bagian = jam.split('–', '-').map { it.trim().replace('.', ':') }
        return (bagian.getOrNull(0) ?: "") to (bagian.getOrNull(1) ?: "")
    }
}

/**
 * Tulis [SeedData] dalam satu batch, HANYA jika koleksi `kategori` masih kosong.
 * Butuh login sebagai petugas (Security Rules: kategori & bankSampah hanya bisa ditulis petugas).
 *
 * @param uid petugas yang menjalankan, dicatat di `harga.updatedBy`.
 * @return true jika data ditulis, false jika sudah ada.
 */
suspend fun seedIfEmpty(db: FirebaseFirestore, uid: String?): Boolean {
    // Source.SERVER: saat offline, cache kosong tidak boleh dianggap "koleksi kosong".
    val sudahAda = !db.collection(FirestorePaths.KATEGORI).limit(1).get(Source.SERVER).await().isEmpty
    if (sudahAda) return false

    val batch = db.batch()
    SeedData.kategori.forEach { k ->
        batch.set(db.collection(FirestorePaths.KATEGORI).document(k.id), k)
    }
    SeedData.bankSampah.forEach { bank ->
        val bankRef = db.collection(FirestorePaths.BANK_SAMPAH).document(bank.id)
        batch.set(bankRef, bank)
        SeedData.harga(bank.id, uid).forEach { h ->
            batch.set(bankRef.collection(FirestorePaths.HARGA).document(h.id), h)
        }
    }
    batch.commit().await()
    return true
}
