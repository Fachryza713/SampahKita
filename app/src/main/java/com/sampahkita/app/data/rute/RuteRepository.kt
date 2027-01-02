package com.sampahkita.app.data.rute

import com.sampahkita.app.data.lokasi.Koordinat
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import org.json.JSONObject

/** Mode rute. Motor memakai profil mobil OSRM (FOSSGIS tidak punya profil motor). */
enum class ModeRute(val label: String, val jalurUrl: String) {
    MOTOR("Motor", "routed-car/route/v1/driving"),
    JALAN_KAKI("Jalan kaki", "routed-foot/route/v1/foot"),
}

/** Rute jalan dari OSRM: garis [titik], jarak dalam meter, dan perkiraan waktu dalam detik. */
data class Rute(
    val titik: List<Koordinat>,
    val jarakMeter: Double,
    val durasiDetik: Double,
)

// Penghitung rute dari lokasi HP ke Bank Sampah.
interface RuteRepository {
    /** Satu permintaan rute. Gagal (offline, server sibuk, rute tidak ada) → exception. */
    suspend fun rute(asal: Koordinat, tujuan: Koordinat, mode: ModeRute): Rute
}

/**
 * Layanan rute OSRM gratis dari FOSSGIS (routing.openstreetmap.de), tanpa API key.
 * Kebijakan pemakaiannya meminta User-Agent yang jelas dan tidak membanjiri server, jadi pemanggil
 * hanya meminta saat pengguna mengetuk tombol (lihat PetaViewModel).
 */
class OsrmRuteRepository(
    private val baseUrl: String = "https://routing.openstreetmap.de",
) : RuteRepository {

    override suspend fun rute(asal: Koordinat, tujuan: Koordinat, mode: ModeRute): Rute =
        runInterruptible(Dispatchers.IO) {
            // OSRM memakai urutan lng,lat.
            val url = URL(
                "$baseUrl/${mode.jalurUrl}/${asal.lng},${asal.lat};${tujuan.lng},${tujuan.lat}" +
                    "?overview=full&geometries=geojson",
            )
            val koneksi = url.openConnection() as HttpURLConnection
            try {
                koneksi.connectTimeout = TIMEOUT_MS
                koneksi.readTimeout = TIMEOUT_MS
                koneksi.setRequestProperty("User-Agent", USER_AGENT)
                koneksi.setRequestProperty("Accept", "application/json")
                val kode = koneksi.responseCode
                if (kode != HttpURLConnection.HTTP_OK) throw IOException("Server rute membalas HTTP $kode")
                parseRuteOsrm(koneksi.inputStream.bufferedReader().use { it.readText() })
            } finally {
                koneksi.disconnect()
            }
        }

    // Nama aplikasi yang dikirim ke server rute dan batas waktu menunggu (10 detik).
    private companion object {
        const val USER_AGENT = "SampahKita/1.0 (tugas kuliah UII)"
        const val TIMEOUT_MS = 10_000
    }
}

/** Ambil rute pertama dari balasan OSRM `geometries=geojson`. */
fun parseRuteOsrm(json: String): Rute {
    val root = JSONObject(json)
    val kode = root.optString("code")
    if (kode != "Ok") throw IOException("Rute tidak ditemukan ($kode)")
    val rute = root.getJSONArray("routes").optJSONObject(0) ?: throw IOException("Rute tidak ditemukan")
    val koordinat = rute.getJSONObject("geometry").getJSONArray("coordinates")
    val titik = (0 until koordinat.length()).map { i ->
        val c = koordinat.getJSONArray(i)
        Koordinat(lat = c.getDouble(1), lng = c.getDouble(0))
    }
    if (titik.size < 2) throw IOException("Rute kosong")
    return Rute(titik = titik, jarakMeter = rute.getDouble("distance"), durasiDetik = rute.getDouble("duration"))
}
