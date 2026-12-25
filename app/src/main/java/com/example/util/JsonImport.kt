package com.example.util

import android.util.JsonReader
import android.util.JsonToken
import android.util.MalformedJsonException
import com.example.data.model.CompressedProductImage
import com.example.data.model.ImportRowError
import com.example.data.model.ImportableProduct
import com.example.data.model.JsonImportResult
import com.example.data.model.Product
import com.example.data.model.ProductImportMatch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import kotlin.math.roundToLong

const val MAX_IMPORT_ITEMS = 2000
private const val MAX_DETAILED_ERRORS = 50
private const val STREAM_BUFFER_BYTES = 64 * 1024

private val IMAGE_PRIORITY_KEYS = listOf(
    "photoBase64", "imageBase64", "photoData", "imageData",
    "imageUrl", "photoUrl", "photo", "image", "gambar", "foto",
    "img", "thumb", "thumbnail", "photoPath",
)

private val ROOT_ARRAY_KEYS = setOf("products", "produk", "items", "data")

fun normalizeProductNameKey(name: String): String =
    name.trim().lowercase().replace(Regex("\\s+"), " ")

fun mergeImportableProduct(
    previous: ImportableProduct,
    incoming: ImportableProduct,
): ImportableProduct = previous.copy(
    name = incoming.name.ifEmpty { previous.name },
    category = incoming.category.ifEmpty { previous.category },
    description = incoming.description.ifEmpty { previous.description },
    material = incoming.material.ifEmpty { previous.material },
    price = incoming.price,
    stock = incoming.stock,
    imageUrl = incoming.imageUrl.ifEmpty { previous.imageUrl },
    photo = incoming.photo ?: previous.photo,
    variants = if (incoming.variants.isNotEmpty()) incoming.variants else previous.variants,
    featured = previous.featured || incoming.featured,
    active = incoming.active,
)

fun resolveProductMatches(
    items: List<ImportableProduct>,
    existingProducts: List<Product>,
    storeScope: Pair<String, Boolean>? = null, // (storeId, isDefaultStore)
): Triple<List<ProductImportMatch>, Int, Int> {
    val byId = mutableMapOf<String, Product>()
    val byName = mutableMapOf<String, Product>()

    val scopedPrefix = if (storeScope != null && !storeScope.second && storeScope.first != DEFAULT_STORE_ID) {
        hashStoreScope(storeScope.first)
    } else {
        ""
    }

    for (prod in existingProducts) {
        if (storeScope != null) {
            val prodStoreId = getEffectiveProductStoreId(prod)
            if (prodStoreId != storeScope.first) continue
        }
        byId[prod.id] = prod
        val key = normalizeProductNameKey(prod.name)
        if (key.isNotEmpty() && !byName.containsKey(key)) {
            byName[key] = prod
        }
    }

    var createCount = 0
    var updateCount = 0
    val matches = items.map { item ->
        val namespacedId = if (scopedPrefix.isNotEmpty() && !item.id.startsWith("$scopedPrefix-")) {
            "$scopedPrefix-${item.id}".take(120)
        } else {
            item.id
        }
        val matched = byId[namespacedId] ?: byId[item.id] ?: byName[normalizeProductNameKey(item.name)]
        if (matched != null) {
            updateCount += 1
            ProductImportMatch(item = item, targetId = matched.id, action = "update", existing = matched)
        } else {
            createCount += 1
            ProductImportMatch(item = item, targetId = namespacedId, action = "create")
        }
    }
    return Triple(matches, createCount, updateCount)
}

private class RawRecord {
    val fields = HashMap<String, Any?>(16)
    var rawBase64Candidate: String? = null
    var rawBase64Priority = Int.MAX_VALUE
    var hadLocalImagePath = false
}

private fun readFirstValue(fields: Map<String, Any?>, keys: List<String>): Any? {
    for (key in keys) {
        val v = fields[key]
        if (v != null) return v
    }
    return null
}

private fun parseBoolean(value: Any?, defaultValue: Boolean): Boolean = when (value) {
    is Boolean -> value
    is String -> when (value.trim().lowercase()) {
        "true", "ya", "1" -> true
        "false", "tidak", "0" -> false
        else -> defaultValue
    }
    else -> defaultValue
}

private fun parseInteger(value: Any?): Long? = when (value) {
    is Number -> value.toDouble().takeIf { it.isFinite() }?.roundToLong()
    is String -> {
        val cleaned = value.trim().replace(Regex("[Rp.\\s]", RegexOption.IGNORE_CASE), "").replace(',', '.')
        if (cleaned.isEmpty()) null else cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }?.roundToLong()
    }
    else -> null
}

/**
 * Parses stock robustly so 0, negative (oversold POS), blank, or text like "habis"/"0 pcs"
 * are normalized to 0L and always imported into the catalog instead of being rejected.
 */
private fun parseStock(value: Any?): Long {
    if (value == null) return 0L
    val parsed = when (value) {
        is Number -> value.toDouble().takeIf { it.isFinite() }?.roundToLong()
        is Boolean -> if (value) 1L else 0L
        is String -> {
            val trimmed = value.trim()
            when {
                trimmed.isEmpty() -> 0L
                trimmed.equals("habis", ignoreCase = true) ||
                    trimmed.equals("kosong", ignoreCase = true) ||
                    trimmed == "-" -> 0L
                else -> {
                    val direct = trimmed.replace(',', '.').toDoubleOrNull()
                    if (direct != null && direct.isFinite()) {
                        direct.roundToLong()
                    } else {
                        val numberToken = Regex("-?\\d+(?:[.,]\\d+)?").find(trimmed)?.value
                        numberToken?.replace(',', '.')?.toDoubleOrNull()
                            ?.takeIf { it.isFinite() }?.roundToLong()
                            ?: 0L
                    }
                }
            }
        }
        else -> 0L
    } ?: 0L
    return parsed.coerceIn(0L, FieldLimits.PRODUCT_STOCK_MAX)
}

private fun parseVariants(value: Any?, fallbackUnit: String): List<String> {
    if (value is List<*>) {
        val list = value
            .mapNotNull { it?.toString()?.trim()?.take(FieldLimits.VARIANT_MAX) }
            .filter { it.isNotEmpty() }
        if (list.isNotEmpty()) return list.take(FieldLimits.PRODUCT_VARIANTS_MAX)
    }
    if (value is String) {
        val list = value.split(",")
            .map { it.trim().take(FieldLimits.VARIANT_MAX) }
            .filter { it.isNotEmpty() }
        if (list.isNotEmpty()) return list.take(FieldLimits.PRODUCT_VARIANTS_MAX)
    }
    if (fallbackUnit.isNotEmpty()) return listOf(fallbackUnit.take(FieldLimits.VARIANT_MAX))
    return listOf("Standar")
}

private fun sanitizeImageUrl(raw: Any?): String {
    val trimmed = (raw as? String)?.trim().orEmpty()
    if (trimmed.isEmpty()) return ""
    if (
        trimmed.startsWith("/data/") ||
        trimmed.startsWith("/storage/") ||
        trimmed.startsWith("file://") ||
        trimmed.startsWith("content://") ||
        trimmed.startsWith("data:") ||
        trimmed.length > FieldLimits.PRODUCT_IMAGE_URL_MAX
    ) return ""
    if (
        trimmed.startsWith("http://") ||
        trimmed.startsWith("https://") ||
        trimmed.startsWith("/src/") ||
        trimmed.startsWith("/assets/")
    ) return trimmed
    return ""
}

private fun sanitizeId(rawId: Any?, fallbackName: String, rowIndex: Int): String {
    if (rawId is String) {
        val trimmed = rawId.trim()
        if (trimmed.isNotEmpty() && FieldLimits.idPattern.matches(trimmed) && trimmed.length <= 128) {
            return trimmed
        }
    }
    return "${slugifyProductId(fallbackName)}-$rowIndex"
}

private fun readStringList(reader: JsonReader): List<String> {
    val out = mutableListOf<String>()
    reader.beginArray()
    while (reader.hasNext()) {
        when (reader.peek()) {
            JsonToken.STRING -> if (out.size < FieldLimits.PRODUCT_VARIANTS_MAX) out.add(reader.nextString()) else reader.skipValue()
            JsonToken.NUMBER -> if (out.size < FieldLimits.PRODUCT_VARIANTS_MAX) out.add(reader.nextString()) else reader.skipValue()
            else -> reader.skipValue()
        }
    }
    reader.endArray()
    return out
}

private val KNOWN_SCALAR_KEYS = setOf(
    "name", "nama", "namaProduk", "title", "judul",
    "category", "kategori",
    "description", "deskripsi", "desc",
    "material", "bahan", "origin", "asal",
    "sellPrice", "price", "hargaJual", "harga_jual", "sellingPrice", "harga",
    "stock", "stok", "qty", "jumlah", "quantity", "currentStock", "sisaStok", "sisa_stok", "stokAkhir", "stok_akhir",
    "unit", "satuan",
    "barcode", "kode", "sku", "id",
    "featured", "unggulan", "active", "aktif",
    "costPrice", "minStock",
)

private val VARIANT_KEYS = setOf("variants", "varian", "variant")

/**
 * Reads ONE product object directly from [JsonReader] without retaining unrelated huge fields
 * or raw base64 blobs in the field map.
 */
private fun readOneRecord(reader: JsonReader): RawRecord {
    val record = RawRecord()
    reader.beginObject()
    while (reader.hasNext()) {
        val key = reader.nextName()
        when (reader.peek()) {
            JsonToken.NULL -> reader.nextNull()
            JsonToken.BOOLEAN -> {
                val b = reader.nextBoolean()
                if (key in KNOWN_SCALAR_KEYS) record.fields[key] = b
            }
            JsonToken.NUMBER -> {
                val numStr = reader.nextString()
                if (key in KNOWN_SCALAR_KEYS) {
                    record.fields[key] = numStr.toDoubleOrNull()
                }
            }
            JsonToken.STRING -> {
                val value = reader.nextString()
                val isImageKey = IMAGE_KEY_PATTERN.containsMatchIn(key)
                val priority = IMAGE_PRIORITY_KEYS.indexOf(key).let { if (it >= 0) it else 100 }
                if (isImageKey && value.length > FieldLimits.PRODUCT_IMAGE_URL_MAX) {
                    // Long string on an image key: inspect immediately as base64 candidate without bloating fields map
                    if (isLocalDevicePath(value)) {
                        record.hadLocalImagePath = true
                    } else if (priority < record.rawBase64Priority) {
                        val normalized = normalizeBase64Image(value, key)
                        if (normalized != null) {
                            record.rawBase64Candidate = normalized
                            record.rawBase64Priority = priority
                        }
                    }
                } else if (key in KNOWN_SCALAR_KEYS || key in VARIANT_KEYS || isImageKey) {
                    if (isImageKey) {
                        if (isLocalDevicePath(value)) {
                            record.hadLocalImagePath = true
                        } else if (value.length <= FieldLimits.PRODUCT_IMAGE_URL_MAX) {
                            record.fields[key] = value
                        } else if (priority < record.rawBase64Priority) {
                            val normalized = normalizeBase64Image(value, key)
                            if (normalized != null) {
                                record.rawBase64Candidate = normalized
                                record.rawBase64Priority = priority
                            }
                        }
                    } else {
                        // Guard individual text fields against absurdly large unexpected values
                        record.fields[key] = if (value.length > 2000) value.take(2000) else value
                    }
                }
            }
            JsonToken.BEGIN_ARRAY -> {
                if (key in VARIANT_KEYS) record.fields[key] = readStringList(reader)
                else reader.skipValue()
            }
            else -> reader.skipValue()
        }
    }
    reader.endObject()
    return record
}

private fun normalizeStreamRecord(
    record: RawRecord,
    row: Int,
    seenIds: MutableSet<String>,
    detectedSource: String?,
): Pair<ImportableProduct?, ImportRowError?> {
    val fields = record.fields
    val isPosFormat = detectedSource == "KasirToko" ||
        fields.containsKey("sellPrice") ||
        fields.containsKey("costPrice") ||
        fields.containsKey("minStock") ||
        fields.containsKey("barcode")

    val rawName = readFirstValue(fields, listOf("name", "nama", "namaProduk", "title", "judul"))
    val rawCategory = readFirstValue(fields, listOf("category", "kategori"))
    val rawDescription = readFirstValue(fields, listOf("description", "deskripsi", "desc"))
    val rawMaterial = readFirstValue(fields, listOf("material", "bahan", "origin", "asal"))
    val rawPrice = readFirstValue(fields, listOf("sellPrice", "price", "hargaJual", "harga_jual", "sellingPrice", "harga"))
    val rawStock = readFirstValue(
        fields,
        listOf("stock", "stok", "qty", "jumlah", "quantity", "currentStock", "sisaStok", "sisa_stok", "stokAkhir", "stok_akhir"),
    )
    val rawUnit = readFirstValue(fields, listOf("unit", "satuan"))
    val rawBarcode = readFirstValue(fields, listOf("barcode", "kode", "sku"))
    val rawImageUrl = readFirstValue(fields, listOf("imageUrl", "photoUrl", "image", "gambar", "foto"))
    val rawVariants = readFirstValue(fields, listOf("variants", "varian", "variant"))
    val rawFeatured = readFirstValue(fields, listOf("featured", "unggulan"))
    val rawActive = readFirstValue(fields, listOf("active", "aktif"))
    val rawId = readFirstValue(fields, listOf("id", "sku", "barcode"))

    val name = (rawName as? String)?.trim().orEmpty()
    val unit = (rawUnit as? String)?.trim().orEmpty()
    val barcode = (rawBarcode as? String)?.trim().orEmpty()
    val categoryRaw = (rawCategory as? String)?.trim().orEmpty()
    val category = categoryRaw.ifEmpty { if (isPosFormat) "Umum" else "" }.take(FieldLimits.CATEGORY_MAX)

    var description = (rawDescription as? String)?.trim().orEmpty()
    if (description.isEmpty() && isPosFormat && name.isNotEmpty()) {
        val parts = mutableListOf(name)
        if (barcode.isNotEmpty()) parts.add("kode $barcode")
        if (unit.isNotEmpty()) parts.add("satuan $unit")
        if (category.isNotEmpty()) parts.add("kategori $category")
        description = "Produk ${parts.joinToString(", ")}."
    }
    description = description.take(FieldLimits.PRODUCT_DESC_MAX)

    var material = (rawMaterial as? String)?.trim().orEmpty()
    if (material.isEmpty() && isPosFormat) {
        material = when {
            unit.isNotEmpty() -> "Satuan $unit"
            barcode.isNotEmpty() -> "Kode $barcode"
            category.isNotEmpty() -> category
            else -> ""
        }
    }
    material = material.take(FieldLimits.PRODUCT_MATERIAL_MAX)

    val price = parseInteger(rawPrice)
    val stock = parseStock(rawStock)
    val imageUrl = sanitizeImageUrl(rawImageUrl)
    val variants = if (rawVariants != null || isPosFormat) parseVariants(rawVariants, unit) else emptyList()
    val featured = parseBoolean(rawFeatured, false)
    // Keep 0-stock items visible in the catalog as requested instead of hiding them via active=false
    val active = if (stock <= 0L) true else parseBoolean(rawActive, true)

    val fieldErrors = validateProductDraft(
        name = name,
        category = category,
        description = description,
        material = material,
        price = price,
        stock = stock,
        imageUrl = imageUrl,
        variants = variants,
    )
    if (fieldErrors.isNotEmpty()) {
        return null to ImportRowError(
            row = row,
            name = name.ifEmpty { "Baris $row" },
            messages = fieldErrors.values.toList(),
        )
    }

    var id = sanitizeId(rawId, name, row)
    if (seenIds.contains(id)) {
        var suffix = 2
        while (seenIds.contains("$id-$suffix")) suffix += 1
        id = "$id-$suffix"
    }
    seenIds.add(id)

    return ImportableProduct(
        id = id,
        name = name,
        category = category,
        description = description,
        material = material,
        price = price!!,
        stock = stock,
        imageUrl = imageUrl,
        variants = variants.take(FieldLimits.PRODUCT_VARIANTS_MAX),
        featured = featured,
        active = active,
    ) to null
}

private class CountingInputStream(
    private val delegate: InputStream,
) : InputStream() {
    var bytesRead: Long = 0L
        private set

    override fun read(): Int {
        val b = delegate.read()
        if (b >= 0) bytesRead += 1L
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val n = delegate.read(b, off, len)
        if (n > 0) bytesRead += n.toLong()
        return n
    }

    override fun close() = delegate.close()
}

private fun skipUtf8Bom(input: BufferedInputStream) {
    input.mark(3)
    val b1 = input.read()
    val b2 = input.read()
    val b3 = input.read()
    if (!(b1 == 0xEF && b2 == 0xBB && b3 == 0xBF)) {
        input.reset()
    }
}

/**
 * Memory-safe streaming JSON importer using [JsonReader].
 * Reads one product object at a time directly from [inputStream] and writes compressed
 * photos to [imageCacheDir] so large files with hundreds of embedded photos never cause OOM.
 */
fun parseProductsJsonStream(
    inputStream: InputStream,
    imageCacheDir: File? = null,
    totalBytesEstimate: Long = -1L,
    onProgress: ((Int) -> Unit)? = null,
): JsonImportResult {
    val counting = CountingInputStream(inputStream)
    val buffered = BufferedInputStream(counting, STREAM_BUFFER_BYTES)
    val validItems = mutableListOf<ImportableProduct>()
    val indexByName = mutableMapOf<String, Int>()
    val errors = mutableListOf<ImportRowError>()
    var totalErrorsCount = 0
    val seenIds = mutableSetOf<String>()
    var totalFound = 0
    var detectedSource: String? = null
    var extractedImages = 0
    var strippedImages = 0
    var skippedLocalImages = 0
    var mergedDuplicates = 0
    var lastReportedPct = -1

    fun reportProgress(force: Boolean = false) {
        val pct = if (totalBytesEstimate > 0L) {
            ((counting.bytesRead.toDouble() / totalBytesEstimate.toDouble()) * 98.0).toInt().coerceIn(1, 98)
        } else {
            ((totalFound.coerceAtMost(200) * 90) / 200).coerceIn(5, 90)
        }
        if (force || pct >= lastReportedPct + 2) {
            lastReportedPct = pct
            onProgress?.invoke(pct)
        }
    }

    fun formatErr(msg: String): JsonImportResult {
        if (imageCacheDir != null) clearImportImageCache(imageCacheDir)
        onProgress?.invoke(100)
        return JsonImportResult(
            totalFound = totalFound,
            validItems = emptyList(),
            errors = emptyList(),
            totalErrorsCount = 0,
            formatError = msg,
        )
    }

    fun processArray(reader: JsonReader): String? {
        reader.beginArray()
        while (reader.hasNext()) {
            totalFound += 1
            if (totalFound > MAX_IMPORT_ITEMS) {
                return "Maksimal $MAX_IMPORT_ITEMS produk per sekali import agar proses penyimpanan tetap aman dan cepat."
            }
            if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                reader.skipValue()
                totalErrorsCount += 1
                if (errors.size < MAX_DETAILED_ERRORS) {
                    errors.add(
                        ImportRowError(
                            row = totalFound,
                            name = "Baris $totalFound",
                            messages = listOf("Setiap item produk harus berupa objek JSON { ... }."),
                        ),
                    )
                }
                reportProgress()
                continue
            }

            val rawRecord = readOneRecord(reader)
            val (itemRaw, error) = normalizeStreamRecord(rawRecord, totalFound, seenIds, detectedSource)
            if (itemRaw != null) {
                var photo: CompressedProductImage? = null
                if (itemRaw.imageUrl.isEmpty()) {
                    val rawDataUrl = rawRecord.rawBase64Candidate
                    rawRecord.rawBase64Candidate = null // release raw base64 reference before decoding
                    if (rawDataUrl != null) {
                        val compressed = if (imageCacheDir != null) {
                            compressImageDataUrlToFile(
                                rawDataUrl = rawDataUrl,
                                cacheDir = imageCacheDir,
                                fileKey = "imp_${totalFound}_${itemRaw.id}",
                            )
                        } else {
                            compressImageDataUrl(rawDataUrl)
                        }
                        if (compressed != null) {
                            photo = compressed
                            extractedImages += 1
                        } else {
                            strippedImages += 1
                        }
                    } else if (rawRecord.hadLocalImagePath) {
                        skippedLocalImages += 1
                    }
                } else {
                    rawRecord.rawBase64Candidate = null
                }

                val item = itemRaw.copy(photo = photo)
                val nameKey = normalizeProductNameKey(item.name)
                val prevIdx = indexByName[nameKey]
                if (prevIdx != null) {
                    val prev = validItems[prevIdx]
                    if (prev.photo != null && item.photo != null) {
                        deleteCachedImageFile(prev.photo)
                        if (extractedImages > 0) extractedImages -= 1
                    }
                    validItems[prevIdx] = mergeImportableProduct(prev, item)
                    mergedDuplicates += 1
                } else {
                    indexByName[nameKey] = validItems.size
                    validItems.add(item)
                }
            } else if (error != null) {
                rawRecord.rawBase64Candidate = null
                totalErrorsCount += 1
                if (errors.size < MAX_DETAILED_ERRORS) {
                    errors.add(error)
                }
            }
            reportProgress()
        }
        reader.endArray()
        return null
    }

    return try {
        skipUtf8Bom(buffered)
        JsonReader(InputStreamReader(buffered, Charsets.UTF_8)).use { reader ->
            reader.isLenient = true
            when (reader.peek()) {
                JsonToken.BEGIN_ARRAY -> {
                    val err = processArray(reader)
                    if (err != null) return formatErr(err)
                }
                JsonToken.BEGIN_OBJECT -> {
                    var foundArray = false
                    reader.beginObject()
                    while (reader.hasNext()) {
                        val key = reader.nextName()
                        when {
                            key == "app" && reader.peek() == JsonToken.STRING -> {
                                detectedSource = reader.nextString().trim().takeIf { it.isNotEmpty() }
                            }
                            !foundArray && key in ROOT_ARRAY_KEYS && reader.peek() == JsonToken.BEGIN_ARRAY -> {
                                foundArray = true
                                val err = processArray(reader)
                                if (err != null) return formatErr(err)
                            }
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()
                    if (!foundArray) {
                        return formatErr("Struktur JSON harus berupa array produk [...] atau objek dengan properti \"products\" / \"produk\" / \"items\" / \"data\".")
                    }
                }
                JsonToken.END_DOCUMENT -> {
                    return formatErr("File JSON kosong. Unggah atau tempel data array produk JSON yang valid.")
                }
                else -> {
                    return formatErr("Format JSON tidak valid. File harus diawali dengan \"[\" atau \"{\".")
                }
            }
        }

        if (totalFound == 0) {
            return formatErr("Daftar produk di dalam file JSON kosong (0 item).")
        }

        onProgress?.invoke(100)
        JsonImportResult(
            totalFound = totalFound,
            validItems = validItems,
            errors = errors,
            totalErrorsCount = totalErrorsCount,
            detectedSource = detectedSource,
            extractedImagesCount = extractedImages,
            strippedImagesCount = strippedImages,
            skippedLocalImagesCount = skippedLocalImages,
            mergedDuplicatesCount = mergedDuplicates,
        )
    } catch (_: OutOfMemoryError) {
        formatErr("Ukuran file terlalu besar untuk memori perangkat ini. Coba pisah file JSON menjadi beberapa bagian yang lebih kecil (mis. tanpa foto berukuran besar).")
    } catch (_: MalformedJsonException) {
        formatErr("Format JSON tidak valid. Periksa tanda kutip, koma, dan kurung kurawal pada file Anda.")
    } catch (_: IllegalStateException) {
        formatErr("Format JSON tidak sesuai struktur katalog. Pastikan file berupa array produk atau objek dengan properti \"products\".")
    } catch (_: IOException) {
        formatErr("Gagal membaca file JSON. Pastikan file masih tersedia di perangkat dan tidak rusak.")
    } catch (_: Exception) {
        formatErr("Format JSON tidak valid. Periksa isi file Anda dan coba lagi.")
    }
}

fun parseProductsJsonWithImages(
    rawText: String,
    imageCacheDir: File? = null,
    onProgress: ((Int) -> Unit)? = null,
): JsonImportResult {
    if (rawText.isBlank()) {
        onProgress?.invoke(100)
        return JsonImportResult(
            totalFound = 0,
            validItems = emptyList(),
            errors = emptyList(),
            formatError = "File JSON kosong. Unggah atau tempel data array produk JSON yang valid.",
        )
    }
    val bytes = rawText.toByteArray(Charsets.UTF_8)
    return parseProductsJsonStream(
        inputStream = ByteArrayInputStream(bytes),
        imageCacheDir = imageCacheDir,
        totalBytesEstimate = bytes.size.toLong(),
        onProgress = onProgress,
    )
}

fun generateSampleProductsJson(): String {
    val arr = JSONArray()
    arr.put(
        JSONObject().apply {
            put("id", "teko-keramik-minimalis")
            put("name", "Teko Keramik Minimalis 450ml")
            put("category", PRODUCT_CATEGORIES[1])
            put("material", "Stoneware Bandung")
            put("price", 295000)
            put("stock", 15)
            put("imageUrl", "")
            put("variants", JSONArray(listOf("Putih Tulang", "Abu Arang")))
            put("description", "Teko seduh teh dan kopi buatan tangan berkapasitas 450 ml dengan gagang ergonomis.")
            put("featured", false)
            put("active", true)
        },
    )
    arr.put(
        JSONObject().apply {
            put("id", "diffuser-minyak-atsiri-sereh")
            put("name", "Diffuser Ruangan Sereh & Kayu Putih")
            put("category", PRODUCT_CATEGORIES[3])
            put("material", "Minyak Atsiri Lokal 100ml")
            put("price", 165000)
            put("stock", 20)
            put("imageUrl", "")
            put("variants", JSONArray(listOf("100 ml", "200 ml")))
            put("description", "Pengharum ruangan reed diffuser berbahan minyak atsiri alami dengan aroma segar menenangkan.")
            put("featured", true)
            put("active", true)
        },
    )
    return arr.toString(2)
}

fun exportProductsToJson(products: List<Product>): String {
    val arr = JSONArray()
    products.forEach { p ->
        arr.put(
            JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("category", p.category)
                put("material", p.material)
                put("price", p.price)
                put("stock", p.stock)
                put("imageUrl", p.imageUrl)
                put("variants", JSONArray(p.variants))
                put("description", p.description)
                put("featured", p.featured)
                put("active", p.active)
            },
        )
    }
    return arr.toString(2)
}
