package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SeedCatalog
import com.example.data.model.Product
import com.example.data.model.SortOption
import com.example.data.model.StoreRecord
import com.example.ui.components.ProductVisual
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CanvasWarm
import com.example.ui.theme.DisabledGray
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.InkDark
import com.example.ui.theme.MutedText
import com.example.ui.theme.PinePrimary
import com.example.ui.theme.PineTintSoft
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RgbAmber
import com.example.ui.theme.RgbGreen
import com.example.ui.theme.RgbRose
import com.example.ui.theme.RgbSky
import com.example.ui.theme.RgbViolet
import com.example.ui.theme.StageNeutral
import com.example.ui.theme.SubtleText
import com.example.util.DEFAULT_STORE_ID
import com.example.util.PRODUCT_CATEGORIES
import com.example.util.filterAndSortProducts
import com.example.util.formatRupiah
import com.example.util.getEffectiveProductStoreId
import com.example.util.getEffectiveProductStoreName
import com.example.viewmodel.MainUiState
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatalogScreen(
    state: MainUiState,
    onSelectCategory: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onSelectStore: (String) -> Unit,
    onProductClick: (Product) -> Unit,
    onQuickAdd: (Product) -> Unit,
    onLoadMoreProducts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val display = state.displaySettings
    val headlineText = display.headlineText.ifBlank { SeedCatalog.HEADLINE_TEXT }
    val primaryAccent = MaterialTheme.colorScheme.primary

    // Typewriter animation for headline
    var typedLength by remember(headlineText) { mutableIntStateOf(headlineText.length) }
    LaunchedEffect(headlineText) {
        var len = 0
        var deleting = false
        typedLength = 0
        delay(250)
        while (true) {
            if (!deleting) {
                len += 1
                typedLength = len
                if (len >= headlineText.length) {
                    deleting = true
                    delay(2800)
                } else {
                    delay(75)
                }
            } else {
                len -= 1
                typedLength = len
                if (len <= 0) {
                    deleting = false
                    delay(150)
                } else {
                    delay(35)
                }
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "rgb_flow")
    val gradientShift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 800f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "rgb_shift",
    )
    val caretAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 530),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "caret",
    )

    val rgbBrush = Brush.linearGradient(
        colors = listOf(RgbRose, RgbAmber, RgbGreen, RgbSky, RgbViolet, RgbRose),
        start = Offset(gradientShift - 400f, 0f),
        end = Offset(gradientShift + 400f, 0f),
    )

    val storeFilteredProducts = remember(state.products, state.activeStoreId) {
        when (state.activeStoreId) {
            "ALL" -> state.products
            else -> state.products.filter { getEffectiveProductStoreId(it) == state.activeStoreId }
        }
    }

    val categories = remember(state.discoveredCategories, storeFilteredProducts) {
        val cats = (PRODUCT_CATEGORIES + state.discoveredCategories + storeFilteredProducts
            .filter { it.active && it.category.isNotBlank() }
            .map { it.category })
            .distinct()
            .sorted()
        listOf("Semua") + cats
    }

    val visibleProducts = remember(
        storeFilteredProducts,
        state.activeCategory,
        state.searchQuery,
        state.sortBy,
    ) {
        filterAndSortProducts(
            products = storeFilteredProducts,
            category = state.activeCategory,
            searchQuery = state.searchQuery,
            sortBy = state.sortBy,
            includeInactive = false,
        )
    }

    var sortMenuExpanded by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val shouldLoadMore by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val totalItems = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - 3
        }
    }

    LaunchedEffect(
        shouldLoadMore,
        state.hasMoreProducts,
        state.isLoadingMoreProducts,
        state.isLoadingProducts,
    ) {
        if (shouldLoadMore && state.hasMoreProducts && !state.isLoadingMoreProducts && !state.isLoadingProducts) {
            onLoadMoreProducts()
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val columns = when {
            maxWidth >= 820.dp -> 3
            maxWidth >= 340.dp -> display.gridColumnsPhone.coerceIn(1, 2)
            else -> 1
        }
        val productRows = remember(visibleProducts, columns) {
            visibleProducts.chunked(columns)
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Optional dev-configured announcement banner
            if (display.announcementText.isNotBlank()) {
                item {
                    Surface(
                        color = primaryAccent.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.35f)),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Campaign,
                                contentDescription = "Pengumuman",
                                tint = primaryAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = display.announcementText,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkDark,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            // Compact store headline + account action bar
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val shown = headlineText.take(typedLength)
                        Text(
                            text = shown.ifEmpty { " " },
                            style = if (display.headlineRgbAnimation) {
                                TextStyle(
                                    fontFamily = FrauncesFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 26.sp,
                                    lineHeight = 32.sp,
                                    brush = rgbBrush,
                                )
                            } else {
                                TextStyle(
                                    fontFamily = FrauncesFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 26.sp,
                                    lineHeight = 32.sp,
                                    color = primaryAccent,
                                )
                            },
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Box(
                            modifier = Modifier
                                .padding(start = 2.dp)
                                .width(2.5.dp)
                                .height(26.dp)
                                .background(primaryAccent.copy(alpha = caretAlpha)),
                        )
                    }

                    if (display.subheadlineText.isNotBlank()) {
                        Text(
                            text = display.subheadlineText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedText,
                        )
                    }
                }
            }

            // Store switcher chips (controllable from Dev Panel)
            if (display.showStoreChips) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StoreFilterChip(
                            label = "Semua Toko",
                            selected = state.activeStoreId == "ALL",
                            onClick = { onSelectStore("ALL") },
                        )
                        StoreFilterChip(
                            label = "${state.shopConfig.storeName} Utama",
                            selected = state.activeStoreId == DEFAULT_STORE_ID,
                            onClick = { onSelectStore(DEFAULT_STORE_ID) },
                        )
                        state.stores.forEach { store ->
                            StoreFilterChip(
                                label = store.storeName,
                                selected = state.activeStoreId == store.id,
                                onClick = { onSelectStore(store.id) },
                            )
                        }
                    }
                }
            }

            // Active store info banner
            val activeStore = state.activeStore
            if (activeStore != null) {
                item {
                    ActiveStoreBanner(store = activeStore)
                }
            }

            // Search and sort controls
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Cari produk, kategori, atau bahan...") },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = null, tint = SubtleText)
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Hapus pencarian", tint = SubtleText)
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = PureWhite,
                            unfocusedContainerColor = PureWhite,
                            focusedBorderColor = primaryAccent,
                            unfocusedBorderColor = BorderHairline,
                        ),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("catalog_search_input"),
                    )

                    Box {
                        Surface(
                            onClick = { sortMenuExpanded = true },
                            shape = MaterialTheme.shapes.small,
                            color = PureWhite,
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier
                                .height(56.dp)
                                .testTag("catalog_sort_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Outlined.Sort, contentDescription = "Urutkan", tint = InkDark, modifier = Modifier.size(18.dp))
                                Text("Urutkan", style = MaterialTheme.typography.labelLarge, color = InkDark)
                            }
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false },
                        ) {
                            SortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.label,
                                            color = if (option == state.sortBy) PinePrimary else InkDark,
                                            fontWeight = if (option == state.sortBy) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                    },
                                    onClick = {
                                        onSortChange(option)
                                        sortMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Category chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    categories.forEach { cat ->
                        val selected = cat == state.activeCategory
                        Surface(
                            onClick = { onSelectCategory(cat) },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) InkDark else PureWhite,
                            border = BorderStroke(1.dp, if (selected) InkDark else BorderHairline),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) PureWhite else MutedText,
                                )
                            }
                        }
                    }
                }
            }

            // Result count
            item {
                Text(
                    text = "Menampilkan ${visibleProducts.size} produk",
                    style = MaterialTheme.typography.bodySmall,
                    color = SubtleText,
                )
            }

            // Product Grid (true lazy rows for smooth infinite scroll pagination)
            if (state.isLoadingProducts && visibleProducts.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(color = primaryAccent)
                            Text(
                                text = "Memuat produk...",
                                style = MaterialTheme.typography.bodySmall,
                                color = SubtleText,
                            )
                        }
                    }
                }
            } else if (visibleProducts.isEmpty()) {
                item {
                    Surface(
                        color = PureWhite,
                        border = BorderStroke(1.dp, BorderHairline),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Produk tidak ditemukan",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkDark,
                            )
                            Text(
                                text = if (state.searchQuery.isNotBlank() && state.hasMoreProducts) {
                                    "Belum ditemukan di halaman yang sudah dimuat. Coba muat produk berikutnya."
                                } else {
                                    "Coba ubah kata kunci pencarian atau pilih kategori lain."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = SubtleText,
                            )
                            if (state.searchQuery.isNotBlank() && state.hasMoreProducts) {
                                OutlinedButton(
                                    onClick = onLoadMoreProducts,
                                    enabled = !state.isLoadingMoreProducts,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text(
                                        text = if (state.isLoadingMoreProducts) "Memuat..." else "Muat 20 produk berikutnya",
                                        color = primaryAccent,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                items(
                    items = productRows,
                    key = { row -> "row_" + row.first().id },
                ) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItems.forEach { product ->
                            val resolvedImg = state.productImages[product.id] ?: product.imageUrl
                            val storeName = getEffectiveProductStoreName(
                                product = product,
                                storesById = state.storesById,
                                defaultStoreName = state.shopConfig.storeName,
                            )
                            ProductCard(
                                product = product,
                                imageUrl = resolvedImg,
                                storeName = storeName,
                                onClick = { onProductClick(product) },
                                onQuickAdd = { onQuickAdd(product) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(columns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Infinite scroll footer: loading spinner or end-of-list indicator
                item(key = "catalog_pagination_footer") {
                    when {
                        state.isLoadingMoreProducts -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = primaryAccent,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = "Memuat produk berikutnya...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SubtleText,
                                    )
                                }
                            }
                        }
                        !state.hasMoreProducts -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Semua produk sudah ditampilkan",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SubtleText,
                                )
                            }
                        }
                        state.searchQuery.isNotBlank() && state.hasMoreProducts -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                OutlinedButton(
                                    onClick = onLoadMoreProducts,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text("Muat produk berikutnya", color = primaryAccent)
                                }
                            }
                        }
                    }
                }
            }

            // Story banner section with bundled hero living image
            if (display.showStoryBanner) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = StageNeutral,
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            ProductVisual(
                                name = "JOEMBE Muara Bengkal",
                                category = "",
                                imageUrl = SeedCatalog.HERO_IMAGE_PATH,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f),
                            )
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "TENTANG JOEMBE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = primaryAccent,
                                    letterSpacing = 1.2.sp,
                                )
                                Text(
                                    text = display.storyTitle.ifBlank { "Belanja lokal lebih dekat di Muara Bengkal." },
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = InkDark,
                                )
                                Text(
                                    text = state.shopConfig.tagline,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedText,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Outlined.LocalShipping, contentDescription = null, tint = primaryAccent, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Gratis ongkir mulai ${formatRupiah(state.shopConfig.freeShippingThreshold)} (toko utama)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = InkDark,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Footer
            if (display.showFooter) {
                item {
                    HorizontalDivider(color = BorderHairline, modifier = Modifier.padding(top = 8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "${state.shopConfig.storeName} · Jualen Online Etam Muara Bengkal",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkDark,
                        )
                        Text(
                            text = "WhatsApp: ${state.shopConfig.whatsappNumber} · ${state.shopConfig.bankAccountInfo}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SubtleText,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (selected) accent.copy(alpha = 0.08f) else PureWhite,
        border = BorderStroke(1.dp, if (selected) accent else BorderHairline),
        modifier = Modifier.height(48.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Storefront,
                contentDescription = null,
                tint = if (selected) accent else SubtleText,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) accent else InkDark,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ActiveStoreBanner(store: StoreRecord) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        color = PureWhite,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Storefront, contentDescription = null, tint = PinePrimary, modifier = Modifier.size(18.dp))
                Text(store.storeName, style = MaterialTheme.typography.titleMedium, color = InkDark)
            }
            if (store.tagline.isNotBlank()) {
                Text(store.tagline, style = MaterialTheme.typography.bodySmall, color = MutedText)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (store.location.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = SubtleText, modifier = Modifier.size(14.dp))
                        Text(store.location, style = MaterialTheme.typography.labelSmall, color = SubtleText)
                    }
                }
                if (store.whatsappNumber.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.Phone, contentDescription = null, tint = SubtleText, modifier = Modifier.size(14.dp))
                        Text(store.whatsappNumber, style = MaterialTheme.typography.labelSmall, color = SubtleText)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductCard(
    product: Product,
    imageUrl: String,
    storeName: String,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val outOfStock = product.stock <= 0L
    Surface(
        shape = MaterialTheme.shapes.small,
        color = PureWhite,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("product_card_${product.id}"),
    ) {
        Column {
            Box {
                ProductVisual(
                    name = product.name,
                    category = product.category,
                    imageUrl = imageUrl,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                )
                if (outOfStock) {
                    Surface(
                        color = InkDark.copy(alpha = 0.8f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    ) {
                        Text(
                            text = "Stok Habis",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = product.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = SubtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = InkDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = storeName,
                    style = MaterialTheme.typography.labelSmall,
                    color = PinePrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatRupiah(product.price),
                        style = MaterialTheme.typography.labelLarge,
                        color = InkDark,
                        fontWeight = FontWeight.SemiBold,
                    )
                    IconButton(
                        onClick = onQuickAdd,
                        enabled = !outOfStock,
                        modifier = Modifier.testTag("quick_add_${product.id}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(
                                    color = if (outOfStock) DisabledGray else PinePrimary,
                                    shape = MaterialTheme.shapes.small,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Tambah ${product.name}",
                                tint = PureWhite,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
