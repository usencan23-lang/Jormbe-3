package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import com.example.data.model.CompressedProductImage
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

val IMAGE_KEY_PATTERN = Regex("(photo|image|img|gambar|foto|thumb|base64|pic)", RegexOption.IGNORE_CASE)
const val MAX_STORED_IMAGE_BYTES = 200 * 1024 // Target strictly below 200 KB
const val MAX_STORED_IMAGE_CHARS = 275_000 // Strictly below Firestore rule max 280,000 chars
private const val MAX_RAW_BASE64_CHARS = 8_000_000 // Guard against decoding gigantic corrupt payloads (~6 MB raw)
private const val DATA_URL_JPEG_PREFIX = "data:image/jpeg;base64,"

private fun stripWhitespaceIfNeeded(input: String): String {
    var hasWs = false
    for (i in input.indices) {
        if (input[i].isWhitespace()) {
            hasWs = true
            break
        }
    }
    if (!hasWs) return input
    val sb = StringBuilder(input.length)
    for (i in input.indices) {
        val ch = input[i]
        if (!ch.isWhitespace()) sb.append(ch)
    }
    return sb.toString()
}

fun normalizeBase64Image(raw: String, keyName: String = ""): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed.length > MAX_RAW_BASE64_CHARS) return null
    if (
        trimmed.startsWith("/data/") ||
        trimmed.startsWith("/storage/") ||
        trimmed.startsWith("file://") ||
        trimmed.startsWith("content://") ||
        trimmed.startsWith("http://") ||
        trimmed.startsWith("https://") ||
        trimmed.startsWith("/src/") ||
        trimmed.startsWith("/assets/")
    ) {
        return null
    }
    // Fast non-regex data URL parsing to avoid catastrophic backtracking/RAM spikes on huge base64 strings
    if (trimmed.startsWith("data:image/", ignoreCase = true)) {
        val commaIdx = trimmed.indexOf(',')
        if (commaIdx in 12..40) {
            val header = trimmed.substring(5, commaIdx).lowercase()
            if (header.endsWith(";base64")) {
                val rawMime = header.removeSuffix(";base64")
                val mime = when (rawMime) {
                    "image/jpg", "image/jpeg" -> "image/jpeg"
                    "image/png" -> "image/png"
                    "image/webp" -> "image/webp"
                    "image/gif" -> "image/gif"
                    else -> return null
                }
                val body = stripWhitespaceIfNeeded(trimmed.substring(commaIdx + 1))
                if (body.length < 32) return null
                return "data:$mime;base64,$body"
            }
        }
        return null
    }
    if (IMAGE_KEY_PATTERN.containsMatchIn(keyName)) {
        val compact = stripWhitespaceIfNeeded(trimmed)
        if (compact.length < 64) return null
        return when {
            compact.startsWith("/9j/") -> "data:image/jpeg;base64,$compact"
            compact.startsWith("iVBORw0KGgo") -> "data:image/png;base64,$compact"
            compact.startsWith("UklGR") -> "data:image/webp;base64,$compact"
            compact.startsWith("R0lGOD") -> "data:image/gif;base64,$compact"
            else -> null
        }
    }
    return null
}

fun isLocalDevicePath(raw: String): Boolean {
    val trimmed = raw.trim()
    return trimmed.startsWith("/data/") ||
        trimmed.startsWith("/storage/") ||
        trimmed.startsWith("file://") ||
        trimmed.startsWith("content://")
}

private fun calculateInSampleSize(width: Int, height: Int, reqMaxDim: Int): Int {
    var inSampleSize = 1
    val longest = max(width, height)
    while (longest / inSampleSize > reqMaxDim * 2) {
        inSampleSize *= 2
    }
    return inSampleSize
}

private val decodedBitmapCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
    minOf(24 * 1024 * 1024, (Runtime.getRuntime().maxMemory() / 8L).toInt()).coerceAtLeast(4 * 1024 * 1024),
) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
}

private fun cacheKeyForDataUrl(dataUrl: String, maxDimension: Int): String =
    "${dataUrl.length}:${dataUrl.hashCode()}:$maxDimension"

fun getCachedDataUrlBitmap(dataUrl: String, maxDimension: Int = 420): Bitmap? {
    if (dataUrl.isEmpty() || dataUrl.length > MAX_RAW_BASE64_CHARS) return null
    return decodedBitmapCache.get(cacheKeyForDataUrl(dataUrl, maxDimension))
}

fun decodeDataUrlToBitmapCached(dataUrl: String, maxDimension: Int = 420): Bitmap? {
    if (dataUrl.isEmpty() || dataUrl.length > MAX_RAW_BASE64_CHARS) return null
    val key = cacheKeyForDataUrl(dataUrl, maxDimension)
    decodedBitmapCache.get(key)?.let { if (!it.isRecycled) return it }
    val decoded = decodeDataUrlToBitmap(dataUrl, maxDimension) ?: return null
    decodedBitmapCache.put(key, decoded)
    return decoded
}

fun decodeDataUrlToBitmap(dataUrl: String, maxDimension: Int = 512): Bitmap? {
    if (dataUrl.length > MAX_RAW_BASE64_CHARS) return null
    val comma = dataUrl.indexOf(',')
    if (comma < 0) return null
    return try {
        val bytes = Base64.decode(dataUrl.substring(comma + 1), Base64.DEFAULT)
        // Pass 1: inspect bounds without allocating pixel memory
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        // Pass 2: downsample directly to safe memory size using RGB_565 (50% less RAM than ARGB_8888)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: Exception) {
        null
    }
}

private fun fitDimensions(naturalW: Int, naturalH: Int, maxDim: Int): Pair<Int, Int> {
    val safeW = max(1, naturalW)
    val safeH = max(1, naturalH)
    val longest = max(safeW, safeH)
    if (longest <= maxDim) return safeW to safeH
    val scale = maxDim.toFloat() / longest.toFloat()
    return max(1, (safeW * scale).roundToInt()) to max(1, (safeH * scale).roundToInt())
}

private data class EncodedJpeg(val bytes: ByteArray, val width: Int, val height: Int)

private fun compressDataUrlToJpegBytes(
    rawDataUrl: String,
    maxDimension: Int,
    maxChars: Int,
): EncodedJpeg? {
    val source = decodeDataUrlToBitmap(rawDataUrl, maxDimension) ?: return null
    val maxRawBytes = minOf(MAX_STORED_IMAGE_BYTES - 1, ((maxChars - DATA_URL_JPEG_PREFIX.length) * 3) / 4)
    val attempts = listOf(
        maxDimension to 80,
        maxDimension to 75,
        maxDimension to 70,
        640 to 70,
        480 to 62,
        360 to 52,
        280 to 46,
        200 to 40,
    )
    try {
        for ((maxDim, quality) in attempts) {
            var scaled: Bitmap? = null
            var canvasBitmap: Bitmap? = null
            try {
                val (w, h) = fitDimensions(source.width, source.height, maxDim)
                canvasBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
                val canvas = Canvas(canvasBitmap)
                canvas.drawColor(Color.WHITE)
                scaled = if (source.width == w && source.height == h) source
                else Bitmap.createScaledBitmap(source, w, h, true)
                canvas.drawBitmap(scaled, 0f, 0f, null)

                val out = ByteArrayOutputStream()
                canvasBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val bytes = out.toByteArray()
                if (bytes.size <= maxRawBytes) {
                    return EncodedJpeg(bytes = bytes, width = w, height = h)
                }
            } catch (_: OutOfMemoryError) {
                return null
            } finally {
                if (scaled != null && scaled !== source) scaled.recycle()
                canvasBitmap?.recycle()
            }
        }
    } finally {
        source.recycle()
    }
    return null
}

fun compressImageDataUrl(
    rawDataUrl: String,
    maxDimension: Int = 420,
    maxChars: Int = MAX_STORED_IMAGE_CHARS,
): CompressedProductImage? {
    val encoded = compressDataUrlToJpegBytes(rawDataUrl, maxDimension, maxChars) ?: return null
    return try {
        val base64 = Base64.encodeToString(encoded.bytes, Base64.NO_WRAP)
        val dataUrl = "$DATA_URL_JPEG_PREFIX$base64"
        if (dataUrl.length > maxChars) null
        else CompressedProductImage(
            dataUrl = dataUrl,
            mimeType = "image/jpeg",
            width = encoded.width,
            height = encoded.height,
        )
    } catch (_: OutOfMemoryError) {
        null
    }
}

fun compressImageDataUrlToFile(
    rawDataUrl: String,
    cacheDir: File,
    fileKey: String,
    maxDimension: Int = 420,
    maxChars: Int = MAX_STORED_IMAGE_CHARS,
): CompressedProductImage? {
    val encoded = compressDataUrlToJpegBytes(rawDataUrl, maxDimension, maxChars) ?: return null
    return try {
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val safeName = fileKey.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80).ifEmpty { "img" }
        val file = File(cacheDir, "$safeName.jpg")
        file.outputStream().use { it.write(encoded.bytes) }
        CompressedProductImage(
            dataUrl = "",
            mimeType = "image/jpeg",
            width = encoded.width,
            height = encoded.height,
            cacheFilePath = file.absolutePath,
        )
    } catch (_: Exception) {
        null
    }
}

fun readCompressedImageDataUrl(photo: CompressedProductImage): String? {
    if (photo.dataUrl.isNotEmpty()) return photo.dataUrl
    val path = photo.cacheFilePath?.takeIf { it.isNotBlank() } ?: return null
    return try {
        val file = File(path)
        if (!file.exists() || file.length() == 0L) return null
        val bytes = file.readBytes()
        val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        val dataUrl = "data:${photo.mimeType};base64,$base64"
        if (dataUrl.length in 32..280_000) dataUrl else null
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: Exception) {
        null
    }
}

fun deleteCachedImageFile(photo: CompressedProductImage?) {
    val path = photo?.cacheFilePath ?: return
    try {
        File(path).delete()
    } catch (_: Exception) {
        // Ignore cleanup failures
    }
}

fun clearImportImageCache(cacheDir: File) {
    try {
        if (cacheDir.exists()) {
            cacheDir.listFiles()?.forEach { it.delete() }
        }
    } catch (_: Exception) {
        // Ignore cleanup failures
    }
}

private fun readExifRotationDegrees(context: Context, uri: Uri): Float {
    return try {
        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } catch (_: Exception) {
        0f
    }
}

/**
 * Memory-safe two-pass decode + EXIF auto-rotation + JPEG compression for camera or Photo Picker URIs.
 * Resizes images larger than [maxDimension] (never upscales smaller images), compresses JPEG at 70–80%
 * quality targeting strictly under 200 KB, and keeps base64 below Firestore's 280,000-character limit.
 */
fun compressImageUri(
    context: Context,
    uri: Uri,
    maxDimension: Int = 800,
    maxChars: Int = MAX_STORED_IMAGE_CHARS,
    maxBytes: Int = MAX_STORED_IMAGE_BYTES,
): CompressedProductImage? {
    val resolver = context.contentResolver
    var source: Bitmap? = null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val rotation = readExifRotationDegrees(context, uri)
        source = if (rotation != 0f) {
            val matrix = Matrix().apply { postRotate(rotation) }
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated !== decoded) decoded.recycle()
            rotated
        } else {
            decoded
        }

        val maxRawBytes = minOf(maxBytes - 1, ((maxChars - DATA_URL_JPEG_PREFIX.length) * 3) / 4)
        val attempts = listOf(
            maxDimension to 80,
            maxDimension to 75,
            maxDimension to 70,
            680 to 70,
            560 to 65,
            440 to 60,
            360 to 52,
            280 to 46,
        )
        for ((maxDim, quality) in attempts) {
            var scaled: Bitmap? = null
            var canvasBitmap: Bitmap? = null
            try {
                val (w, h) = fitDimensions(source.width, source.height, maxDim)
                canvasBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
                val canvas = Canvas(canvasBitmap)
                canvas.drawColor(Color.WHITE)
                scaled = if (source.width == w && source.height == h) source
                else Bitmap.createScaledBitmap(source, w, h, true)
                canvas.drawBitmap(scaled, 0f, 0f, null)

                val out = ByteArrayOutputStream()
                canvasBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val bytes = out.toByteArray()
                if (bytes.size <= maxRawBytes) {
                    val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    val dataUrl = "$DATA_URL_JPEG_PREFIX$base64"
                    if (dataUrl.length in 32..maxChars) {
                        return CompressedProductImage(
                            dataUrl = dataUrl,
                            mimeType = "image/jpeg",
                            width = w,
                            height = h,
                        )
                    }
                }
            } finally {
                if (scaled != null && scaled !== source) scaled.recycle()
                canvasBitmap?.recycle()
            }
        }
        null
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: Exception) {
        null
    } finally {
        source?.recycle()
    }
}
