package com.sampahkita.app.ui.notifikasi

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.ui.splash.LocalPembukaSelesai

/**
 * Android 13+: penjelasan singkat lalu dialog izin `POST_NOTIFICATIONS` sistem. Hanya ditanya
 * sekali per instalasi, baik dijawab "Izinkan" maupun "Nanti saja". Tampilkan setelah login.
 */
@Composable
fun MintaIzinNotifikasi(
    role: Role,
    viewModel: IzinNotifikasiViewModel = viewModel(factory = IzinNotifikasiViewModel.Factory),
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val sudahDitanya by viewModel.sudahDitanya.collectAsStateWithLifecycle()
    // Menutup dialog seketika, sebelum DataStore selesai menyimpan.
    var ditutup by rememberSaveable { mutableStateOf(false) }
    // Hasil tidak perlu diproses: pop-up mengecek izin setiap kali akan tampil.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    val sudahDiizinkan = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    // Tunggu animasi pembuka selesai: dialog tampil di atasnya dan bisa disentuh.
    if (ditutup || sudahDitanya != false || sudahDiizinkan || !LocalPembukaSelesai.current) return

    val selesai = {
        ditutup = true
        viewModel.tandaiSudahDitanya()
    }
    AlertDialog(
        onDismissRequest = selesai,
        icon = { Icon(Icons.Outlined.NotificationsActive, contentDescription = null) },
        title = { Text("Aktifkan notifikasi?") },
        text = {
            Text(
                if (role == Role.PETUGAS) {
                    "Agar kamu langsung tahu saat ada nasabah yang mengajukan pencairan saldo."
                } else {
                    "Agar kamu langsung tahu saat setoranmu dikonfirmasi petugas dan saat pencairan " +
                        "saldo disetujui atau ditolak."
                },
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    selesai()
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
            ) { Text("Izinkan") }
        },
        dismissButton = { TextButton(onClick = selesai) { Text("Nanti saja") } },
    )
}
