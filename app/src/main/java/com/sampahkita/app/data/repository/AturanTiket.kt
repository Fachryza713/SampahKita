package com.sampahkita.app.data.repository

import com.sampahkita.app.ui.common.formatKg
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

/** Subtotal satu item: berat × harga, dibulatkan ke rupiah. */
fun subtotal(kg: Double, hargaPerKg: Long): Long = (kg * hargaPerKg).roundToLong()

/** Bulatkan ke 2 desimal agar total kg tidak menumpuk galat pecahan (1.5 + 2.3 = 3.8, bukan 3.7999…). */
fun bulatkanKg(kg: Double): Double = (kg * 100).roundToLong() / 100.0

/** ("Kardus", 1.5), ("Botol PET", 1.0) → "Setor Kardus 1,5 kg & Botol PET 1,0 kg". */
fun keteranganSetor(item: List<Pair<String, Double>>): String =
    "Setor " + item.joinToString(" & ") { (nama, kg) -> "$nama ${formatKg(kg)}" }
