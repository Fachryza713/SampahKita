package com.sampahkita.app.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.toObject
import com.google.firebase.firestore.toObjects
import com.sampahkita.app.data.model.HasilSetoran
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.SatuanSampah
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.data.model.TipeNotifikasi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.remote.dto.HargaDto
import com.sampahkita.app.data.remote.dto.NotifikasiDto
import com.sampahkita.app.data.remote.dto.StatusTransaksiFirestore
import com.sampahkita.app.data.remote.dto.TiketDto
import com.sampahkita.app.data.remote.dto.TransaksiDto
import com.sampahkita.app.data.remote.dto.UserDto
import com.sampahkita.app.data.repository.MASA_BERLAKU_TIKET_JAM
import com.sampahkita.app.data.repository.OperasiGagalException
import com.sampahkita.app.data.repository.POLA_KODE_TIKET
import com.sampahkita.app.data.repository.TiketRepository
import com.sampahkita.app.data.repository.buatKodeTiket
import com.sampahkita.app.data.repository.bulatkanJumlah
import com.sampahkita.app.data.repository.totalSatuan
import com.sampahkita.app.ui.common.formatRupiah
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Tiket terbaru yang dipantau di HP nasabah. */
private const val BATAS_TIKET_SAYA = 20L

/** Id dokumen tiket = kodenya, sehingga petugas cukup membaca satu dokumen saat memindai. */
class FirestoreTiketRepository(
    private val db: FirebaseFirestore,
    private val sekarang: () -> Instant = Instant::now,
) : TiketRepository {

    private val koleksi get() = db.collection(FirestorePaths.TIKET)

    override fun tiketSaya(nasabahId: String): Flow<List<TiketSetor>> =
        koleksi.whereEqualTo(Field.NASABAH_ID, nasabahId)
            .orderBy(Field.CREATED_AT, Query.Direction.DESCENDING)
            .limit(BATAS_TIKET_SAYA)
            .snapshotFlow()
            .map { snapshot -> snapshot.toObjects<TiketDto>().map { it.toDomain(sekarang()) } }

    override suspend fun buatTiket(
        nasabah: User,
        bankSampahId: String,
        items: List<ItemSetor>,
        kategori: List<KategoriSampah>,
    ): TiketSetor {
        val dibuat = sekarang()
        val kode = buatKodeTiket(dibuat.atZone(ZoneId.systemDefault()).toLocalDate())
        val itemDto = items.map { item ->
            item.toDto(nama = kategori.firstOrNull { it.id == item.kategoriId }?.nama ?: item.kategoriId)
        }
        val estimasi = items.sumOf { item ->
            item.perkiraanKg * (kategori.firstOrNull { it.id == item.kategoriId }?.hargaPerKg ?: 0)
        }.roundToLong()
        val dto = TiketDto(
            kode = kode,
            nasabahId = nasabah.id,
            nasabahNama = nasabah.nama,
            bankSampahId = bankSampahId,
            items = itemDto,
            estimasiTotal = estimasi,
            status = StatusTiket.MENUNGGU.name,
            // Waktu HP (bukan server) agar expiresAt = createdAt + 24 jam tepat dan tiket langsung
            // terurut di listener walau belum terkirim.
            createdAt = dibuat.keTimestamp(),
            expiresAt = dibuat.plus(MASA_BERLAKU_TIKET_JAM, ChronoUnit.HOURS).keTimestamp(),
        )
        koleksi.document(kode).set(dto).tungguTulis()
        return dto.copy(id = kode).toDomain(dibuat)
    }

    override suspend fun batalkan(tiketId: String) {
        koleksi.document(tiketId).update(Field.STATUS, StatusTiket.BATAL.name).tungguTulis()
    }

    override suspend fun cariByKode(kode: String): TiketSetor? {
        val k = kode.trim().uppercase()
        // Juga mencegah path Firestore tidak valid (mis. kode berisi "/").
        if (!POLA_KODE_TIKET.matches(k)) return null
        return koleksi.document(k).get().await().toObject<TiketDto>()?.toDomain(sekarang())
    }

    override suspend fun cariById(tiketId: String): TiketSetor? {
        if (!idTiketValid(tiketId)) return null
        return koleksi.document(tiketId).get().await().toObject<TiketDto>()?.toDomain(sekarang())
    }

    override suspend fun konfirmasiSetoran(
        tiketId: String,
        beratAktual: Map<String, Double>,
        petugas: User,
    ): HasilSetoran {
        val tiketRef = koleksi.document(tiketId)
        // Dua petugas memindai tiket yang sama bersamaan: Firestore mengulang transaksi yang kalah,
        // yang lalu membaca status SELESAI dan gagal dengan "Tiket sudah dipakai".
        return db.runTransaction { tx ->
            // 1. Tiket harus MENUNGGU dan belum kedaluwarsa.
            val tiket = tx.get(tiketRef).toObject<TiketDto>()
                ?: throw OperasiGagalException("Tiket tidak ditemukan")
            when (tiket.status) {
                StatusTiket.MENUNGGU.name -> Unit
                StatusTiket.SELESAI.name -> throw OperasiGagalException("Tiket sudah dipakai")
                StatusTiket.BATAL.name -> throw OperasiGagalException("Tiket sudah dibatalkan")
                else -> throw OperasiGagalException("Tiket sudah dipakai/dibatalkan")
            }
            if (tiket.expiresAt?.toInstant()?.isBefore(sekarang()) == true) {
                throw OperasiGagalException("Tiket kedaluwarsa")
            }

            // 2. Nasabah.
            val userRef = db.collection(FirestorePaths.USERS).document(tiket.nasabahId)
            val nasabah = tx.get(userRef).toObject<UserDto>()
                ?: throw OperasiGagalException("Data nasabah tidak ditemukan")

            // 3. Harga hari ini di unit tiket × jumlah aktual. Semua baca harus sebelum tulis.
            val koleksiHarga = db.collection(FirestorePaths.harga(tiket.bankSampahId))
            val items = tiket.items.map { item ->
                val harga = tx.get(koleksiHarga.document(item.kategoriId)).toObject<HargaDto>()?.hargaPerKg ?: 0
                item.ditimbang(beratAktual[item.kategoriId], harga)
            }
            val total = items.sumOf { it.subtotal ?: 0 }
            val rincian = items.map { it.toDomain() }
            val totalKg = totalSatuan(rincian, SatuanSampah.KG)
            val totalLiter = totalSatuan(rincian, SatuanSampah.LITER)

            // 4. Tiket selesai.
            tx.update(
                tiketRef,
                mapOf(
                    Field.ITEMS to items,
                    Field.TOTAL to total,
                    Field.STATUS to StatusTiket.SELESAI.name,
                    Field.PETUGAS_ID to petugas.id,
                    Field.SELESAI_AT to FieldValue.serverTimestamp(),
                ),
            )
            // 5. Saldo, total kg & total liter nasabah (Security Rules: petugas hanya boleh mengubah 4 field ini).
            tx.update(
                userRef,
                mapOf(
                    Field.SALDO to nasabah.saldo + total,
                    Field.TOTAL_KG to bulatkanJumlah(nasabah.totalKg + totalKg),
                    Field.TOTAL_LITER to bulatkanJumlah(nasabah.totalLiter + totalLiter),
                    Field.UPDATED_AT to FieldValue.serverTimestamp(),
                ),
            )
            // 6. Riwayat transaksi.
            tx.set(
                db.collection(FirestorePaths.TRANSAKSI).document(),
                TransaksiDto(
                    userId = tiket.nasabahId,
                    userNama = nasabah.nama,
                    jenis = JenisTransaksi.SETOR.name,
                    nominal = total,
                    status = StatusTransaksiFirestore.SELESAI.name,
                    keterangan = keteranganSetorDari(items),
                    tiketId = tiketId,
                    bankSampahId = tiket.bankSampahId,
                    petugasId = petugas.id,
                    petugasNama = petugas.nama,
                    items = items,
                ),
            )
            // 7. Notifikasi nasabah.
            tx.set(
                db.collection(FirestorePaths.notifikasi(tiket.nasabahId)).document(),
                NotifikasiDto(
                    judul = "Setoran dikonfirmasi",
                    isi = "Setoran dikonfirmasi: +${formatRupiah(total)}",
                    tipe = TipeNotifikasi.SETOR.name,
                    refId = tiketId,
                ),
            )
            HasilSetoran(
                kode = tiket.kode,
                namaNasabah = nasabah.nama,
                totalKg = totalKg,
                total = total,
                totalLiter = totalLiter,
            )
        }.await()
    }
}

// Waktu Java menjadi format waktu Firestore.
private fun Instant.keTimestamp(): Timestamp = Timestamp(epochSecond, nano)

/** Id dokumen dari QR: cegah path Firestore tidak valid seperti "a/b". */
private val POLA_ID_TIKET = Regex("[A-Za-z0-9_-]{1,64}")

// Benar jika id tiket dari QR aman dipakai sebagai alamat dokumen.
private fun idTiketValid(tiketId: String): Boolean = POLA_ID_TIKET.matches(tiketId)
