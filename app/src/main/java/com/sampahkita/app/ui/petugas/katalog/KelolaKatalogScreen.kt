package com.sampahkita.app.ui.petugas.katalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sampahkita.app.data.model.KategoriSampah
import com.sampahkita.app.ui.common.dataOrNull
import com.sampahkita.app.ui.common.formatHargaSatuan
import com.sampahkita.app.ui.common.formatRupiah
import com.sampahkita.app.ui.common.formatTanggalPanjang
import com.sampahkita.app.ui.common.kategoriIcon
import com.sampahkita.app.ui.components.EmptyState
import com.sampahkita.app.ui.components.KontenUiState
import com.sampahkita.app.ui.components.LoadingState
import com.sampahkita.app.ui.components.SkeletonBaris
import com.sampahkita.app.ui.components.SkeletonTeks

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KelolaKatalogScreen(viewModel: KelolaKatalogViewModel = viewModel(factory = KelolaKatalogViewModel.Factory)) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Tombol simpan & dialog hanya rekomposisi saat nilai yang dibacanya berubah.
    val bisaSimpan by remember {
        derivedStateOf { uiState.dataOrNull()?.let { it.adaPerubahan && !it.isMenyimpan } == true }
    }
    val isMenyimpan by remember { derivedStateOf { uiState.dataOrNull()?.isMenyimpan == true } }
    val stateDialog by remember { derivedStateOf { uiState.dataOrNull()?.takeIf { it.sedangDiedit != null } } }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { viewModel.pesan.collect { snackbarHostState.showSnackbar(it) } }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Kelola Katalog") }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Box(Modifier.padding(16.dp)) {
                Button(
                    onClick = viewModel::simpan,
                    enabled = bisaSimpan,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    if (isMenyimpan) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                    } else {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Simpan Harga Hari Ini")
                    }
                }
            }
        },
    ) { innerPadding ->
        KontenUiState(
            uiState = uiState,
            onCobaLagi = viewModel::cobaLagi,
            modifier = Modifier.padding(innerPadding),
            loading = {
                LoadingState {
                    SkeletonTeks(Modifier.fillMaxWidth(0.5f))
                    repeat(6) { SkeletonBaris() }
                }
            },
            kosong = {
                EmptyState(
                    ikon = Icons.Outlined.Category,
                    judul = "Belum ada kategori",
                    deskripsi = "Isi data awal lewat tombol \"Isi Data Awal\" di Profil.",
                )
            },
        ) { state ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(contentType = "judul") {
                    Text(
                        text = state.unit?.nama ?: "",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Harga per kg atau liter · ${formatTanggalPanjang()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.adaPerubahan) {
                        Text(
                            text = "Ada perubahan yang belum disimpan.",
                            style = MaterialTheme.typography.bodySmall,
                            // tertiary (kuning) tidak terbaca sebagai teks di latar terang.
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
                item(contentType = "tutupHariIni") {
                    KartuTutupHariIni(
                        tutup = state.tutupHariIni,
                        enabled = state.unit != null && !state.isMengubahTutup,
                        onUbah = viewModel::aturTutupHariIni,
                    )
                    Spacer(Modifier.height(4.dp))
                }
                items(state.kategori, key = { it.id }, contentType = { "harga" }) { k ->
                    HargaItem(
                        kategori = k,
                        hargaBaru = state.draft[k.id]?.takeIf { it != k.hargaPerKg },
                        onEdit = { viewModel.mulaiEdit(k) },
                    )
                }
            }
        }
    }

    val state = stateDialog ?: return
    state.sedangDiedit?.let { k ->
        val error = state.errorInput
        AlertDialog(
            onDismissRequest = viewModel::batalEdit,
            title = { Text("Ubah harga ${k.nama}") },
            text = {
                OutlinedTextField(
                    value = state.inputHarga,
                    onValueChange = viewModel::onInputHarga,
                    label = { Text("Harga per ${k.satuan.label}") },
                    prefix = { Text("Rp") },
                    suffix = { Text("/${k.satuan.label}") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = {
                        Text(error ?: "Harga saat ini ${formatHargaSatuan(k.hargaPerKg, k.satuan)}")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::terapkanEdit, enabled = error == null) { Text("Terapkan") }
            },
            dismissButton = { TextButton(onClick = viewModel::batalEdit) { Text("Batal") } },
        )
    }
}

/** Saklar "Tutup hari ini" untuk unit petugas; langsung tersimpan tanpa tombol Simpan. */
@Composable
private fun KartuTutupHariIni(tutup: Boolean, enabled: Boolean, onUbah: (Boolean) -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (tutup) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .toggleable(value = tutup, enabled = enabled, role = Role.Switch, onValueChange = onUbah)
                .padding(12.dp),
        ) {
            Icon(
                Icons.Outlined.EventBusy,
                contentDescription = null,
                tint = if (tutup) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Tutup hari ini",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (tutup) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (tutup) "Nasabah melihat Bank Sampah ini \"Tutup\". Besok otomatis kembali sesuai jadwal."
                    else "Nyalakan jika Bank Sampah tidak buka hari ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (tutup) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            // Klik ditangani Row (toggleable) agar seluruh kartu bisa diketuk.
            Switch(checked = tutup, onCheckedChange = null, enabled = enabled)
        }
    }
}

@Composable
private fun HargaItem(kategori: KategoriSampah, hargaBaru: Long?, onEdit: () -> Unit) {
    Card(
        onClick = onEdit,
        colors = CardDefaults.cardColors(
            containerColor = if (hargaBaru != null) MaterialTheme.colorScheme.tertiaryContainer
            else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            ) {
                Icon(
                    kategoriIcon(kategori.ikon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = kategori.nama,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Column(horizontalAlignment = Alignment.End) {
                if (hargaBaru != null) {
                    Text(
                        text = formatRupiah(kategori.hargaPerKg),
                        style = MaterialTheme.typography.bodySmall,
                        textDecoration = TextDecoration.LineThrough,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
                Text(
                    text = formatHargaSatuan(hargaBaru ?: kategori.hargaPerKg, kategori.satuan),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (hargaBaru != null) MaterialTheme.colorScheme.onTertiaryContainer
                    else MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Outlined.Edit,
                contentDescription = "Ubah harga ${kategori.nama}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
        }
    }
}
