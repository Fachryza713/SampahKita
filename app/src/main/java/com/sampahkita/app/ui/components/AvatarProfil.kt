package com.sampahkita.app.ui.components

import android.graphics.BitmapFactory
import android.util.Log
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.sampahkita.app.SampahKitaApp
import com.sampahkita.app.data.repository.UserRepository
import com.sampahkita.app.ui.profil.inisial
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** Batas cache foto profil di memori: ±16 foto 512 px (RGB_565 = 512 KB per foto). */
private const val BATAS_CACHE_KB = 8 * 1024

/**
 * Memuat foto profil dari [UserRepository.fotoProfil] dan menyimpan hasil decode di memori dengan
 * kunci "uid-fotoVersi", supaya avatar tidak di-decode ulang setiap recomposition / pindah layar,
 * dan langsung berganti begitu fotoVersi berubah. Satu instance untuk seluruh aplikasi (AppContainer).
 */
class PemuatFotoProfil(private val userRepository: UserRepository) {

    private val cache = object : LruCache<String, ImageBitmap>(BATAS_CACHE_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            (value.asAndroidBitmap().byteCount / 1024).coerceAtLeast(1)
    }

    // Kunci cache: foto baru punya versi baru, jadi foto lama tidak terpakai lagi.
    private fun kunci(uid: String, versi: Long) = "$uid-$versi"

    // Foto yang sudah pernah dimuat, supaya avatar langsung tampil.
    fun dariCache(uid: String, versi: Long?): ImageBitmap? = versi?.let { cache.get(kunci(uid, it)) }

    /** Foto [uid] versi [versi]; null jika tidak ada, gagal dimuat, atau rusak (tampilkan inisial). */
    fun foto(uid: String, versi: Long): Flow<ImageBitmap?> {
        dariCache(uid, versi)?.let { return flowOf(it) }
        return userRepository.fotoProfil(uid)
            .map { bytes -> bytes?.let(::decode)?.also { cache.put(kunci(uid, versi), it) } }
            .catch {
                Log.w(TAG, "Gagal memuat foto profil", it)
                emit(null)
            }
            .flowOn(Dispatchers.Default)
    }

    // Byte JPEG menjadi gambar; null jika rusak.
    private fun decode(bytes: ByteArray): ImageBitmap? {
        // JPEG tanpa transparansi: RGB_565 cukup dan memakai separuh memori.
        val opsi = BitmapFactory.Options().apply { inPreferredConfig = android.graphics.Bitmap.Config.RGB_565 }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opsi)?.asImageBitmap()
    }

    // Label Logcat untuk file ini.
    private companion object {
        const val TAG = "PemuatFotoProfil"
    }
}

/** null di Preview Android Studio (tanpa AppContainer): avatar inisial saja. */
@Composable
private fun pemuatFotoProfil(): PemuatFotoProfil? {
    if (LocalInspectionMode.current) return null
    val app = LocalContext.current.applicationContext as? SampahKitaApp
    return app?.container?.pemuatFotoProfil
}

/**
 * Foto profil bulat; jika tidak punya foto ([fotoVersi] null) atau gagal dimuat, avatar inisial.
 * Saat [fotoVersi] berganti, foto lama tetap tampil sampai foto baru selesai dimuat.
 *
 * @param contentDescription null jika avatar hanya hiasan (mis. sudah dibungkus tombol berlabel).
 */
@Composable
fun AvatarProfil(
    uid: String,
    nama: String,
    fotoVersi: Long?,
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = "Foto profil",
) {
    val pemuat = pemuatFotoProfil()
    var foto by remember(uid) { mutableStateOf(pemuat?.dariCache(uid, fotoVersi)) }
    LaunchedEffect(uid, fotoVersi, pemuat) {
        if (fotoVersi == null || pemuat == null) {
            foto = null
            return@LaunchedEffect
        }
        pemuat.foto(uid, fotoVersi).collect { foto = it }
    }

    val semantik = Modifier.clearAndSetSemantics {
        if (contentDescription != null) {
            this.contentDescription = contentDescription
            role = Role.Image
        }
    }
    val bulat = modifier
        .size(size)
        .clip(CircleShape)
        .then(semantik)

    val gambar = foto
    if (gambar != null) {
        Image(bitmap = gambar, contentDescription = null, contentScale = ContentScale.Crop, modifier = bulat)
    } else {
        val (latar, teks) = warnaAvatar(uid)
        Box(contentAlignment = Alignment.Center, modifier = bulat.background(latar)) {
            Text(
                text = inisial(nama),
                // Proporsional dengan lingkaran, tidak ikut skala huruf sistem (agar tidak keluar lingkaran).
                fontSize = with(LocalDensity.current) { (size * 0.38f).toSp() },
                fontWeight = FontWeight.Bold,
                color = teks,
                maxLines = 1,
            )
        }
    }
}

/** Pasangan (latar, teks) dari colorScheme agar tetap kontras di tema terang & gelap; tetap per akun. */
@Composable
fun warnaAvatar(uid: String): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    val pilihan = listOf(
        c.primary to c.onPrimary,
        c.secondary to c.onSecondary,
        c.tertiary to c.onTertiary,
        c.primaryContainer to c.onPrimaryContainer,
        c.secondaryContainer to c.onSecondaryContainer,
        c.tertiaryContainer to c.onTertiaryContainer,
    )
    return pilihan[Math.floorMod(uid.hashCode(), pilihan.size)]
}
