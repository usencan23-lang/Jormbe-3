package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.example.data.attemptAutoSignIn
import com.example.data.model.AdminTab
import com.example.data.model.AppView
import com.example.data.onGoogleSignInClicked
import com.example.data.signOutGoogle
import com.example.ui.components.CartDrawerSheet
import com.example.ui.components.HeaderBar
import com.example.ui.components.ProductDetailSheet
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.CheckoutScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SellerDashboardScreen
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CanvasWarm
import com.example.ui.theme.InkDark
import com.example.ui.theme.MutedText
import com.example.ui.theme.PinePrimary
import com.example.ui.theme.PineTintSoft
import com.example.ui.theme.PureWhite
import com.example.util.getEffectiveProductStoreId
import com.example.util.getEffectiveProductStoreName
import com.example.util.getEffectiveProductWhatsApp
import com.example.viewmodel.JoembeViewModel

@Composable
fun JoembeApp(viewModel: JoembeViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        var heartbeatJob: Job? = null
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    viewModel.sendVisitorPresence(online = true)
                    heartbeatJob?.cancel()
                    heartbeatJob = scope.launch {
                        while (isActive) {
                            delay(60_000L)
                            viewModel.sendVisitorPresence(online = true)
                        }
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    heartbeatJob?.cancel()
                    heartbeatJob = null
                    viewModel.sendVisitorPresence(online = false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            heartbeatJob?.cancel()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = { user -> viewModel.onAuthSignedIn(user) },
            onUnauthenticated = {},
        )
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (msg.isNotBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val handleSignIn = {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = { user -> viewModel.onAuthSignedIn(user) },
            onAuthError = { err -> viewModel.showToast(err) },
            onAuthCancelled = { viewModel.showToast("Proses masuk dibatalkan.") },
        )
    }

    val handleSignOut = {
        signOutGoogle(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = { viewModel.onAuthSignedOut() },
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            containerColor = CanvasWarm,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                HeaderBar(
                    cartCount = state.cartItemCount,
                    onLogoClick = { viewModel.navigateTo(AppView.CATALOG) },
                    onCartClick = { viewModel.openCart() },
                )
            },
            bottomBar = {
                if (!isExpanded && state.view != AppView.CHECKOUT) {
                    val accent = MaterialTheme.colorScheme.primary
                    val accentSoft = accent.copy(alpha = 0.1f)
                    val isProfileSection = state.view == AppView.PROFILE ||
                        state.view == AppView.ORDERS ||
                        state.view == AppView.ADMIN
                    HorizontalDivider(color = BorderHairline)
                    NavigationBar(containerColor = PureWhite) {
                        NavigationBarItem(
                            selected = state.view == AppView.CATALOG,
                            onClick = { viewModel.navigateTo(AppView.CATALOG) },
                            icon = {
                                Icon(
                                    imageVector = if (state.view == AppView.CATALOG) Icons.Rounded.ShoppingBag else Icons.Outlined.ShoppingBag,
                                    contentDescription = "Katalog",
                                )
                            },
                            label = { Text("Katalog") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = accent,
                                selectedTextColor = accent,
                                indicatorColor = accentSoft,
                                unselectedIconColor = MutedText,
                                unselectedTextColor = MutedText,
                            ),
                        )
                        NavigationBarItem(
                            selected = isProfileSection,
                            onClick = { viewModel.navigateTo(AppView.PROFILE) },
                            icon = {
                                Icon(
                                    imageVector = if (isProfileSection) Icons.Rounded.Person else Icons.Outlined.Person,
                                    contentDescription = "Profil",
                                )
                            },
                            label = { Text("Profil") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = accent,
                                selectedTextColor = accent,
                                indicatorColor = accentSoft,
                                unselectedIconColor = MutedText,
                                unselectedTextColor = MutedText,
                            ),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isExpanded) {
                    val accent = MaterialTheme.colorScheme.primary
                    val accentSoft = accent.copy(alpha = 0.1f)
                    val isProfileSection = state.view == AppView.PROFILE ||
                        state.view == AppView.ORDERS ||
                        state.view == AppView.ADMIN
                    NavigationRail(
                        containerColor = PureWhite,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        NavigationRailItem(
                            selected = state.view == AppView.CATALOG,
                            onClick = { viewModel.navigateTo(AppView.CATALOG) },
                            icon = {
                                Icon(
                                    imageVector = if (state.view == AppView.CATALOG) Icons.Rounded.ShoppingBag else Icons.Outlined.ShoppingBag,
                                    contentDescription = "Katalog",
                                )
                            },
                            label = { Text("Katalog") },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = accent,
                                selectedTextColor = accent,
                                indicatorColor = accentSoft,
                                unselectedIconColor = InkDark,
                            ),
                        )
                        NavigationRailItem(
                            selected = isProfileSection,
                            onClick = { viewModel.navigateTo(AppView.PROFILE) },
                            icon = {
                                Icon(
                                    imageVector = if (isProfileSection) Icons.Rounded.Person else Icons.Outlined.Person,
                                    contentDescription = "Profil",
                                )
                            },
                            label = { Text("Profil") },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = accent,
                                selectedTextColor = accent,
                                indicatorColor = accentSoft,
                                unselectedIconColor = InkDark,
                            ),
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (state.view) {
                        AppView.CATALOG -> CatalogScreen(
                            state = state,
                            onSelectCategory = viewModel::selectCategory,
                            onSearchChange = viewModel::updateSearchQuery,
                            onSortChange = viewModel::updateSortBy,
                            onSelectStore = viewModel::openStorefront,
                            onProductClick = viewModel::openProductDetail,
                            onQuickAdd = { prod ->
                                viewModel.addToCart(prod, prod.variants.firstOrNull() ?: "Standar", 1)
                            },
                            onLoadMoreProducts = viewModel::loadMoreProducts,
                        )
                        AppView.PROFILE -> ProfileScreen(
                            state = state,
                            onBackToCatalog = { viewModel.navigateTo(AppView.CATALOG) },
                            onOpenSeller = { viewModel.navigateTo(AppView.ADMIN) },
                            onOpenOrders = { viewModel.navigateTo(AppView.ORDERS) },
                            onOpenDevPanel = {
                                viewModel.selectSellerTab(AdminTab.DEV)
                                viewModel.navigateTo(AppView.ADMIN)
                            },
                            onSignIn = handleSignIn,
                            onSignOut = handleSignOut,
                        )
                        AppView.CHECKOUT -> CheckoutScreen(
                            state = state,
                            onBack = { viewModel.navigateTo(AppView.CATALOG) },
                            onGoToOrders = { viewModel.navigateTo(AppView.ORDERS) },
                            onSignIn = handleSignIn,
                            onSubmit = viewModel::submitCheckout,
                        )
                        AppView.ORDERS -> OrdersScreen(
                            state = state,
                            onBack = { viewModel.navigateTo(AppView.PROFILE) },
                            onSignIn = handleSignIn,
                            onRefresh = viewModel::refreshBuyerOrders,
                            onToggleExpand = viewModel::toggleBuyerOrderExpand,
                            onCancelOrder = viewModel::cancelBuyerOrder,
                        )
                        AppView.ADMIN -> SellerDashboardScreen(
                            state = state,
                            onBack = { viewModel.navigateTo(AppView.PROFILE) },
                            onSignIn = handleSignIn,
                            onRefresh = { viewModel.refreshSellerData(force = true) },
                            onSelectTab = viewModel::selectSellerTab,
                            onOpenStorefront = viewModel::openStorefront,
                            onSaveStoreProfile = viewModel::registerOrUpdateStore,
                            onToggleStoreActive = viewModel::toggleStoreActive,
                            onDeleteStore = viewModel::deleteStoreByDev,
                            onSaveDisplaySettings = viewModel::saveDisplaySettings,
                            onRefreshAnalytics = { viewModel.refreshDevAnalytics() },
                            onShiftAnalyticsDate = viewModel::shiftAnalyticsDate,
                            onSaveProduct = viewModel::saveProduct,
                            onDeleteProduct = viewModel::deleteProduct,
                            onSeedCatalog = viewModel::seedCatalog,
                            onImportJson = { items, onDone ->
                                viewModel.importProductsJson(items) { onDone() }
                            },
                            onToggleOrderExpand = viewModel::toggleSellerOrderExpand,
                            onUpdateOrderStatus = viewModel::updateOrderStatus,
                            onSaveShopConfig = viewModel::saveShopConfig,
                        )
                    }
                }
            }
        }
    }

    // Overlays
    val selected = state.selectedProduct
    if (selected != null) {
        val img = state.productImages[selected.id] ?: selected.imageUrl
        val storeName = getEffectiveProductStoreName(selected, state.storesById, state.shopConfig.storeName)
        val storeId = getEffectiveProductStoreId(selected)
        val storeWhatsApp = getEffectiveProductWhatsApp(selected, state.storesById, state.shopConfig)
        ProductDetailSheet(
            product = selected,
            imageUrl = img,
            storeName = storeName,
            storeWhatsApp = storeWhatsApp,
            onDismiss = viewModel::closeProductDetail,
            onOpenStore = { viewModel.openStorefront(storeId) },
            onAddToCart = { variant, qty -> viewModel.addToCart(selected, variant, qty) },
        )
    }

    if (state.cartOpen) {
        CartDrawerSheet(
            grouped = state.cartGrouped,
            productImages = state.productImages,
            onDismiss = viewModel::closeCart,
            onUpdateQty = viewModel::updateCartItemQty,
            onRemove = viewModel::removeCartItem,
            onCheckout = { viewModel.navigateTo(AppView.CHECKOUT) },
        )
    }
}
