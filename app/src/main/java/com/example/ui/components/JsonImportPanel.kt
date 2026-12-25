package com.example.ui.components

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.ImportProgress
import com.example.data.model.ImportableProduct
import com.example.data.model.JsonImportResult
import com.example.data.model.Product
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CanvasWarm
import com.example.ui.theme.ErrorBg
import com.example.ui.theme.ErrorBorder
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.InkDark
import com.example.ui.theme.MutedText
import com.example.ui.theme.PinePrimary
import com.example.ui.theme.PineTint
import com.example.ui.theme.PineTintSoft
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SubtleText
import com.example.util.clearImportImageCache
import com.example.util.formatRupiah
import com.example.util.generateSampleProductsJson
import com.example.util.parseProductsJsonStream
import com.example.util.parseProductsJsonWithImages
import com.example.util.resolveProductMatches
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private const val MAX_JSON_FILE_BYTES = 60L * 1024L * 1024L // 60 MB safety ceiling
private const val MAX_MANUAL_PASTE_CHARS = 500_000

private data class PickedFileMeta(val displayName: String, val sizeBytes: Long)

private fun queryPickedFileMeta(context: Context, uri: Uri): PickedFileMeta {
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "produk.json"
    var size = -1L
    try {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                    name = cursor.getString(nameIdx)
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    size = cursor.getLong(sizeIdx)
                }
            }
        }
    } catch (_: Exception) {
        // Fallback to segment name and unknown size
    }
    return PickedFileMeta(displayName = name, sizeBytes = size)
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    return when {
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> "${bytes / 1024L} KB"
        else -> "$bytes B"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JsonImportPanel(
    existingProducts: List<Product>,
    storeScope: Pair<String, Boolean>?,
    saving: Boolean,
    importProgress: ImportProgress?,
    canCommit: Boolean,
    onImport: (List<ImportableProduct>, () -> Unit) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imageCacheDir = remember(context) { File(context.cacheDir, "joembe_import_images") }

    var rawText by remember { mutableStateOf("") }
    var fileLabel by remember { mutableStateOf("") }
    var parsing by remember { mutableStateOf(false) }
    var parsePercent by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<JsonImportResult?>(null) }
    var committing by remember { mutableStateOf(false) }

    DisposableEffect(imageCacheDir) {
        onDispose {
            // Only clear temp files if no active Firestore upload is still reading them
            if (!committing && !saving) {
                clearImportImageCache(imageCacheDir)
            }
        }
    }

    fun emitProgressSafe(pct: Int) {
        scope.launch(Dispatchers.Main.immediate) {
            parsePercent = pct
        }
    }

    fun runParseText(text: String) {
        if (text.length > MAX_MANUAL_PASTE_CHARS) {
            result = JsonImportResult(
                totalFound = 0,
                validItems = emptyList(),
                errors = emptyList(),
                formatError = "Teks terlalu panjang untuk ditempel langsung. Gunakan tombol \"Pilih File JSON\" agar lebih aman dan hemat memori.",
            )
            return
        }
        scope.launch {
            parsing = true
            parsePercent = 5
            result = null
            val parsed = withContext(Dispatchers.IO) {
                clearImportImageCache(imageCacheDir)
                parseProductsJsonWithImages(
                    rawText = text,
                    imageCacheDir = imageCacheDir,
                    onProgress = ::emitProgressSafe,
                )
            }
            result = parsed
            parsePercent = 100
            parsing = false
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            parsing = true
            parsePercent = 2
            result = null
            rawText = "" // Keep Compose TextField empty for picked files so large JSON never freezes UI

            val parsed = try {
                val meta = withContext(Dispatchers.IO) { queryPickedFileMeta(context, uri) }
                val sizeText = formatFileSize(meta.sizeBytes)
                fileLabel = if (sizeText.isNotEmpty()) "${meta.displayName} ($sizeText)" else meta.displayName

                if (meta.sizeBytes > MAX_JSON_FILE_BYTES) {
                    JsonImportResult(
                        totalFound = 0,
                        validItems = emptyList(),
                        errors = emptyList(),
                        formatError = "Ukuran file ($sizeText) terlalu besar (maks. 60 MB). Bagi file JSON menjadi beberapa bagian yang lebih kecil.",
                    )
                } else {
                    withContext(Dispatchers.IO) {
                        clearImportImageCache(imageCacheDir)
                        val stream = context.contentResolver.openInputStream(uri)
                        if (stream == null) {
                            JsonImportResult(
                                totalFound = 0,
                                validItems = emptyList(),
                                errors = emptyList(),
                                formatError = "Tidak dapat membuka file JSON dari perangkat. Coba pilih file ulang.",
                            )
                        } else {
                            stream.use { input ->
                                parseProductsJsonStream(
                                    inputStream = input,
                                    imageCacheDir = imageCacheDir,
                                    totalBytesEstimate = meta.sizeBytes,
                                    onProgress = ::emitProgressSafe,
                                )
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: OutOfMemoryError) {
                withContext(Dispatchers.IO) { clearImportImageCache(imageCacheDir) }
                JsonImportResult(
                    totalFound = 0,
                    validItems = emptyList(),
                    errors = emptyList(),
                    formatError = "Memori perangkat tidak mencukupi untuk membaca file JSON ini. Coba pisah file menjadi beberapa bagian lebih kecil.",
                )
            } catch (_: SecurityException) {
                JsonImportResult(
                    totalFound = 0,
                    validItems = emptyList(),
                    errors = emptyList(),
                    formatError = "Izin akses file ditolak oleh sistem. Pilih ulang file dari penyimpanan lokal.",
                )
            } catch (_: Exception) {
                JsonImportResult(
                    totalFound = 0,
                    validItems = emptyList(),
                    errors = emptyList(),
                    formatError = "Gagal membaca file JSON. Pastikan file tidak rusak dan masih tersimpan di perangkat.",
                )
            }

            result = parsed
            parsePercent = 100
            parsing = false
        }
    }

    val saveTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            try {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(generateSampleProductsJson())
                }
            } catch (_: Exception) {
                // Ignore save cancellations
            }
        }
    }

    val matchPreview = remember(result, existingProducts, storeScope) {
        result?.validItems?.takeIf { it.isNotEmpty() }?.let { valid ->
            resolveProductMatches(valid, existingProducts, storeScope)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = PureWhite,
        border = BorderStroke(1.dp, BorderHairline),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (canCommit) "Import Produk dari JSON" else "Cek File JSON (Mode Pratinjau)",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkDark,
                    )
                    Text(
                        text = "Mendukung format KasirToko, Indonesia, maupun Inggris.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SubtleText,
                    )
                }
                IconButton(
                    onClick = {
                        if (!saving) clearImportImageCache(imageCacheDir)
                        onClose()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Tutup panel JSON",
                        tint = MutedText,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { openDocLauncher.launch(arrayOf("application/json", "text/*")) },
                    enabled = !parsing && !saving,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("json_pick_file_button"),
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pilih File JSON")
                }
                OutlinedButton(
                    onClick = { saveTemplateLauncher.launch("contoh-produk-joembe.json") },
                    enabled = !parsing && !saving,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Unduh Contoh")
                }
                TextButton(
                    onClick = {
                        val sample = generateSampleProductsJson()
                        rawText = sample
                        fileLabel = "contoh-produk.json"
                        runParseText(sample)
                    },
                    enabled = !parsing && !saving,
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Muat Contoh", color = PinePrimary)
                }
            }

            if (fileLabel.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text("File terpilih: $fileLabel", style = MaterialTheme.typography.labelSmall, color = PinePrimary)
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = rawText,
                onValueChange = { next ->
                    rawText = if (next.length > MAX_MANUAL_PASTE_CHARS) next.take(MAX_MANUAL_PASTE_CHARS) else next
                },
                label = { Text("Atau tempel teks JSON singkat di sini") },
                supportingText = {
                    Text("Untuk file besar atau berisi foto, gunakan \"Pilih File JSON\".")
                },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
            )

            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { runParseText(rawText) },
                enabled = rawText.isNotBlank() && !parsing && !saving,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(containerColor = InkDark, contentColor = PureWhite),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("json_validate_button"),
            ) {
                Text("Periksa Isi JSON")
            }

            if (parsing) {
                Spacer(modifier = Modifier.height(12.dp))
                Text("Memproses file JSON secara streaming... ($parsePercent%)", style = MaterialTheme.typography.bodySmall, color = MutedText)
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { parsePercent / 100f },
                    color = PinePrimary,
                    trackColor = PineTint,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(MaterialTheme.shapes.small),
                )
            }

            val parsed = result
            if (parsed != null && !parsing) {
                Spacer(modifier = Modifier.height(12.dp))
                if (parsed.formatError != null) {
                    Surface(
                        color = ErrorBg,
                        border = BorderStroke(1.dp, ErrorBorder),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(18.dp))
                            Text(parsed.formatError, style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                        }
                    }
                } else {
                    Surface(
                        color = CanvasWarm,
                        border = BorderStroke(1.dp, BorderHairline),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Hasil Analisis (${parsed.totalFound} baris${parsed.detectedSource?.let { " · sumber: $it" }.orEmpty()})",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkDark,
                            )
                            Text(
                                text = if (matchPreview != null) {
                                    "${parsed.validItems.size} valid (${matchPreview.second} baru, ${matchPreview.third} diperbarui) · ${parsed.totalErrorsCount} bermasalah"
                                } else {
                                    "${parsed.validItems.size} valid · ${parsed.totalErrorsCount} bermasalah"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedText,
                            )
                            if (parsed.extractedImagesCount > 0) {
                                Text(
                                    text = "${parsed.extractedImagesCount} foto base64 berhasil dikompres dan siap disimpan.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PinePrimary,
                                )
                            }
                            if (parsed.mergedDuplicatesCount > 0) {
                                Text(
                                    text = "${parsed.mergedDuplicatesCount} produk duplikat otomatis digabung berdasarkan nama.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedText,
                                )
                            }
                            if (parsed.skippedLocalImagesCount > 0) {
                                Text(
                                    text = "${parsed.skippedLocalImagesCount} path foto lokal perangkat dilewati (hanya URL https atau base64 yang didukung).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SubtleText,
                                )
                            }
                            if (parsed.strippedImagesCount > 0) {
                                Text(
                                    text = "${parsed.strippedImagesCount} foto gagal dikompres karena ukuran terlalu besar.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ErrorRed,
                                )
                            }
                        }
                    }

                    if (parsed.validItems.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Pratinjau Produk (maks. 6 ditampilkan)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedText,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        parsed.validItems.take(6).forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .background(PineTintSoft, MaterialTheme.shapes.small)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = InkDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val stockLabel = if (item.stock <= 0L) "Stok 0 (masuk katalog)" else "Stok ${item.stock}"
                                    Text(
                                        text = "${item.category} · $stockLabel${if (item.photo?.hasData == true) " · Foto ✓" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SubtleText,
                                    )
                                }
                                Text(
                                    text = formatRupiah(item.price),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PinePrimary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    if (parsed.errors.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Baris dengan Kendala (${parsed.totalErrorsCount})",
                            style = MaterialTheme.typography.labelMedium,
                            color = ErrorRed,
                        )
                        parsed.errors.take(5).forEach { err ->
                            Text(
                                text = "• Baris ${err.row} (${err.name}): ${err.messages.joinToString("; ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }

                    if (importProgress != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val label = if (importProgress.phase == "images") "Menyimpan foto" else "Menyimpan produk"
                        Text(
                            text = "$label... ${importProgress.saved}/${importProgress.total}",
                            style = MaterialTheme.typography.bodySmall,
                            color = PinePrimary,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = {
                                if (importProgress.total > 0) importProgress.saved.toFloat() / importProgress.total.toFloat() else 0f
                            },
                            color = PinePrimary,
                            trackColor = PineTint,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(MaterialTheme.shapes.small),
                        )
                    }

                    if (canCommit && parsed.validItems.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                committing = true
                                val itemsToUpload = parsed.validItems
                                onImport(itemsToUpload) {
                                    committing = false
                                    rawText = ""
                                    fileLabel = ""
                                    result = null
                                }
                            },
                            enabled = !saving,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("json_commit_import_button"),
                        ) {
                            Text(
                                text = if (saving) "Mengimpor..." else "Import ${parsed.validItems.size} Produk ke Toko",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}
