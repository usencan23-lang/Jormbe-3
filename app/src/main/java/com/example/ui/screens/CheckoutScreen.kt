package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CheckoutFormInput
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CanvasWarm
import com.example.ui.theme.ErrorBg
import com.example.ui.theme.ErrorBorder
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.InkDark
import com.example.ui.theme.MutedText
import com.example.ui.theme.PinePrimary
import com.example.ui.theme.PineTintSoft
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SubtleText
import com.example.util.PAYMENT_METHODS
import com.example.util.formatRupiah
import com.example.util.validateCheckoutForm
import com.example.viewmodel.MainUiState

@Composable
fun CheckoutScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onGoToOrders: () -> Unit,
    onSignIn: () -> Unit,
    onSubmit: (CheckoutFormInput) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val checkout = state.checkout
    val grouped = state.cartGrouped

    var customerName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var postalCode by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("COD") }
    var notes by remember { mutableStateOf("") }
    var fieldErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    LaunchedEffect(checkout.savedProfile) {
        val p = checkout.savedProfile ?: return@LaunchedEffect
        if (customerName.isBlank()) customerName = p.fullName
        if (phone.isBlank()) phone = p.phone
        if (address.isBlank()) address = p.address
        if (city.isBlank()) city = p.city
        if (postalCode.isBlank()) postalCode = p.postalCode
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedButton(
                onClick = onBack,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("checkout_back_button"),
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, tint = InkDark, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Kembali ke Katalog", color = InkDark)
            }

            // Confirmation state
            val confirmed = checkout.confirmedOrders
            if (confirmed != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = PureWhite,
                    border = BorderStroke(1.dp, PinePrimary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = "Berhasil",
                            tint = PinePrimary,
                            modifier = Modifier.size(48.dp),
                        )
                        Text(
                            text = if (confirmed.size > 1) "${confirmed.size} Pesanan Berhasil Dibuat!" else "Pesanan Berhasil Dibuat!",
                            style = MaterialTheme.typography.headlineSmall,
                            color = InkDark,
                        )
                        Text(
                            text = "Simpan nomor pesanan berikut untuk pelacakan status pengiriman.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedText,
                        )
                        confirmed.forEach { order ->
                            Surface(
                                color = CanvasWarm,
                                border = BorderStroke(1.dp, BorderHairline),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(order.storeName, style = MaterialTheme.typography.titleSmall, color = PinePrimary)
                                        Text(order.orderNumber, style = MaterialTheme.typography.labelLarge, color = InkDark, fontWeight = FontWeight.Bold)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Total tagihan", style = MaterialTheme.typography.bodySmall, color = MutedText)
                                        Text(formatRupiah(order.total), style = MaterialTheme.typography.titleSmall, color = InkDark)
                                    }
                                    if (checkout.confirmedPaymentMethod == "Transfer Bank" && order.bankAccountInfo.isNotBlank()) {
                                        Text(
                                            text = "Transfer ke: ${order.bankAccountInfo}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PinePrimary,
                                        )
                                    }
                                    if (order.whatsappNumber.isNotBlank()) {
                                        Text(
                                            text = "Konfirmasi WA: ${order.whatsappNumber}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SubtleText,
                                        )
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onGoToOrders,
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("Lihat Pesanan Saya")
                            }
                            OutlinedButton(
                                onClick = onBack,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("Belanja Lagi", color = InkDark)
                            }
                        }
                    }
                }
                return@Column
            }

            Text("Checkout Pengiriman", style = MaterialTheme.typography.headlineMedium, color = InkDark)

            if (state.currentUser == null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = PureWhite,
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Masuk dengan Google untuk Checkout", style = MaterialTheme.typography.titleMedium, color = InkDark)
                        Text(
                            "Masuk diperlukan agar pesanan dan alamat pengiriman tersimpan aman ke akun Anda.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedText,
                        )
                        Button(
                            onClick = onSignIn,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Masuk dengan Google")
                        }
                    }
                }
                return@Column
            }

            if (grouped.groups.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = PureWhite,
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Keranjang belanja kosong.", style = MaterialTheme.typography.titleMedium, color = InkDark)
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onBack,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Pilih Produk")
                        }
                    }
                }
                return@Column
            }

            // Form Card
            Surface(
                shape = MaterialTheme.shapes.small,
                color = PureWhite,
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Informasi Penerima", style = MaterialTheme.typography.titleMedium, color = InkDark)

                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Nama Lengkap") },
                        isError = fieldErrors.containsKey("customerName"),
                        supportingText = fieldErrors["customerName"]?.let { err -> { Text(err) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Nomor HP / WhatsApp") },
                        isError = fieldErrors.containsKey("phone"),
                        supportingText = fieldErrors["phone"]?.let { err -> { Text(err) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Alamat Lengkap (Jalan, No. Rumah, RT/RW)") },
                        isError = fieldErrors.containsKey("address"),
                        supportingText = fieldErrors["address"]?.let { err -> { Text(err) } },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it },
                            label = { Text("Kota / Kab.") },
                            isError = fieldErrors.containsKey("city"),
                            supportingText = fieldErrors["city"]?.let { err -> { Text(err) } },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f),
                        )
                        OutlinedTextField(
                            value = postalCode,
                            onValueChange = { if (it.length <= 5) postalCode = it.filter(Char::isDigit) },
                            label = { Text("Kode Pos") },
                            isError = fieldErrors.containsKey("postalCode"),
                            supportingText = fieldErrors["postalCode"]?.let { err -> { Text(err) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Text("Metode Pembayaran", style = MaterialTheme.typography.titleSmall, color = InkDark)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        PAYMENT_METHODS.forEach { method ->
                            val selected = method == paymentMethod
                            Surface(
                                onClick = { paymentMethod = method },
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) PineTintSoft else PureWhite,
                                border = BorderStroke(1.dp, if (selected) PinePrimary else BorderHairline),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (method == "COD") "Bayar di Tempat (COD)" else "Transfer Bank",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) PinePrimary else InkDark,
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Catatan untuk penjual (opsional)") },
                        isError = fieldErrors.containsKey("notes"),
                        supportingText = fieldErrors["notes"]?.let { err -> { Text(err) } },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Order summary per store
            Surface(
                shape = MaterialTheme.shapes.small,
                color = PureWhite,
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Ringkasan Pesanan", style = MaterialTheme.typography.titleMedium, color = InkDark)
                    grouped.groups.forEach { group ->
                        Surface(
                            color = CanvasWarm,
                            border = BorderStroke(1.dp, BorderHairline),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Outlined.Storefront, contentDescription = null, tint = PinePrimary, modifier = Modifier.size(16.dp))
                                    Text(group.storeName, style = MaterialTheme.typography.titleSmall, color = InkDark)
                                }
                                group.items.forEach { item ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(
                                            text = "${item.quantity}× ${item.productName} (${item.variant})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedText,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(formatRupiah(item.unitPrice * item.quantity), style = MaterialTheme.typography.bodySmall, color = InkDark)
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Ongkir", style = MaterialTheme.typography.bodySmall, color = SubtleText)
                                    Text(
                                        if (group.shippingFee == 0L) "Gratis" else formatRupiah(group.shippingFee),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (group.shippingFee == 0L) PinePrimary else InkDark,
                                    )
                                }
                                if (paymentMethod == "Transfer Bank" && group.bankAccountInfo.isNotBlank()) {
                                    Text("Rekening: ${group.bankAccountInfo}", style = MaterialTheme.typography.labelSmall, color = PinePrimary)
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = BorderHairline)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Bayar", style = MaterialTheme.typography.titleMedium, color = InkDark)
                        Text(
                            formatRupiah(grouped.total),
                            style = MaterialTheme.typography.titleLarge,
                            color = InkDark,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (checkout.submitError.isNotBlank()) {
                Surface(
                    color = ErrorBg,
                    border = BorderStroke(1.dp, ErrorBorder),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(checkout.submitError, style = MaterialTheme.typography.bodySmall, color = ErrorRed, modifier = Modifier.padding(12.dp))
                }
            }

            Button(
                onClick = {
                    val form = CheckoutFormInput(
                        customerName = customerName,
                        phone = phone,
                        address = address,
                        city = city,
                        postalCode = postalCode,
                        paymentMethod = paymentMethod,
                        notes = notes,
                    )
                    val errors = validateCheckoutForm(form)
                    fieldErrors = errors
                    if (errors.isEmpty()) {
                        onSubmit(form)
                    }
                },
                enabled = !checkout.isSubmitting,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("checkout_submit_button"),
            ) {
                Text(
                    text = if (checkout.isSubmitting) "Mengirim Pesanan..." else "Konfirmasi Pesanan · ${formatRupiah(grouped.total)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
