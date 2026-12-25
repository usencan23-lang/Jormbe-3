package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.CartStoreGroup
import com.example.data.model.CheckoutFormInput
import com.example.data.model.CompressedProductImage
import com.example.data.model.CreatedOrderSummary
import com.example.data.model.DailyProductViewRecord
import com.example.data.model.DisplaySettingsData
import com.example.data.model.ImportProgress
import com.example.data.model.ImportSummaryResult
import com.example.data.model.ImportableProduct
import com.example.data.model.OrderItemRecord
import com.example.data.model.OrderRecord
import com.example.data.model.Product
import com.example.data.model.SavedCustomerProfile
import com.example.data.model.ShopConfigData
import com.example.data.model.StoreDraftInput
import com.example.data.model.StoreMetaInput
import com.example.data.model.StoreRecord
import com.example.data.model.VisitorSessionRecord
import com.example.util.DEFAULT_SELLER_ID
import com.example.util.DEFAULT_STORE_ID
import com.example.util.OperationType
import com.example.util.buildStoreScopedProductId
import com.example.util.deleteCachedImageFile
import com.example.util.generateOrderNumber
import com.example.util.handleFirestoreError
import com.example.util.readCompressedImageDataUrl
import com.example.util.resolveProductMatches
import com.example.util.slugifyProductId
import com.example.util.slugifyStoreName
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

fun currentAnalyticsDateKey(nowMs: Long = System.currentTimeMillis()): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("Asia/Makassar")
    return sdf.format(Date(nowMs))
}

fun shiftAnalyticsDateKey(dateKey: String, offsetDays: Int): String {
    return try {
        val tz = TimeZone.getTimeZone("Asia/Makassar")
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
        val cal = Calendar.getInstance(tz).apply {
            time = sdf.parse(dateKey) ?: Date()
            add(Calendar.DAY_OF_YEAR, offsetDays)
        }
        sdf.format(cal.time)
    } catch (_: Exception) {
        currentAnalyticsDateKey()
    }
}

class JoembeRepository(private val firestore: FirebaseFirestore?) {

    constructor(context: Context) : this(
        if (FirebaseApp.getApps(context.applicationContext).isNotEmpty()) {
            val dbId = context.applicationContext.getString(R.string.firestore_database_id).trim()
            if (dbId.isEmpty() || dbId == "(default)") {
                FirebaseFirestore.getInstance()
            } else {
                FirebaseFirestore.getInstance(dbId)
            }
        } else {
            null
        },
    )

    val isFirebaseConfigured: Boolean get() = firestore != null

    private val db: FirebaseFirestore
        get() = firestore
            ?: throw IllegalStateException("Firebase belum dikonfigurasi. Tambahkan app/google-services.json.")

    private val auth = if (firestore != null) Firebase.auth else null

    private fun requireUserId(): String =
        auth?.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: if (firestore == null) {
                throw IllegalStateException("Firebase belum dikonfigurasi. Tambahkan app/google-services.json.")
            } else {
                throw IllegalStateException("Silakan masuk dengan akun Google terlebih dahulu.")
            }

    private fun mapProduct(doc: DocumentSnapshot): Product {
        val data = doc.data ?: return Product(id = doc.id)
        val rawVariants = data["variants"] as? List<*>
        val variants = rawVariants?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
            ?.takeIf { it.isNotEmpty() } ?: listOf("Standar")
        return Product(
            id = doc.id,
            name = (data["name"] as? String).orEmpty(),
            category = (data["category"] as? String).orEmpty(),
            description = (data["description"] as? String).orEmpty(),
            material = (data["material"] as? String).orEmpty(),
            price = (data["price"] as? Number)?.toLong() ?: 0L,
            stock = (data["stock"] as? Number)?.toLong() ?: 0L,
            imageUrl = (data["imageUrl"] as? String).orEmpty(),
            variants = variants,
            featured = (data["featured"] as? Boolean) ?: false,
            active = (data["active"] as? Boolean) ?: true,
            storeId = (data["storeId"] as? String)?.trim()?.takeIf { it.isNotEmpty() },
            storeName = (data["storeName"] as? String)?.trim()?.takeIf { it.isNotEmpty() },
            ownerId = (data["ownerId"] as? String)?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        )
    }

    private fun mapStore(doc: DocumentSnapshot): StoreRecord {
        val data = doc.data ?: return StoreRecord(id = doc.id)
        return StoreRecord(
            id = doc.id,
            ownerId = (data["ownerId"] as? String).orEmpty().ifEmpty { doc.id },
            storeName = (data["storeName"] as? String).orEmpty(),
            slug = (data["slug"] as? String).orEmpty().ifEmpty { doc.id },
            tagline = (data["tagline"] as? String).orEmpty(),
            location = (data["location"] as? String).orEmpty().ifEmpty { "Muara Bengkal" },
            whatsappNumber = (data["whatsappNumber"] as? String).orEmpty(),
            bankAccountInfo = (data["bankAccountInfo"] as? String).orEmpty(),
            freeShippingThreshold = (data["freeShippingThreshold"] as? Number)?.toLong() ?: 0L,
            defaultShippingFee = (data["defaultShippingFee"] as? Number)?.toLong() ?: 0L,
            active = (data["active"] as? Boolean) ?: true,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        )
    }

    private fun mapOrder(doc: DocumentSnapshot): OrderRecord {
        val data = doc.data ?: return OrderRecord(id = doc.id)
        val storeId = (data["storeId"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_STORE_ID
        return OrderRecord(
            id = doc.id,
            orderNumber = (data["orderNumber"] as? String).orEmpty(),
            buyerId = (data["buyerId"] as? String).orEmpty(),
            buyerEmail = (data["buyerEmail"] as? String).orEmpty(),
            storeId = storeId,
            storeName = (data["storeName"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: SeedCatalog.DEFAULT_SHOP_CONFIG.storeName,
            sellerId = (data["sellerId"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_SELLER_ID,
            customerName = (data["customerName"] as? String).orEmpty(),
            phone = (data["phone"] as? String).orEmpty(),
            address = (data["address"] as? String).orEmpty(),
            city = (data["city"] as? String).orEmpty(),
            postalCode = (data["postalCode"] as? String).orEmpty(),
            paymentMethod = if (data["paymentMethod"] == "Transfer Bank") "Transfer Bank" else "COD",
            notes = (data["notes"] as? String).orEmpty(),
            subtotal = (data["subtotal"] as? Number)?.toLong() ?: 0L,
            shippingFee = (data["shippingFee"] as? Number)?.toLong() ?: 0L,
            total = (data["total"] as? Number)?.toLong() ?: 0L,
            itemCount = (data["itemCount"] as? Number)?.toLong() ?: 0L,
            status = (data["status"] as? String).orEmpty().ifEmpty { "Menunggu Konfirmasi" },
            trackingNumber = (data["trackingNumber"] as? String).orEmpty(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        )
    }

    private fun buildSafeProductFields(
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
    ): MutableMap<String, Any> {
        val cleanVariants = variants.map { it.trim().take(60) }.filter { it.isNotEmpty() }.take(10)
        return mutableMapOf(
            "name" to name.trim().take(120),
            "category" to category.trim().take(60),
            "description" to description.trim().take(1200),
            "material" to material.trim().take(100),
            "price" to min(100_000_000L, max(0L, price)),
            "stock" to min(100_000L, max(0L, stock)),
            "imageUrl" to imageUrl.trim().take(300),
            "variants" to if (cleanVariants.isNotEmpty()) cleanVariants else listOf("Standar"),
            "featured" to featured,
            "active" to active,
        )
    }

    // ---- Stores ----
    suspend fun fetchPublicStores(): List<StoreRecord> {
        if (firestore == null) return emptyList()
        return try {
            val snap = db.collection("stores")
                .whereEqualTo("active", true)
                .limit(100)
                .get()
                .await()
            snap.documents.map { mapStore(it) }.sortedBy { it.storeName.lowercase() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchAllStoresForAdmin(): Result<List<StoreRecord>> = try {
        requireUserId()
        val snap = db.collection("stores").limit(200).get().await()
        Result.success(snap.documents.map { mapStore(it) }.sortedByDescending { it.createdAt?.seconds ?: 0L })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "stores")
        Result.failure(e)
    }

    suspend fun fetchStoreByOwner(ownerId: String): StoreRecord? {
        if (firestore == null || ownerId.isBlank()) return null
        return try {
            val snap = db.collection("stores").document(ownerId).get().await()
            if (!snap.exists()) null else mapStore(snap)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "stores/$ownerId")
            null
        }
    }

    suspend fun fetchStoreByIdOrSlug(identifier: String): StoreRecord? {
        if (firestore == null) return null
        val clean = identifier.trim()
        if (clean.isEmpty()) return null
        return try {
            val byId = db.collection("stores").document(clean).get().await()
            if (byId.exists()) return mapStore(byId)
            val slug = clean.lowercase()
            val bySlug = db.collection("stores")
                .whereEqualTo("slug", slug)
                .whereEqualTo("active", true)
                .limit(1)
                .get()
                .await()
            bySlug.documents.firstOrNull()?.let { mapStore(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveStoreProfile(
        ownerId: String,
        draft: StoreDraftInput,
        isNew: Boolean,
    ): Result<StoreRecord> {
        val path = "stores/$ownerId"
        return try {
            val uid = requireUserId()
            check(uid == ownerId) { "Tidak dapat mengubah toko akun lain." }
            val cleanName = draft.storeName.trim().take(80)
            val slug = slugifyStoreName(cleanName)
            val payload = mutableMapOf<String, Any>(
                "storeName" to cleanName,
                "slug" to slug,
                "tagline" to draft.tagline.trim().take(160),
                "location" to draft.location.trim().take(100),
                "whatsappNumber" to draft.whatsappNumber.trim().take(20),
                "bankAccountInfo" to draft.bankAccountInfo.trim().take(200),
                "freeShippingThreshold" to min(100_000_000L, max(0L, draft.freeShippingThreshold)),
                "defaultShippingFee" to min(1_000_000L, max(0L, draft.defaultShippingFee)),
                "active" to if (isNew) true else draft.active,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val ref = db.collection("stores").document(ownerId)
            if (isNew) {
                payload["ownerId"] = ownerId
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            } else {
                ref.update(payload).await()
            }
            Result.success(
                StoreRecord(
                    id = ownerId,
                    ownerId = ownerId,
                    storeName = cleanName,
                    slug = slug,
                    tagline = draft.tagline.trim().take(160),
                    location = draft.location.trim().take(100),
                    whatsappNumber = draft.whatsappNumber.trim().take(20),
                    bankAccountInfo = draft.bankAccountInfo.trim().take(200),
                    freeShippingThreshold = min(100_000_000L, max(0L, draft.freeShippingThreshold)),
                    defaultShippingFee = min(1_000_000L, max(0L, draft.defaultShippingFee)),
                    active = if (isNew) true else draft.active,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStoreActiveByAdmin(store: StoreRecord, active: Boolean): Result<Unit> {
        val path = "stores/${store.id}"
        return try {
            requireUserId()
            db.collection("stores").document(store.id).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    data class StoreDeleteSummary(
        val productsRemoved: Int,
        val imagesRemoved: Int,
        val ordersRemoved: Int,
        val analyticsRemoved: Int,
    )

    private suspend fun deleteDocsInBatches(refs: List<com.google.firebase.firestore.DocumentReference>) {
        refs.distinctBy { it.path }.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }

    private suspend fun collectRefsByField(
        collectionName: String,
        field: String,
        value: String,
    ): List<com.google.firebase.firestore.DocumentSnapshot> {
        val collected = mutableListOf<com.google.firebase.firestore.DocumentSnapshot>()
        var lastDoc: DocumentSnapshot? = null
        while (true) {
            var q = db.collection(collectionName)
                .whereEqualTo(field, value)
                .limit(400)
            if (lastDoc != null) {
                q = q.startAfter(lastDoc)
            }
            val snap = q.get().await()
            if (snap.isEmpty) break
            collected.addAll(snap.documents)
            if (snap.documents.size < 400) break
            lastDoc = snap.documents.last()
        }
        return collected
    }

    private suspend fun collectProductViewRefsForDev(productIds: Collection<String>): List<com.google.firebase.firestore.DocumentReference> {
        val uniqueIds = productIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (uniqueIds.isEmpty()) return emptyList()

        val refs = mutableListOf<com.google.firebase.firestore.DocumentReference>()
        var needsFallback = false
        for (chunk in uniqueIds.chunked(10)) {
            try {
                var lastDoc: DocumentSnapshot? = null
                while (true) {
                    var q = db.collectionGroup("productViews")
                        .whereIn("productId", chunk)
                        .limit(400)
                    if (lastDoc != null) {
                        q = q.startAfter(lastDoc)
                    }
                    val snap = q.get().await()
                    if (snap.isEmpty) break
                    snap.documents.forEach { refs.add(it.reference) }
                    if (snap.documents.size < 400) break
                    lastDoc = snap.documents.last()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                    needsFallback = true
                    break
                }
            } catch (_: Exception) {
                needsFallback = true
                break
            }
        }

        if (needsFallback) {
            val today = currentAnalyticsDateKey()
            uniqueIds.forEach { id ->
                refs.add(db.collection("analyticsDaily").document(today).collection("productViews").document(id))
            }
        }
        return refs.distinctBy { it.path }
    }

    suspend fun deleteStoreAndProductsByDev(store: StoreRecord): Result<StoreDeleteSummary> {
        val path = "stores/${store.id}"
        return try {
            requireUserId()
            // Collect all products owned by or scoped to this store (no 500 cap)
            val prodDocs = (
                collectRefsByField("products", "ownerId", store.id) +
                    collectRefsByField("products", "storeId", store.id)
                ).distinctBy { it.id }
            val productIds = prodDocs.map { it.id }

            // Collect all product images owned by or scoped to this store
            val imgDocs = (
                collectRefsByField("productImages", "ownerId", store.id) +
                    collectRefsByField("productImages", "storeId", store.id)
                ).distinctBy { it.id }
            val imageIds = (productIds + imgDocs.map { it.id }).distinct()

            // Collect all orders belonging to this store + every subcollection item
            val orderDocs = (
                collectRefsByField("orders", "storeId", store.id) +
                    collectRefsByField("orders", "sellerId", store.id)
                ).distinctBy { it.id }
            val orderItemRefs = mutableListOf<com.google.firebase.firestore.DocumentReference>()
            for (orderDoc in orderDocs) {
                var lastItem: DocumentSnapshot? = null
                while (true) {
                    var q = db.collection("orders")
                        .document(orderDoc.id)
                        .collection("items")
                        .limit(400)
                    if (lastItem != null) {
                        q = q.startAfter(lastItem)
                    }
                    val itemsSnap = q.get().await()
                    if (itemsSnap.isEmpty) break
                    itemsSnap.documents.forEach { orderItemRefs.add(it.reference) }
                    if (itemsSnap.documents.size < 400) break
                    lastItem = itemsSnap.documents.last()
                }
            }

            // Collect all daily product view analytics for deleted products
            val analyticsRefs = collectProductViewRefsForDev(productIds)

            val allDeleteRefs = buildList {
                addAll(orderItemRefs)
                orderDocs.forEach { add(it.reference) }
                addAll(analyticsRefs)
                prodDocs.forEach { add(it.reference) }
                imageIds.forEach { add(db.collection("productImages").document(it)) }
                add(db.collection("stores").document(store.id))
            }

            deleteDocsInBatches(allDeleteRefs)

            Result.success(
                StoreDeleteSummary(
                    productsRemoved = productIds.size,
                    imagesRemoved = imageIds.size,
                    ordersRemoved = orderDocs.size,
                    analyticsRemoved = analyticsRefs.size,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Products & Product Images ----
    data class ProductPageResult(
        val products: List<Product>,
        val images: Map<String, String>,
        val lastDocument: DocumentSnapshot?,
        val hasMore: Boolean,
        val emptyDatabase: Boolean = false,
    )

    suspend fun fetchPublicProductsPage(
        pageSize: Long = 20L,
        lastDocument: DocumentSnapshot? = null,
        storeId: String? = null,
        category: String? = null,
    ): Result<ProductPageResult> {
        if (firestore == null) {
            return Result.success(
                ProductPageResult(
                    products = emptyList(),
                    images = emptyMap(),
                    lastDocument = null,
                    hasMore = false,
                    emptyDatabase = true,
                ),
            )
        }
        val hasStoreFilter = !storeId.isNullOrBlank() && storeId != "ALL"
        val hasCategoryFilter = !category.isNullOrBlank() && category != "Semua"

        suspend fun runQuery(includeStore: Boolean, includeCategory: Boolean): com.google.firebase.firestore.QuerySnapshot {
            var q: Query = db.collection("products").whereEqualTo("active", true)
            if (includeStore && hasStoreFilter) {
                q = q.whereEqualTo("storeId", storeId)
            }
            if (includeCategory && hasCategoryFilter) {
                q = q.whereEqualTo("category", category)
            }
            q = q.orderBy("createdAt", Query.Direction.DESCENDING)
            if (lastDocument != null) {
                q = q.startAfter(lastDocument)
            }
            return q.limit(pageSize).get().await()
        }

        return try {
            val usedNoIndexFallback: Boolean
            val snap = try {
                runQuery(includeStore = true, includeCategory = true)
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION && (hasStoreFilter || hasCategoryFilter)) {
                    // Fallback to base (active + createdAt DESC) index if compound filter index isn't deployed yet
                    try {
                        runQuery(includeStore = false, includeCategory = false)
                    } catch (inner: FirebaseFirestoreException) {
                        if (inner.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                            null
                        } else {
                            throw inner
                        }
                    }
                } else if (e.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                    null
                } else {
                    throw e
                }
            }

            val rawProducts: List<Product>
            val lastDocOut: DocumentSnapshot?
            val hasMoreOut: Boolean
            val emptyDb: Boolean

            if (snap != null) {
                usedNoIndexFallback = false
                rawProducts = snap.documents.map { mapProduct(it) }
                lastDocOut = snap.documents.lastOrNull()
                hasMoreOut = snap.documents.size >= pageSize.toInt()
                emptyDb = lastDocument == null && !hasStoreFilter && !hasCategoryFilter && snap.isEmpty
            } else {
                // Zero-index fallback: works on a brand-new Firestore DB before composite indexes are built
                usedNoIndexFallback = true
                val fallbackSnap = db.collection("products")
                    .whereEqualTo("active", true)
                    .limit(200)
                    .get()
                    .await()
                val allActive = fallbackSnap.documents
                    .map { mapProduct(it) }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                rawProducts = allActive.filter { prod ->
                    val storeOk = !hasStoreFilter || (prod.storeId?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_STORE_ID) == storeId
                    val catOk = !hasCategoryFilter || prod.category.equals(category, ignoreCase = true)
                    storeOk && catOk
                }
                lastDocOut = null
                hasMoreOut = false
                emptyDb = !hasStoreFilter && !hasCategoryFilter && fallbackSnap.isEmpty
            }

            val imgMap = fetchPublicProductImagesByIds(rawProducts.map { it.id })
            if (usedNoIndexFallback) {
                Result.success(
                    ProductPageResult(
                        products = rawProducts,
                        images = imgMap,
                        lastDocument = null,
                        hasMore = false,
                        emptyDatabase = emptyDb,
                    ),
                )
            } else {
                Result.success(
                    ProductPageResult(
                        products = rawProducts,
                        images = imgMap,
                        lastDocument = lastDocOut,
                        hasMore = hasMoreOut,
                        emptyDatabase = emptyDb,
                    ),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "products")
            Result.failure(e)
        }
    }

    suspend fun fetchPublicProductImagesByIds(ids: List<String>): Map<String, String> {
        if (firestore == null) return emptyMap()
        val cleanIds = ids.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, String>()
        return try {
            for (chunk in cleanIds.chunked(20)) {
                try {
                    val snap = db.collection("productImages")
                        .whereEqualTo("active", true)
                        .whereIn(FieldPath.documentId(), chunk)
                        .get()
                        .await()
                    result.putAll(extractImageMap(snap.documents))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Fallback to direct document reads if composite/in index isn't ready
                    for (id in chunk) {
                        try {
                            val doc = db.collection("productImages").document(id).get().await()
                            if (doc.exists()) {
                                result.putAll(extractImageMap(listOf(doc)))
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Exception) {
                            // Ignore missing/unreadable single image
                        }
                    }
                }
            }
            result
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            result
        }
    }

    suspend fun fetchPublicProducts(): List<Product>? {
        if (firestore == null) return null
        return try {
            val snap = db.collection("products")
                .whereEqualTo("active", true)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .get()
                .await()
            if (snap.isEmpty) null else snap.documents.map { mapProduct(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun extractImageMap(docs: List<DocumentSnapshot>): Map<String, String> {
        val map = mutableMapOf<String, String>()
        for (doc in docs) {
            val url = doc.getString("dataUrl")
            if (!url.isNullOrEmpty() && url.startsWith("data:image/")) {
                map[doc.id] = url
            }
        }
        return map
    }

    suspend fun fetchPublicProductImages(): Map<String, String> = if (firestore == null) emptyMap() else try {
        val snap = db.collection("productImages").whereEqualTo("active", true).limit(20).get().await()
        extractImageMap(snap.documents)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyMap()
    }

    suspend fun fetchAllProductImagesForAdmin(): Map<String, String> = try {
        requireUserId()
        val snap = db.collection("productImages").limit(500).get().await()
        extractImageMap(snap.documents)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyMap()
    }

    suspend fun fetchProductImagesForSeller(ownerId: String): Map<String, String> = try {
        requireUserId()
        val snap = db.collection("productImages").whereEqualTo("ownerId", ownerId).limit(500).get().await()
        extractImageMap(snap.documents)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyMap()
    }

    suspend fun fetchAllProductsForAdmin(): Result<List<Product>> = try {
        requireUserId()
        val snap = db.collection("products").limit(500).get().await()
        Result.success(snap.documents.map { mapProduct(it) })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "products")
        Result.failure(e)
    }

    suspend fun fetchProductsForSeller(ownerId: String): Result<List<Product>> = try {
        requireUserId()
        val snap = db.collection("products").whereEqualTo("ownerId", ownerId).limit(500).get().await()
        Result.success(snap.documents.map { mapProduct(it) })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "products")
        Result.failure(e)
    }

    // ---- Shop Config ----
    suspend fun fetchShopConfig(): ShopConfigData = if (firestore == null) SeedCatalog.DEFAULT_SHOP_CONFIG else try {
        val snap = db.collection("shopConfig").document("public").get().await()
        if (!snap.exists()) SeedCatalog.DEFAULT_SHOP_CONFIG
        else {
            val d = snap.data ?: return SeedCatalog.DEFAULT_SHOP_CONFIG
            ShopConfigData(
                storeName = (d["storeName"] as? String) ?: SeedCatalog.DEFAULT_SHOP_CONFIG.storeName,
                tagline = (d["tagline"] as? String) ?: SeedCatalog.DEFAULT_SHOP_CONFIG.tagline,
                whatsappNumber = (d["whatsappNumber"] as? String) ?: SeedCatalog.DEFAULT_SHOP_CONFIG.whatsappNumber,
                bankAccountInfo = (d["bankAccountInfo"] as? String) ?: SeedCatalog.DEFAULT_SHOP_CONFIG.bankAccountInfo,
                freeShippingThreshold = (d["freeShippingThreshold"] as? Number)?.toLong() ?: SeedCatalog.DEFAULT_SHOP_CONFIG.freeShippingThreshold,
                defaultShippingFee = (d["defaultShippingFee"] as? Number)?.toLong() ?: SeedCatalog.DEFAULT_SHOP_CONFIG.defaultShippingFee,
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        SeedCatalog.DEFAULT_SHOP_CONFIG
    }

    suspend fun saveShopConfig(config: ShopConfigData): Result<Unit> = try {
        requireUserId()
        db.collection("shopConfig").document("public").set(
            mapOf(
                "storeName" to config.storeName.trim().take(80),
                "tagline" to config.tagline.trim().take(160),
                "whatsappNumber" to config.whatsappNumber.trim().take(20),
                "bankAccountInfo" to config.bankAccountInfo.trim().take(200),
                "freeShippingThreshold" to max(0L, config.freeShippingThreshold),
                "defaultShippingFee" to max(0L, config.defaultShippingFee),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "shopConfig/public")
        Result.failure(e)
    }

    // ---- Dev Display Settings (/appSettings/display) ----
    suspend fun fetchDisplaySettings(): DisplaySettingsData = if (firestore == null) SeedCatalog.DEFAULT_DISPLAY_SETTINGS else try {
        val snap = db.collection("appSettings").document("display").get().await()
        if (!snap.exists()) SeedCatalog.DEFAULT_DISPLAY_SETTINGS
        else {
            val d = snap.data ?: return SeedCatalog.DEFAULT_DISPLAY_SETTINGS
            val def = SeedCatalog.DEFAULT_DISPLAY_SETTINGS
            val preset = (d["themePreset"] as? String).orEmpty()
            val allowedPresets = setOf("pinus", "samudra", "terakota", "plum", "batu")
            val cols = (d["gridColumnsPhone"] as? Number)?.toInt() ?: def.gridColumnsPhone
            DisplaySettingsData(
                headlineText = (d["headlineText"] as? String)?.takeIf { it.isNotBlank() } ?: def.headlineText,
                subheadlineText = (d["subheadlineText"] as? String) ?: def.subheadlineText,
                announcementText = (d["announcementText"] as? String) ?: def.announcementText,
                themePreset = if (preset in allowedPresets) preset else def.themePreset,
                headlineRgbAnimation = (d["headlineRgbAnimation"] as? Boolean) ?: def.headlineRgbAnimation,
                showStoreChips = (d["showStoreChips"] as? Boolean) ?: def.showStoreChips,
                showStoryBanner = (d["showStoryBanner"] as? Boolean) ?: def.showStoryBanner,
                storyTitle = (d["storyTitle"] as? String) ?: def.storyTitle,
                showFooter = (d["showFooter"] as? Boolean) ?: def.showFooter,
                gridColumnsPhone = if (cols == 1 || cols == 2) cols else def.gridColumnsPhone,
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        SeedCatalog.DEFAULT_DISPLAY_SETTINGS
    }

    suspend fun saveDisplaySettings(settings: DisplaySettingsData): Result<DisplaySettingsData> = try {
        requireUserId()
        val allowedPresets = setOf("pinus", "samudra", "terakota", "plum", "batu")
        val clean = DisplaySettingsData(
            headlineText = settings.headlineText.trim().take(80).ifEmpty { SeedCatalog.HEADLINE_TEXT },
            subheadlineText = settings.subheadlineText.trim().take(160),
            announcementText = settings.announcementText.trim().take(180),
            themePreset = if (settings.themePreset in allowedPresets) settings.themePreset else "pinus",
            headlineRgbAnimation = settings.headlineRgbAnimation,
            showStoreChips = settings.showStoreChips,
            showStoryBanner = settings.showStoryBanner,
            storyTitle = settings.storyTitle.trim().take(120),
            showFooter = settings.showFooter,
            gridColumnsPhone = if (settings.gridColumnsPhone == 1) 1 else 2,
        )
        db.collection("appSettings").document("display").set(
            mapOf(
                "headlineText" to clean.headlineText,
                "subheadlineText" to clean.subheadlineText,
                "announcementText" to clean.announcementText,
                "themePreset" to clean.themePreset,
                "headlineRgbAnimation" to clean.headlineRgbAnimation,
                "showStoreChips" to clean.showStoreChips,
                "showStoryBanner" to clean.showStoryBanner,
                "storyTitle" to clean.storyTitle,
                "showFooter" to clean.showFooter,
                "gridColumnsPhone" to clean.gridColumnsPhone,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Result.success(clean)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "appSettings/display")
        Result.failure(e)
    }

    suspend fun seedInitialCatalogToFirestore(existingIds: Set<String>): Result<Int> = try {
        requireUserId()
        val batch = db.batch()
        var count = 0
        for (item in SeedCatalog.SEED_PRODUCTS) {
            val ref = db.collection("products").document(item.id)
            val fields = buildSafeProductFields(
                name = item.name,
                category = item.category,
                description = item.description,
                material = item.material,
                price = item.price,
                stock = item.stock,
                imageUrl = item.imageUrl,
                variants = item.variants,
                featured = item.featured,
                active = item.active,
            )
            fields["updatedAt"] = FieldValue.serverTimestamp()
            if (existingIds.contains(item.id)) {
                batch.update(ref, fields)
            } else {
                fields["storeId"] = DEFAULT_STORE_ID
                fields["storeName"] = SeedCatalog.DEFAULT_SHOP_CONFIG.storeName
                fields["ownerId"] = DEFAULT_SELLER_ID
                fields["createdAt"] = FieldValue.serverTimestamp()
                batch.set(ref, fields)
            }
            count += 1
        }
        batch.set(
            db.collection("shopConfig").document("public"),
            mapOf(
                "storeName" to SeedCatalog.DEFAULT_SHOP_CONFIG.storeName,
                "tagline" to SeedCatalog.DEFAULT_SHOP_CONFIG.tagline,
                "whatsappNumber" to SeedCatalog.DEFAULT_SHOP_CONFIG.whatsappNumber,
                "bankAccountInfo" to SeedCatalog.DEFAULT_SHOP_CONFIG.bankAccountInfo,
                "freeShippingThreshold" to SeedCatalog.DEFAULT_SHOP_CONFIG.freeShippingThreshold,
                "defaultShippingFee" to SeedCatalog.DEFAULT_SHOP_CONFIG.defaultShippingFee,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.commit().await()
        Result.success(count)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "products")
        Result.failure(e)
    }

    suspend fun saveProductToFirestore(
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
        hasStoredImage: Boolean,
        storeMeta: StoreMetaInput?,
        photo: CompressedProductImage? = null,
        removeStoredPhoto: Boolean = false,
    ): Result<String> {
        val suffix = Random.nextInt(1000, 9999).toString(36)
        val id = existingId ?: if (storeMeta != null) {
            "${buildStoreScopedProductId(storeMeta.storeId, name, storeMeta.isDefaultStore)}-$suffix"
        } else {
            "${slugifyProductId(name)}-$suffix"
        }
        val path = "products/$id"
        return try {
            requireUserId()
            val ref = db.collection("products").document(id)
            val imgRef = db.collection("productImages").document(id)
            val resolvedPhotoDataUrl = photo?.let { readCompressedImageDataUrl(it) }
            val fields = buildSafeProductFields(
                name, category, description, material, price, stock, imageUrl, variants, featured, active,
            )
            fields["updatedAt"] = FieldValue.serverTimestamp()
            val batch = db.batch()
            if (existingId != null) {
                if (storeMeta?.storeName?.isNotBlank() == true) {
                    fields["storeName"] = storeMeta.storeName.trim().take(80)
                }
                batch.update(ref, fields)
                when {
                    resolvedPhotoDataUrl != null && photo != null -> {
                        if (hasStoredImage) {
                            batch.update(
                                imgRef,
                                mapOf(
                                    "dataUrl" to resolvedPhotoDataUrl,
                                    "mimeType" to photo.mimeType,
                                    "width" to photo.width.coerceIn(1, 1200),
                                    "height" to photo.height.coerceIn(1, 1200),
                                    "active" to active,
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                ),
                            )
                        } else {
                            val imgPayload = mutableMapOf<String, Any>(
                                "productId" to id,
                                "dataUrl" to resolvedPhotoDataUrl,
                                "mimeType" to photo.mimeType,
                                "width" to photo.width.coerceIn(1, 1200),
                                "height" to photo.height.coerceIn(1, 1200),
                                "active" to active,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                            if (storeMeta != null) {
                                imgPayload["storeId"] = storeMeta.storeId
                                imgPayload["ownerId"] = storeMeta.ownerId
                            }
                            batch.set(imgRef, imgPayload)
                        }
                    }
                    removeStoredPhoto && hasStoredImage -> {
                        batch.delete(imgRef)
                    }
                    hasStoredImage -> {
                        batch.update(
                            imgRef,
                            mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp()),
                        )
                    }
                }
            } else {
                fields["createdAt"] = FieldValue.serverTimestamp()
                if (storeMeta != null) {
                    fields["storeId"] = storeMeta.storeId
                    fields["storeName"] = storeMeta.storeName.trim().take(80)
                    fields["ownerId"] = storeMeta.ownerId
                }
                batch.set(ref, fields)
                if (resolvedPhotoDataUrl != null && photo != null) {
                    val imgPayload = mutableMapOf<String, Any>(
                        "productId" to id,
                        "dataUrl" to resolvedPhotoDataUrl,
                        "mimeType" to photo.mimeType,
                        "width" to photo.width.coerceIn(1, 1200),
                        "height" to photo.height.coerceIn(1, 1200),
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (storeMeta != null) {
                        imgPayload["storeId"] = storeMeta.storeId
                        imgPayload["ownerId"] = storeMeta.ownerId
                    }
                    batch.set(imgRef, imgPayload)
                }
            }
            batch.commit().await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId != null) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProductFromFirestore(productId: String, isDev: Boolean = false): Result<Unit> = try {
        requireUserId()
        val prodRef = db.collection("products").document(productId)
        val imgRef = db.collection("productImages").document(productId)
        val imgExists = try {
            imgRef.get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }

        val refsToDelete = buildList {
            add(prodRef)
            if (imgExists || isDev) {
                add(imgRef)
            }
            if (isDev) {
                addAll(collectProductViewRefsForDev(listOf(productId)))
            }
        }
        deleteDocsInBatches(refsToDelete)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "products/$productId")
        Result.failure(e)
    }

    suspend fun importProductsToFirestore(
        items: List<ImportableProduct>,
        existingProducts: List<Product>,
        storeMeta: StoreMetaInput?,
        onProgress: (ImportProgress) -> Unit,
    ): Result<ImportSummaryResult> {
        var currentPath = "products"
        return try {
            requireUserId()
            val scope = storeMeta?.let { it.storeId to it.isDefaultStore }
            val (matches, createCount, updateCount) = resolveProductMatches(items, existingProducts, scope)

            val total = matches.size
            var saved = 0
            onProgress(ImportProgress(0, total, "products"))
            for (chunk in matches.chunked(150)) {
                val batch = db.batch()
                for (match in chunk) {
                    val ref = db.collection("products").document(match.targetId)
                    if (match.action == "update" && match.existing != null) {
                        val prev = match.existing
                        val fields = buildSafeProductFields(
                            name = match.item.name.ifEmpty { prev.name },
                            category = match.item.category.ifEmpty { prev.category },
                            description = match.item.description.ifEmpty { prev.description },
                            material = match.item.material.ifEmpty { prev.material },
                            price = match.item.price,
                            stock = match.item.stock,
                            imageUrl = match.item.imageUrl.ifEmpty { prev.imageUrl },
                            variants = if (match.item.variants.isNotEmpty()) match.item.variants else prev.variants,
                            featured = prev.featured || match.item.featured,
                            active = match.item.active,
                        )
                        fields["updatedAt"] = FieldValue.serverTimestamp()
                        if (storeMeta?.storeName?.isNotBlank() == true) {
                            fields["storeName"] = storeMeta.storeName.trim().take(80)
                        }
                        batch.update(ref, fields)
                    } else {
                        val fields = buildSafeProductFields(
                            name = match.item.name,
                            category = match.item.category,
                            description = match.item.description,
                            material = match.item.material,
                            price = match.item.price,
                            stock = match.item.stock,
                            imageUrl = match.item.imageUrl,
                            variants = match.item.variants,
                            featured = match.item.featured,
                            active = match.item.active,
                        )
                        fields["createdAt"] = FieldValue.serverTimestamp()
                        fields["updatedAt"] = FieldValue.serverTimestamp()
                        if (storeMeta != null) {
                            fields["storeId"] = storeMeta.storeId
                            fields["storeName"] = storeMeta.storeName.trim().take(80)
                            fields["ownerId"] = storeMeta.ownerId
                        }
                        batch.set(ref, fields)
                    }
                    saved += 1
                }
                batch.commit().await()
                onProgress(ImportProgress(saved, total, "products"))
            }

            currentPath = "productImages"
            val withPhotos = matches.filter { it.item.photo?.hasData == true }
            var savedImages = 0
            if (withPhotos.isNotEmpty()) {
                onProgress(ImportProgress(0, withPhotos.size, "images"))
                // Smaller batch of 8 keeps peak RAM and Firestore write batch size comfortably low on budget phones
                for (chunk in withPhotos.chunked(8)) {
                    val batch = db.batch()
                    var chunkCount = 0
                    for (match in chunk) {
                        val photo = match.item.photo ?: continue
                        val dataUrl = withContext(Dispatchers.IO) {
                            readCompressedImageDataUrl(photo)
                        } ?: continue
                        val imgPayload = mutableMapOf<String, Any>(
                            "productId" to match.targetId,
                            "dataUrl" to dataUrl,
                            "mimeType" to photo.mimeType,
                            "width" to photo.width.coerceIn(1, 1200),
                            "height" to photo.height.coerceIn(1, 1200),
                            "active" to match.item.active,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                        if (storeMeta != null) {
                            imgPayload["storeId"] = storeMeta.storeId
                            imgPayload["ownerId"] = storeMeta.ownerId
                        }
                        batch.set(db.collection("productImages").document(match.targetId), imgPayload)
                        chunkCount += 1
                    }
                    if (chunkCount > 0) {
                        batch.commit().await()
                        savedImages += chunkCount
                    }
                    onProgress(ImportProgress(savedImages, withPhotos.size, "images"))
                }
            }

            Result.success(ImportSummaryResult(saved, createCount, updateCount, savedImages))
        } catch (e: CancellationException) {
            throw e
        } catch (e: OutOfMemoryError) {
            Result.failure(Exception("Memori perangkat tidak mencukupi saat mengunggah data. Coba bagi file JSON menjadi beberapa bagian."))
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        } finally {
            withContext(Dispatchers.IO) {
                items.forEach { deleteCachedImageFile(it.photo) }
            }
        }
    }

    // ---- Orders ----
    suspend fun createOrdersPerStoreInFirestore(
        buyerId: String,
        buyerEmail: String,
        form: CheckoutFormInput,
        storeGroups: List<CartStoreGroup>,
    ): Result<List<CreatedOrderSummary>> = try {
        val uid = requireUserId()
        check(uid == buyerId) { "Akun pembeli tidak sesuai." }
        val batch = db.batch()
        val created = mutableListOf<CreatedOrderSummary>()
        val nowMs = System.currentTimeMillis()

        storeGroups.forEachIndexed { groupIdx, group ->
            val orderId = "ord-$nowMs-$groupIdx-${Random.nextInt(1000, 9999)}"
            val orderNumber = generateOrderNumber()
            val orderRef = db.collection("orders").document(orderId)
            val subtotal = group.subtotal
            val shippingFee = group.shippingFee
            val total = subtotal + shippingFee

            batch.set(
                orderRef,
                mapOf(
                    "orderNumber" to orderNumber,
                    "buyerId" to buyerId,
                    "buyerEmail" to buyerEmail,
                    "storeId" to group.storeId,
                    "storeName" to group.storeName.trim().take(80),
                    "sellerId" to group.sellerId,
                    "customerName" to form.customerName.trim().take(100),
                    "phone" to form.phone.trim().take(20),
                    "address" to form.address.trim().take(400),
                    "city" to form.city.trim().take(80),
                    "postalCode" to form.postalCode.trim().take(5),
                    "paymentMethod" to form.paymentMethod,
                    "notes" to form.notes.trim().take(300),
                    "subtotal" to subtotal,
                    "shippingFee" to shippingFee,
                    "total" to total,
                    "itemCount" to max(1, group.itemCount),
                    "status" to "Menunggu Konfirmasi",
                    "trackingNumber" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            group.items.forEachIndexed { index, item ->
                val itemRef = orderRef.collection("items").document("item-${index + 1}")
                val qty = item.quantity.coerceIn(1, 99)
                batch.set(
                    itemRef,
                    mapOf(
                        "orderId" to orderId,
                        "productId" to item.productId,
                        "productName" to item.productName.trim().take(120),
                        "variant" to item.variant.trim().take(60),
                        "unitPrice" to item.unitPrice,
                        "quantity" to qty,
                        "lineTotal" to item.unitPrice * qty.toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            created.add(
                CreatedOrderSummary(
                    orderId = orderId,
                    orderNumber = orderNumber,
                    storeId = group.storeId,
                    storeName = group.storeName,
                    subtotal = subtotal,
                    shippingFee = shippingFee,
                    total = total,
                    bankAccountInfo = group.bankAccountInfo,
                    whatsappNumber = group.whatsappNumber,
                ),
            )
        }

        val profileRef = db.collection("users").document(buyerId).collection("private").document("profile")
        batch.set(
            profileRef,
            mapOf(
                "fullName" to form.customerName.trim().take(100),
                "phone" to form.phone.trim().take(20),
                "address" to form.address.trim().take(400),
                "city" to form.city.trim().take(80),
                "postalCode" to form.postalCode.trim().take(5),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )

        batch.commit().await()
        Result.success(created)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "orders")
        Result.failure(e)
    }

    suspend fun fetchBuyerOrders(buyerId: String): Result<List<OrderRecord>> = try {
        requireUserId()
        val snap = db.collection("orders")
            .whereEqualTo("buyerId", buyerId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .get()
            .await()
        Result.success(snap.documents.map { mapOrder(it) })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Fallback without composite index ordering if Firestore index isn't created yet
        try {
            val snap = db.collection("orders")
                .whereEqualTo("buyerId", buyerId)
                .limit(50)
                .get()
                .await()
            Result.success(snap.documents.map { mapOrder(it) }.sortedByDescending { it.createdAtMs })
        } catch (fallbackErr: CancellationException) {
            throw fallbackErr
        } catch (fallbackErr: Exception) {
            handleFirestoreError(fallbackErr, OperationType.LIST, "orders")
            Result.failure(fallbackErr)
        }
    }

    suspend fun fetchSellerOrders(sellerId: String): Result<List<OrderRecord>> = try {
        requireUserId()
        val snap = db.collection("orders")
            .whereEqualTo("sellerId", sellerId)
            .limit(100)
            .get()
            .await()
        Result.success(snap.documents.map { mapOrder(it) }.sortedByDescending { it.createdAtMs })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "orders")
        Result.failure(e)
    }

    suspend fun fetchAllOrdersForAdmin(): Result<List<OrderRecord>> = try {
        requireUserId()
        val snap = db.collection("orders")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .get()
            .await()
        Result.success(snap.documents.map { mapOrder(it) })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "orders")
        Result.failure(e)
    }

    suspend fun fetchOrderItems(orderId: String): Result<List<OrderItemRecord>> = try {
        requireUserId()
        val snap = db.collection("orders").document(orderId).collection("items").limit(50).get().await()
        val items = snap.documents.map { doc ->
            val d = doc.data ?: emptyMap()
            OrderItemRecord(
                id = doc.id,
                orderId = (d["orderId"] as? String) ?: orderId,
                productId = (d["productId"] as? String).orEmpty(),
                productName = (d["productName"] as? String).orEmpty(),
                variant = (d["variant"] as? String).orEmpty(),
                unitPrice = (d["unitPrice"] as? Number)?.toLong() ?: 0L,
                quantity = (d["quantity"] as? Number)?.toLong() ?: 1L,
                lineTotal = (d["lineTotal"] as? Number)?.toLong() ?: 0L,
            )
        }
        Result.success(items)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "orders/$orderId/items")
        Result.failure(e)
    }

    suspend fun updateOrderStatusBySeller(
        orderId: String,
        status: String,
        trackingNumber: String,
    ): Result<Unit> = try {
        requireUserId()
        db.collection("orders").document(orderId).update(
            mapOf(
                "status" to status,
                "trackingNumber" to trackingNumber.trim().take(64),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "orders/$orderId")
        Result.failure(e)
    }

    suspend fun cancelOrderByBuyer(orderId: String): Result<Unit> = try {
        requireUserId()
        db.collection("orders").document(orderId).update(
            mapOf(
                "status" to "Dibatalkan",
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "orders/$orderId")
        Result.failure(e)
    }

    suspend fun fetchSavedCustomerProfile(userId: String): SavedCustomerProfile? {
        if (firestore == null || userId.isBlank()) return null
        return try {
            val snap = db.collection("users").document(userId).collection("private").document("profile").get().await()
            if (!snap.exists()) null
            else {
                val d = snap.data ?: return null
                SavedCustomerProfile(
                    fullName = (d["fullName"] as? String).orEmpty(),
                    phone = (d["phone"] as? String).orEmpty(),
                    address = (d["address"] as? String).orEmpty(),
                    city = (d["city"] as? String).orEmpty(),
                    postalCode = (d["postalCode"] as? String).orEmpty(),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    // ---- Daily Visitor Presence & Product View Analytics ----
    suspend fun upsertVisitorPresence(
        visitorId: String,
        label: String,
        signedIn: Boolean,
        online: Boolean,
        incrementView: Boolean = false,
        dateKey: String = currentAnalyticsDateKey(),
    ) {
        if (firestore == null) return
        val cleanId = visitorId.trim()
        if (!cleanId.matches(Regex("^[a-zA-Z0-9_\\-]{6,64}$"))) return
        if (!dateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) return
        val safeLabel = label.trim().ifEmpty { "Pengunjung" }.take(60)
        val docRef = db.collection("analyticsDaily")
            .document(dateKey)
            .collection("visitors")
            .document(cleanId)

        val updatePayload = buildMap<String, Any> {
            put("label", safeLabel)
            put("source", "app")
            put("online", online)
            put("signedIn", signedIn)
            if (incrementView) {
                put("viewCount", FieldValue.increment(1L))
            }
            put("lastSeenAt", FieldValue.serverTimestamp())
        }

        try {
            docRef.update(updatePayload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                try {
                    docRef.set(
                        mapOf(
                            "dateKey" to dateKey,
                            "visitorId" to cleanId,
                            "label" to safeLabel,
                            "source" to "app",
                            "online" to online,
                            "signedIn" to signedIn,
                            "viewCount" to if (incrementView) 1L else 0L,
                            "firstSeenAt" to FieldValue.serverTimestamp(),
                            "lastSeenAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Best-effort analytics write; never disrupt browsing
                }
            }
        } catch (_: Exception) {
            // Best-effort analytics write; never disrupt browsing
        }
    }

    suspend fun recordProductView(
        product: Product,
        storeName: String,
        visitorId: String,
        visitorLabel: String,
        signedIn: Boolean,
        dateKey: String = currentAnalyticsDateKey(),
    ) {
        if (firestore == null) return
        val productId = product.id.trim()
        if (!productId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) return
        if (!dateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) return

        val safeName = product.name.trim().ifEmpty { "Produk" }.take(120)
        val safeStore = storeName.trim().take(80)
        val safeCategory = product.category.trim().take(60)
        val safeImageUrl = product.imageUrl.trim().let {
            if (it.startsWith("https://") && it.length <= 300) it else ""
        }

        val docRef = db.collection("analyticsDaily")
            .document(dateKey)
            .collection("productViews")
            .document(productId)

        try {
            docRef.update(
                mapOf(
                    "productName" to safeName,
                    "storeName" to safeStore,
                    "category" to safeCategory,
                    "imageUrl" to safeImageUrl,
                    "views" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                try {
                    docRef.set(
                        mapOf(
                            "dateKey" to dateKey,
                            "productId" to productId,
                            "productName" to safeName,
                            "storeName" to safeStore,
                            "category" to safeCategory,
                            "imageUrl" to safeImageUrl,
                            "views" to 1L,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Best-effort analytics write
                }
            }
        } catch (_: Exception) {
            // Best-effort analytics write
        }

        upsertVisitorPresence(
            visitorId = visitorId,
            label = visitorLabel,
            signedIn = signedIn,
            online = true,
            incrementView = true,
            dateKey = dateKey,
        )
    }

    suspend fun fetchDailyVisitors(dateKey: String): Result<List<VisitorSessionRecord>> = try {
        requireUserId()
        val snap = db.collection("analyticsDaily")
            .document(dateKey)
            .collection("visitors")
            .orderBy("lastSeenAt", Query.Direction.DESCENDING)
            .limit(200)
            .get()
            .await()
        val list = snap.documents.map { doc ->
            val d = doc.data ?: emptyMap()
            VisitorSessionRecord(
                id = doc.id,
                dateKey = (d["dateKey"] as? String) ?: dateKey,
                visitorId = (d["visitorId"] as? String) ?: doc.id,
                label = (d["label"] as? String).orEmpty().ifEmpty { "Pengunjung" },
                source = (d["source"] as? String).orEmpty().ifEmpty { "app" },
                online = (d["online"] as? Boolean) ?: false,
                signedIn = (d["signedIn"] as? Boolean) ?: false,
                viewCount = (d["viewCount"] as? Number)?.toLong() ?: 0L,
                firstSeenAt = doc.getTimestamp("firstSeenAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                lastSeenAt = doc.getTimestamp("lastSeenAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            )
        }
        Result.success(list)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "analyticsDaily/$dateKey/visitors")
        Result.failure(e)
    }

    suspend fun fetchDailyProductViews(dateKey: String): Result<List<DailyProductViewRecord>> = try {
        requireUserId()
        val snap = db.collection("analyticsDaily")
            .document(dateKey)
            .collection("productViews")
            .orderBy("views", Query.Direction.DESCENDING)
            .limit(100)
            .get()
            .await()
        val list = snap.documents.map { doc ->
            val d = doc.data ?: emptyMap()
            DailyProductViewRecord(
                id = doc.id,
                dateKey = (d["dateKey"] as? String) ?: dateKey,
                productId = (d["productId"] as? String) ?: doc.id,
                productName = (d["productName"] as? String).orEmpty().ifEmpty { "Produk" },
                storeName = (d["storeName"] as? String).orEmpty(),
                category = (d["category"] as? String).orEmpty(),
                imageUrl = (d["imageUrl"] as? String).orEmpty(),
                views = (d["views"] as? Number)?.toLong() ?: 0L,
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            )
        }
        Result.success(list)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "analyticsDaily/$dateKey/productViews")
        Result.failure(e)
    }
}
