package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminTab
import com.example.data.model.CompressedProductImage
import com.example.data.model.DisplaySettingsData
import com.example.data.model.ImportableProduct
import com.example.data.model.Product
import com.example.data.model.ShopConfigData
import com.example.data.model.StoreDraftInput
import com.example.data.model.StoreRecord
import com.example.ui.components.JsonImportPanel
import com.example.ui.components.ProductVisual
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CanvasWarm
import com.example.ui.theme.ErrorBg
import com.example.ui.theme.ErrorBorder
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.InkDark
import com.example.ui.theme.MutedText
import com.example.ui.theme.PinePrimary
import com.example.ui.theme.PineTintSoft
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SubtleText
import com.example.util.DEFAULT_STORE_ID
import com.example.util.ORDER_STATUSES
import com.example.util.buildStoreCatalogShareMessage
import com.example.util.buildStoreCatalogWebUrl
import com.example.util.exportProductsToJson
import com.example.util.formatRupiah
import com.example.viewmodel.MainUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SellerDashboardScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onRefresh: () -> Unit,
    onSelectTab: (AdminTab) -> Unit,
    onOpenStorefront: (String) -> Unit,
    onSaveStoreProfile: (StoreDraftInput, isNew: Boolean) -> Unit,
    onToggleStoreActive: (StoreRecord, Boolean) -> Unit,
    onDeleteStore: (StoreRecord) -> Unit,
    onSaveDisplaySettings: (DisplaySettingsData) -> Unit,
    onRefreshAnalytics: () -> Unit,
    onShiftAnalyticsDate: (Int) -> Unit,
    onSaveProduct: (
        name: String, category: String, description: String, material: String,
        price: Long, stock: Long, imageUrl: String, variants: List<String>,
        featured: Boolean, active: Boolean, existingId: String?,
        photo: CompressedProductImage?, removeStoredPhoto: Boolean, onSaved: () -> Unit,
    ) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    onSeedCatalog: () -> Unit,
    onImportJson: (List<ImportableProduct>, () -> Unit) -> Unit,
    onToggleOrderExpand: (String) -> Unit,
    onUpdateOrderStatus: (orderId: String, status: String, tracking: String) -> Unit,
    onSaveShopConfig: (ShopConfigData) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val seller = state.seller

    var showJsonPanel by remember { mutableStateOf(false) }
    var showProductEditor by remember { mutableStateOf(false) }
    var showShareCatalogDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var storePendingDelete by remember { mutableStateOf<StoreRecord?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val snapshot = seller.products
        scope.launch(Dispatchers.Default) {
            val json = exportProductsToJson(snapshot)
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
            }
        }
    }

    // Memoize derived dashboard metrics & tabs so recompositions stay cheap
    val totalRevenue = remember(seller.orders) {
        seller.orders.filter { it.status != "Dibatalkan" }.sumOf { it.total }
    }
    val activeProductsCount = remember(seller.products) {
        seller.products.count { it.active }
    }
    val pendingOrdersCount = remember(seller.orders) {
        seller.orders.count { it.status == "Menunggu Konfirmasi" }
    }
    val tabs = remember(seller.products.size, seller.orders.size, seller.allStores.size, state.isAdmin, state.isDev) {
        buildList {
            add(AdminTab.PRODUCTS to "Produk (${seller.products.size})")
            add(AdminTab.ORDERS to "Pesanan (${seller.orders.size})")
            if (state.isAdmin) add(AdminTab.STORES to "Daftar Toko (${seller.allStores.size})")
            add(AdminTab.SETTINGS to "Pengaturan Toko")
            if (state.isDev) add(AdminTab.DEV to "Panel Dev")
        }
    }
    val headerTitle = if (state.isAdmin) "Dashboard Admin ${state.shopConfig.storeName}" else seller.ownStore?.storeName ?: "Toko Saya"
    val storeIdForLink = if (state.isAdmin) DEFAULT_STORE_ID else seller.ownStore?.id ?: DEFAULT_STORE_ID
    val storeSlugForShare = if (state.isAdmin) {
        DEFAULT_STORE_ID
    } else {
        seller.ownStore?.slug?.takeIf { it.isNotBlank() } ?: seller.ownStore?.id ?: DEFAULT_STORE_ID
    }
    val catalogWebUrl = remember(storeSlugForShare) {
        buildStoreCatalogWebUrl(storeSlugForShare)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 920.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header_nav") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        OutlinedButton(
                            onClick = onBack,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, tint = InkDark, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Profil", color = InkDark)
                        }
                        if (state.currentUser != null) {
                            IconButton(onClick = onRefresh) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Muat ulang dashboard", tint = InkDark)
                            }
                        }
                    }
                    if (state.currentUser != null && seller.storeChecked && (seller.loading || seller.imagesLoading)) {
                        LinearProgressIndicator(
                            color = PinePrimary,
                            trackColor = PineTintSoft,
                            modifier = Modifier.fillMaxWidth().height(2.dp),
                        )
                    }
                }
            }

            // State 1: Signed Out
            if (state.currentUser == null) {
                item(key = "signed_out") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Kelola Toko & Jualan", style = MaterialTheme.typography.headlineMedium, color = InkDark)
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = PureWhite,
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(Icons.Outlined.Storefront, contentDescription = null, tint = PinePrimary, modifier = Modifier.size(44.dp))
                                Text("Buka atau Kelola Toko Anda", style = MaterialTheme.typography.titleLarge, color = InkDark)
                                Text(
                                    "Masuk dengan akun Google untuk membuka toko baru, mengunggah produk, mengimpor katalog JSON, dan mengelola pesanan.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedText,
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onSignIn,
                                        shape = MaterialTheme.shapes.small,
                                        colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("seller_sign_in_button"),
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Masuk dengan Google")
                                    }
                                    OutlinedButton(
                                        onClick = { showJsonPanel = !showJsonPanel },
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Cek File JSON")
                                    }
                                }
                            }
                        }
                        if (showJsonPanel) {
                            JsonImportPanel(
                                existingProducts = emptyList(),
                                storeScope = null,
                                saving = false,
                                importProgress = null,
                                canCommit = false,
                                onImport = { _, _ -> },
                                onClose = { showJsonPanel = false },
                            )
                        }
                    }
                }
                return@LazyColumn
            }

            // State 2: Checking store on very first open
            if (!seller.storeChecked && seller.loading) {
                item(key = "initial_loading") {
                    Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PinePrimary)
                    }
                }
                return@LazyColumn
            }

            // Notices / errors
            if (seller.notice.isNotBlank()) {
                item(key = "notice_banner") {
                    Surface(
                        color = PineTintSoft,
                        border = BorderStroke(1.dp, PinePrimary.copy(alpha = 0.35f)),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(seller.notice, style = MaterialTheme.typography.bodySmall, color = PinePrimary, modifier = Modifier.padding(12.dp))
                    }
                }
            }
            if (seller.error.isNotBlank()) {
                item(key = "error_banner") {
                    Surface(
                        color = ErrorBg,
                        border = BorderStroke(1.dp, ErrorBorder),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(seller.error, style = MaterialTheme.typography.bodySmall, color = ErrorRed, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            // State 3: Store Onboarding (signed-in non-admin with no store yet)
            if (!state.isAdmin && seller.ownStore == null) {
                item(key = "onboarding") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Buka Akun Toko Anda", style = MaterialTheme.typography.headlineMedium, color = InkDark)
                        StoreProfileForm(
                            title = "Pendaftaran Toko Baru",
                            subtitle = "Buat profil toko agar produk Anda tampil di katalog publik JOEMBE Muara Bengkal.",
                            initial = null,
                            saving = seller.saving,
                            submitLabel = "Buat Toko Sekarang",
                            onSubmit = { draft -> onSaveStoreProfile(draft, true) },
                        )
                    }
                }
                return@LazyColumn
            }

            // State 4: Active Store / Admin Dashboard header + KPIs + Tabs
            item(key = "dashboard_header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(headerTitle, style = MaterialTheme.typography.headlineMedium, color = InkDark)
                            Text(
                                text = when {
                                    state.isDev -> "Akun Developer · ${state.currentUser.email}"
                                    state.isAdmin -> "Admin Utama · ${state.currentUser.email}"
                                    else -> "${seller.ownStore?.location.orEmpty()} · ${state.currentUser.email}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SubtleText,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { showShareCatalogDialog = true },
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("share_catalog_button"),
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Bagikan Katalog")
                            }
                            OutlinedButton(
                                onClick = { onOpenStorefront(storeIdForLink) },
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Outlined.Storefront, contentDescription = null, tint = PinePrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Lihat Toko", color = PinePrimary)
                            }
                        }
                    }

                    // KPI Strip (4 cards in 2x2 grid on phones)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiCard("Produk Aktif", activeProductsCount.toString(), Modifier.weight(1f))
                            KpiCard("Total Pesanan", seller.orders.size.toString(), Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiCard("Menunggu Konfirmasi", pendingOrdersCount.toString(), Modifier.weight(1f))
                            KpiCard("Total Omzet", formatRupiah(totalRevenue), Modifier.weight(1f))
                        }
                    }

                    // Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        tabs.forEach { (tab, label) ->
                            val selected = tab == seller.tab
                            val accent = MaterialTheme.colorScheme.primary
                            Surface(
                                onClick = { onSelectTab(tab) },
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) accent else PureWhite,
                                border = BorderStroke(1.dp, if (selected) accent else BorderHairline),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                    Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) PureWhite else InkDark)
                                }
                            }
                        }
                    }
                }
            }

            when (seller.tab) {
                AdminTab.PRODUCTS -> {
                    item(key = "products_toolbar") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        editingProduct = null
                                        showProductEditor = true
                                    },
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("add_product_button"),
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Tambah Produk")
                                }
                                OutlinedButton(
                                    onClick = { showJsonPanel = !showJsonPanel },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Import JSON")
                                }
                                if (seller.products.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = { exportLauncher.launch("katalog-joembe.json") },
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Export JSON")
                                    }
                                }
                                if (state.isAdmin) {
                                    OutlinedButton(
                                        onClick = onSeedCatalog,
                                        enabled = !seller.saving,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Text("Sinkronkan Katalog Awal", color = InkDark)
                                    }
                                }
                            }

                            if (showJsonPanel) {
                                val scopePair = if (state.isAdmin) DEFAULT_STORE_ID to true
                                else seller.ownStore?.let { it.id to false }
                                JsonImportPanel(
                                    existingProducts = seller.products,
                                    storeScope = scopePair,
                                    saving = seller.saving,
                                    importProgress = seller.importProgress,
                                    canCommit = true,
                                    onImport = { items, onDone ->
                                        onImportJson(items) {
                                            onDone()
                                            showJsonPanel = false
                                        }
                                    },
                                    onClose = { showJsonPanel = false },
                                )
                            }

                            if (showProductEditor) {
                                ProductEditorForm(
                                    initial = editingProduct,
                                    existingStoredImageUrl = editingProduct?.id?.let { seller.productImages[it] },
                                    saving = seller.saving,
                                    onCancel = {
                                        showProductEditor = false
                                        editingProduct = null
                                    },
                                    onSave = { name, cat, desc, mat, price, stock, img, vars, feat, act, photo, removePhoto ->
                                        onSaveProduct(name, cat, desc, mat, price, stock, img, vars, feat, act, editingProduct?.id, photo, removePhoto) {
                                            showProductEditor = false
                                            editingProduct = null
                                        }
                                    },
                                )
                            }
                        }
                    }

                    if (seller.products.isEmpty()) {
                        item(key = "products_empty") {
                            Surface(
                                color = PureWhite,
                                border = BorderStroke(1.dp, BorderHairline),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    "Belum ada produk. Tambahkan produk pertama Anda atau impor dari file JSON.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SubtleText,
                                    modifier = Modifier.padding(24.dp),
                                )
                            }
                        }
                    } else {
                        items(
                            items = seller.products,
                            key = { "prod_${it.id}" },
                            contentType = { "product_row" },
                        ) { prod ->
                            val resolvedImg = seller.productImages[prod.id] ?: prod.imageUrl
                            Surface(
                                color = PureWhite,
                                border = BorderStroke(1.dp, BorderHairline),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ProductVisual(
                                        name = prod.name,
                                        category = prod.category,
                                        imageUrl = resolvedImg,
                                        maxDecodePx = 160,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(MaterialTheme.shapes.small),
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = prod.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = InkDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${prod.category} · ${formatRupiah(prod.price)} · Stok ${prod.stock}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedText,
                                        )
                                        if (!prod.active) {
                                            Text("Nonaktif", style = MaterialTheme.typography.labelSmall, color = ErrorRed)
                                        }
                                    }
                                    IconButton(onClick = {
                                        editingProduct = prod
                                        showProductEditor = true
                                    }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit ${prod.name}", tint = InkDark)
                                    }
                                    IconButton(onClick = { onDeleteProduct(prod) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus ${prod.name}", tint = ErrorRed)
                                    }
                                }
                            }
                        }
                    }
                }

                AdminTab.ORDERS -> {
                    if (seller.orders.isEmpty()) {
                        item(key = "orders_empty") {
                            Surface(
                                color = PureWhite,
                                border = BorderStroke(1.dp, BorderHairline),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Belum ada pesanan masuk.", style = MaterialTheme.typography.bodyMedium, color = SubtleText, modifier = Modifier.padding(24.dp))
                            }
                        }
                    } else {
                        items(
                            items = seller.orders,
                            key = { "order_${it.id}" },
                            contentType = { "order_row" },
                        ) { order ->
                            val expanded = seller.expandedOrderId == order.id
                            val items = seller.orderItemsById[order.id].orEmpty()
                            val terminalLocked = !state.isAdmin && (order.status == "Selesai" || order.status == "Dibatalkan")
                            var nextStatus by remember(order.id, order.status) { mutableStateOf(order.status) }
                            var nextTracking by remember(order.id, order.trackingNumber) { mutableStateOf(order.trackingNumber) }

                            Surface(
                                color = PureWhite,
                                border = BorderStroke(1.dp, BorderHairline),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onToggleOrderExpand(order.id) }
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${order.orderNumber} · ${order.customerName}", style = MaterialTheme.typography.titleSmall, color = InkDark)
                                            Text("${order.status} · ${formatRupiah(order.total)} · ${order.paymentMethod}", style = MaterialTheme.typography.bodySmall, color = MutedText)
                                        }
                                        Icon(
                                            imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                            contentDescription = "Detail pesanan",
                                            tint = MutedText,
                                        )
                                    }
                                    if (expanded) {
                                        HorizontalDivider(color = BorderHairline)
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                "${order.phone}\n${order.address}, ${order.city} ${order.postalCode}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = InkDark,
                                            )
                                            if (items.isNotEmpty()) {
                                                items.forEach { it ->
                                                    Text(
                                                        "• ${it.quantity}× ${it.productName} (${it.variant}) — ${formatRupiah(it.lineTotal)}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MutedText,
                                                    )
                                                }
                                            }
                                            Text("Ubah Status Pesanan", style = MaterialTheme.typography.labelMedium, color = SubtleText)
                                            Row(
                                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                ORDER_STATUSES.forEach { st ->
                                                    val sel = st == nextStatus
                                                    Surface(
                                                        onClick = { if (!terminalLocked) nextStatus = st },
                                                        shape = MaterialTheme.shapes.small,
                                                        color = if (sel) PineTintSoft else CanvasWarm,
                                                        border = BorderStroke(1.dp, if (sel) PinePrimary else BorderHairline),
                                                        modifier = Modifier.height(48.dp),
                                                    ) {
                                                        Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                                            Text(st, style = MaterialTheme.typography.labelSmall, color = if (sel) PinePrimary else InkDark)
                                                        }
                                                    }
                                                }
                                            }
                                            OutlinedTextField(
                                                value = nextTracking,
                                                onValueChange = { if (!terminalLocked) nextTracking = it },
                                                label = { Text("No. Resi Pengiriman (opsional)") },
                                                enabled = !terminalLocked,
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            Button(
                                                onClick = { onUpdateOrderStatus(order.id, nextStatus, nextTracking) },
                                                enabled = !terminalLocked && !seller.saving,
                                                shape = MaterialTheme.shapes.small,
                                                colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                            ) {
                                                Text(if (terminalLocked) "Status Sudah Final" else "Simpan Status")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AdminTab.STORES -> {
                    if (state.isAdmin) {
                        items(
                            items = seller.allStores,
                            key = { "store_${it.id}" },
                            contentType = { "store_row" },
                        ) { store ->
                            Surface(
                                color = PureWhite,
                                border = BorderStroke(1.dp, BorderHairline),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(store.storeName, style = MaterialTheme.typography.titleSmall, color = InkDark)
                                        Text("${store.location} · WA ${store.whatsappNumber}", style = MaterialTheme.typography.bodySmall, color = MutedText)
                                        Text(
                                            if (store.active) "Aktif" else "Nonaktif",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (store.active) PinePrimary else ErrorRed,
                                        )
                                    }
                                    Switch(
                                        checked = store.active,
                                        enabled = seller.togglingStoreId != store.id && seller.deletingStoreId != store.id,
                                        onCheckedChange = { onToggleStoreActive(store, it) },
                                    )
                                    if (state.isDev) {
                                        IconButton(
                                            onClick = { storePendingDelete = store },
                                            enabled = seller.deletingStoreId == null,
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
                    }
                }

                AdminTab.SETTINGS -> {
                    item(key = "settings_content") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(
                                color = PureWhite,
                                border = BorderStroke(1.dp, BorderHairline),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text("Link Katalog Web (Tanpa APK)", style = MaterialTheme.typography.titleSmall, color = InkDark)
                                    Text(
                                        "Bagikan link katalog toko Anda agar pembeli bisa melihat produk langsung dari browser HP tanpa perlu download aplikasi.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedText,
                                    )
                                    Text(
                                        catalogWebUrl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PinePrimary,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Button(
                                        onClick = { showShareCatalogDialog = true },
                                        shape = MaterialTheme.shapes.small,
                                        colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("settings_share_catalog_button"),
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Bagikan Katalog")
                                    }
                                }
                            }
                            if (state.isAdmin) {
                                AdminShopConfigForm(
                                    initial = state.shopConfig,
                                    saving = seller.saving,
                                    onSubmit = onSaveShopConfig,
                                )
                            } else if (seller.ownStore != null) {
                                StoreProfileForm(
                                    title = "Pengaturan Profil Toko",
                                    subtitle = "Perbarui informasi toko, WhatsApp, rekening bank, dan tarif ongkos kirim.",
                                    initial = seller.ownStore,
                                    saving = seller.saving,
                                    submitLabel = "Simpan Perubahan",
                                    onSubmit = { draft -> onSaveStoreProfile(draft, false) },
                                )
                            }
                        }
                    }
                }

                AdminTab.DEV -> {
                    if (state.isDev) {
                        item(key = "dev_panel") {
                            DevPanelSection(
                                devEmail = state.currentUser.email.orEmpty(),
                                initialDisplay = state.displaySettings,
                                allProducts = seller.products,
                                productImages = seller.productImages,
                                allStores = seller.allStores,
                                saving = seller.saving,
                                togglingStoreId = seller.togglingStoreId,
                                deletingStoreId = seller.deletingStoreId,
                                analytics = seller.analytics,
                                onRefreshAnalytics = onRefreshAnalytics,
                                onShiftAnalyticsDate = onShiftAnalyticsDate,
                                onSaveDisplay = onSaveDisplaySettings,
                                onDeleteProduct = onDeleteProduct,
                                onToggleStoreActive = onToggleStoreActive,
                                onDeleteStore = onDeleteStore,
                            )
                        }
                    }
                }
            }
        }
    }

    storePendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { storePendingDelete = null },
            title = { Text("Hapus Akun Toko?") },
            text = {
                Text(
                    "Toko \"${target.storeName}\", seluruh produk, foto, riwayat pesanan & item, serta statistik klik produknya akan dihapus permanen dari Firebase.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteStore(target)
                        storePendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = PureWhite),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Hapus Permanen")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { storePendingDelete = null },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Batal", color = InkDark)
                }
            },
        )
    }

    if (showShareCatalogDialog && state.currentUser != null) {
        val shareSlug = if (state.isAdmin) {
            DEFAULT_STORE_ID
        } else {
            seller.ownStore?.slug?.takeIf { it.isNotBlank() } ?: seller.ownStore?.id ?: DEFAULT_STORE_ID
        }
        val shareName = if (state.isAdmin) {
            state.shopConfig.storeName
        } else {
            seller.ownStore?.storeName ?: "Toko Saya"
        }
        ShareStoreCatalogDialog(
            storeName = shareName,
            catalogUrl = buildStoreCatalogWebUrl(shareSlug),
            onDismiss = { showShareCatalogDialog = false },
        )
    }
}

@Composable
private fun ShareStoreCatalogDialog(
    storeName: String,
    catalogUrl: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val shareMessage = remember(catalogUrl) { buildStoreCatalogShareMessage(catalogUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bagikan Katalog $storeName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Pembeli dapat membuka katalog toko Anda langsung di browser HP tanpa perlu mengunduh aplikasi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedText,
                )
                Surface(
                    color = CanvasWarm,
                    border = BorderStroke(1.dp, BorderHairline),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = catalogUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = PinePrimary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                Text(
                    text = "Pesan WhatsApp:",
                    style = MaterialTheme.typography.labelSmall,
                    color = SubtleText,
                )
                Text(
                    text = shareMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkDark,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val waIntent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://wa.me/?text=${Uri.encode(shareMessage)}"),
                            )
                            try {
                                context.startActivity(waIntent)
                            } catch (_: Exception) {
                                Toast.makeText(
                                    context,
                                    "Tidak ada aplikasi WhatsApp atau browser yang tersedia.",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("share_catalog_whatsapp_button"),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan ke WhatsApp")
                    }
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Link Katalog Toko", catalogUrl))
                            Toast.makeText(context, "Link katalog berhasil disalin!", Toast.LENGTH_SHORT).show()
                        },
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("copy_catalog_link_button"),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = InkDark, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salin Link", color = InkDark)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp),
            ) {
                Text("Tutup", color = InkDark)
            }
        },
    )
}

@Composable
private fun KpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = PureWhite,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = SubtleText)
            Text(value, style = MaterialTheme.typography.titleLarge, color = InkDark, fontWeight = FontWeight.SemiBold)
        }
    }
}
