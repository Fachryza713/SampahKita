package com.sampahkita.app.data.remote

import com.google.firebase.Timestamp
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.Notifikasi
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.data.model.TipeNotifikasi
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.remote.dto.BankSampahDto
import com.sampahkita.app.data.remote.dto.ItemTiketDto
import com.sampahkita.app.data.remote.dto.KategoriDto
import com.sampahkita.app.data.remote.dto.NotifikasiDto
import com.sampahkita.app.data.remote.dto.StatusTransaksiFirestore
import com.sampahkita.app.data.remote.dto.TiketDto
import com.sampahkita.app.data.remote.dto.TransaksiDto
import com.sampahkita.app.data.remote.dto.UserDto
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Mapper DTO Firestore ↔ model domain. Nilai string yang tidak dikenal jatuh ke nilai bawaan
// yang aman, supaya data lama/salah ketik di Console tidak membuat aplikasi crash.

private val FORMAT_WAKTU: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/**
 * Timestamp Firestore → teks "yyyy-MM-dd HH:mm" (format waktu di model domain).
 * null (serverTimestamp yang belum dikonfirmasi server) dianggap "sekarang".
 */
fun Timestamp?.keTeksWaktu(zona: ZoneId = ZoneId.systemDefault()): String =
    LocalDateTime.ofInstant(this?.toInstant() ?: Instant.now(), zona).format(FORMAT_WAKTU)

private inline fun <reified T : Enum<T>> String.keEnum(bawaan: T): T =
    enumValues<T>().firstOrNull { it.name == this } ?: bawaan

// ---------- users ----------

fun UserDto.toDomain(): User = User(
    id = id,
    nama = nama,
    username = username,
    email = email,
    role = role.keEnum(Role.NASABAH),
    saldo = saldo,
    totalKg = totalKg,
    bankSampahId = bankSampahId,
    noHp = noHp,
    fotoVersi = fotoVersi,
)

/** Untuk membuat dokumen users/{uid} baru (fitur 14). Timestamp diisi server. */
fun User.toDto(): UserDto = UserDto(
    nama = nama,
    username = username.lowercase(),
    email = email,
    noHp = noHp,
    role = role.name,
    saldo = saldo,
    totalKg = totalKg,
    bankSampahId = bankSampahId,
)

// ---------- notifikasi ----------

fun NotifikasiDto.toDomain(): Notifikasi = Notifikasi(
    id = id,
    judul = judul,
    isi = isi,
    tipe = tipe.keEnum(TipeNotifikasi.INFO),
    refId = refId,
    dibaca = dibaca,
    dibuat = createdAt.keTeksWaktu(),
)

// ---------- kategori & harga ----------

/** @param hargaPerKg dari bankSampah/{bankId}/harga/{kategoriId}. */
fun KategoriDto.toDomain(hargaPerKg: Long): KategoriSampah = KategoriSampah(
    id = id,
    nama = nama,
    hargaPerKg = hargaPerKg,
    ikon = ikon,
)

// ---------- bankSampah ----------

/** ("08:00", "15:00") → "08.00–15.00", format yang dibaca [com.sampahkita.app.data.model.isBukaPada]. */
fun gabungJam(jamBuka: String, jamTutup: String): String =
    "${jamBuka.replace(':', '.')}–${jamTutup.replace(':', '.')}"

/** @param jarakKm dihitung di HP dari lat/lng; null jika lokasi HP belum tersedia. */
fun BankSampahDto.toDomain(jarakKm: Double? = null): BankSampah = BankSampah(
    id = id,
    nama = nama,
    alamat = alamat,
    jarakKm = jarakKm,
    jamBuka = gabungJam(jamBuka, jamTutup),
    kontak = kontak,
)

// ---------- tiket ----------

fun ItemTiketDto.toDomain(): ItemSetor = ItemSetor(
    kategoriId = kategoriId,
    perkiraanKg = perkiraanKg,
    beratAktualKg = beratAktualKg,
)

/** Tiket MENUNGGU yang `expiresAt`-nya sudah lewat ditampilkan sebagai KEDALUWARSA. */
fun TiketDto.toDomain(sekarang: Instant = Instant.now()): TiketSetor {
    val tersimpan = status.keEnum(StatusTiket.MENUNGGU)
    val lewat = expiresAt?.toInstant()?.isBefore(sekarang) == true
    return TiketSetor(
        id = id,
        kodeQr = kode,
        bankSampahId = bankSampahId,
        items = items.map { it.toDomain() },
        status = if (tersimpan == StatusTiket.MENUNGGU && lewat) StatusTiket.KEDALUWARSA else tersimpan,
        dibuat = createdAt.keTeksWaktu(),
        nasabahId = nasabahId,
        nasabahNama = nasabahNama,
        total = total,
    )
}

// ---------- transaksi ----------

fun StatusTransaksiFirestore.toDomain(): StatusTransaksi = when (this) {
    StatusTransaksiFirestore.MENUNGGU -> StatusTransaksi.MENUNGGU_VALIDASI
    StatusTransaksiFirestore.DISETUJUI, StatusTransaksiFirestore.SELESAI -> StatusTransaksi.BERHASIL
    StatusTransaksiFirestore.DITOLAK -> StatusTransaksi.DITOLAK
}

/** BERHASIL disimpan sebagai SELESAI untuk setoran dan DISETUJUI untuk pencairan. */
fun StatusTransaksi.toFirestore(jenis: JenisTransaksi): StatusTransaksiFirestore = when (this) {
    StatusTransaksi.MENUNGGU_VALIDASI -> StatusTransaksiFirestore.MENUNGGU
    StatusTransaksi.DITOLAK -> StatusTransaksiFirestore.DITOLAK
    StatusTransaksi.BERHASIL ->
        if (jenis == JenisTransaksi.SETOR) StatusTransaksiFirestore.SELESAI else StatusTransaksiFirestore.DISETUJUI
}

fun TransaksiDto.toDomain(): Transaksi = Transaksi(
    id = id,
    jenis = jenis.keEnum(JenisTransaksi.SETOR),
    nominal = nominal,
    keterangan = keterangan,
    tanggal = createdAt.keTeksWaktu(),
    status = status.keEnum(StatusTransaksiFirestore.MENUNGGU).toDomain(),
    rincian = items.map { it.toDomain() },
    petugas = petugasNama,
    bankSampahId = bankSampahId,
    nasabahId = userId,
    nasabahNama = userNama,
    alasanDitolak = alasanTolak,
    tiketId = tiketId,
)
