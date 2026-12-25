package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CartDataStore
import com.example.data.JoembeRepository
import com.example.data.SeedCatalog
import com.example.data.currentAnalyticsDateKey
import com.example.data.model.AdminTab
import com.example.data.model.AppView
import com.example.data.model.CartGroupedSummary
import com.example.data.model.CartItem
import com.example.data.model.CheckoutFormInput
import com.example.data.model.CompressedProductImage
import com.example.data.model.CreatedOrderSummary
import com.example.data.model.DailyAnalyticsUiState
import com.example.data.model.DisplaySettingsData
import com.example.data.shiftAnalyticsDateKey
import com.example.data.model.ImportProgress
import com.example.data.model.ImportSummaryResult
import com.example.data.model.ImportableProduct
import com.example.data.model.OrderItemRecord
import com.example.data.model.OrderRecord
import com.example.data.model.Product
import com.example.data.model.SavedCustomerProfile
import com.example.data.model.ShopConfigData
import com.example.data.model.SortOption
import com.example.data.model.StoreDraftInput
import com.example.data.model.StoreMetaInput
import com.example.data.model.StoreRecord
import com.example.util.DEFAULT_SELLER_ID
import com.example.util.DEFAULT_STORE_ID
import com.example.util.getEffectiveProductSellerId
import com.example.util.getEffectiveProductStoreId
import com.example.util.getEffectiveProductStoreName
import com.example.util.groupCartItemsByStore
import com.example.util.updateCartQuantity
import com.example.util.upsertCartItem
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CheckoutUiState(
    val savedProfile: SavedCustomerProfile? = null,
    val isSubmitting: Boolean = false,
    val submitError: String = "",
    val confirmedOrders: List<CreatedOrderSummary>? = null,
    val confirmedPaymentMethod: String = "COD",
)

data class OrdersUiState(
    val orders: List<OrderRecord> = emptyList(),
    val expandedOrderId: String? = null,
    val itemsByOrder: Map<String, List<OrderItemRecord>> = emptyMap(),
    val loading: Boolean = false,
    val error: String = "",
    val cancellingId: String? = null,
)

data class SellerUiState(
    val tab: AdminTab = AdminTab.PRODUCTS,
    val ownStore: StoreRecord? = null,
    val allStores: List<StoreRecord> = emptyList(),
    val storeChecked: Boolean = false,
    val products: List<Product> = emptyList(),
    val productImages: Map<String, String> = emptyMap(),
    val orders: List<OrderRecord> = emptyList(),
    val orderItemsById: Map<String, List<OrderItemRecord>> = emptyMap(),
    val expandedOrderId: String? = null,
    val loading: Boolean = false,
    val imagesLoading: Boolean = false,
    val lastLoadedMs: Long = 0L,
    val saving: Boolean = false,
    val notice: String = "",
    val error: String = "",
    val importProgress: ImportProgress? = null,
    val togglingStoreId: String? = null,
    val deletingStoreId: String? = null,
    val analytics: DailyAnalyticsUiState = DailyAnalyticsUiState(
        selectedDateKey = currentAnalyticsDateKey(),
        todayDateKey = currentAnalyticsDateKey(),
    ),
)

data class MainUiState(
    val view: AppView = AppView.CATALOG,
    val products: List<Product> = SeedCatalog.SEED_PRODUCTS,
    val productImages: Map<String, String> = emptyMap(),
    val discoveredCategories: Set<String> = emptySet(),
    val isLoadingProducts: Boolean = false,
    val isLoadingMoreProducts: Boolean = false,
    val hasMoreProducts: Boolean = true,
    val isUsingSeedCatalog: Boolean = false,
    val catalogError: String = "",
    val stores: List<StoreRecord> = emptyList(),
    val activeStoreId: String = "ALL",
    val shopConfig: ShopConfigData = SeedCatalog.DEFAULT_SHOP_CONFIG,
    val displaySettings: DisplaySettingsData = SeedCatalog.DEFAULT_DISPLAY_SETTINGS,
    val cart: List<CartItem> = emptyList(),
    val cartOpen: Boolean = false,
    val selectedProduct: Product? = null,
    val activeCategory: String = "Semua",
    val searchQuery: String = "",
    val sortBy: SortOption = SortOption.FEATURED,
    val currentUser: FirebaseUser? = null,
    val authReady: Boolean = false,
    val toastMessage: String = "",
    val checkout: CheckoutUiState = CheckoutUiState(),
    val ordersState: OrdersUiState = OrdersUiState(),
    val seller: SellerUiState = SellerUiState(),
) {
    val isDev: Boolean
        get() = currentUser?.email?.equals(SeedCatalog.DEV_EMAIL, ignoreCase = true) == true

    val isAdmin: Boolean
        get() = isDev || currentUser?.email?.equals(SeedCatalog.ADMIN_EMAIL, ignoreCase = true) == true

    val storesById: Map<String, StoreRecord>
        get() = stores.associateBy { it.id }

    val activeStore: StoreRecord?
        get() = if (activeStoreId != "ALL" && activeStoreId != DEFAULT_STORE_ID) {
            storesById[activeStoreId]
        } else null

    val cartGrouped: CartGroupedSummary
        get() = groupCartItemsByStore(cart, storesById, shopConfig)

    val cartItemCount: Int
        get() = cartGrouped.itemCount
}

class JoembeViewModel(
    private val repository: JoembeRepository,
    private val cartDataStore: CartDataStore,
) : ViewModel() {

    private val auth: FirebaseAuth? = if (repository.isFirebaseConfigured) Firebase.auth else null
    private val _uiState = MutableStateFlow(MainUiState(currentUser = auth?.currentUser))
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var lastProductDoc: DocumentSnapshot? = null
    private var catalogLoadJob: Job? = null
    private var sellerLoadJob: Job? = null
    private var sellerImagesJob: Job? = null
    private val catalogPageSize = 20L
    private var visitorId: String = ""
    private var isAppForeground: Boolean = true

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        val prevUid = _uiState.value.currentUser?.uid
        _uiState.update {
            it.copy(
                currentUser = user,
                authReady = true,
            )
        }
        if (user == null) {
            _uiState.update {
                it.copy(
                    checkout = CheckoutUiState(),
                    ordersState = OrdersUiState(),
                    seller = SellerUiState(),
                )
            }
        } else if (user.uid != prevUid) {
            loadSavedProfile(user.uid)
            when (_uiState.value.view) {
                AppView.ORDERS -> refreshBuyerOrders()
                AppView.ADMIN -> refreshSellerData()
                else -> Unit
            }
        }
    }

    init {
        auth?.addAuthStateListener(authListener)
        if (auth == null) {
            _uiState.update { it.copy(authReady = true) }
        }
        viewModelScope.launch {
            val savedCart = cartDataStore.loadCart()
            _uiState.update { it.copy(cart = savedCart) }
            visitorId = cartDataStore.getOrCreateVisitorId()
            if (isAppForeground) {
                sendVisitorPresence(online = true)
            }
        }
        refreshCatalog()
        refreshStores()
        refreshShopConfig()
        refreshDisplaySettings()
        auth?.currentUser?.uid?.let { loadSavedProfile(it) }
    }

    override fun onCleared() {
        auth?.removeAuthStateListener(authListener)
        super.onCleared()
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = "") }
    }

    fun navigateTo(view: AppView) {
        if (view != AppView.CHECKOUT) {
            _uiState.update {
                it.copy(
                    view = view,
                    checkout = it.checkout.copy(submitError = "", confirmedOrders = null),
                )
            }
        } else {
            _uiState.update { it.copy(view = view, cartOpen = false) }
        }
        val uid = _uiState.value.currentUser?.uid
        if (uid != null) {
            when (view) {
                AppView.ORDERS -> refreshBuyerOrders()
                AppView.ADMIN -> refreshSellerData(force = false)
                AppView.CHECKOUT -> loadSavedProfile(uid)
                AppView.CATALOG, AppView.PROFILE -> Unit
            }
        }
    }

    fun selectCategory(category: String) {
        if (_uiState.value.activeCategory == category) return
        _uiState.update { it.copy(activeCategory = category) }
        refreshCatalog()
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun updateSortBy(sort: SortOption) {
        _uiState.update { it.copy(sortBy = sort) }
    }

    fun openStorefront(storeId: String) {
        val changedStore = _uiState.value.activeStoreId != storeId || _uiState.value.activeCategory != "Semua"
        _uiState.update {
            it.copy(
                activeStoreId = storeId,
                activeCategory = "Semua",
                searchQuery = "",
                view = AppView.CATALOG,
            )
        }
        if (changedStore) refreshCatalog()
    }

    fun openStorefrontBySlugOrId(identifier: String) {
        val clean = identifier.trim()
        if (clean.isEmpty()) return
        if (clean.equals(DEFAULT_STORE_ID, ignoreCase = true)) {
            openStorefront(DEFAULT_STORE_ID)
            return
        }
        viewModelScope.launch {
            val matched = repository.fetchStoreByIdOrSlug(clean)
            if (matched != null) {
                _uiState.update { s ->
                    val mergedStores = if (s.stores.any { it.id == matched.id }) s.stores else s.stores + matched
                    s.copy(stores = mergedStores)
                }
                openStorefront(matched.id)
            } else {
                showToast("Toko \"$clean\" tidak ditemukan.")
                openStorefront("ALL")
            }
        }
    }

    private fun currentVisitorLabel(): String {
        val user = _uiState.value.currentUser
        val displayName = user?.displayName?.trim()
        if (!displayName.isNullOrEmpty()) return displayName.take(60)
        val suffix = visitorId.takeLast(4).ifEmpty { "0000" }
        return "Pengunjung #$suffix"
    }

    fun sendVisitorPresence(online: Boolean) {
        isAppForeground = online
        viewModelScope.launch {
            if (visitorId.isBlank()) {
                visitorId = cartDataStore.getOrCreateVisitorId()
            }
            val user = _uiState.value.currentUser
            repository.upsertVisitorPresence(
                visitorId = visitorId,
                label = currentVisitorLabel(),
                signedIn = user != null,
                online = online,
                incrementView = false,
            )
        }
    }

    fun openProductDetail(product: Product) {
        _uiState.update { it.copy(selectedProduct = product) }
        val state = _uiState.value
        val storeName = getEffectiveProductStoreName(product, state.storesById, state.shopConfig.storeName)
        viewModelScope.launch {
            if (visitorId.isBlank()) {
                visitorId = cartDataStore.getOrCreateVisitorId()
            }
            repository.recordProductView(
                product = product,
                storeName = storeName,
                visitorId = visitorId,
                visitorLabel = currentVisitorLabel(),
                signedIn = state.currentUser != null,
            )
        }
    }

    fun closeProductDetail() {
        _uiState.update { it.copy(selectedProduct = null) }
    }

    fun openCart() {
        _uiState.update { it.copy(cartOpen = true) }
    }

    fun closeCart() {
        _uiState.update { it.copy(cartOpen = false) }
    }

    fun refreshCatalog() {
        catalogLoadJob?.cancel()
        val storeId = _uiState.value.activeStoreId
        val category = _uiState.value.activeCategory
        lastProductDoc = null
        catalogLoadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingProducts = true,
                    isLoadingMoreProducts = false,
                    hasMoreProducts = true,
                    catalogError = "",
                )
            }
            val res = repository.fetchPublicProductsPage(
                pageSize = catalogPageSize,
                lastDocument = null,
                storeId = storeId,
                category = category,
            )
            res.fold(
                onSuccess = { page ->
                    lastProductDoc = page.lastDocument
                    if (page.emptyDatabase && storeId == "ALL" && category == "Semua") {
                        _uiState.update {
                            it.copy(
                                products = SeedCatalog.SEED_PRODUCTS,
                                productImages = emptyMap(),
                                discoveredCategories = it.discoveredCategories + SeedCatalog.SEED_PRODUCTS.map { p -> p.category }.filter { c -> c.isNotBlank() },
                                isLoadingProducts = false,
                                hasMoreProducts = false,
                                isUsingSeedCatalog = true,
                            )
                        }
                    } else {
                        val newCats = page.products.map { it.category }.filter { it.isNotBlank() }
                        _uiState.update {
                            it.copy(
                                products = page.products,
                                productImages = page.images,
                                discoveredCategories = it.discoveredCategories + newCats,
                                isLoadingProducts = false,
                                hasMoreProducts = page.hasMore,
                                isUsingSeedCatalog = false,
                            )
                        }
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingProducts = false,
                            hasMoreProducts = false,
                            catalogError = err.localizedMessage ?: "Gagal memuat produk.",
                        )
                    }
                },
            )
        }
    }

    fun loadMoreProducts() {
        val state = _uiState.value
        val cursor = lastProductDoc
        if (state.isLoadingProducts || state.isLoadingMoreProducts || !state.hasMoreProducts || cursor == null || state.isUsingSeedCatalog) {
            return
        }
        val storeId = state.activeStoreId
        val category = state.activeCategory
        catalogLoadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreProducts = true, catalogError = "") }
            val res = repository.fetchPublicProductsPage(
                pageSize = catalogPageSize,
                lastDocument = cursor,
                storeId = storeId,
                category = category,
            )
            res.fold(
                onSuccess = { page ->
                    lastProductDoc = page.lastDocument
                    val newCats = page.products.map { it.category }.filter { it.isNotBlank() }
                    _uiState.update { s ->
                        val existingIds = s.products.map { it.id }.toSet()
                        val uniqueNew = page.products.filterNot { it.id in existingIds }
                        s.copy(
                            products = s.products + uniqueNew,
                            productImages = s.productImages + page.images,
                            discoveredCategories = s.discoveredCategories + newCats,
                            isLoadingMoreProducts = false,
                            hasMoreProducts = page.hasMore && page.products.isNotEmpty(),
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingMoreProducts = false,
                            catalogError = err.localizedMessage ?: "Gagal memuat produk berikutnya.",
                        )
                    }
                },
            )
        }
    }

    fun refreshStores() {
        viewModelScope.launch {
            val list = repository.fetchPublicStores()
            _uiState.update { it.copy(stores = list) }
        }
    }

    fun refreshShopConfig() {
        viewModelScope.launch {
            val cfg = repository.fetchShopConfig()
            _uiState.update { it.copy(shopConfig = cfg) }
        }
    }

    fun refreshDisplaySettings() {
        viewModelScope.launch {
            val settings = repository.fetchDisplaySettings()
            _uiState.update { it.copy(displaySettings = settings) }
        }
    }

    private fun persistCart(items: List<CartItem>) {
        _uiState.update { it.copy(cart = items) }
        viewModelScope.launch { cartDataStore.saveCart(items) }
    }

    fun addToCart(product: Product, variant: String, quantity: Int = 1) {
        if (product.stock <= 0L) {
            showToast("Stok ${product.name} sedang habis.")
            return
        }
        val state = _uiState.value
        val storeId = getEffectiveProductStoreId(product)
        val storeName = getEffectiveProductStoreName(product, state.storesById, state.shopConfig.storeName)
        val sellerId = getEffectiveProductSellerId(product)
        val incoming = CartItem(
            productId = product.id,
            productName = product.name,
            category = product.category,
            variant = variant.ifBlank { product.variants.firstOrNull() ?: "Standar" },
            unitPrice = product.price,
            imageUrl = product.imageUrl,
            quantity = quantity,
            maxStock = product.stock.toInt().coerceAtLeast(1),
            storeId = storeId,
            storeName = storeName,
            sellerId = sellerId,
        )
        val updated = upsertCartItem(state.cart, incoming)
        persistCart(updated)
        showToast("Ditambahkan ke keranjang: ${product.name}")
    }

    fun updateCartItemQty(productId: String, variant: String, delta: Int) {
        val updated = updateCartQuantity(_uiState.value.cart, productId, variant, delta)
        persistCart(updated)
    }

    fun removeCartItem(productId: String, variant: String) {
        val updated = _uiState.value.cart.filterNot {
            it.productId == productId && it.variant == variant
        }
        persistCart(updated)
    }

    fun clearCart() {
        persistCart(emptyList())
    }

    // ---- Auth callbacks ----
    fun onAuthSignedIn(user: FirebaseUser?) {
        _uiState.update { it.copy(currentUser = user, authReady = true) }
        if (user != null) {
            showToast("Berhasil masuk dengan akun Google.")
            loadSavedProfile(user.uid)
            when (_uiState.value.view) {
                AppView.ORDERS -> refreshBuyerOrders()
                AppView.ADMIN -> refreshSellerData()
                else -> Unit
            }
        }
    }

    fun onAuthSignedOut() {
        _uiState.update {
            it.copy(
                currentUser = null,
                checkout = CheckoutUiState(),
                ordersState = OrdersUiState(),
                seller = SellerUiState(),
                view = if (it.view == AppView.ADMIN) AppView.PROFILE else it.view,
            )
        }
        showToast("Anda telah keluar dari akun.")
    }

    private fun loadSavedProfile(uid: String) {
        viewModelScope.launch {
            val profile = repository.fetchSavedCustomerProfile(uid)
            if (profile != null) {
                _uiState.update { it.copy(checkout = it.checkout.copy(savedProfile = profile)) }
            }
        }
    }

    // ---- Checkout ----
    fun submitCheckout(form: CheckoutFormInput) {
        val state = _uiState.value
        val user = state.currentUser ?: run {
            _uiState.update {
                it.copy(checkout = it.checkout.copy(submitError = "Silakan masuk dengan akun Google untuk menyelesaikan pesanan."))
            }
            return
        }
        val groups = state.cartGrouped.groups
        if (groups.isEmpty()) {
            _uiState.update {
                it.copy(checkout = it.checkout.copy(submitError = "Keranjang belanja Anda masih kosong."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(checkout = it.checkout.copy(isSubmitting = true, submitError = ""))
            }
            val result = repository.createOrdersPerStoreInFirestore(
                buyerId = user.uid,
                buyerEmail = user.email.orEmpty(),
                form = form,
                storeGroups = groups,
            )
            result.fold(
                onSuccess = { created ->
                    persistCart(emptyList())
                    _uiState.update {
                        it.copy(
                            checkout = CheckoutUiState(
                                savedProfile = SavedCustomerProfile(
                                    fullName = form.customerName.trim(),
                                    phone = form.phone.trim(),
                                    address = form.address.trim(),
                                    city = form.city.trim(),
                                    postalCode = form.postalCode.trim(),
                                ),
                                isSubmitting = false,
                                confirmedOrders = created,
                                confirmedPaymentMethod = form.paymentMethod,
                            ),
                        )
                    }
                    showToast("Pesanan berhasil dikirim!")
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            checkout = it.checkout.copy(
                                isSubmitting = false,
                                submitError = err.localizedMessage ?: "Gagal menyimpan pesanan. Periksa koneksi internet Anda dan coba lagi.",
                            ),
                        )
                    }
                },
            )
        }
    }

    // ---- Buyer Orders ----
    fun refreshBuyerOrders() {
        val uid = _uiState.value.currentUser?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(ordersState = it.ordersState.copy(loading = true, error = "")) }
            val result = repository.fetchBuyerOrders(uid)
            result.fold(
                onSuccess = { orders ->
                    _uiState.update {
                        it.copy(ordersState = it.ordersState.copy(orders = orders, loading = false, error = ""))
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            ordersState = it.ordersState.copy(
                                loading = false,
                                error = err.localizedMessage ?: "Tidak dapat memuat riwayat pesanan. Silakan coba lagi.",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun toggleBuyerOrderExpand(orderId: String) {
        val current = _uiState.value.ordersState
        if (current.expandedOrderId == orderId) {
            _uiState.update { it.copy(ordersState = it.ordersState.copy(expandedOrderId = null)) }
            return
        }
        _uiState.update { it.copy(ordersState = it.ordersState.copy(expandedOrderId = orderId)) }
        if (!current.itemsByOrder.containsKey(orderId)) {
            viewModelScope.launch {
                val res = repository.fetchOrderItems(orderId)
                res.onSuccess { items ->
                    _uiState.update { state ->
                        state.copy(
                            ordersState = state.ordersState.copy(
                                itemsByOrder = state.ordersState.itemsByOrder + (orderId to items),
                            ),
                        )
                    }
                }
            }
        }
    }

    fun cancelBuyerOrder(orderId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(ordersState = it.ordersState.copy(cancellingId = orderId)) }
            val res = repository.cancelOrderByBuyer(orderId)
            res.fold(
                onSuccess = {
                    _uiState.update { state ->
                        state.copy(
                            ordersState = state.ordersState.copy(
                                cancellingId = null,
                                orders = state.ordersState.orders.map {
                                    if (it.id == orderId) it.copy(status = "Dibatalkan") else it
                                },
                            ),
                        )
                    }
                    showToast("Pesanan berhasil dibatalkan.")
                },
                onFailure = { err ->
                    _uiState.update { it.copy(ordersState = it.ordersState.copy(cancellingId = null)) }
                    showToast(err.localizedMessage ?: "Gagal membatalkan pesanan.")
                },
            )
        }
    }

    // ---- Seller & Admin Dashboard ----
    fun selectSellerTab(tab: AdminTab) {
        _uiState.update { it.copy(seller = it.seller.copy(tab = tab, notice = "", error = "")) }
        if (tab == AdminTab.DEV && _uiState.value.isDev) {
            refreshDevAnalytics()
        }
    }

    fun shiftAnalyticsDate(offsetDays: Int) {
        val today = currentAnalyticsDateKey()
        val current = _uiState.value.seller.analytics.selectedDateKey.ifBlank { today }
        val next = shiftAnalyticsDateKey(current, offsetDays)
        if (next > today) return
        _uiState.update { s ->
            s.copy(
                seller = s.seller.copy(
                    analytics = s.seller.analytics.copy(selectedDateKey = next, todayDateKey = today),
                ),
            )
        }
        refreshDevAnalytics(next)
    }

    fun refreshDevAnalytics(dateKeyOverride: String? = null) {
        if (!_uiState.value.isDev) return
        val today = currentAnalyticsDateKey()
        val targetDate = (dateKeyOverride ?: _uiState.value.seller.analytics.selectedDateKey).ifBlank { today }
        viewModelScope.launch {
            _uiState.update { s ->
                s.copy(
                    seller = s.seller.copy(
                        analytics = s.seller.analytics.copy(
                            selectedDateKey = targetDate,
                            todayDateKey = today,
                            loading = true,
                            error = "",
                        ),
                    ),
                )
            }
            val visitorsDef = async { repository.fetchDailyVisitors(targetDate) }
            val viewsDef = async { repository.fetchDailyProductViews(targetDate) }
            val visitorsRes = visitorsDef.await()
            val viewsRes = viewsDef.await()
            val err = visitorsRes.exceptionOrNull() ?: viewsRes.exceptionOrNull()
            _uiState.update { s ->
                s.copy(
                    seller = s.seller.copy(
                        analytics = s.seller.analytics.copy(
                            selectedDateKey = targetDate,
                            todayDateKey = today,
                            visitors = visitorsRes.getOrDefault(emptyList()),
                            productViews = viewsRes.getOrDefault(emptyList()),
                            loading = false,
                            error = err?.localizedMessage.orEmpty(),
                            lastRefreshedMs = System.currentTimeMillis(),
                        ),
                    ),
                )
            }
        }
    }

    fun clearSellerMessages() {
        _uiState.update { it.copy(seller = it.seller.copy(notice = "", error = "")) }
    }

    fun refreshSellerData(force: Boolean = true) {
        val state = _uiState.value
        val user = state.currentUser ?: return
        val isAdmin = state.isAdmin
        val seller = state.seller
        val isFresh = seller.storeChecked && (System.currentTimeMillis() - seller.lastLoadedMs) < 60_000L
        if (!force && isFresh) {
            if (state.isDev && seller.tab == AdminTab.DEV && seller.analytics.lastRefreshedMs == 0L) {
                refreshDevAnalytics()
            }
            return
        }

        sellerLoadJob?.cancel()
        sellerImagesJob?.cancel()
        sellerLoadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(seller = it.seller.copy(loading = true, error = ""))
            }
            if (isAdmin) {
                // Phase 1: load lightweight metadata first so dashboard renders immediately
                val prodsDef = async { repository.fetchAllProductsForAdmin() }
                val ordersDef = async { repository.fetchAllOrdersForAdmin() }
                val storesDef = async { repository.fetchAllStoresForAdmin() }
                val prodsRes = prodsDef.await()
                val ordersRes = ordersDef.await()
                val storesRes = storesDef.await()
                val firstErr = prodsRes.exceptionOrNull() ?: ordersRes.exceptionOrNull() ?: storesRes.exceptionOrNull()
                _uiState.update { s ->
                    s.copy(
                        seller = s.seller.copy(
                            storeChecked = true,
                            products = prodsRes.getOrDefault(emptyList()),
                            productImages = if (s.seller.productImages.isNotEmpty()) s.seller.productImages else s.productImages,
                            orders = ordersRes.getOrDefault(emptyList()),
                            allStores = storesRes.getOrDefault(emptyList()),
                            loading = false,
                            lastLoadedMs = System.currentTimeMillis(),
                            error = firstErr?.localizedMessage.orEmpty(),
                        ),
                    )
                }
                if (state.isDev && _uiState.value.seller.tab == AdminTab.DEV) {
                    refreshDevAnalytics()
                }
                // Phase 2: fetch Base64 product images in background without blocking the UI
                sellerImagesJob = launch {
                    _uiState.update { s -> s.copy(seller = s.seller.copy(imagesLoading = true)) }
                    val imgs = repository.fetchAllProductImagesForAdmin()
                    _uiState.update { s ->
                        s.copy(
                            seller = s.seller.copy(
                                productImages = if (imgs.isNotEmpty()) s.seller.productImages + imgs else s.seller.productImages,
                                imagesLoading = false,
                            ),
                        )
                    }
                }
            } else {
                val store = repository.fetchStoreByOwner(user.uid)
                if (store == null) {
                    _uiState.update { s ->
                        s.copy(
                            seller = s.seller.copy(
                                ownStore = null,
                                storeChecked = true,
                                loading = false,
                                imagesLoading = false,
                                lastLoadedMs = System.currentTimeMillis(),
                                products = emptyList(),
                                productImages = emptyMap(),
                                orders = emptyList(),
                            ),
                        )
                    }
                } else {
                    // Phase 1: lightweight store products & orders first
                    val prodsDef = async { repository.fetchProductsForSeller(user.uid) }
                    val ordersDef = async { repository.fetchSellerOrders(user.uid) }
                    val prodsRes = prodsDef.await()
                    val ordersRes = ordersDef.await()
                    val firstErr = prodsRes.exceptionOrNull() ?: ordersRes.exceptionOrNull()
                    _uiState.update { s ->
                        s.copy(
                            seller = s.seller.copy(
                                ownStore = store,
                                storeChecked = true,
                                products = prodsRes.getOrDefault(emptyList()),
                                productImages = if (s.seller.productImages.isNotEmpty()) s.seller.productImages else s.productImages,
                                orders = ordersRes.getOrDefault(emptyList()),
                                loading = false,
                                lastLoadedMs = System.currentTimeMillis(),
                                error = firstErr?.localizedMessage.orEmpty(),
                            ),
                        )
                    }
                    // Phase 2: fetch product images in background without blocking the UI
                    sellerImagesJob = launch {
                        _uiState.update { s -> s.copy(seller = s.seller.copy(imagesLoading = true)) }
                        val imgs = repository.fetchProductImagesForSeller(user.uid)
                        _uiState.update { s ->
                            s.copy(
                                seller = s.seller.copy(
                                    productImages = if (imgs.isNotEmpty()) s.seller.productImages + imgs else s.seller.productImages,
                                    imagesLoading = false,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    fun registerOrUpdateStore(draft: StoreDraftInput, isNew: Boolean) {
        val uid = _uiState.value.currentUser?.uid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(seller = it.seller.copy(saving = true, error = "", notice = "")) }
            val res = repository.saveStoreProfile(uid, draft, isNew)
            res.fold(
                onSuccess = { saved ->
                    _uiState.update {
                        it.copy(
                            seller = it.seller.copy(
                                ownStore = saved,
                                storeChecked = true,
                                saving = false,
                                notice = if (isNew) "Akun toko \"${saved.storeName}\" berhasil dibuat!" else "Pengaturan toko berhasil diperbarui.",
                            ),
                        )
                    }
                    refreshStores()
                    if (isNew) refreshSellerData()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            seller = it.seller.copy(
                                saving = false,
                                error = err.localizedMessage ?: "Gagal menyimpan profil toko.",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun toggleStoreActive(store: StoreRecord, active: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(seller = it.seller.copy(togglingStoreId = store.id)) }
            val res = repository.toggleStoreActiveByAdmin(store, active)
            res.fold(
                onSuccess = {
                    _uiState.update { s ->
                        s.copy(
                            seller = s.seller.copy(
                                togglingStoreId = null,
                                allStores = s.seller.allStores.map {
                                    if (it.id == store.id) it.copy(active = active) else it
                                },
                                notice = if (active) "Toko ${store.storeName} diaktifkan." else "Toko ${store.storeName} dinonaktifkan.",
                            ),
                        )
                    }
                    refreshStores()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            seller = it.seller.copy(
                                togglingStoreId = null,
                                error = err.localizedMessage ?: "Gagal mengubah status toko.",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun deleteStoreByDev(store: StoreRecord) {
        if (!_uiState.value.isDev) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(seller = it.seller.copy(deletingStoreId = store.id, error = "", notice = ""))
            }
            val res = repository.deleteStoreAndProductsByDev(store)
            res.fold(
                onSuccess = { summary ->
                    val removedProductIds = _uiState.value.seller.products
                        .filter { it.ownerId == store.id || it.storeId == store.id }
                        .map { it.id }
                        .toSet() + _uiState.value.products
                        .filter { it.ownerId == store.id || it.storeId == store.id }
                        .map { it.id }
                        .toSet()
                    val filteredCart = _uiState.value.cart.filterNot {
                        it.storeId == store.id || it.productId in removedProductIds
                    }
                    if (filteredCart.size != _uiState.value.cart.size) {
                        persistCart(filteredCart)
                    }
                    _uiState.update { s ->
                        val nextActiveStoreId = if (s.activeStoreId == store.id) "ALL" else s.activeStoreId
                        s.copy(
                            activeStoreId = nextActiveStoreId,
                            stores = s.stores.filterNot { it.id == store.id },
                            products = s.products.filterNot { it.ownerId == store.id || it.storeId == store.id },
                            productImages = s.productImages - removedProductIds,
                            selectedProduct = s.selectedProduct?.takeUnless { it.ownerId == store.id || it.storeId == store.id },
                            seller = s.seller.copy(
                                deletingStoreId = null,
                                allStores = s.seller.allStores.filterNot { it.id == store.id },
                                products = s.seller.products.filterNot { it.ownerId == store.id || it.storeId == store.id },
                                productImages = s.seller.productImages - removedProductIds,
                                orders = s.seller.orders.filterNot { it.storeId == store.id || it.sellerId == store.id },
                                analytics = s.seller.analytics.copy(
                                    productViews = s.seller.analytics.productViews.filterNot { it.productId in removedProductIds },
                                ),
                                notice = "Toko \"${store.storeName}\" (${summary.productsRemoved} produk, ${summary.ordersRemoved} pesanan) dihapus permanen dari Firebase.",
                            ),
                        )
                    }
                    refreshStores()
                    refreshCatalog()
                    refreshSellerData()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            seller = it.seller.copy(
                                deletingStoreId = null,
                                error = err.localizedMessage ?: "Gagal menghapus akun toko.",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun saveDisplaySettings(settings: DisplaySettingsData) {
        if (!_uiState.value.isDev) return
        viewModelScope.launch {
            _uiState.update { it.copy(seller = it.seller.copy(saving = true, error = "", notice = "")) }
            val res = repository.saveDisplaySettings(settings)
            res.fold(
                onSuccess = { saved ->
                    _uiState.update {
                        it.copy(
                            displaySettings = saved,
                            seller = it.seller.copy(
                                saving = false,
                                notice = "Pengaturan tampilan aplikasi berhasil disimpan.",
                            ),
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            seller = it.seller.copy(
                                saving = false,
                                error = err.localizedMessage ?: "Gagal menyimpan pengaturan tampilan.",
                            ),
                        )
                    }
                },
            )
        }
    }

    private fun currentStoreMeta(): StoreMetaInput? {
        val state = _uiState.value
        val user = state.currentUser ?: return null
        return if (state.isAdmin) {
            StoreMetaInput(
                storeId = DEFAULT_STORE_ID,
                storeName = state.shopConfig.storeName,
                ownerId = DEFAULT_SELLER_ID,
                isDefaultStore = true,
            )
        } else {
            val store = state.seller.ownStore ?: return null
            StoreMetaInput(
                storeId = store.id,
                storeName = store.storeName,
                ownerId = user.uid,
                isDefaultStore = false,
            )
        }
    }

    fun saveProduct(
        name: String,
        category: String,
        description: String,
        material: String,
        price: Long,
        stock: Long,
        imageUrl: String,
        variants: List<String>,
        featured: Boolean,
        active: Boolean,
        existingId: String?,
        photo: CompressedProductImage? = null,
        removeStoredPhoto: Boolean = false,
        onSaved: () -> Unit,
    ) {
        val meta = currentStoreMeta() ?: return
        val hasStoredImage = existingId != null && _uiState.value.seller.productImages.containsKey(existingId)
        viewModelScope.launch {
            _uiState.update { it.copy(seller = it.seller.copy(saving = true, error = "", notice = "")) }
            val res = repository.saveProductToFirestore(
                name = name,
                category = category,
                description = description,
                material = material,
                price = price,
                stock = stock,
                imageUrl = imageUrl,
                variants = variants,
                featured = featured,
                active = active,
                existingId = existingId,
                hasStoredImage = hasStoredImage,
                storeMeta = meta,
                photo = photo,
                removeStoredPhoto = removeStoredPhoto,
            )
            res.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            seller = it.seller.copy(
                                saving = false,
                                notice = if (existingId != null) "Produk \"$name\" diperbarui." else "Produk \"$name\" ditambahkan.",
                            ),
                        )
                    }
                    refreshSellerData()
                    refreshCatalog()
                    onSaved()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            seller = it.seller.copy(
                                saving = false,
                                error = err.localizedMessage ?: "Gagal menyimpan produk.",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun deleteProduct(product: Product) {
        val isDev = _uiState.value.isDev
        viewModelScope.launch {
            _uiState.update { it.copy(seller = it.seller.copy(saving = true, error = "", notice = "")) }
            val res = repository.deleteProductFromFirestore(product.id, isDev = isDev)
            res.fold(
                onSuccess = {
                    val filteredCart = _uiState.value.cart.filterNot { it.productId == product.id }
                    if (filteredCart.size != _uiState.value.cart.size) {
                        persistCart(filteredCart)
                    }
                    _uiState.update { s ->
                        s.copy(
                            products = s.products.filterNot { it.id == product.id },
                            productImages = s.productImages - product.id,
                            selectedProduct = s.selectedProduct?.takeUnless { it.id == product.id },
                            seller = s.seller.copy(
                                saving = false,
                                products = s.seller.products.filterNot { it.id == product.id },
                                productImages = s.seller.productImages - product.id,
                                analytics = s.seller.analytics.copy(
                                    productViews = s.seller.analytics.productViews.filterNot { it.productId == product.id },
                                ),
                                notice = "Produk \"${product.name}\" dan datanya dihapus permanen dari Firebase.",
                            ),
                        )
                    }
                    refreshSellerData()
                    refreshCatalog()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            seller = it.seller.copy(
                                saving = false,
                                error = err.localizedMessage ?: "Gagal menghapus produk.",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun seedCatalog() {
        val existingIds = _uiState.value.seller.products.map { it.id }.toSet()
        viewModelScope.launch {
            _uiState.update { it.copy(seller = it.seller.copy(saving = true, error = "", notice = "")) }
            val res = repository.seedInitialCatalogToFirestore(existingIds)
            res.fold(
                onSuccess = { count ->
                    _uiState.update {
                        it.copy(
                            seller = it.seller.copy(
                                saving = false,
                                notice = "$count produk katalog awal berhasil disinkronkan.",
                            ),
                        )
                    }
                    refreshSellerData()
                    refreshCatalog()
                    refreshShopConfig()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            seller = it.seller.copy(
                                saving = false,
                                error = err.localizedMessage ?: "Gagal sinkronisasi katalog awal.",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun importProductsJson(
        items: List<ImportableProduct>,
        onComplete: (ImportSummaryResult) -> Unit,
    ) {
        val meta = currentStoreMeta() ?: return
        val existing = _uiState.value.seller.products
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    seller = it.seller.copy(
                        saving = true,
                        error = "",
                        notice = "",
                        importProgress = ImportProgress(0, items.size, "products"),
                    ),
                )
            }
            val res = repository.importProductsToFirestore(
                items = items,
                existingProducts = existing,
                storeMeta = meta,
                onProgress = { prog ->
                    _uiState.update { s -> s.copy(seller = s.seller.copy(importProgress = prog)) }
                },
            )
            res.fold(
                onSuccess = { summary ->
                    val imgInfo = if (summary.imagesCount > 0) " (${summary.imagesCount} foto tersimpan)" else ""
                    _uiState.update {
                        it.copy(
                            seller = it.seller.copy(
                                saving = false,
                                importProgress = null,
                                notice = "Import selesai: ${summary.createdCount} baru, ${summary.updatedCount} diperbarui$imgInfo.",
                            ),
                        )
                    }
                    refreshSellerData()
                    refreshCatalog()
                    onComplete(summary)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            seller = it.seller.copy(
                                saving = false,
                                importProgress = null,
                                error = err.localizedMessage ?: "Gagal mengimpor produk ke database.",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun toggleSellerOrderExpand(orderId: String) {
        val seller = _uiState.value.seller
        if (seller.expandedOrderId == orderId) {
            _uiState.update { it.copy(seller = it.seller.copy(expandedOrderId = null)) }
            return
        }
        _uiState.update { it.copy(seller = it.seller.copy(expandedOrderId = orderId)) }
        if (!seller.orderItemsById.containsKey(orderId)) {
            viewModelScope.launch {
                val res = repository.fetchOrderItems(orderId)
                res.onSuccess { items ->
                    _uiState.update { s ->
                        s.copy(
                            seller = s.seller.copy(
                                orderItemsById = s.seller.orderItemsById + (orderId to items),
                            ),
                        )
                    }
                }
            }
        }
    }

    fun updateOrderStatus(orderId: String, status: String, trackingNumber: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(seller = it.seller.copy(saving = true, error = "", notice = "")) }
            val res = repository.updateOrderStatusBySeller(orderId, status, trackingNumber)
            res.fold(
                onSuccess = {
                    _uiState.update { s ->
                        s.copy(
                            seller = s.seller.copy(
                                saving = false,
                                notice = "Status pesanan diperbarui ke \"$status\".",
                                orders = s.seller.orders.map {
                                    if (it.id == orderId) it.copy(status = status, trackingNumber = trackingNumber.trim()) else it
                                },
                            ),
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            seller = it.seller.copy(
                                saving = false,
                                error = err.localizedMessage ?: "Gagal memperbarui status pesanan.",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun saveShopConfig(config: ShopConfigData) {
        viewModelScope.launch {
            _uiState.update { it.copy(seller = it.seller.copy(saving = true, error = "", notice = "")) }
            val res = repository.saveShopConfig(config)
            res.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            shopConfig = config,
                            seller = it.seller.copy(
                                saving = false,
                                notice = "Pengaturan toko JOEMBE berhasil disimpan.",
                            ),
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            seller = it.seller.copy(
                                saving = false,
                                error = err.localizedMessage ?: "Gagal menyimpan pengaturan toko.",
                            ),
                        )
                    }
                },
            )
        }
    }
}
