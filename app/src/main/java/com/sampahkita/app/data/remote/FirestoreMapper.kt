package com.sampahkita.app.data.remote

import com.google.firebase.Timestamp
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.data.model.HariOperasional
import com.sampahkita.app.data.model.ID_MINYAK_JELANTAH
import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.JamBukaTutup
import com.sampahkita.app.data.model.JenisTransaksi
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.Notifikasi
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.data.model.SatuanSampah
import com.sampahkita.app.data.model.StatusTiket
import com.sampahkita.app.data.model.StatusTransaksi
import com.sampahkita.app.data.model.TiketSetor
import com.sampahkita.app.data.model.TipeNotifikasi
import com.sampahkita.app.data.model.Transaksi
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.model.satuanBawaan
import com.sampahkita.app.data.remote.dto.BankSampahDto
import com.sampahkita.app.data.remote.dto.ItemTiketDto
import com.sampahkita.app.data.remote.dto.KategoriDto
import com.sampahkita.app.data.remote.dto.NotifikasiDto
import com.sampahkita.app.data.remote.dto.StatusTransaksiFirestore
import com.sampahkita.app.data.remote.dto.TiketDto
import com.sampahkita.app.data.remote.dto.TransaksiDto
import com.sampahkita.app.data.remote.dto.UserDto
import com.sampahkita.app.data.repository.bulatkanJumlah
import com.sampahkita.app.data.repository.keteranganSetor
import com.sampahkita.app.data.repository.subtotal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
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
    totalLiter = totalLiter,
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
    totalLiter = totalLiter,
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

// ---------- satuan ----------

/**
 * Konversi minyak jelantah data lama: 1 kg kira-kira 1,1 liter. Sama dengan LITER_PER_KG_MINYAK di
 * tools/seed-petugas/hitung-ulang.js.
 */
const val LITER_PER_KG_MINYAK = 1.1

/** null (dokumen lama) atau nilai yang tidak dikenal → [satuanBawaan]. */
private fun String?.keSatuan(kategoriId: String): SatuanSampah =
    orEmpty().keEnum(satuanBawaan(kategoriId))

/**
 * Item dengan `satuan` terisi. Minyak jelantah TANPA satuan = data lama dalam kg, jumlahnya
 * dikonversi ke liter (harga dan subtotal tetap). Item yang sudah bersatuan tidak dikonversi lagi.
 */
fun ItemTiketDto.denganSatuan(): ItemTiketDto = when {
    satuan != null -> this
    kategoriId == ID_MINYAK_JELANTAH -> copy(
        perkiraanKg = bulatkanJumlah(perkiraanKg * LITER_PER_KG_MINYAK),
        beratAktualKg = beratAktualKg?.let { bulatkanJumlah(it * LITER_PER_KG_MINYAK) },
        satuan = SatuanSampah.LITER.name,
    )
    else -> copy(satuan = satuanBawaan(kategoriId).name)
}

// ---------- kategori & harga ----------

/** @param hargaPerKg harga per satuan dari bankSampah/{bankId}/harga/{kategoriId}. */
fun KategoriDto.toDomain(hargaPerKg: Long): KategoriSampah = KategoriSampah(
    id = id,
    nama = nama,
    hargaPerKg = hargaPerKg,
    ikon = ikon,
    satuan = satuan.keSatuan(id),
)

// ---------- bankSampah ----------

private val FORMAT_JAM_FIRESTORE: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val BACA_JAM_FIRESTORE: DateTimeFormatter = DateTimeFormatter.ofPattern("H:mm")

/**
 * {"SENIN": ["08:00", "15:00"]} → jadwal domain. Hari atau jam yang tidak terbaca (salah ketik di
 * Console, jam tutup ≤ jam buka) dilewati, sehingga hari itu dianggap tutup.
 */
fun bacaJamOperasional(data: Map<String, List<String>>): Map<HariOperasional, JamBukaTutup> =
    data.mapNotNull { (namaHari, jam) ->
        val hari = HariOperasional.entries.firstOrNull { it.name == namaHari.trim().uppercase() }
        val buka = jam.getOrNull(0)?.keJam()
        val tutup = jam.getOrNull(1)?.keJam()
        if (hari == null || buka == null || tutup == null || !tutup.isAfter(buka)) null
        else hari to JamBukaTutup(buka, tutup)
    }.toMap()

private fun String.keJam(): LocalTime? = runCatching { LocalTime.parse(trim(), BACA_JAM_FIRESTORE) }.getOrNull()

/** Kebalikan [bacaJamOperasional]: jadwal domain → {"SENIN": ["08:00", "15:00"]}. */
fun Map<HariOperasional, JamBukaTutup>.keFirestore(): Map<String, List<String>> =
    entries.associate { (hari, jam) ->
        hari.name to listOf(jam.buka.format(FORMAT_JAM_FIRESTORE), jam.tutup.format(FORMAT_JAM_FIRESTORE))
    }

/** @param jarakKm dihitung di HP dari lat/lng; null jika lokasi HP belum tersedia. */
fun BankSampahDto.toDomain(jarakKm: Double? = null): BankSampah = BankSampah(
    id = id,
    nama = nama,
    alamat = alamat,
    lat = lat,
    lng = lng,
    jarakKm = jarakKm,
    jamOperasional = bacaJamOperasional(jamOperasional),
    jamPerkiraan = jamPerkiraan,
    tutupHariIni = tutupHariIni,
    tutupTanggal = tutupTanggal?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
    kontak = kontak?.trim()?.takeIf { it.isNotEmpty() },
)

/** Untuk data awal (SeedData). petugasIds tidak diisi: diisi script tools/seed-petugas. */
fun BankSampah.toDto(): BankSampahDto = BankSampahDto(
    nama = nama,
    alamat = alamat,
    lat = lat,
    lng = lng,
    jamOperasional = jamOperasional.keFirestore(),
    jamPerkiraan = jamPerkiraan,
    tutupHariIni = tutupHariIni,
    tutupTanggal = tutupTanggal?.toString(),
    kontak = kontak,
)

// ---------- tiket ----------

fun ItemTiketDto.toDomain(): ItemSetor = denganSatuan().let { item ->
    ItemSetor(
        kategoriId = item.kategoriId,
        perkiraanKg = item.perkiraanKg,
        beratAktualKg = item.beratAktualKg,
        satuan = item.satuan.keSatuan(item.kategoriId),
        subtotal = item.subtotal,
    )
}

/** Untuk tiket baru: satuan selalu ditulis. */
fun ItemSetor.toDto(nama: String): ItemTiketDto = ItemTiketDto(
    kategoriId = kategoriId,
    nama = nama,
    perkiraanKg = perkiraanKg,
    satuan = satuan.name,
)

/**
 * Item yang dikonfirmasi petugas, siap ditulis ke tiket dan transaksi.
 * @param jumlahAktual dalam satuan item; null = pakai perkiraan (tiket lama sudah dikonversi ke liter).
 * @param harga harga per satuan hari ini.
 */
fun ItemTiketDto.ditimbang(jumlahAktual: Double?, harga: Long): ItemTiketDto {
    val item = denganSatuan()
    val jumlah = jumlahAktual ?: item.perkiraanKg
    return item.copy(beratAktualKg = jumlah, hargaPerKg = harga, subtotal = subtotal(jumlah, harga))
}

/** "Setor Kardus 1,5 kg & Minyak Jelantah 1,0 L" dari item tiket/transaksi. */
fun keteranganSetorDari(items: List<ItemTiketDto>): String =
    keteranganSetor(items.map { it.nama.ifBlank { it.kategoriId } to it.toDomain() })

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
    // Disusun ulang dari items agar riwayat lama (teksnya "kg") juga tampil dalam liter.
    keterangan = if (jenis == JenisTransaksi.SETOR.name && items.isNotEmpty()) keteranganSetorDari(items) else keterangan,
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
