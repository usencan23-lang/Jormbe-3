package com.example.util

import com.example.data.model.CartItem
import com.example.data.model.CheckoutFormInput
import com.example.data.model.Product
import com.example.data.model.SortOption
import java.security.SecureRandom
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

val PRODUCT_CATEGORIES = listOf(
    "Keramik",
    "Kopi & Teh",
    "Tas & Kulit",
    "Aroma",
    "Kayu & Rumah",
)

val PAYMENT_METHODS = listOf("COD", "Transfer Bank")

val ORDER_STATUSES = listOf(
    "Menunggu Konfirmasi",
    "Diproses",
    "Dikirim",
    "Selesai",
    "Dibatalkan",
)

object FieldLimits {
    val idPattern = Regex("^[a-zA-Z0-9_-]+$")
    val orderNumberPattern = Regex("^KRS-[A-Z0-9]{6,10}$")
    val phonePattern = Regex("^[0-9+\\-\\s]{8,20}$")
    val postalCodePattern = Regex("^[0-9]{5}$")
    val storeSlugPattern = Regex("^[a-z0-9-]+$")

    const val PRODUCT_NAME_MIN = 2
    const val PRODUCT_NAME_MAX = 120
    const val PRODUCT_DESC_MIN = 10
    const val PRODUCT_DESC_MAX = 1200
    const val PRODUCT_MATERIAL_MIN = 2
    const val PRODUCT_MATERIAL_MAX = 100
    const val CATEGORY_MIN = 1
    const val CATEGORY_MAX = 60
    const val PRODUCT_PRICE_MIN = 0L
    const val PRODUCT_PRICE_MAX = 100_000_000L
    const val PRODUCT_STOCK_MAX = 100_000L
    const val PRODUCT_IMAGE_URL_MAX = 300
    const val PRODUCT_VARIANTS_MAX = 10
    const val VARIANT_MAX = 60
    const val CUSTOMER_NAME_MIN = 2
    const val CUSTOMER_NAME_MAX = 100
    const val ADDRESS_MIN = 10
    const val ADDRESS_MAX = 400
    const val CITY_MIN = 2
    const val CITY_MAX = 80
    const val NOTES_MAX = 300
    const val TRACKING_NUMBER_MAX = 64
    const val STORE_NAME_MIN = 2
    const val STORE_NAME_MAX = 80
    const val STORE_SLUG_MIN = 2
    const val STORE_SLUG_MAX = 80
    const val STORE_LOCATION_MIN = 2
    const val STORE_LOCATION_MAX = 100
    const val TAGLINE_MIN = 5
    const val TAGLINE_MAX = 160
    const val BANK_ACCOUNT_INFO_MAX = 200
}

private val idLocale = Locale.forLanguageTag("id-ID")
private val secureRandom = SecureRandom()

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getCurrencyInstance(idLocale).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }
    return formatter.format(amount)
}

data class BasicCartSummary(
    val itemCount: Int,
    val subtotal: Long,
    val shippingFee: Long,
    val total: Long,
    val qualifiesFreeShipping: Boolean,
    val remainingForFreeShipping: Long,
    val progressPercent: Int,
)

fun calculateCartSummary(
    items: List<CartItem>,
    freeShippingThreshold: Long = 500_000L,
    defaultShippingFee: Long = 25_000L,
): BasicCartSummary {
    val itemCount = items.sumOf { max(0, it.quantity) }
    val subtotal = items.sumOf { max(0L, it.unitPrice) * max(0, it.quantity).toLong() }
    val qualifiesFreeShipping = subtotal >= freeShippingThreshold && subtotal > 0L
    val shippingFee = when {
        subtotal == 0L -> 0L
        qualifiesFreeShipping -> 0L
        else -> defaultShippingFee
    }
    val remaining = max(0L, freeShippingThreshold - subtotal)
    val progressPercent = if (freeShippingThreshold > 0L) {
        min(100, ((subtotal.toDouble() / freeShippingThreshold.toDouble()) * 100.0).toInt())
    } else {
        100
    }
    return BasicCartSummary(
        itemCount = itemCount,
        subtotal = subtotal,
        shippingFee = shippingFee,
        total = subtotal + shippingFee,
        qualifiesFreeShipping = qualifiesFreeShipping,
        remainingForFreeShipping = remaining,
        progressPercent = progressPercent,
    )
}

fun generateOrderNumber(): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val sb = StringBuilder("KRS-")
    repeat(6) {
        sb.append(alphabet[secureRandom.nextInt(alphabet.length)])
    }
    return sb.toString()
}

fun validateCheckoutForm(input: CheckoutFormInput): Map<String, String> {
    val errors = mutableMapOf<String, String>()
    val name = input.customerName.trim()
    val phone = input.phone.trim()
    val address = input.address.trim()
    val city = input.city.trim()
    val postalCode = input.postalCode.trim()
    val notes = input.notes.trim()

    if (name.length < FieldLimits.CUSTOMER_NAME_MIN || name.length > FieldLimits.CUSTOMER_NAME_MAX) {
        errors["customerName"] = "Nama lengkap wajib diisi (2–100 karakter)."
    }
    if (!FieldLimits.phonePattern.matches(phone)) {
        errors["phone"] = "Masukkan nomor HP atau WhatsApp yang valid (8–20 digit)."
    }
    if (address.length < FieldLimits.ADDRESS_MIN || address.length > FieldLimits.ADDRESS_MAX) {
        errors["address"] = "Alamat lengkap minimal 10 karakter (jalan, nomor rumah, RT/RW)."
    }
    if (city.length < FieldLimits.CITY_MIN || city.length > FieldLimits.CITY_MAX) {
        errors["city"] = "Nama kota atau kabupaten wajib diisi."
    }
    if (!FieldLimits.postalCodePattern.matches(postalCode)) {
        errors["postalCode"] = "Kode pos harus terdiri dari 5 digit angka."
    }
    if (input.paymentMethod !in PAYMENT_METHODS) {
        errors["paymentMethod"] = "Pilih metode pembayaran yang tersedia."
    }
    if (notes.length > FieldLimits.NOTES_MAX) {
        errors["notes"] = "Catatan maksimal 300 karakter."
    }
    return errors
}

fun validateProductDraft(
    name: String,
    category: String,
    description: String,
    material: String,
    price: Long?,
    stock: Long?,
    imageUrl: String,
    variants: List<String>,
): Map<String, String> {
    val errors = mutableMapOf<String, String>()
    val cleanName = name.trim()
    val cleanCategory = category.trim()
    val cleanDescription = description.trim()
    val cleanMaterial = material.trim()
    val cleanImageUrl = imageUrl.trim()
    val cleanVariants = variants.map { it.trim() }.filter { it.isNotEmpty() }

    if (cleanName.length < FieldLimits.PRODUCT_NAME_MIN || cleanName.length > FieldLimits.PRODUCT_NAME_MAX) {
        errors["name"] = "Nama produk wajib 2–120 karakter."
    }
    if (cleanCategory.length < FieldLimits.CATEGORY_MIN || cleanCategory.length > FieldLimits.CATEGORY_MAX) {
        errors["category"] = "Kategori produk wajib diisi (1–60 karakter)."
    }
    if (cleanDescription.length < FieldLimits.PRODUCT_DESC_MIN || cleanDescription.length > FieldLimits.PRODUCT_DESC_MAX) {
        errors["description"] = "Deskripsi produk wajib 10–1200 karakter."
    }
    if (cleanMaterial.length < FieldLimits.PRODUCT_MATERIAL_MIN || cleanMaterial.length > FieldLimits.PRODUCT_MATERIAL_MAX) {
        errors["material"] = "Material wajib 2–100 karakter."
    }
    if (price == null || price < FieldLimits.PRODUCT_PRICE_MIN || price > FieldLimits.PRODUCT_PRICE_MAX) {
        errors["price"] = "Harga harus berupa bilangan bulat antara Rp 0 – Rp 100.000.000."
    }
    if (stock == null || stock < 0L || stock > FieldLimits.PRODUCT_STOCK_MAX) {
        errors["stock"] = "Stok harus berupa angka bulat antara 0 – 100.000."
    }
    if (cleanImageUrl.length > FieldLimits.PRODUCT_IMAGE_URL_MAX) {
        errors["imageUrl"] = "URL gambar terlalu panjang (maksimal 300 karakter)."
    }
    if (
        cleanVariants.isEmpty() ||
        cleanVariants.size > FieldLimits.PRODUCT_VARIANTS_MAX ||
        cleanVariants.any { it.length > FieldLimits.VARIANT_MAX }
    ) {
        errors["variants"] = "Isi 1–10 varian (maksimal 60 karakter per varian)."
    }
    return errors
}

fun filterAndSortProducts(
    products: List<Product>,
    category: String,
    searchQuery: String,
    sortBy: SortOption,
    includeInactive: Boolean = false,
): List<Product> {
    val q = searchQuery.trim().lowercase(idLocale)
    val filtered = products.filter { item ->
        if (!includeInactive && !item.active) return@filter false
        if (category != "Semua" && item.category != category) return@filter false
        if (q.isNotEmpty()) {
            val hay = "${item.name} ${item.category} ${item.material} ${item.description}".lowercase(idLocale)
            return@filter hay.contains(q)
        }
        true
    }
    return when (sortBy) {
        SortOption.PRICE_ASC -> filtered.sortedBy { it.price }
        SortOption.PRICE_DESC -> filtered.sortedByDescending { it.price }
        SortOption.NAME -> filtered.sortedBy { it.name.lowercase(idLocale) }
        SortOption.FEATURED -> filtered.sortedWith(
            compareByDescending<Product> { it.featured }
                .thenByDescending { it.stock > 0L }
                .thenBy { it.name.lowercase(idLocale) },
        )
    }
}

fun slugifyProductId(name: String): String {
    val base = name
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .take(48)
    return base.ifEmpty { "produk" }
}

fun canBuyerCancelOrder(status: String): Boolean = status == "Menunggu Konfirmasi"

fun upsertCartItem(cart: List<CartItem>, incoming: CartItem): List<CartItem> {
    val existingIndex = cart.indexOfFirst {
        it.productId == incoming.productId && it.variant == incoming.variant
    }
    val safeMax = max(1, incoming.maxStock)
    if (existingIndex == -1) {
        val qty = max(1, min(incoming.quantity, safeMax))
        return cart + incoming.copy(quantity = qty)
    }
    return cart.mapIndexed { idx, item ->
        if (idx != existingIndex) item
        else item.copy(
            quantity = min(item.quantity + incoming.quantity, safeMax),
            maxStock = incoming.maxStock,
        )
    }
}

fun updateCartQuantity(
    cart: List<CartItem>,
    productId: String,
    variant: String,
    delta: Int,
): List<CartItem> {
    return cart.mapNotNull { item ->
        if (item.productId != productId || item.variant != variant) item
        else {
            val nextQty = min(item.quantity + delta, max(1, item.maxStock))
            if (nextQty <= 0) null else item.copy(quantity = nextQty)
        }
    }
}
