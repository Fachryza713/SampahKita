package com.sampahkita.app.navigation

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sampahkita.app.data.model.Role
import com.sampahkita.app.ui.theme.LocalKedalaman

/** [icon] bergaris; [iconTerpilih] terisi, penanda tab aktif selain warna. */
data class BottomNavItem(
    val screen: Screen,
    val label: String,
    val icon: ImageVector,
    val iconTerpilih: ImageVector,
)

val nasabahNavItems = listOf(
    BottomNavItem(Screen.Home, "Beranda", Icons.Outlined.Home, Icons.Filled.Home),
    BottomNavItem(Screen.Peta, "Peta", Icons.Outlined.Map, Icons.Filled.Map),
    BottomNavItem(Screen.TiketSetor, "Setor", Icons.Outlined.QrCode, Icons.Filled.QrCode),
    BottomNavItem(Screen.Tabungan, "Tabungan", Icons.Outlined.AccountBalanceWallet, Icons.Filled.AccountBalanceWallet),
    BottomNavItem(Screen.Profil, "Profil", Icons.Outlined.Person, Icons.Filled.Person),
)

val petugasNavItems = listOf(
    BottomNavItem(Screen.HomePetugas, "Beranda", Icons.Outlined.Home, Icons.Filled.Home),
    BottomNavItem(Screen.Scan, "Scan", Icons.Outlined.QrCodeScanner, Icons.Filled.QrCodeScanner),
    BottomNavItem(Screen.KelolaKatalog, "Katalog", Icons.Outlined.Sell, Icons.Filled.Sell),
    BottomNavItem(Screen.ValidasiPencairan, "Pencairan", Icons.Outlined.Payments, Icons.Filled.Payments),
    BottomNavItem(Screen.Profil, "Profil", Icons.Outlined.Person, Icons.Filled.Person),
)

fun navItemsFor(role: Role): List<BottomNavItem> =
    if (role == Role.PETUGAS) petugasNavItems else nasabahNavItems

private val BentukBar = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

@Composable
fun BottomNavBar(
    items: List<BottomNavItem>,
    currentRoute: String?,
    onItemClick: (Screen) -> Unit,
) {
    val kedalaman = LocalKedalaman.current
    // Lima label harus muat sebaris. Huruf besar di HP diikuti sampai 1,3x (bar tidak bisa lebih
    // lebar), lalu label yang tetap tidak muat di layar sempit mengecil secukupnya.
    val kepadatan = LocalDensity.current
    val kepadatanLabel = Density(kepadatan.density, kepadatan.fontScale.coerceAtMost(1.3f))
    val ukuranLabel = TextAutoSize.StepBased(
        minFontSize = 8.sp,
        maxFontSize = MaterialTheme.typography.labelMedium.fontSize,
        stepSize = 0.5.sp,
    )
    NavigationBar(
        containerColor = kedalaman.kartu,
        modifier = Modifier
            .shadow(16.dp, BentukBar, ambientColor = kedalaman.bayangan, spotColor = kedalaman.bayangan)
            // Garis tepi hanya di atas: sisi dan bawahnya jatuh di luar layar.
            .drawWithContent {
                drawContent()
                val tebal = 1.dp.toPx()
                drawRoundRect(
                    color = kedalaman.garisKartu,
                    topLeft = Offset(-tebal, tebal / 2),
                    size = Size(size.width + tebal * 2, size.height * 2),
                    cornerRadius = CornerRadius(24.dp.toPx()),
                    style = Stroke(tebal),
                )
            },
    ) {
        items.forEach { item ->
            val terpilih = currentRoute == item.screen.route
            NavigationBarItem(
                selected = terpilih,
                onClick = { onItemClick(item.screen) },
                icon = { Icon(if (terpilih) item.iconTerpilih else item.icon, contentDescription = item.label) },
                label = {
                    CompositionLocalProvider(LocalDensity provides kepadatanLabel) {
                        Text(
                            text = item.label,
                            fontWeight = if (terpilih) FontWeight.Bold else null,
                            maxLines = 1,
                            autoSize = ukuranLabel,
                        )
                    }
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            )
        }
    }
}
