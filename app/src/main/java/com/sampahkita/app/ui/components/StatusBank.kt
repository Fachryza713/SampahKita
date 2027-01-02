package com.sampahkita.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sampahkita.app.data.model.BankSampah
import com.sampahkita.app.domain.StatusBuka
import com.sampahkita.app.domain.StatusOperasional
import com.sampahkita.app.ui.common.formatJarak

// Teks status yang dibaca pengguna.
val StatusBuka.label: String
    get() = when (this) {
        StatusBuka.BUKA -> "Buka"
        StatusBuka.TUTUP_SEBENTAR_LAGI -> "Tutup sebentar lagi"
        StatusBuka.TUTUP -> "Tutup"
    }

/** Satu baris ringkas untuk menu pilih Bank Sampah: "2,4 km · Buka" / "Tutup · Buka Senin pukul 08.00". */
fun ringkasanBank(bank: BankSampah, status: StatusOperasional): String =
    listOfNotNull(
        bank.jarakKm?.let(::formatJarak),
        status.status.label,
        status.keterangan?.takeIf { status.status == StatusBuka.TUTUP },
    ).joinToString(" · ")

/** Badge Buka (hijau), Tutup sebentar lagi (kuning), Tutup (merah). */
@Composable
fun BadgeStatusBank(status: StatusBuka, modifier: Modifier = Modifier) {
    val warna = MaterialTheme.colorScheme
    val (latar, teks) = when (status) {
        StatusBuka.BUKA -> warna.primaryContainer to warna.onPrimaryContainer
        StatusBuka.TUTUP_SEBENTAR_LAGI -> warna.tertiaryContainer to warna.onTertiaryContainer
        StatusBuka.TUTUP -> warna.errorContainer to warna.onErrorContainer
    }
    Text(
        text = status.label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = teks,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(latar)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}
