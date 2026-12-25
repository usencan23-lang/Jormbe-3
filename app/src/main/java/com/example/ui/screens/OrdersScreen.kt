package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.example.util.canBuyerCancelOrder
import com.example.util.formatRupiah
import com.example.viewmodel.MainUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OrdersScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onRefresh: () -> Unit,
    onToggleExpand: (String) -> Unit,
    onCancelOrder: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val ordersState = state.ordersState
    val dateFmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                OutlinedButton(
                    onClick = onBack,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, tint = InkDark, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Profil", color = InkDark)
                }
                if (state.currentUser != null) {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Muat ulang pesanan", tint = InkDark)
                    }
                }
            }

            Text("Pesanan Saya", style = MaterialTheme.typography.headlineMedium, color = InkDark)

            if (state.currentUser == null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = PureWhite,
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = SubtleText, modifier = Modifier.size(44.dp))
                        Text("Masuk untuk Melihat Pesanan", style = MaterialTheme.typography.titleMedium, color = InkDark)
                        Text(
                            "Masuk dengan akun Google untuk melacak status pengiriman dan riwayat belanja Anda.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedText,
                        )
                        Button(
                            onClick = onSignIn,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.buttonColors(containerColor = PinePrimary, contentColor = PureWhite),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("orders_sign_in_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Masuk dengan Google")
                        }
                    }
                }
                return@Column
            }

            if (ordersState.error.isNotBlank()) {
                Surface(
                    color = ErrorBg,
                    border = BorderStroke(1.dp, ErrorBorder),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(ordersState.error, style = MaterialTheme.typography.bodySmall, color = ErrorRed, modifier = Modifier.padding(12.dp))
                }
            }

            when {
                ordersState.loading -> {
                    Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PinePrimary)
                    }
                }
                ordersState.orders.isEmpty() -> {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = PureWhite,
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = SubtleText, modifier = Modifier.size(40.dp))
                            Text("Belum ada pesanan.", style = MaterialTheme.typography.titleMedium, color = InkDark)
                            Text("Pesanan yang Anda buat akan muncul di sini.", style = MaterialTheme.typography.bodyMedium, color = SubtleText)
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(ordersState.orders, key = { it.id }) { order ->
                            val expanded = ordersState.expandedOrderId == order.id
                            val items = ordersState.itemsByOrder[order.id].orEmpty()
                            val isCancelled = order.status == "Dibatalkan"
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = PureWhite,
                                border = BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onToggleExpand(order.id) }
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(
                                                    text = order.orderNumber,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = InkDark,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Surface(
                                                    color = if (isCancelled) ErrorBg else PineTintSoft,
                                                    shape = MaterialTheme.shapes.small,
                                                ) {
                                                    Text(
                                                        text = order.status,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isCancelled) ErrorRed else PinePrimary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Icon(Icons.Outlined.Storefront, contentDescription = null, tint = SubtleText, modifier = Modifier.size(14.dp))
                                                Text(
                                                    text = "${order.storeName} · ${dateFmt.format(Date(order.createdAtMs))}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = SubtleText,
                                                )
                                            }
                                            Text(
                                                text = "${order.itemCount} item · ${formatRupiah(order.total)} · ${order.paymentMethod}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = InkDark,
                                            )
                                        }
                                        Icon(
                                            imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                            contentDescription = if (expanded) "Tutup detail" else "Buka detail",
                                            tint = MutedText,
                                        )
                                    }

                                    if (expanded) {
                                        HorizontalDivider(color = BorderHairline)
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = "Alamat Pengiriman",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = SubtleText,
                                            )
                                            Text(
                                                text = "${order.customerName} (${order.phone})\n${order.address}, ${order.city} ${order.postalCode}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = InkDark,
                                            )
                                            if (order.trackingNumber.isNotBlank()) {
                                                Text(
                                                    text = "No. Resi: ${order.trackingNumber}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = PinePrimary,
                                                )
                                            }

                                            HorizontalDivider(color = BorderHairline)
                                            Text("Rincian Produk", style = MaterialTheme.typography.labelMedium, color = SubtleText)
                                            if (items.isEmpty()) {
                                                Text("Memuat rincian...", style = MaterialTheme.typography.bodySmall, color = SubtleText)
                                            } else {
                                                items.forEach { item ->
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                        Text(
                                                            text = "${item.quantity}× ${item.productName} (${item.variant})",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = InkDark,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        Text(formatRupiah(item.lineTotal), style = MaterialTheme.typography.bodySmall, color = InkDark)
                                                    }
                                                }
                                            }

                                            Surface(
                                                color = CanvasWarm,
                                                shape = MaterialTheme.shapes.small,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                        Text("Subtotal", style = MaterialTheme.typography.bodySmall, color = MutedText)
                                                        Text(formatRupiah(order.subtotal), style = MaterialTheme.typography.bodySmall, color = InkDark)
                                                    }
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                        Text("Ongkir", style = MaterialTheme.typography.bodySmall, color = MutedText)
                                                        Text(
                                                            if (order.shippingFee == 0L) "Gratis" else formatRupiah(order.shippingFee),
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = if (order.shippingFee == 0L) PinePrimary else InkDark,
                                                        )
                                                    }
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                        Text("Total", style = MaterialTheme.typography.labelLarge, color = InkDark)
                                                        Text(formatRupiah(order.total), style = MaterialTheme.typography.labelLarge, color = InkDark, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }

                                            if (canBuyerCancelOrder(order.status)) {
                                                OutlinedButton(
                                                    onClick = { onCancelOrder(order.id) },
                                                    enabled = ordersState.cancellingId != order.id,
                                                    border = BorderStroke(1.dp, ErrorBorder),
                                                    shape = MaterialTheme.shapes.small,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(48.dp)
                                                        .testTag("cancel_order_${order.id}"),
                                                ) {
                                                    Text(
                                                        text = if (ordersState.cancellingId == order.id) "Membatalkan..." else "Batalkan Pesanan",
                                                        color = ErrorRed,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
