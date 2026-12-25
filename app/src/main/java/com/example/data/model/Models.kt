package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.serialization.Serializable

enum class AppView {
    CATALOG,
    ORDERS,
    ADMIN,
    CHECKOUT,
    PROFILE,
}

enum class SortOption(val label: String) {
    FEATURED("Urutkan: Unggulan"),
    PRICE_ASC("Harga: Terendah"),
    PRICE_DESC("Harga: Tertinggi"),
    NAME("Nama: A–Z"),
}

enum class AdminTab {
    PRODUCTS,
    ORDERS,
    STORES,
    SETTINGS,
    DEV,
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "",
    val description: String = "",
    val material: String = "",
    val price: Long = 0L,
    val stock: Long = 0L,
    val imageUrl: String = "",
    val variants: List<String> = listOf("Standar"),
    val featured: Boolean = false,
    val active: Boolean = true,
    val storeId: String? = null,
    val storeName: String? = null,
    val ownerId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StoreRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val storeName: String = "",
    val slug: String = "",
    val tagline: String = "",
    val location: String = "Muara Bengkal",
    val whatsappNumber: String = "",
    val bankAccountInfo: String = "",
    val freeShippingThreshold: Long = 0L,
    val defaultShippingFee: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class OrderRecord(
    @DocumentId val id: String = "",
    val orderNumber: String = "",
    val buyerId: String = "",
    val buyerEmail: String = "",
    val storeId: String = "joembe-utama",
    val storeName: String = "JOEMBE",
    val sellerId: String = "admin",
    val customerName: String = "",
    val phone: String = "",
    val address: String = "",
    val city: String = "",
    val postalCode: String = "",
    val paymentMethod: String = "COD",
    val notes: String = "",
    val subtotal: Long = 0L,
    val shippingFee: Long = 0L,
    val total: Long = 0L,
    val itemCount: Long = 0L,
    val status: String = "Menunggu Konfirmasi",
    val trackingNumber: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val createdAtMs: Long
        get() = createdAt?.toDate()?.time ?: System.currentTimeMillis()
}

@Keep
@IgnoreExtraProperties
data class OrderItemRecord(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val productId: String = "",
    val productName: String = "",
    val variant: String = "",
    val unitPrice: Long = 0L,
    val quantity: Long = 1L,
    val lineTotal: Long = 0L,
)

@Keep
@IgnoreExtraProperties
data class ShopConfigData(
    val storeName: String = "JOEMBE",
    val tagline: String = "Jualen Online Etam Muara Bengkal — belanja kebutuhan harian dan produk pilihan lokal dengan praktis.",
    val whatsappNumber: String = "081280004512",
    val bankAccountInfo: String = "BCA 8010-4452-918 a.n. JOEMBE",
    val freeShippingThreshold: Long = 500_000L,
    val defaultShippingFee: Long = 25_000L,
)

@Keep
@IgnoreExtraProperties
data class DisplaySettingsData(
    val headlineText: String = "Jualen Online Etam Muara Bengkal",
    val subheadlineText: String = "Odeh etam juelen untuk orang Muara Bengkal dan sekitarnya",
    val announcementText: String = "",
    val themePreset: String = "pinus",
    val headlineRgbAnimation: Boolean = true,
    val showStoreChips: Boolean = true,
    val showStoryBanner: Boolean = true,
    val storyTitle: String = "Belanja lokal lebih dekat di Muara Bengkal.",
    val showFooter: Boolean = true,
    val gridColumnsPhone: Int = 2,
)

@Keep
@IgnoreExtraProperties
data class SavedCustomerProfile(
    val fullName: String = "",
    val phone: String = "",
    val address: String = "",
    val city: String = "",
    val postalCode: String = "",
)

@Serializable
data class CartItem(
    val productId: String,
    val productName: String,
    val category: String,
    val variant: String,
    val unitPrice: Long,
    val imageUrl: String,
    val quantity: Int,
    val maxStock: Int,
    val storeId: String = "joembe-utama",
    val storeName: String = "JOEMBE",
    val sellerId: String = "admin",
)

data class CartStoreGroup(
    val storeId: String,
    val storeName: String,
    val sellerId: String,
    val bankAccountInfo: String,
    val whatsappNumber: String,
    val freeShippingThreshold: Long,
    val defaultShippingFee: Long,
    val items: List<CartItem>,
    val itemCount: Int,
    val subtotal: Long,
    val shippingFee: Long,
    val total: Long,
    val qualifiesFreeShipping: Boolean,
    val remainingForFreeShipping: Long,
    val progressPercent: Int,
)

data class CartGroupedSummary(
    val groups: List<CartStoreGroup>,
    val itemCount: Int,
    val subtotal: Long,
    val shippingFee: Long,
    val total: Long,
)

data class StoreDraftInput(
    val storeName: String = "",
    val tagline: String = "",
    val location: String = "Muara Bengkal",
    val whatsappNumber: String = "",
    val bankAccountInfo: String = "",
    val freeShippingThreshold: Long = 150_000L,
    val defaultShippingFee: Long = 15_000L,
    val active: Boolean = true,
)

data class StoreMetaInput(
    val storeId: String,
    val storeName: String,
    val ownerId: String,
    val isDefaultStore: Boolean = false,
)

data class CheckoutFormInput(
    val customerName: String = "",
    val phone: String = "",
    val address: String = "",
    val city: String = "",
    val postalCode: String = "",
    val paymentMethod: String = "COD",
    val notes: String = "",
)

data class CreatedOrderSummary(
    val orderId: String,
    val orderNumber: String,
    val storeId: String,
    val storeName: String,
    val subtotal: Long,
    val shippingFee: Long,
    val total: Long,
    val bankAccountInfo: String,
    val whatsappNumber: String,
)

data class CompressedProductImage(
    val dataUrl: String = "",
    val mimeType: String = "image/jpeg",
    val width: Int = 1,
    val height: Int = 1,
    val cacheFilePath: String? = null,
) {
    val hasData: Boolean
        get() = dataUrl.isNotEmpty() || !cacheFilePath.isNullOrBlank()
}

data class ImportableProduct(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val material: String,
    val price: Long,
    val stock: Long,
    val imageUrl: String,
    val photo: CompressedProductImage? = null,
    val variants: List<String>,
    val featured: Boolean,
    val active: Boolean,
)

data class ImportRowError(
    val row: Int,
    val name: String,
    val messages: List<String>,
)

data class JsonImportResult(
    val totalFound: Int,
    val validItems: List<ImportableProduct>,
    val errors: List<ImportRowError>,
    val totalErrorsCount: Int = errors.size,
    val formatError: String? = null,
    val detectedSource: String? = null,
    val extractedImagesCount: Int = 0,
    val strippedImagesCount: Int = 0,
    val skippedLocalImagesCount: Int = 0,
    val mergedDuplicatesCount: Int = 0,
)

data class ProductImportMatch(
    val item: ImportableProduct,
    val targetId: String,
    val action: String, // "create" or "update"
    val existing: Product? = null,
)

data class ImportProgress(
    val saved: Int,
    val total: Int,
    val phase: String, // "products" or "images"
)

data class ImportSummaryResult(
    val productsCount: Int,
    val createdCount: Int,
    val updatedCount: Int,
    val imagesCount: Int,
)

@Keep
@IgnoreExtraProperties
data class VisitorSessionRecord(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val visitorId: String = "",
    val label: String = "",
    val source: String = "app",
    val online: Boolean = false,
    val signedIn: Boolean = false,
    val viewCount: Long = 0L,
    @ServerTimestamp val firstSeenAt: Timestamp? = null,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
) {
    val lastSeenAtMs: Long
        get() = lastSeenAt?.toDate()?.time ?: 0L

    val firstSeenAtMs: Long
        get() = firstSeenAt?.toDate()?.time ?: 0L
}

@Keep
@IgnoreExtraProperties
data class DailyProductViewRecord(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val productId: String = "",
    val productName: String = "",
    val storeName: String = "",
    val category: String = "",
    val imageUrl: String = "",
    val views: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class DailyAnalyticsUiState(
    val selectedDateKey: String = "",
    val todayDateKey: String = "",
    val visitors: List<VisitorSessionRecord> = emptyList(),
    val productViews: List<DailyProductViewRecord> = emptyList(),
    val loading: Boolean = false,
    val error: String = "",
    val lastRefreshedMs: Long = 0L,
)

