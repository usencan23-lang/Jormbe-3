package com.example.util

import com.example.data.model.CartGroupedSummary
import com.example.data.model.CartItem
import com.example.data.model.CartStoreGroup
import com.example.data.model.Product
import com.example.data.model.ShopConfigData
import com.example.data.model.StoreDraftInput
import com.example.data.model.StoreRecord
import java.net.URLEncoder
import java.util.Locale

const val DEFAULT_STORE_ID = "joembe-utama"
const val DEFAULT_SELLER_ID = "admin"
const val DEFAULT_STORE_LOCATION = "Muara Bengkal"
const val JOEMBE_WEB_CATALOG_BASE_URL = "https://usencan23-lang.github.io/Jormbe-3"

fun buildStoreCatalogWebUrl(storeIdOrSlug: String): String {
    val clean = storeIdOrSlug.trim().ifEmpty { DEFAULT_STORE_ID }
    val encoded = URLEncoder.encode(clean, "UTF-8").replace("+", "%20")
    return "$JOEMBE_WEB_CATALOG_BASE_URL/toko.html?id=$encoded"
}

fun buildStoreCatalogShareMessage(catalogUrl: String): String =
    "Halo, lihat katalog toko saya di JOEMBE: $catalogUrl Tanpa perlu download aplikasi."

fun normalizeWhatsAppPhone(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    if (digits.length < 8) return ""
    return when {
        digits.startsWith("0") -> "62" + digits.drop(1)
        digits.startsWith("62") -> digits
        else -> "62$digits"
    }
}

fun buildProductInquiryMessage(
    productName: String,
    price: Long,
    storeName: String,
): String {
    val formattedPrice = formatRupiah(price).removePrefix("Rp").trim()
    val safeProduct = productName.trim().ifEmpty { "Produk" }
    val safeStore = storeName.trim().ifEmpty { "JOEMBE" }
    return "Halo, saya mau tanya produk $safeProduct harga Rp$formattedPrice di toko $safeStore. Masih ada stoknya?"
}

fun buildProductInquiryWhatsAppUrl(
    whatsappNumber: String,
    productName: String,
    price: Long,
    storeName: String,
): String? {
    val normalized = normalizeWhatsAppPhone(whatsappNumber)
    if (normalized.isEmpty()) return null
    val message = buildProductInquiryMessage(productName, price, storeName)
    val encoded = URLEncoder.encode(message, "UTF-8").replace("+", "%20")
    return "https://wa.me/$normalized?text=$encoded"
}

fun slugifyStoreName(name: String): String {
    val base = name
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .take(FieldLimits.STORE_SLUG_MAX)
    if (base.length >= FieldLimits.STORE_SLUG_MIN) return base
    return "${base.ifEmpty { "t" }}-toko".take(FieldLimits.STORE_SLUG_MAX)
}

fun hashStoreScope(storeId: String): String {
    val input = storeId.trim()
    var hash = 2166136261L.toInt()
    for (ch in input) {
        hash = hash xor ch.code
        hash *= 16777619
    }
    val unsigned = hash.toUInt()
    return "s${unsigned.toString(36).padStart(7, '0')}"
}

fun buildStoreScopedProductId(
    storeId: String,
    productName: String,
    isDefaultStore: Boolean = false,
): String {
    val cleanSlug = slugifyProductId(productName)
    if (isDefaultStore || storeId == DEFAULT_STORE_ID) return cleanSlug
    return "${hashStoreScope(storeId)}-$cleanSlug".take(120)
}

fun getEffectiveProductStoreId(product: Product): String =
    product.storeId?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_STORE_ID

fun getEffectiveProductSellerId(product: Product): String {
    val owner = product.ownerId?.trim()
    if (!owner.isNullOrEmpty()) return owner
    val store = product.storeId?.trim()
    if (!store.isNullOrEmpty() && store != DEFAULT_STORE_ID) return store
    return DEFAULT_SELLER_ID
}

fun getEffectiveProductStoreName(
    product: Product,
    storesById: Map<String, StoreRecord>,
    defaultStoreName: String,
): String {
    val effectiveId = getEffectiveProductStoreId(product)
    if (effectiveId == DEFAULT_STORE_ID) return defaultStoreName
    storesById[effectiveId]?.storeName?.takeIf { it.isNotBlank() }?.let { return it }
    return product.storeName?.trim()?.takeIf { it.isNotEmpty() } ?: defaultStoreName
}

fun getEffectiveProductWhatsApp(
    product: Product,
    storesById: Map<String, StoreRecord>,
    shopConfig: ShopConfigData,
): String {
    val effectiveId = getEffectiveProductStoreId(product)
    return if (effectiveId == DEFAULT_STORE_ID) {
        shopConfig.whatsappNumber.trim()
    } else {
        storesById[effectiveId]?.whatsappNumber?.trim().orEmpty()
    }
}

fun validateStoreDraft(input: StoreDraftInput): Map<String, String> {
    val errors = mutableMapOf<String, String>()
    val name = input.storeName.trim()
    val tagline = input.tagline.trim()
    val location = input.location.trim()
    val wa = input.whatsappNumber.trim()
    val bank = input.bankAccountInfo.trim()

    if (name.length < FieldLimits.STORE_NAME_MIN || name.length > FieldLimits.STORE_NAME_MAX) {
        errors["storeName"] = "Nama toko wajib 2–80 karakter."
    }
    if (tagline.length < FieldLimits.TAGLINE_MIN || tagline.length > FieldLimits.TAGLINE_MAX) {
        errors["tagline"] = "Deskripsi singkat toko wajib 5–160 karakter."
    }
    if (location.length < FieldLimits.STORE_LOCATION_MIN || location.length > FieldLimits.STORE_LOCATION_MAX) {
        errors["location"] = "Lokasi toko wajib 2–100 karakter."
    }
    if (!FieldLimits.phonePattern.matches(wa)) {
        errors["whatsappNumber"] = "Masukkan nomor WhatsApp yang valid (8–20 digit)."
    }
    if (bank.length > FieldLimits.BANK_ACCOUNT_INFO_MAX) {
        errors["bankAccountInfo"] = "Info rekening maksimal 200 karakter."
    }
    if (input.freeShippingThreshold < 0L || input.freeShippingThreshold > 100_000_000L) {
        errors["freeShippingThreshold"] = "Minimal gratis ongkir harus antara Rp 0 – Rp 100.000.000."
    }
    if (input.defaultShippingFee < 0L || input.defaultShippingFee > 1_000_000L) {
        errors["defaultShippingFee"] = "Ongkos kirim standar harus antara Rp 0 – Rp 1.000.000."
    }
    return errors
}

fun groupCartItemsByStore(
    cart: List<CartItem>,
    storesById: Map<String, StoreRecord>,
    defaultConfig: ShopConfigData,
): CartGroupedSummary {
    val map = LinkedHashMap<String, MutableList<CartItem>>()
    for (raw in cart) {
        val storeId = raw.storeId.trim().ifEmpty { DEFAULT_STORE_ID }
        val sellerId = raw.sellerId.trim().ifEmpty {
            if (storeId == DEFAULT_STORE_ID) DEFAULT_SELLER_ID else storeId
        }
        val storeName = raw.storeName.trim().ifEmpty { defaultConfig.storeName }
        val normalized = raw.copy(storeId = storeId, storeName = storeName, sellerId = sellerId)
        map.getOrPut(storeId) { mutableListOf() }.add(normalized)
    }

    val groups = mutableListOf<CartStoreGroup>()
    var grandCount = 0
    var grandSubtotal = 0L
    var grandShipping = 0L

    for ((storeId, items) in map) {
        val store = storesById[storeId]
        val isDefault = storeId == DEFAULT_STORE_ID
        val storeName = store?.storeName?.takeIf { it.isNotBlank() }
            ?: items.firstOrNull()?.storeName
            ?: defaultConfig.storeName
        val sellerId = if (isDefault) DEFAULT_SELLER_ID
        else store?.ownerId?.takeIf { it.isNotBlank() } ?: items.firstOrNull()?.sellerId ?: storeId
        val freeThreshold = store?.freeShippingThreshold ?: defaultConfig.freeShippingThreshold
        val defaultFee = store?.defaultShippingFee ?: defaultConfig.defaultShippingFee
        val bankInfo = store?.bankAccountInfo ?: defaultConfig.bankAccountInfo
        val wa = store?.whatsappNumber ?: defaultConfig.whatsappNumber

        val summary = calculateCartSummary(items, freeThreshold, defaultFee)
        grandCount += summary.itemCount
        grandSubtotal += summary.subtotal
        grandShipping += summary.shippingFee

        groups.add(
            CartStoreGroup(
                storeId = storeId,
                storeName = storeName,
                sellerId = sellerId,
                bankAccountInfo = bankInfo,
                whatsappNumber = wa,
                freeShippingThreshold = freeThreshold,
                defaultShippingFee = defaultFee,
                items = items,
                itemCount = summary.itemCount,
                subtotal = summary.subtotal,
                shippingFee = summary.shippingFee,
                total = summary.total,
                qualifiesFreeShipping = summary.qualifiesFreeShipping,
                remainingForFreeShipping = summary.remainingForFreeShipping,
                progressPercent = summary.progressPercent,
            ),
        )
    }

    return CartGroupedSummary(
        groups = groups,
        itemCount = grandCount,
        subtotal = grandSubtotal,
        shippingFee = grandShipping,
        total = grandSubtotal + grandShipping,
    )
}
