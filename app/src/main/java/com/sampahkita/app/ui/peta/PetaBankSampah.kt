package com.sampahkita.app.ui.peta

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sampahkita.app.data.lokasi.Koordinat
import com.sampahkita.app.ui.theme.BiruLokasiPeta
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdate
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** Style peta gratis tanpa API key dari OpenFreeMap (data OpenStreetMap). */
private const val URL_STYLE = "https://tiles.openfreemap.org/styles/liberty"

private const val SUMBER_BANK = "sumber-bank"
private const val SUMBER_SAYA = "sumber-lokasi-saya"
private const val SUMBER_RUTE = "sumber-rute"
private const val LAPISAN_BANK = "lapisan-bank"
private const val LAPISAN_SAYA = "lapisan-lokasi-saya"
private const val LAPISAN_RUTE = "lapisan-rute"
private const val LAPISAN_RUTE_CADANGAN = "lapisan-rute-cadangan"
private const val IKON_BANK = "ikon-bank"
private const val IKON_BANK_TERPILIH = "ikon-bank-terpilih"
private const val PROP_ID = "id"
private const val PROP_TERPILIH = "terpilih"
private const val PROP_CADANGAN = "cadangan"

/** Zoom saat kamera mendekat ke satu Bank Sampah. */
const val ZOOM_FOKUS = 16.0
private const val ZOOM_LOKASI_SAYA = 15.0
private const val DURASI_ANIMASI_MS = 800

/** Satu marker Bank Sampah di peta. */
@Immutable
data class PenandaBank(val id: String, val lat: Double, val lng: Double)

/** Garis di peta: rute OSRM, atau garis lurus putus-putus jika rute gagal dimuat ([cadangan]). */
@Immutable
data class GarisRute(val titik: List<Koordinat>, val cadangan: Boolean)

/**
 * Perintah kamera dari layar (ketuk kartu, tombol "Lokasi saya", rute dimuat). Perintah yang datang
 * sebelum peta siap disimpan lalu dijalankan begitu style selesai dimuat.
 *
 * Peta mengisi seluruh layar di belakang panel; titik tujuan kamera diletakkan di tengah bagian
 * peta yang masih terlihat, di antara [tertutupAtasPx] dan [tertutupBawahPx].
 */
@Stable
class KontrolPeta {
    private var peta: MapLibreMap? = null
    private var tertunda: ((MapLibreMap) -> Unit)? = null

    /** Tinggi bagian atas peta (px) yang tertutup status bar dan kartu rute. */
    var tertutupAtasPx = 0

    /** Tinggi bagian bawah peta (px) yang tertutup sheet daftar Bank Sampah. */
    var tertutupBawahPx = 0

    /** Jarak tepi (px) saat menampilkan beberapa titik sekaligus. */
    internal var marginPx = 0
    internal var lebarPx = 0
    internal var tinggiPx = 0

    // Peta selesai dimuat: simpan, lalu jalankan perintah kamera yang tertunda.
    internal fun siap(map: MapLibreMap) {
        peta = map
        tertunda?.invoke(map)
        tertunda = null
    }

    // Peta ditutup: lupakan supaya tidak dipakai lagi.
    internal fun lepas() {
        peta = null
    }

    // Jalankan perintah kamera sekarang, atau simpan dulu jika peta belum siap.
    private fun jalankan(aksi: (MapLibreMap) -> Unit) {
        peta?.let(aksi) ?: run { tertunda = aksi }
    }

    /** Animasi ke satu Bank Sampah (zoom 16). */
    fun fokus(lat: Double, lng: Double) = jalankan {
        it.animateCamera(keTitik(lat, lng, ZOOM_FOKUS), DURASI_ANIMASI_MS)
    }

    // Geser kamera ke lokasi HP.
    fun keLokasiSaya(posisi: Koordinat) = jalankan {
        it.animateCamera(keTitik(posisi.lat, posisi.lng, ZOOM_LOKASI_SAYA), DURASI_ANIMASI_MS)
    }

    /** Tampilkan semua [titik] sekaligus (fit bounds). Satu titik saja → zoom ke titik itu. */
    fun tampilkanSemua(titik: List<Koordinat>, animasi: Boolean = true) = jalankan { map ->
        val update = when (titik.size) {
            0 -> return@jalankan
            1 -> keTitik(titik[0].lat, titik[0].lng, ZOOM_FOKUS)
            else -> {
                val bounds = LatLngBounds.Builder().includes(titik.map { LatLng(it.lat, it.lng) }).build()
                val (kiri, atas, kanan, bawah) = padding(marginPx)
                CameraUpdateFactory.newLatLngBounds(bounds, kiri, atas, kanan, bawah)
            }
        }
        if (animasi) map.animateCamera(update, DURASI_ANIMASI_MS) else map.moveCamera(update)
    }

    /** Kamera ke satu titik, di tengah bagian peta yang tidak tertutup panel. */
    private fun keTitik(lat: Double, lng: Double, zoom: Double): CameraUpdate {
        val (kiri, atas, kanan, bawah) = padding(0)
        val posisi = CameraPosition.Builder()
            .target(LatLng(lat, lng))
            .zoom(zoom)
            .padding(kiri.toDouble(), atas.toDouble(), kanan.toDouble(), bawah.toDouble())
            .build()
        return CameraUpdateFactory.newCameraPosition(posisi)
    }

    /** Padding kamera (kiri, atas, kanan, bawah) dalam px: bagian yang tertutup panel ditambah [margin]. */
    private fun padding(margin: Int): IntArray {
        var atas = tertutupAtasPx + margin
        var bawah = tertutupBawahPx + margin
        // Layar pendek (landscape): panel bisa lebih tinggi dari peta. Sisakan minimal 1/6 tinggi peta
        // agar perhitungan kamera MapLibre tetap valid.
        val batas = tinggiPx - maxOf(tinggiPx / 6, marginPx)
        if (tinggiPx > 0 && atas + bawah > batas) {
            val skala = batas.toFloat() / (atas + bawah)
            atas = (atas * skala).toInt()
            bawah = (bawah * skala).toInt()
        }
        val sisi = if (lebarPx > 0) minOf(margin, lebarPx / 4) else margin
        return intArrayOf(sisi, atas, sisi, bawah)
    }
}

/**
 * Peta OpenStreetMap (MapLibre Native) berisi marker Bank Sampah, titik biru lokasi HP, dan garis rute.
 * MapView mengikuti lifecycle layar (onStart/onResume/onPause/onStop) dan dihancurkan saat composable
 * ini keluar dari komposisi. Pakai `key(...)` di pemanggil untuk membuat ulang peta (Coba lagi).
 *
 * @param onGagalMuat style peta gagal dimuat (mis. offline); pemanggil menampilkan pesan pengganti.
 */
@Composable
fun PetaBankSampah(
    penanda: List<PenandaBank>,
    terpilihId: String?,
    lokasiSaya: Koordinat?,
    garisRute: GarisRute?,
    kontrol: KontrolPeta,
    onPenandaDiketuk: (String) -> Unit,
    onGagalMuat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val warnaBank = MaterialTheme.colorScheme.primary.toArgb()
    val warnaTerpilih = MaterialTheme.colorScheme.tertiary.toArgb()
    val warnaTepi = MaterialTheme.colorScheme.surface.toArgb()
    val warnaRute = MaterialTheme.colorScheme.primary.toArgb()
    val onKetuk by rememberUpdatedState(onPenandaDiketuk)
    val onGagal by rememberUpdatedState(onGagalMuat)

    val mapView = remember {
        // Wajib dipanggil sekali sebelum MapView dibuat; tanpa API key (style OpenFreeMap).
        MapLibre.getInstance(context.applicationContext)
        val opsi = MapLibreMapOptions.createFromAttributes(context)
            .textureMode(true) // TextureView: ikut dipotong/dianimasikan Compose dengan benar
            .logoEnabled(false)
            .attributionEnabled(false) // atribusi ditulis sendiri di pojok kiri bawah
            .compassEnabled(false)
        MapView(context, opsi).apply { onCreate(null) }
    }
    var style by remember { mutableStateOf<Style?>(null) }

    kontrol.marginPx = with(density) { 48.dp.roundToPx() }

    // Lifecycle MapView mengikuti layar; dihancurkan saat keluar komposisi.
    DisposableEffect(lifecycleOwner, mapView) {
        val siklus = SiklusMapView(mapView)
        lifecycleOwner.lifecycle.addObserver(siklus)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(siklus)
            siklus.hancurkan()
        }
    }

    // Muat style sekali, lalu pasang sumber data dan lapisan milik SampahKita di atasnya.
    DisposableEffect(mapView) {
        val gagal = MapView.OnDidFailLoadingMapListener { onGagal() }
        mapView.addOnDidFailLoadingMapListener(gagal)
        mapView.getMapAsync { map ->
            map.uiSettings.isRotateGesturesEnabled = false
            map.uiSettings.isTiltGesturesEnabled = false
            map.setStyle(Style.Builder().fromUri(URL_STYLE)) { s ->
                pasangLapisan(s, warnaRute)
                map.addOnMapClickListener { latLng ->
                    val titik = map.projection.toScreenLocation(latLng)
                    val r = with(density) { 20.dp.toPx() }
                    val area = RectF(titik.x - r, titik.y - r, titik.x + r, titik.y + r)
                    val id = map.queryRenderedFeatures(area, LAPISAN_BANK).firstOrNull()?.getStringProperty(PROP_ID)
                    if (id != null) onKetuk(id)
                    id != null
                }
                style = s
                kontrol.siap(map)
            }
        }
        onDispose {
            mapView.removeOnDidFailLoadingMapListener(gagal)
            kontrol.lepas()
        }
    }

    // Ikon marker mengikuti warna tema (terang/gelap).
    LaunchedEffect(style, warnaBank, warnaTerpilih, warnaTepi) {
        val s = style ?: return@LaunchedEffect
        s.addImage(IKON_BANK, buatPin(context, warnaBank, warnaTepi, lebarDp = 32))
        s.addImage(IKON_BANK_TERPILIH, buatPin(context, warnaTerpilih, warnaTepi, lebarDp = 44))
    }

    LaunchedEffect(style, penanda, terpilihId) {
        val s = style ?: return@LaunchedEffect
        val fitur = penanda.map { p ->
            Feature.fromGeometry(Point.fromLngLat(p.lng, p.lat)).apply {
                addStringProperty(PROP_ID, p.id)
                addBooleanProperty(PROP_TERPILIH, p.id == terpilihId)
            }
        }
        s.getSourceAs<GeoJsonSource>(SUMBER_BANK)?.setGeoJson(FeatureCollection.fromFeatures(fitur))
    }

    LaunchedEffect(style, lokasiSaya) {
        val s = style ?: return@LaunchedEffect
        val fitur = lokasiSaya?.let { listOf(Feature.fromGeometry(Point.fromLngLat(it.lng, it.lat))) }.orEmpty()
        s.getSourceAs<GeoJsonSource>(SUMBER_SAYA)?.setGeoJson(FeatureCollection.fromFeatures(fitur))
    }

    LaunchedEffect(style, garisRute, warnaRute) {
        val s = style ?: return@LaunchedEffect
        val fitur = garisRute?.takeIf { it.titik.size >= 2 }?.let { g ->
            val garis = LineString.fromLngLats(g.titik.map { Point.fromLngLat(it.lng, it.lat) })
            listOf(Feature.fromGeometry(garis).apply { addBooleanProperty(PROP_CADANGAN, g.cadangan) })
        }.orEmpty()
        s.getSourceAs<GeoJsonSource>(SUMBER_RUTE)?.setGeoJson(FeatureCollection.fromFeatures(fitur))
        listOf(LAPISAN_RUTE, LAPISAN_RUTE_CADANGAN).forEach { id ->
            s.getLayerAs<LineLayer>(id)?.setProperties(PropertyFactory.lineColor(warnaRute))
        }
    }

    // Saat dibuka, kamera menampilkan semua marker (sekali saja).
    var sudahFitAwal by remember { mutableStateOf(false) }
    LaunchedEffect(style, penanda) {
        if (style != null && penanda.isNotEmpty() && !sudahFitAwal) {
            kontrol.tampilkanSemua(penanda.map { Koordinat(it.lat, it.lng) }, animasi = false)
            sudahFitAwal = true
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier.onSizeChanged {
            kontrol.lebarPx = it.width
            kontrol.tinggiPx = it.height
        },
    )
}

/**
 * Atribusi wajib OpenStreetMap/OpenFreeMap. Ditaruh oleh layar (bukan di dalam peta) agar selalu
 * terlihat di atas panel yang menutupi bagian bawah peta.
 */
@Composable
fun AtribusiPeta(modifier: Modifier = Modifier) {
    Text(
        text = "© OpenStreetMap contributors · OpenFreeMap",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** Sumber GeoJSON + lapisan: rute paling bawah, lalu titik lokasi HP, lalu marker Bank Sampah. */
private fun pasangLapisan(style: Style, warnaRute: Int) {
    style.addSource(GeoJsonSource(SUMBER_RUTE))
    style.addSource(GeoJsonSource(SUMBER_SAYA))
    style.addSource(GeoJsonSource(SUMBER_BANK))

    val cadangan = Expression.eq(Expression.get(PROP_CADANGAN), true)
    style.addLayer(
        LineLayer(LAPISAN_RUTE, SUMBER_RUTE)
            .withFilter(Expression.not(cadangan))
            .withProperties(
                PropertyFactory.lineColor(warnaRute),
                PropertyFactory.lineWidth(6f), // satuan MapLibre = dp
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
    )
    // Rute gagal dimuat: garis lurus putus-putus dari lokasi HP ke Bank Sampah.
    style.addLayer(
        LineLayer(LAPISAN_RUTE_CADANGAN, SUMBER_RUTE)
            .withFilter(cadangan)
            .withProperties(
                PropertyFactory.lineColor(warnaRute),
                PropertyFactory.lineWidth(4f),
                PropertyFactory.lineDasharray(arrayOf(2f, 2f)),
            ),
    )
    style.addLayer(
        CircleLayer(LAPISAN_SAYA, SUMBER_SAYA).withProperties(
            PropertyFactory.circleRadius(8f),
            PropertyFactory.circleColor(BiruLokasiPeta.toArgb()),
            PropertyFactory.circleStrokeWidth(3f),
            PropertyFactory.circleStrokeColor(android.graphics.Color.WHITE),
        ),
    )
    val terpilih = Expression.eq(Expression.get(PROP_TERPILIH), true)
    style.addLayer(
        SymbolLayer(LAPISAN_BANK, SUMBER_BANK).withProperties(
            PropertyFactory.iconImage(
                Expression.switchCase(terpilih, Expression.literal(IKON_BANK_TERPILIH), Expression.literal(IKON_BANK)),
            ),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            // Marker terpilih digambar paling atas.
            PropertyFactory.symbolSortKey(Expression.switchCase(terpilih, Expression.literal(1f), Expression.literal(0f))),
        ),
    )
}

/** Gambar pin (lingkaran + ujung lancip) berwarna [warna] dengan tepi dan titik tengah [warnaTepi]. */
private fun buatPin(context: Context, warna: Int, warnaTepi: Int, lebarDp: Int): Bitmap {
    val d = context.resources.displayMetrics.density
    val lebar = (lebarDp * d).toInt()
    val tinggi = (lebarDp * 1.35f * d).toInt()
    val tepi = 2f * d
    val r = lebar / 2f - tepi
    val cx = lebar / 2f
    val cy = r + tepi
    val bentuk = Path().apply {
        addCircle(cx, cy, r, Path.Direction.CW)
        val segitiga = Path().apply {
            moveTo(cx - r * 0.75f, cy + r * 0.6f)
            lineTo(cx, tinggi - tepi)
            lineTo(cx + r * 0.75f, cy + r * 0.6f)
            close()
        }
        op(segitiga, Path.Op.UNION)
    }
    return Bitmap.createBitmap(lebar, tinggi, Bitmap.Config.ARGB_8888).also { bitmap ->
        val canvas = Canvas(bitmap)
        val cat = Paint(Paint.ANTI_ALIAS_FLAG)
        cat.style = Paint.Style.FILL
        cat.color = warna
        canvas.drawPath(bentuk, cat)
        cat.style = Paint.Style.STROKE
        cat.strokeWidth = tepi
        cat.color = warnaTepi
        canvas.drawPath(bentuk, cat)
        cat.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, r * 0.38f, cat)
    }
}

/**
 * Meneruskan lifecycle layar ke MapView. onCreate sudah dipanggil saat MapView dibuat; urutan
 * onStart → onResume → onPause → onStop dijaga agar tidak ada langkah yang terlewat atau ganda.
 */
private class SiklusMapView(private val mapView: MapView) : LifecycleEventObserver {
    private var state = Lifecycle.State.CREATED

    override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
        when (event) {
            Lifecycle.Event.ON_START -> if (state == Lifecycle.State.CREATED) {
                mapView.onStart()
                state = Lifecycle.State.STARTED
            }
            Lifecycle.Event.ON_RESUME -> if (state == Lifecycle.State.STARTED) {
                mapView.onResume()
                state = Lifecycle.State.RESUMED
            }
            Lifecycle.Event.ON_PAUSE -> if (state == Lifecycle.State.RESUMED) {
                mapView.onPause()
                state = Lifecycle.State.STARTED
            }
            Lifecycle.Event.ON_STOP -> if (state == Lifecycle.State.STARTED) {
                mapView.onStop()
                state = Lifecycle.State.CREATED
            }
            Lifecycle.Event.ON_DESTROY -> hancurkan()
            else -> Unit
        }
    }

    /** Turunkan ke DESTROYED: onPause/onStop dulu jika perlu, lalu onDestroy (sekali saja). */
    fun hancurkan() {
        if (state == Lifecycle.State.DESTROYED) return
        if (state == Lifecycle.State.RESUMED) mapView.onPause()
        if (state == Lifecycle.State.RESUMED || state == Lifecycle.State.STARTED) mapView.onStop()
        mapView.onDestroy()
        state = Lifecycle.State.DESTROYED
    }
}
