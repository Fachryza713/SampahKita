package com.sampahkita.app.data.foto

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Mengubah foto pilihan user menjadi JPEG persegi kecil untuk disimpan di Firestore. */
interface PengolahFoto {
    /**
     * Decode [uri] (Photo Picker / kamera), putar sesuai EXIF, crop tengah jadi persegi, lalu
     * kompres ke JPEG ≤ 200 KB. File sementara kamera dihapus setelah selesai.
     * @throws FotoTidakValidException dengan pesan untuk user.
     */
    suspend fun olah(uri: String): ByteArray
}

/** Folder di cacheDir untuk foto dari kamera; harus sama dengan res/xml/file_paths.xml. */
private const val FOLDER_KAMERA = "kamera"

// Nama FileProvider aplikasi ini; harus sama dengan yang ada di AndroidManifest.
private fun otoritasFileProvider(context: Context) = "${context.packageName}.fileprovider"

/** Buat file kosong untuk `ActivityResultContracts.TakePicture` dan kembalikan Uri FileProvider-nya. */
fun buatUriKamera(context: Context): Uri {
    hapusBerkasKamera(context)
    val folder = File(context.cacheDir, FOLDER_KAMERA).apply { mkdirs() }
    val berkas = File(folder, "foto_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, otoritasFileProvider(context), berkas)
}

/** Hapus semua foto sementara kamera (setelah diolah, atau saat batal memotret). */
fun hapusBerkasKamera(context: Context) {
    File(context.cacheDir, FOLDER_KAMERA).deleteRecursively()
}

// Mengolah foto di HP sebelum diunggah: cek format, potong persegi, perkecil, lalu kompres ke JPEG.
class PengolahFotoProfil(context: Context) : PengolahFoto {

    private val appContext = context.applicationContext
    private val resolver: ContentResolver get() = appContext.contentResolver

    override suspend fun olah(uri: String): ByteArray = withContext(Dispatchers.Default) {
        val u = Uri.parse(uri)
        try {
            val format = periksaFotoAsli(mimeDari(u), ukuranDari(u), Build.VERSION.SDK_INT)
            val persegi = try {
                val asli = decode(u, format)
                persegiPutih(asli, SISI_HASIL.first()).also { if (it !== asli) asli.recycle() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: FotoTidakValidException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gagal decode foto", e)
                throw FotoTidakValidException(PESAN_FOTO_RUSAK)
            } catch (e: OutOfMemoryError) {
                Log.w(TAG, "Foto terlalu besar untuk memori", e)
                throw FotoTidakValidException(PESAN_FOTO_RUSAK)
            }
            try {
                kompresBertahap { sisi, kualitas -> encodeJpeg(persegi, sisi, kualitas) }
            } finally {
                persegi.recycle()
            }
        } finally {
            if (u.authority == otoritasFileProvider(appContext)) hapusBerkasKamera(appContext)
        }
    }

    /** MIME dari provider; jika kosong, tebak dari header file (PNG/JPEG/HEIF dikenali BitmapFactory). */
    private fun mimeDari(uri: Uri): String? =
        resolver.getType(uri) ?: runCatching {
            val opsi = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opsi) }
            opsi.outMimeType
        }.getOrNull()

    /** Ukuran file asli dalam byte; null jika provider tidak memberi tahu. */
    private fun ukuranDari(uri: Uri): Long? {
        val dariQuery = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                val kolom = c.getColumnIndex(OpenableColumns.SIZE)
                if (kolom >= 0 && c.moveToFirst() && !c.isNull(kolom)) c.getLong(kolom) else null
            }
        }.getOrNull()
        if (dariQuery != null && dariQuery > 0) return dariQuery
        return runCatching { resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } }
            .getOrNull()
            ?.takeIf { it > 0 }
    }

    // Baca file foto menjadi bitmap. Android 9+ memakai ImageDecoder, versi lama memakai BitmapFactory.
    private fun decode(uri: Uri, format: FormatFoto): Bitmap =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            decodeImageDecoder(uri)
        } else {
            // HEIF sudah ditolak di periksaFotoAsli untuk Android 8.x.
            check(format != FormatFoto.HEIF)
            decodeBitmapFactory(uri)
        }

    /** Android 9+: PNG/JPG/HEIC; orientasi EXIF diterapkan otomatis oleh ImageDecoder. */
    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeImageDecoder(uri: Uri): Bitmap {
        val source = ImageDecoder.createSource(resolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            // Bitmap software agar bisa digambar ulang dan dikompres.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize(hitungSampleSize(info.size.width, info.size.height))
        }
    }

    /** Android 8.x: PNG/JPG dengan downsampling; orientasi dibaca dari EXIF. */
    private fun decodeBitmapFactory(uri: Uri): Bitmap {
        val batas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, batas) }
        if (batas.outWidth <= 0 || batas.outHeight <= 0) throw FotoTidakValidException(PESAN_FOTO_RUSAK)

        val opsi = BitmapFactory.Options().apply { inSampleSize = hitungSampleSize(batas.outWidth, batas.outHeight) }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opsi) }
            ?: throw FotoTidakValidException(PESAN_FOTO_RUSAK)

        val exif = runCatching { resolver.openInputStream(uri)?.use { ExifInterface(it) } }.getOrNull()
        val derajat = exif?.rotationDegrees ?: 0
        val cermin = exif?.isFlipped == true
        if (derajat == 0 && !cermin) return bitmap

        // Sama seperti Glide: putar dulu, lalu cerminkan horizontal.
        val matrix = Matrix().apply {
            setRotate(derajat.toFloat())
            if (cermin) postScale(-1f, 1f)
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            .also { if (it !== bitmap) bitmap.recycle() }
    }

    /** Crop tengah jadi persegi berukuran [sisi] px, di atas latar putih (PNG transparan tidak jadi hitam). */
    private fun persegiPutih(sumber: Bitmap, sisi: Int): Bitmap {
        val pendek = minOf(sumber.width, sumber.height)
        val x = (sumber.width - pendek) / 2
        val y = (sumber.height - pendek) / 2
        val hasil = Bitmap.createBitmap(sisi, sisi, Bitmap.Config.ARGB_8888)
        Canvas(hasil).apply {
            drawColor(Color.WHITE)
            drawBitmap(sumber, Rect(x, y, x + pendek, y + pendek), Rect(0, 0, sisi, sisi), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        return hasil
    }

    // Perkecil foto persegi ke ukuran [sisi] lalu simpan sebagai JPEG dengan [kualitas] tertentu.
    private fun encodeJpeg(persegi: Bitmap, sisi: Int, kualitas: Int): ByteArray {
        val bitmap = if (sisi == persegi.width) persegi else Bitmap.createScaledBitmap(persegi, sisi, sisi, true)
        return try {
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, kualitas, out)
                out.toByteArray()
            }
        } finally {
            if (bitmap !== persegi) bitmap.recycle()
        }
    }

    // Label Logcat untuk file ini.
    private companion object {
        const val TAG = "PengolahFotoProfil"
    }
}
