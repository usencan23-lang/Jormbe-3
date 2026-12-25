package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SeedCatalog
import com.example.data.model.DailyAnalyticsUiState
import com.example.data.model.DisplaySettingsData
import com.example.data.model.Product
import com.example.data.model.StoreRecord
import com.example.ui.components.ProductVisual
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CanvasWarm
import com.example.ui.theme.ErrorBg
import com.example.ui.theme.ErrorBorder
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.InkDark
import com.example.ui.theme.MutedText
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SubtleText
import com.example.ui.theme.THEME_PRESET_OPTIONS
import com.example.util.formatRupiah

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DevPanelSection(
    devEmail: String,
    initialDisplay: DisplaySettingsData,
    allProducts: List<Product>,
    productImages: Map<String, String>,
    allStores: List<StoreRecord>,
    saving: Boolean,
    togglingStoreId: String?,
    deletingStoreId: String?,
    analytics: DailyAnalyticsUiState,
    onRefreshAnalytics: () -> Unit,
    onShiftAnalyticsDate: (Int) -> Unit,
    onSaveDisplay: (DisplaySettingsData) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    onToggleStoreActive: (StoreRecord, Boolean) -> Unit,
    onDeleteStore: (StoreRecord) -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary

    var headlineText by remember(initialDisplay) { mutableStateOf(initialDisplay.headlineText) }
    var subheadlineText by remember(initialDisplay) { mutableStateOf(initialDisplay.subheadlineText) }
    var announcementText by remember(initialDisplay) { mutableStateOf(initialDisplay.announcementText) }
    var storyTitle by remember(initialDisplay) { mutableStateOf(initialDisplay.storyTitle) }
    var themePreset by remember(initialDisplay) { mutableStateOf(initialDisplay.themePreset) }
    var headlineRgbAnimation by remember(initialDisplay) { mutableStateOf(initialDisplay.headlineRgbAnimation) }
    var showStoreChips by remember(initialDisplay) { mutableStateOf(initialDisplay.showStoreChips) }
    var showStoryBanner by remember(initialDisplay) { mutableStateOf(initialDisplay.showStoryBanner) }
    var showFooter by remember(initialDisplay) { mutableStateOf(initialDisplay.showFooter) }
    var gridColumnsPhone by remember(initialDisplay) { mutableIntStateOf(initialDisplay.gridColumnsPhone) }

    var productQuery by remember { mutableStateOf("") }
    var visibleProductLimit by remember(productQuery) { mutableIntStateOf(20) }
    var visibleStoreLimit by remember { mutableIntStateOf(20) }
    var productToDelete by remember { mutableStateOf<Product?>(null) }
    var storeToDelete by remember { mutableStateOf<StoreRecord?>(null) }

    val filteredProducts = remember(allProducts, productQuery) {
        val q = productQuery.trim().lowercase()
        if (q.isEmpty()) allProducts
        else allProducts.filter { p ->
            p.name.lowercase().contains(q) ||
                p.category.lowercase().contains(q) ||
                p.storeName.orEmpty().lowercase().contains(q)
        }
    }
    val visibleProducts = remember(filteredProducts, visibleProductLimit) {
        filteredProducts.take(visibleProductLimit)
    }
    val visibleStores = remember(allStores, visibleStoreLimit) {
        allStores.take(visibleStoreLimit)
    }

    val productCountsByStore = remember(allProducts) {
        val map = mutableMapOf<String, Int>()
        allProducts.forEach { p ->
            val key = p.ownerId ?: p.storeId.orEmpty()
            if (key.isNotBlank()) map[key] = (map[key] ?: 0) + 1
        }
        map
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Dev Identity Header
        Surface(
            color = InkDark,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AdminPanelSettings,
                    contentDescription = "Mode Developer",
                    tint = PureWhite,
                    modifier = Modifier.size(28.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Panel Khusus Developer",
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "$devEmail · Akses penuh tampilan, barang & akun toko",
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite.copy(alpha = 0.8f),
                    )
                }
            }
        }

        // Section 0: Daily Visitor & Product View Analytics
        DevAnalyticsSection(
            analytics = analytics,
            productImages = productImages,
            onRefresh = onRefreshAnalytics,
            onShiftDate = onShiftAnalyticsDate,
        )

        // Section 1: Display Settings
        Surface(
            color = PureWhite,
            border = BorderStroke(1.dp, BorderHairline),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Palette, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    Text("Pengaturan Tampilan Aplikasi", style = MaterialTheme.typography.titleMedium, color = InkDark)
                }
                Text(
                    text = "Perubahan tampilan akan disimpan ke database dan langsung diterapkan untuk semua pengguna.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                )

                Text("Tema Warna Utama", style = MaterialTheme.typography.labelMedium, color = SubtleText)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    THEME_PRESET_OPTIONS.forEach { preset ->
                        val selected = themePreset == preset.id
                        Surface(
                            onClick = { themePreset = preset.id },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) preset.primaryColor.copy(alpha = 0.1f) else PureWhite,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) preset.primaryColor else BorderHairline,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("dev_theme_${preset.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(preset.primaryColor),
                                )
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) preset.primaryColor else InkDark,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = headlineText,
                    onValueChange = { if (it.length <= 80) headlineText = it },
                    label = { Text("Judul Utama Katalog") },
                    supportingText = { Text("${headlineText.length}/80 karakter") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dev_headline_input"),
                )
                OutlinedTextField(
                    value = subheadlineText,
                    onValueChange = { if (it.length <= 160) subheadlineText = it },
                    label = { Text("Subjudul Katalog") },
                    supportingText = { Text("${subheadlineText.length}/160 karakter") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("dev_subheadline_input"),
                )
                OutlinedTextField(
                    value = announcementText,
                    onValueChange = { if (it.length <= 180) announcementText = it },
                    label = { Text("Banner Pengumuman / Promo (opsional)") },
                    placeholder = { Text("Kosongkan untuk menyembunyikan banner") },
                    supportingText = { Text("${announcementText.length}/180 karakter") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dev_announcement_input"),
                )
                OutlinedTextField(
                    value = storyTitle,
                    onValueChange = { if (it.length <= 120) storyTitle = it },
                    label = { Text("Judul Banner Cerita") },
                    supportingText = { Text("${storyTitle.length}/120 karakter") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("Jumlah Kolom Produk (Ponsel)", style = MaterialTheme.typography.labelMedium, color = SubtleText)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "1 Kolom (Besar)", 2 to "2 Kolom (Grid)").forEach { (cols, label) ->
                        val selected = gridColumnsPhone == cols
                        Surface(
                            onClick = { gridColumnsPhone = cols },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) accent.copy(alpha = 0.1f) else PureWhite,
                            border = BorderStroke(1.dp, if (selected) accent else BorderHairline),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dev_grid_cols_$cols"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) accent else InkDark,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = BorderHairline)

                DevToggleRow("Animasi teks warna RGB", headlineRgbAnimation) { headlineRgbAnimation = it }
                DevToggleRow("Tampilkan chip filter toko", showStoreChips) { showStoreChips = it }
                DevToggleRow("Tampilkan banner cerita JOEMBE", showStoryBanner) { showStoryBanner = it }
                DevToggleRow("Tampilkan footer kontak toko", showFooter) { showFooter = it }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = {
                            val def = SeedCatalog.DEFAULT_DISPLAY_SETTINGS
                            headlineText = def.headlineText
                            subheadlineText = def.subheadlineText
                            announcementText = def.announcementText
                            storyTitle = def.storyTitle
                            themePreset = def.themePreset
                            headlineRgbAnimation = def.headlineRgbAnimation
                            showStoreChips = def.showStoreChips
                            showStoryBanner = def.showStoryBanner
                            showFooter = def.showFooter
                            gridColumnsPhone = def.gridColumnsPhone
                        },
                        enabled = !saving,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.height(48.dp).testTag("dev_reset_display_button"),
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Default", color = InkDark)
                    }
                    Button(
                        onClick = {
                            onSaveDisplay(
                                DisplaySettingsData(
                                    headlineText = headlineText.trim().ifEmpty { SeedCatalog.HEADLINE_TEXT },
                                    subheadlineText = subheadlineText.trim(),
                                    announcementText = announcementText.trim(),
                                    themePreset = themePreset,
                                    headlineRgbAnimation = headlineRgbAnimation,
                                    showStoreChips = showStoreChips,
                                    showStoryBanner = showStoryBanner,
                                    storyTitle = storyTitle.trim(),
                                    showFooter = showFooter,
                                    gridColumnsPhone = gridColumnsPhone,
                                ),
                            )
                        },
                        enabled = !saving,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = PureWhite),
                        modifier = Modifier.height(48.dp).testTag("dev_save_display_button"),
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (saving) "Menyimpan..." else "Simpan Tampilan")
                    }
                }
            }
        }

        // Section 2: Delete Any Product Across All Stores
        Surface(
            color = PureWhite,
            border = BorderStroke(1.dp, BorderHairline),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Moderasi & Hapus Barang (${allProducts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkDark,
                )
                Text(
                    text = "Hapus barang dari toko mana pun secara permanen beserta fotonya.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                )
                OutlinedTextField(
                    value = productQuery,
                    onValueChange = { productQuery = it },
                    placeholder = { Text("Cari nama barang, kategori, atau nama toko...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = SubtleText) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dev_product_search_input"),
                )
                if (filteredProducts.isEmpty()) {
                    Text(
                        text = "Tidak ada barang yang cocok.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SubtleText,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    Text(
                        text = "Menampilkan ${visibleProducts.size} dari ${filteredProducts.size} barang",
                        style = MaterialTheme.typography.labelSmall,
                        color = SubtleText,
                    )
                    visibleProducts.forEach { prod ->
                        val img = productImages[prod.id] ?: prod.imageUrl
                        Surface(
                            color = CanvasWarm,
                            border = BorderStroke(1.dp, BorderHairline),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ProductVisual(
                                    name = prod.name,
                                    category = prod.category,
                                    imageUrl = img,
                                    maxDecodePx = 144,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(MaterialTheme.shapes.small),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = prod.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = InkDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${prod.storeName ?: "Toko Utama"} · ${formatRupiah(prod.price)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { productToDelete = prod },
                                    enabled = !saving,
                                    modifier = Modifier.testTag("dev_delete_product_${prod.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Hapus ${prod.name}",
                                        tint = ErrorRed,
                                    )
                                }
                            }
                        }
                    }
                    if (filteredProducts.size > visibleProducts.size) {
                        val remaining = filteredProducts.size - visibleProducts.size
                        OutlinedButton(
                            onClick = { visibleProductLimit += 20 },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("Tampilkan ${minOf(20, remaining)} Barang Lagi (sisa $remaining)", color = InkDark)
                        }
                    }
                }
            }
        }

        // Section 3: Manage & Delete Other Store Accounts
        Surface(
            color = PureWhite,
            border = BorderStroke(1.dp, BorderHairline),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Storefront, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Kelola & Hapus Akun Toko (${allStores.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkDark,
                    )
                }
                Text(
                    text = "Menghapus akun toko akan menghapus profil toko sekaligus seluruh produk dan foto milik toko tersebut.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                )
                if (allStores.isEmpty()) {
                    Text(
                        text = "Belum ada akun toko terdaftar selain toko utama.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SubtleText,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    visibleStores.forEach { store ->
                        val count = productCountsByStore[store.id] ?: 0
                        val isDeleting = deletingStoreId == store.id
                        Surface(
                            color = if (store.active) CanvasWarm else ErrorBg,
                            border = BorderStroke(1.dp, if (store.active) BorderHairline else ErrorBorder),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = store.storeName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = InkDark,
                                    )
                                    Text(
                                        text = "${store.location} · $count produk · WA ${store.whatsappNumber}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedText,
                                    )
                                    Text(
                                        text = if (store.active) "Status: Aktif" else "Status: Nonaktif",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (store.active) accent else ErrorRed,
                                    )
                                }
                                Switch(
                                    checked = store.active,
                                    enabled = togglingStoreId != store.id && !isDeleting,
                                    onCheckedChange = { onToggleStoreActive(store, it) },
                                )
                                if (isDeleting) {
                                    CircularProgressIndicator(
                                        color = ErrorRed,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.padding(horizontal = 12.dp).size(22.dp),
                                    )
                                } else {
                                    IconButton(
                                        onClick = { storeToDelete = store },
                                        enabled = deletingStoreId == null,
                                        modifier = Modifier.testTag("dev_delete_store_${store.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Hapus toko ${store.storeName}",
                                            tint = ErrorRed,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (allStores.size > visibleStores.size) {
                        val remaining = allStores.size - visibleStores.size
                        OutlinedButton(
                            onClick = { visibleStoreLimit += 20 },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("Tampilkan ${minOf(20, remaining)} Toko Lagi (sisa $remaining)", color = InkDark)
                        }
                    }
                }
            }
        }
    }

    // Confirm Delete Product Dialog
    productToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { productToDelete = null },
            title = { Text("Hapus Barang?") },
            text = {
                Text(
                    "Barang \"${target.name}\" dari toko \"${target.storeName ?: "Toko Utama"}\" akan dihapus permanen beserta fotonya.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(target)
                        productToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = PureWhite),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Ya, Hapus")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { productToDelete = null },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Batal", color = InkDark)
                }
            },
        )
    }

    // Confirm Delete Store Dialog
    storeToDelete?.let { target ->
        val prodCount = productCountsByStore[target.id] ?: 0
        AlertDialog(
            onDismissRequest = { storeToDelete = null },
            title = { Text("Hapus Akun Toko?") },
            text = {
                Text(
                    "Toko \"${target.storeName}\", $prodCount produk, seluruh foto, riwayat pesanan & item, serta statistik klik produknya akan dihapus permanen dari Firebase.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteStore(target)
                        storeToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = PureWhite),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Hapus Permanen")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { storeToDelete = null },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Batal", color = InkDark)
                }
            },
        )
    }
}

@Composable
private fun DevToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = InkDark, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
