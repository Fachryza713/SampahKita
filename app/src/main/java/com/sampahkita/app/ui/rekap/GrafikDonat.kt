package com.sampahkita.app.ui.rekap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.data.model.SatuanSampah
import com.sampahkita.app.domain.RekapKategori
import com.sampahkita.app.domain.RekapSetoran
import com.sampahkita.app.ui.common.formatJumlah
import com.sampahkita.app.ui.common.formatPersen
import com.sampahkita.app.ui.common.formatRupiah
import com.sampahkita.app.ui.components.Kartu
import com.sampahkita.app.ui.theme.warnaKategori
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

// Ukuran donat besar dan kecil, tebal cincin, serta celah antarpotongan.
private val UKURAN_DONAT = 172.dp
private val TEBAL_CINCIN = 22.dp
private val UKURAN_DONAT_KECIL = 40.dp
private val TEBAL_CINCIN_KECIL = 8.dp
private val CELAH = 2.dp

/** Tambahan tebal potongan yang dipilih, ke arah luar dan dalam. */
private val TONJOLAN = 3.dp

/** Area sentuh tambahan di luar dan dalam cincin 22dp agar mudah diketuk. */
private val LEBIH_SENTUH = 13.dp

/** Lebar minimum legenda di samping donat pada ukuran huruf normal; kurang dari ini pindah ke bawah. */
private val LEBAR_LEGENDA = 140.dp

/** Potongan sekecil apa pun digambar minimal segini (derajat) agar tetap terlihat. */
const val SAPUAN_MINIMUM = 3f

// ---------- Perhitungan (fungsi murni) ----------

/** Satu busur dalam derajat; 0 = arah jam 3, searah jarum jam (sama dengan drawArc). */
data class PotonganDonat(val mulai: Float, val sapuan: Float)

/** Busur untuk setiap [nilai] (> 0), mulai dari pukul 12, dengan [celah] derajat antarpotongan. */
fun potonganDonat(nilai: List<Double>, celah: Float): List<PotonganDonat> {
    if (nilai.isEmpty()) return emptyList()
    if (nilai.size == 1) return listOf(PotonganDonat(-90f, 360f))
    val tersedia = 360f - celah * nilai.size
    val total = nilai.sum()
    val kecil = nilai.map { it / total * tersedia < SAPUAN_MINIMUM }
    val totalBesar = nilai.filterIndexed { i, _ -> !kecil[i] }.sum()
    val sisa = tersedia - SAPUAN_MINIMUM * kecil.count { it }
    var mulai = -90f + celah / 2
    return nilai.mapIndexed { i, n ->
        val sapuan = if (kecil[i]) SAPUAN_MINIMUM else (n / totalBesar * sisa).toFloat()
        PotonganDonat(mulai, sapuan).also { mulai += sapuan + celah }
    }
}

/** Indeks potongan di titik ([dx], [dy]) dari pusat donat; null jika di tengah atau di luar cincin. */
fun potonganDiTitik(
    potongan: List<PotonganDonat>,
    dx: Float,
    dy: Float,
    radiusDalam: Float,
    radiusLuar: Float,
): Int? {
    if (potongan.isEmpty() || hypot(dx, dy) !in radiusDalam..radiusLuar) return null
    val sudut = atan2(dy, dx) * 180f / PI.toFloat()
    // Ketukan di celah dihitung ke potongan dengan tepi terdekat.
    return potongan.indices.minBy { i ->
        val lewat = (sudut - potongan[i].mulai).mod(360f)
        if (lewat <= potongan[i].sapuan) 0f else minOf(lewat - potongan[i].sapuan, 360f - lewat)
    }
}

/** Satu jenis sampah bersatuan KG, siap digambar. */
@Immutable
data class BagianDonat(
    val kategoriId: String,
    val nama: String,
    val kg: Double,
    val rupiah: Long,
    val warna: Color,
)

/** Untuk pembaca layar: setiap jenis dengan jumlahnya, lalu totalnya. */
fun deskripsiDonat(bagian: List<BagianDonat>, totalKg: Double): String =
    "Grafik donat. ${bagian.joinToString { "${it.nama} ${formatJumlah(it.kg, SatuanSampah.KG)}" }}. " +
        "Total ${formatJumlah(totalKg, SatuanSampah.KG)}."

// ---------- Komponen ----------

// Nama jenis sampah dari id-nya.
fun namaKategori(kategori: List<KategoriSampah>, id: String): String =
    kategori.firstOrNull { it.id == id }?.nama ?: id

// Ubah rekap menjadi potongan donat siap gambar (nama, kg, rupiah, warna).
@Composable
fun bagianDonat(rekap: RekapSetoran, kategori: List<KategoriSampah>): List<BagianDonat> =
    rekap.kategoriKg.map {
        BagianDonat(it.kategoriId, namaKategori(kategori, it.kategoriId), it.jumlah, it.rupiah, warnaKategori(it.kategoriId))
    }

/**
 * Donat dengan legenda; ketuk potongan atau baris legenda untuk melihat rinciannya di tengah,
 * ketuk lagi untuk kembali ke total. Legenda pindah ke bawah jika lebarnya tidak cukup.
 *
 * @param kunci pilihan dikosongkan saat kunci berubah (mis. periode diganti).
 */
@Composable
fun DonatDenganLegenda(
    bagian: List<BagianDonat>,
    totalKg: Double,
    kunci: String,
    modifier: Modifier = Modifier,
) {
    var idTerpilih by rememberSaveable(kunci) { mutableStateOf<String?>(null) }
    val terpilih = bagian.firstOrNull { it.kategoriId == idTerpilih }
    val pilih: (String?) -> Unit = { id -> idTerpilih = if (id == idTerpilih) null else id }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val lebarLegenda = LEBAR_LEGENDA * LocalDensity.current.fontScale.coerceAtLeast(1f)
        if (maxWidth >= UKURAN_DONAT + 16.dp + lebarLegenda) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Donat(bagian, totalKg, terpilih, pilih)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    bagian.forEach { BarisLegenda(it, it == terpilih, bertumpuk = true) { pilih(it.kategoriId) } }
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Donat(bagian, totalKg, terpilih, pilih)
                Spacer(Modifier.size(8.dp))
                bagian.forEach { BarisLegenda(it, it == terpilih, bertumpuk = false) { pilih(it.kategoriId) } }
            }
        }
    }
}

// Donat besar yang bisa diketuk; rincian potongan tampil di tengah.
@Composable
private fun Donat(
    bagian: List<BagianDonat>,
    totalKg: Double,
    terpilih: BagianDonat?,
    /** null = area tengah diketuk, kembali ke total. */
    onPilih: (String?) -> Unit,
) {
    val deskripsi = deskripsiDonat(bagian, totalKg)
    val isiTengah = terpilih?.let {
        listOf(it.nama, formatJumlah(it.kg, SatuanSampah.KG), formatPersen(it.kg, totalKg), formatRupiah(it.rupiah))
    }
    val bagianTerbaru by rememberUpdatedState(bagian)
    val onPilihTerbaru by rememberUpdatedState(onPilih)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(UKURAN_DONAT)
            .pointerInput(Unit) {
                detectTapGestures { titik ->
                    val luar = size.width / 2f
                    val radius = luar - TEBAL_CINCIN.toPx() / 2 - TONJOLAN.toPx()
                    val potongan = potonganUntuk(bagianTerbaru, radius, CELAH.toPx())
                    val indeks = potonganDiTitik(
                        potongan = potongan,
                        dx = titik.x - luar,
                        dy = titik.y - luar,
                        radiusDalam = luar - TEBAL_CINCIN.toPx() - LEBIH_SENTUH.toPx(),
                        radiusLuar = luar + LEBIH_SENTUH.toPx(),
                    )
                    onPilihTerbaru(indeks?.let { bagianTerbaru[it].kategoriId })
                }
            }
            // Pembaca layar memilih lewat baris legenda; di sini cukup ringkasannya.
            .clearAndSetSemantics {
                contentDescription = deskripsi
                if (isiTengah != null) stateDescription = "Dipilih: ${isiTengah.joinToString()}"
            },
    ) {
        Cincin(bagian, TEBAL_CINCIN, TONJOLAN, terpilih?.kategoriId, Modifier.fillMaxSize())
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            // Persegi di dalam lingkaran dalam cincin (diameter 172 - 2 × 22 = 128dp).
            modifier = Modifier.width(100.dp),
        ) {
            val gaya = MaterialTheme.typography
            if (isiTengah == null) {
                TeksTengah(formatJumlah(totalKg, SatuanSampah.KG), gaya.titleLarge, FontWeight.Bold)
                TeksTengah("Total", gaya.bodySmall, redup = true)
            } else {
                val (nama, jumlah, persen, rupiah) = isiTengah
                TeksTengah(nama, gaya.labelMedium)
                TeksTengah(jumlah, gaya.titleMedium, FontWeight.Bold)
                TeksTengah(persen, gaya.bodySmall, redup = true)
                TeksTengah(rupiah, gaya.bodySmall, redup = true)
            }
        }
    }
}

/** Satu baris yang mengecil sendiri agar tidak keluar dari lubang donat (huruf besar, nominal panjang). */
@Composable
private fun TeksTengah(teks: String, gaya: TextStyle, tebal: FontWeight? = null, redup: Boolean = false) {
    Text(
        text = teks,
        style = gaya,
        fontWeight = tebal,
        color = if (redup) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = gaya.fontSize, stepSize = 0.5.sp),
    )
}

/** Donat kecil untuk baris daftar, tanpa teks tengah dan tanpa interaksi. */
@Composable
fun DonatKecil(bagian: List<BagianDonat>, totalKg: Double, modifier: Modifier = Modifier) {
    val deskripsi = deskripsiDonat(bagian, totalKg)
    Cincin(
        bagian = bagian,
        tebal = TEBAL_CINCIN_KECIL,
        tonjolan = 0.dp,
        idTerpilih = null,
        modifier = modifier.size(UKURAN_DONAT_KECIL).semantics { contentDescription = deskripsi },
    )
}

/**
 * Cincinnya saja. Potongan yang dipilih menebal sebesar [tonjolan] ke luar dan ke dalam, sisanya
 * memudar. Ruang untuk tonjolan selalu disediakan, jadi ukuran donat tidak berubah saat dipilih.
 */
@Composable
private fun Cincin(bagian: List<BagianDonat>, tebal: Dp, tonjolan: Dp, idTerpilih: String?, modifier: Modifier) {
    Canvas(modifier) {
        val tebalPx = tebal.toPx()
        val tepi = tebalPx / 2 + tonjolan.toPx()
        val potongan = potonganUntuk(bagian, radius = size.width / 2 - tepi, celahPx = CELAH.toPx())
        val kiriAtas = Offset(tepi, tepi)
        val ukuran = Size(size.width - tepi * 2, size.height - tepi * 2)
        potongan.forEachIndexed { i, p ->
            val dipilih = bagian[i].kategoriId == idTerpilih
            drawArc(
                color = bagian[i].warna,
                startAngle = p.mulai,
                sweepAngle = p.sapuan,
                useCenter = false,
                topLeft = kiriAtas,
                size = ukuran,
                alpha = if (idTerpilih == null || dipilih) 1f else 0.35f,
                style = Stroke(if (dipilih) tebalPx + tonjolan.toPx() * 2 else tebalPx),
            )
        }
    }
}

/** @param radius sampai tengah tebal cincin; di situ lebar celahnya tepat [celahPx]. */
private fun potonganUntuk(bagian: List<BagianDonat>, radius: Float, celahPx: Float): List<PotonganDonat> =
    potonganDonat(bagian.map { it.kg }, celah = celahPx / radius * 180f / PI.toFloat())

/** @param bertumpuk true = jumlah di bawah nama (legenda di samping donat). */
@Composable
private fun BarisLegenda(bagian: BagianDonat, dipilih: Boolean, bertumpuk: Boolean, onKetuk: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (dipilih) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
            .toggleable(value = dipilih, onValueChange = { onKetuk() })
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        KotakWarna(bagian.warna)
        Spacer(Modifier.width(8.dp))
        val jumlah = formatJumlah(bagian.kg, SatuanSampah.KG)
        if (bertumpuk) {
            Column(Modifier.weight(1f)) {
                NamaLegenda(bagian.nama)
                JumlahLegenda(jumlah)
            }
        } else {
            NamaLegenda(bagian.nama, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            JumlahLegenda(jumlah)
        }
    }
}

// Nama jenis sampah di legenda.
@Composable
private fun NamaLegenda(nama: String, modifier: Modifier = Modifier) {
    Text(nama, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
}

// Jumlah kg di legenda.
@Composable
private fun JumlahLegenda(jumlah: String) {
    Text(
        text = jumlah,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

// Kotak kecil penanda warna jenis sampah.
@Composable
fun KotakWarna(warna: Color) {
    Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(warna))
}

/** Donat + legenda untuk kategori KG, lalu kartu terpisah untuk setiap kategori LITER. */
@Composable
fun GrafikRekap(
    rekap: RekapSetoran,
    kategori: List<KategoriSampah>,
    kunci: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val bagian = bagianDonat(rekap, kategori)
        if (bagian.isNotEmpty()) {
            Kartu(
                modifier = Modifier.fillMaxWidth(),
            ) {
                DonatDenganLegenda(bagian, rekap.totalKg, kunci, Modifier.padding(16.dp))
            }
        }
        rekap.kategoriLiter.forEach { KartuMinyak(it, namaKategori(kategori, it.kategoriId)) }
    }
}

/** Kategori bersatuan liter tidak masuk donat karena tidak bisa dijumlahkan dengan kg. */
@Composable
private fun KartuMinyak(minyak: RekapKategori, nama: String) {
    Kartu(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.semantics(mergeDescendants = true) {}.padding(16.dp),
        ) {
            IkonTetes(minyak.kategoriId, Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                text = nama,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatJumlah(minyak.jumlah, minyak.satuan),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

// Ikon tetes untuk sampah cair (minyak jelantah).
@Composable
fun IkonTetes(kategoriId: String, modifier: Modifier = Modifier) {
    Icon(Icons.Outlined.WaterDrop, contentDescription = null, tint = warnaKategori(kategoriId), modifier = modifier)
}
