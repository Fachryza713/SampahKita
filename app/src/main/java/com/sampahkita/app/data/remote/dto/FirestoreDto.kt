package com.sampahkita.app.data.remote.dto

import com.google.firebase.Timestamp
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

/*
 * DTO = bentuk dokumen di Firestore, terpisah dari model domain di data/model.
 * Semua properti punya nilai bawaan agar bisa dibaca dengan `snapshot.toObject<XDto>()`.
 *
 * Aturan:
 * - Uang selalu Long (rupiah), jumlah sampah Double dalam satuan item (kg atau liter).
 * - Nama field perkiraanKg, beratAktualKg, dan hargaPerKg dipertahankan supaya data lama tetap
 *   terbaca; isinya "jumlah dalam satuan item" dan "harga per satuan", bukan selalu kg.
 * - Properti ber-@DocumentId diisi dari id dokumen saat dibaca dan TIDAK ikut ditulis.
 * - Properti ber-@ServerTimestamp yang bernilai null diisi waktu server saat ditulis.
 *   Untuk update sebagian, pakai `update(Field.X, ...)` agar createdAt tidak tertimpa.
 * - Saldo hanya boleh berubah di dalam `runTransaction` (lihat FirestoreTiketRepository &
 *   FirestorePencairanRepository).
 */

/** users/{uid} */
data class UserDto(
    @DocumentId val id: String = "",
    val nama: String = "",
    val username: String = "",
    val email: String = "",
    val noHp: String = "",
    /** "NASABAH" | "PETUGAS" */
    val role: String = "NASABAH",
    val saldo: Long = 0,
    /** Hanya item KG. */
    val totalKg: Double = 0.0,
    /** Hanya item LITER. Dokumen lama belum punya field ini. */
    val totalLiter: Double = 0.0,
    /** Khusus petugas: unit Bank Sampah tempat bertugas. */
    val bankSampahId: String? = null,
    /** Token FCM HP terakhir yang login; untuk push lewat Cloud Functions (belum dipakai). */
    val fcmToken: String? = null,
    /** Epoch ms foto profil terakhir diganti; null = tidak ada foto. Lihat [FotoProfilDto]. */
    val fotoVersi: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

/**
 * fotoProfil/{uid} — foto profil sebagai bytes JPEG (persegi, maks. 200 KB), tanpa Firebase Storage.
 * Dipisah dari users/{uid} agar listener profil (saldo, nama) tidak ikut mengunduh foto.
 * Ditulis dalam satu WriteBatch bersama `users/{uid}.fotoVersi`.
 */
data class FotoProfilDto(
    val foto: Blob? = null,
    val mime: String = "image/jpeg",
    val ukuranByte: Long = 0,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

/** users/{uid}/notifikasi/{notifId} */
data class NotifikasiDto(
    @DocumentId val id: String = "",
    val judul: String = "",
    val isi: String = "",
    /** "SETOR" | "PENCAIRAN" | "TIKET" | "INFO" */
    val tipe: String = "INFO",
    val refId: String? = null,
    val dibaca: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

/** usernames/{username} — id dokumen = username huruf kecil. */
data class UsernameDto(
    val uid: String = "",
    val email: String = "",
)

/** kategori/{kategoriId} — harga ada per Bank Sampah, lihat [HargaDto]. */
data class KategoriDto(
    @DocumentId val id: String = "",
    val nama: String = "",
    /** Kunci ikon, dipetakan ke ImageVector di UI (lihat ui/common/KategoriIcon.kt). */
    val ikon: String = "",
    val urutan: Int = 0,
    /** "KG" | "LITER"; null = dokumen lama, lihat satuanBawaan. */
    val satuan: String? = null,
)

/** bankSampah/{bankId} */
data class BankSampahDto(
    @DocumentId val id: String = "",
    val nama: String = "",
    val alamat: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    /**
     * Nama hari ("SENIN".."MINGGU") → ["08:00", "15:00"] (buka, tutup). Hari yang tidak ada = tutup.
     * Sumber datanya tools/seed-petugas/bank-sampah.json.
     */
    val jamOperasional: Map<String, List<String>> = emptyMap(),
    /** true = jam belum dipastikan ke pengelola. */
    val jamPerkiraan: Boolean = false,
    /** Saklar "Tutup hari ini" dari petugas (L-17), hanya berlaku pada [tutupTanggal]. */
    val tutupHariIni: Boolean = false,
    /** "yyyy-MM-dd" menurut HP petugas saat saklar dinyalakan; null saat saklar mati. */
    val tutupTanggal: String? = null,
    /** null = tidak ada nomor kontak. */
    val kontak: String? = null,
    /** Uid petugas unit ini, untuk mengirim notifikasi. */
    val petugasIds: List<String> = emptyList(),
)

/** bankSampah/{bankId}/harga/{kategoriId} */
data class HargaDto(
    /** = kategoriId */
    @DocumentId val id: String = "",
    /** Harga per satuan kategori (per kg, atau per liter untuk minyak jelantah). */
    val hargaPerKg: Long = 0,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    /** Uid petugas yang terakhir mengubah. */
    val updatedBy: String? = null,
)

/** Elemen array `items` di dokumen tiket dan transaksi. */
data class ItemTiketDto(
    val kategoriId: String = "",
    val nama: String = "",
    /** Jumlah dalam satuan item ([satuan]). */
    val perkiraanKg: Double = 0.0,
    /** Jumlah dalam satuan item; diisi petugas saat konfirmasi setoran. */
    val beratAktualKg: Double? = null,
    /** Harga per satuan item saat dikonfirmasi. */
    val hargaPerKg: Long? = null,
    val subtotal: Long? = null,
    /** "KG" | "LITER". Selalu ditulis; null hanya di data lama (semua jumlahnya dalam kg). */
    val satuan: String? = null,
)

/** tiket/{tiketId} */
data class TiketDto(
    @DocumentId val id: String = "",
    /** Contoh "SK-20261201-A7K2"; sama dengan id dokumen. */
    val kode: String = "",
    val nasabahId: String = "",
    val nasabahNama: String = "",
    val bankSampahId: String = "",
    val items: List<ItemTiketDto> = emptyList(),
    val estimasiTotal: Long = 0,
    val total: Long? = null,
    /** "MENUNGGU" | "SELESAI" | "BATAL" | "KEDALUWARSA" */
    val status: String = "MENUNGGU",
    @ServerTimestamp val createdAt: Timestamp? = null,
    /** createdAt + 24 jam, diisi aplikasi saat membuat tiket. */
    val expiresAt: Timestamp? = null,
    val petugasId: String? = null,
    val selesaiAt: Timestamp? = null,
)

/** transaksi/{transaksiId} */
data class TransaksiDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    /** Nama nasabah saat transaksi dibuat (petugas tidak perlu membaca users/{userId}). */
    val userNama: String = "",
    /** "SETOR" | "PENCAIRAN" */
    val jenis: String = "SETOR",
    val nominal: Long = 0,
    /** Lihat [StatusTransaksiFirestore]. */
    val status: String = "MENUNGGU",
    val keterangan: String = "",
    val tiketId: String? = null,
    val bankSampahId: String = "",
    val petugasId: String? = null,
    /** Nama petugas yang memproses (nasabah tidak boleh membaca users/{petugasId}). */
    val petugasNama: String? = null,
    val alasanTolak: String? = null,
    /** Khusus SETOR: salinan item tiket dengan jumlah aktual, harga, dan subtotal. */
    val items: List<ItemTiketDto> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

/** Nilai `transaksi.status` di Firestore (berbeda dari StatusTransaksi di domain). */
enum class StatusTransaksiFirestore { MENUNGGU, DISETUJUI, DITOLAK, SELESAI }
