package com.example.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.model.CompressedProductImage
import com.example.data.model.Product
import com.example.data.model.ShopConfigData
import com.example.data.model.StoreDraftInput
import com.example.data.model.StoreRecord
import com.example.ui.components.ProductVisual
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CanvasWarm
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.InkDark
import com.example.ui.theme.MutedText
import com.example.ui.theme.PinePrimary
import com.example.ui.theme.PineTintSoft
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SubtleText
import com.example.util.DEFAULT_STORE_LOCATION
import com.example.util.PRODUCT_CATEGORIES
import com.example.util.compressImageUri
import com.example.util.validateProductDraft
import com.example.util.validateStoreDraft
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun StoreProfileForm(
    title: String,
    subtitle: String,
    initial: StoreRecord?,
    saving: Boolean,
    submitLabel: String,
    onSubmit: (StoreDraftInput) -> Unit,
) {
    var storeName by remember(initial?.id) { mutableStateOf(initial?.storeName.orEmpty()) }
    var tagline by remember(initial?.id) { mutableStateOf(initial?.tagline.orEmpty()) }
    var location by remember(initial?.id) { mutableStateOf(initial?.location ?: DEFAULT_STORE_LOCATION) }
    var wa by remember(initial?.id) { mutableStateOf(initial?.whatsappNumber.orEmpty()) }
    var bank by remember(initial?.id) { mutableStateOf(initial?.bankAccountInfo.orEmpty()) }
    var freeThreshold by remember(initial?.id) { mutableStateOf((initial?.freeShippingThreshold ?: 150_000L).toString()) }
    var shippingFee by remember(initial?.id) { mutableStateOf((initial?.defaultShippingFee ?: 15_000L).toString()) }
    var active by remember(initial?.id) { mutableStateOf(initial?.active ?: true) }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = PureWhite,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = InkDark)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MutedText)

            OutlinedTextField(
                value = storeName,
                onValueChange = { storeName = it },
                label = { Text("Nama Toko") },
                isError = errors.containsKey("storeName"),
                supportingText = errors["storeName"]?.let { err -> { Text(err) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = tagline,
                onValueChange = { tagline = it },
                label = { Text("Deskripsi Singkat Toko") },
                isError = errors.containsKey("tagline"),
                supportingText = errors["tagline"]?.let { err -> { Text(err) } },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("Lokasi / Desa / Kecamatan") },
                isError = errors.containsKey("location"),
                supportingText = errors["location"]?.let { err -> { Text(err) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = wa,
                onValueChange = { wa = it },
                label = { Text("Nomor WhatsApp Toko") },
                isError = errors.containsKey("whatsappNumber"),
                supportingText = errors["whatsappNumber"]?.let { err -> { Text(err) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = bank,
                onValueChange = { bank = it },
                label = { Text("Info Rekening Transfer (opsional)") },
                isError = errors.containsKey("bankAccountInfo"),
                supportingText = errors["bankAccountInfo"]?.let { err -> { Text(err) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = freeThreshold,
                    onValueChange = { freeThreshold = it.filter(Char::isDigit) },
                    label = { Text("Gratis Ongkir (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = shippingFee,
                    onValueChange = { shippingFee = it.filter(Char::isDigit) },
                    label = { Text("Ongkir Standar (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            if (initial != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Tampilkan toko di katalog publik", style = MaterialTheme.typography.bodyMedium, color = InkDark)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    val draft = StoreDraftInput(
                        storeName = storeName,
                        tagline = tagline,
                        location = location,
                        whatsappNumber = wa,
                        bankAccountInfo = bank,
                        freeShippingThreshold = freeThreshold.toLongOrNull() ?: 0L,
                        defaultShippingFee = shippingFee.toLongOrNull() ?: 0L,
                        active = active,
                    )
                    val validation = validateStoreDraft(draft)
                    errors = validation
                    if (validation.isEmpty()) onSubmit(draft)
                },
                enabled = !saving,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_store_profile_button"),
            ) {
                Text(if (saving) "Menyimpan..." else submitLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun AdminShopConfigForm(
    initial: ShopConfigData,
    saving: Boolean,
    onSubmit: (ShopConfigData) -> Unit,
) {
    var storeName by remember(initial) { mutableStateOf(initial.storeName) }
    var tagline by remember(initial) { mutableStateOf(initial.tagline) }
    var wa by remember(initial) { mutableStateOf(initial.whatsappNumber) }
    var bank by remember(initial) { mutableStateOf(initial.bankAccountInfo) }
    var freeThreshold by remember(initial) { mutableStateOf(initial.freeShippingThreshold.toString()) }
    var shippingFee by remember(initial) { mutableStateOf(initial.defaultShippingFee.toString()) }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = PureWhite,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Pengaturan Toko Utama JOEMBE", style = MaterialTheme.typography.titleLarge, color = InkDark)
            OutlinedTextField(value = storeName, onValueChange = { storeName = it }, label = { Text("Nama Toko") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Tagline") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = wa, onValueChange = { wa = it }, label = { Text("WhatsApp") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = bank, onValueChange = { bank = it }, label = { Text("Info Rekening Bank") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = freeThreshold,
                    onValueChange = { freeThreshold = it.filter(Char::isDigit) },
                    label = { Text("Gratis Ongkir (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = shippingFee,
                    onValueChange = { shippingFee = it.filter(Char::isDigit) },
                    label = { Text("Ongkir Standar (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Button(
                onClick = {
                    onSubmit(
                        ShopConfigData(
                            storeName = storeName.trim(),
                            tagline = tagline.trim(),
                            whatsappNumber = wa.trim(),
                            bankAccountInfo = bank.trim(),
                            freeShippingThreshold = freeThreshold.toLongOrNull() ?: 0L,
                            defaultShippingFee = shippingFee.toLongOrNull() ?: 0L,
                        ),
                    )
                },
                enabled = !saving,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Text(if (saving) "Menyimpan..." else "Simpan Pengaturan")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductEditorForm(
    initial: Product?,
    existingStoredImageUrl: String? = null,
    saving: Boolean,
    onCancel: () -> Unit,
    onSave: (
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
        photo: CompressedProductImage?,
        removeStoredPhoto: Boolean,
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: PRODUCT_CATEGORIES.first()) }
    var material by remember(initial?.id) { mutableStateOf(initial?.material.orEmpty()) }
    var description by remember(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var priceText by remember(initial?.id) { mutableStateOf((initial?.price ?: 0L).toString()) }
    var stockText by remember(initial?.id) { mutableStateOf((initial?.stock ?: 10L).toString()) }
    var imageUrl by remember(initial?.id) { mutableStateOf(initial?.imageUrl.orEmpty()) }
    var variantsText by remember(initial?.id) {
        mutableStateOf(initial?.variants?.joinToString(", ") ?: "Standar")
    }
    var featured by remember(initial?.id) { mutableStateOf(initial?.featured ?: false) }
    var active by remember(initial?.id) { mutableStateOf(initial?.active ?: true) }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    var capturedPhoto by remember(initial?.id) { mutableStateOf<CompressedProductImage?>(null) }
    var removeStoredPhoto by remember(initial?.id) { mutableStateOf(false) }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var processingPhoto by remember { mutableStateOf(false) }
    var photoMessage by remember(initial?.id) { mutableStateOf("") }
    var photoIsError by remember(initial?.id) { mutableStateOf(false) }

    fun deleteTempCameraFile(path: String?) {
        if (path.isNullOrBlank()) return
        scope.launch(Dispatchers.IO) {
            try {
                File(path).delete()
            } catch (_: Exception) {
                // Ignore temp cleanup failure
            }
        }
    }

    fun processSelectedUri(uri: Uri, tempFilePathToDelete: String? = null) {
        scope.launch {
            processingPhoto = true
            photoMessage = ""
            photoIsError = false
            val compressed = withContext(Dispatchers.IO) {
                try {
                    compressImageUri(context, uri)
                } finally {
                    if (!tempFilePathToDelete.isNullOrBlank()) {
                        try {
                            File(tempFilePathToDelete).delete()
                        } catch (_: Exception) {
                            // Ignore temp cleanup failure
                        }
                    }
                }
            }
            processingPhoto = false
            if (compressed != null) {
                capturedPhoto = compressed
                imageUrl = ""
                removeStoredPhoto = false
                val approxKb = ((compressed.dataUrl.substringAfter(',', "").length * 3L) / 4L / 1024L).coerceAtLeast(1L)
                photoMessage = "Foto siap disimpan (${compressed.width}×${compressed.height}px · ${approxKb} KB)."
                photoIsError = false
            } else {
                photoMessage = "Gagal memproses foto. Coba ambil ulang atau pilih gambar lain."
                photoIsError = true
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uriStr = pendingCameraUriString
        val filePath = pendingCameraFilePath
        pendingCameraUriString = null
        pendingCameraFilePath = null
        if (success && !uriStr.isNullOrBlank()) {
            processSelectedUri(Uri.parse(uriStr), tempFilePathToDelete = filePath)
        } else {
            deleteTempCameraFile(filePath)
        }
    }

    fun launchCamera() {
        try {
            val dir = File(context.cacheDir, "product_camera").apply { mkdirs() }
            val tempFile = File(dir, "prod_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile,
            )
            pendingCameraFilePath = tempFile.absolutePath
            pendingCameraUriString = uri.toString()
            photoMessage = ""
            photoIsError = false
            takePictureLauncher.launch(uri)
        } catch (_: ActivityNotFoundException) {
            deleteTempCameraFile(pendingCameraFilePath)
            pendingCameraFilePath = null
            pendingCameraUriString = null
            photoMessage = "Aplikasi kamera tidak tersedia di perangkat ini."
            photoIsError = true
        } catch (_: Exception) {
            deleteTempCameraFile(pendingCameraFilePath)
            pendingCameraFilePath = null
            pendingCameraUriString = null
            photoMessage = "Tidak dapat membuka kamera. Anda bisa memilih foto dari galeri."
            photoIsError = true
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            launchCamera()
        } else {
            photoMessage = "Izin kamera ditolak. Anda masih bisa memilih foto dari galeri atau mengisi URL foto."
            photoIsError = true
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            processSelectedUri(uri)
        }
    }

    val previewImageUrl = when {
        capturedPhoto != null -> capturedPhoto!!.dataUrl
        !removeStoredPhoto && !existingStoredImageUrl.isNullOrBlank() -> existingStoredImageUrl
        else -> imageUrl
    }
    val hasAnyPhoto = previewImageUrl.isNotBlank()

    Surface(
        shape = MaterialTheme.shapes.small,
        color = PureWhite,
        border = BorderStroke(1.dp, PinePrimary.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (initial != null) "Edit Produk" else "Tambah Produk Baru",
                style = MaterialTheme.typography.titleMedium,
                color = InkDark,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama Produk") },
                isError = errors.containsKey("name"),
                supportingText = errors["name"]?.let { err -> { Text(err) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Kategori", style = MaterialTheme.typography.labelMedium, color = SubtleText)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PRODUCT_CATEGORIES.forEach { cat ->
                    val sel = cat == category
                    Surface(
                        onClick = { category = cat },
                        shape = MaterialTheme.shapes.small,
                        color = if (sel) PineTintSoft else PureWhite,
                        border = BorderStroke(1.dp, if (sel) PinePrimary else BorderHairline),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text(cat, style = MaterialTheme.typography.labelMedium, color = if (sel) PinePrimary else MutedText)
                        }
                    }
                }
            }
            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { Text("Atau tulis kategori sendiri") },
                isError = errors.containsKey("category"),
                supportingText = errors["category"]?.let { err -> { Text(err) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = material,
                onValueChange = { material = it },
                label = { Text("Bahan / Satuan / Asal") },
                isError = errors.containsKey("material"),
                supportingText = errors["material"]?.let { err -> { Text(err) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter(Char::isDigit) },
                    label = { Text("Harga (Rp)") },
                    isError = errors.containsKey("price"),
                    supportingText = errors["price"]?.let { err -> { Text(err) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = it.filter(Char::isDigit) },
                    label = { Text("Stok") },
                    isError = errors.containsKey("stock"),
                    supportingText = errors["stock"]?.let { err -> { Text(err) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = variantsText,
                onValueChange = { variantsText = it },
                label = { Text("Varian (pisahkan dengan koma)") },
                isError = errors.containsKey("variants"),
                supportingText = errors["variants"]?.let { err -> { Text(err) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Foto Produk", style = MaterialTheme.typography.labelMedium, color = SubtleText)
                if (hasAnyPhoto) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = CanvasWarm,
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                    ) {
                        ProductVisual(
                            name = name.ifBlank { "Foto Produk" },
                            category = category,
                            imageUrl = previewImageUrl,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(MaterialTheme.shapes.small),
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                launchCamera()
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        enabled = !saving && !processingPhoto,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("product_camera_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoCamera,
                            contentDescription = "Ambil foto dengan kamera",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ambil Foto")
                    }
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        enabled = !saving && !processingPhoto,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("product_gallery_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = "Pilih foto dari galeri",
                            tint = InkDark,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Galeri", color = InkDark)
                    }
                    if (hasAnyPhoto) {
                        TextButton(
                            onClick = {
                                capturedPhoto = null
                                imageUrl = ""
                                photoMessage = ""
                                photoIsError = false
                                removeStoredPhoto = !existingStoredImageUrl.isNullOrBlank()
                            },
                            enabled = !saving && !processingPhoto,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("product_remove_photo_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Hapus foto produk",
                                tint = ErrorRed,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Hapus Foto", color = ErrorRed)
                        }
                    }
                }
                if (processingPhoto) {
                    LinearProgressIndicator(
                        color = PinePrimary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Mengompres foto...",
                        style = MaterialTheme.typography.bodySmall,
                        color = SubtleText,
                    )
                }
                if (photoMessage.isNotBlank()) {
                    Text(
                        text = photoMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (photoIsError) ErrorRed else PinePrimary,
                    )
                }
            }
            OutlinedTextField(
                value = imageUrl,
                onValueChange = { next ->
                    imageUrl = next
                    if (next.isNotBlank()) {
                        capturedPhoto = null
                        if (!existingStoredImageUrl.isNullOrBlank()) {
                            removeStoredPhoto = true
                        }
                    }
                },
                label = { Text("Atau URL Foto Produk (opsional, https://...)") },
                isError = errors.containsKey("imageUrl"),
                supportingText = errors["imageUrl"]?.let { err -> { Text(err) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Deskripsi Produk") },
                isError = errors.containsKey("description"),
                supportingText = errors["description"]?.let { err -> { Text(err) } },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Tampilkan di Unggulan", style = MaterialTheme.typography.bodyMedium, color = InkDark)
                Switch(checked = featured, onCheckedChange = { featured = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Aktif (tampil di katalog)", style = MaterialTheme.typography.bodyMedium, color = InkDark)
                Switch(checked = active, onCheckedChange = { active = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onCancel,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text("Batal", color = MutedText)
                }
                Spacer(modifier = Modifier.width(2.dp))
                Button(
                    onClick = {
                        val price = priceText.toLongOrNull()
                        val stock = stockText.toLongOrNull()
                        val variants = variantsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        val resolvedImageUrl = if (capturedPhoto != null) "" else imageUrl.trim()
                        val vErrors = validateProductDraft(
                            name = name,
                            category = category,
                            description = description,
                            material = material,
                            price = price,
                            stock = stock,
                            imageUrl = resolvedImageUrl,
                            variants = variants,
                        )
                        errors = vErrors
                        if (vErrors.isEmpty() && price != null && stock != null) {
                            onSave(
                                name.trim(),
                                category.trim(),
                                description.trim(),
                                material.trim(),
                                price,
                                stock,
                                resolvedImageUrl,
                                variants,
                                featured,
                                active,
                                capturedPhoto,
                                removeStoredPhoto,
                            )
                        }
                    },
                    enabled = !saving && !processingPhoto,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("save_product_button"),
                ) {
                    Text(if (saving) "Menyimpan..." else "Simpan Produk")
                }
            }
        }
    }
}
