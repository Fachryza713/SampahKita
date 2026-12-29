package com.sampahkita.app.data.repository

import com.sampahkita.app.data.model.ItemSetor
import com.sampahkita.app.data.model.SatuanSampah
import com.sampahkita.app.ui.common.formatJumlah
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToLong
import kotlin.random.Random

/** Tiket berlaku 24 jam sejak dibuat. */
const val MASA_BERLAKU_TIKET_JAM = 24L

/** Contoh "SK-20261203-A7K2". */
val POLA_KODE_TIKET = Regex("""SK-\d{8}-[A-Z0-9]{4}""")

private val FORMAT_TANGGAL_KODE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")

/** Tanpa O/0 dan I/1 agar tidak tertukar saat petugas mengetik kode. */
private const val KARAKTER_KODE = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

/** `SK-yyyyMMdd-XXXX`, XXXX = 4 karakter acak huruf besar/angka. */
fun buatKodeTiket(tanggal: LocalDate, acak: Random = Random.Default): String =
    "SK-${tanggal.format(FORMAT_TANGGAL_KODE)}-" + (1..4).map { KARAKTER_KODE[acak.nextInt(KARAKTER_KODE.length)] }.joinToString("")

/** Subtotal satu item: jumlah × harga per satuan, dibulatkan ke rupiah. */
fun subtotal(jumlah: Double, hargaPerSatuan: Long): Long = (jumlah * hargaPerSatuan).roundToLong()

/** Rupiah satu item: subtotal yang tercatat saat setoran, atau harga sekarang × jumlah jika tidak ada. */
fun nilaiItem(item: ItemSetor, hargaSekarang: Long): Long = item.subtotal ?: subtotal(item.jumlah, hargaSekarang)

/** Bulatkan ke 2 desimal agar total tidak menumpuk galat pecahan (1.5 + 2.3 = 3.8, bukan 3.7999…). */
fun bulatkanJumlah(jumlah: Double): Double = (jumlah * 100).roundToLong() / 100.0

/** Total jumlah item bersatuan [satuan] saja: kg dan liter tidak pernah dijumlahkan. */
fun totalSatuan(items: List<ItemSetor>, satuan: SatuanSampah): Double =
    bulatkanJumlah(items.filter { it.satuan == satuan }.sumOf { it.jumlah })

/** Nama → item, contoh "Setor Kardus 1,5 kg & Minyak Jelantah 1,0 L". */
fun keteranganSetor(item: List<Pair<String, ItemSetor>>): String =
    "Setor " + item.joinToString(" & ") { (nama, i) -> "$nama ${formatJumlah(i.jumlah, i.satuan)}" }
