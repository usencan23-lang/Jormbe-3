package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CartGroupedSummary
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CanvasWarm
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.InkDark
import com.example.ui.theme.MutedText
import com.example.ui.theme.PinePrimary
import com.example.ui.theme.PineTint
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StageNeutral
import com.example.ui.theme.SubtleText
import com.example.util.formatRupiah

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartDrawerSheet(
    grouped: CartGroupedSummary,
    productImages: Map<String, String>,
    onDismiss: () -> Unit,
    onUpdateQty: (productId: String, variant: String, delta: Int) -> Unit,
    onRemove: (productId: String, variant: String) -> Unit,
    onCheckout: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureWhite,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Keranjang Belanja",
                        style = MaterialTheme.typography.titleLarge,
                        color = InkDark,
                    )
                    Surface(
                        color = StageNeutral,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(
                            text = "${grouped.itemCount} item",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_cart_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Tutup keranjang",
                        tint = MutedText,
                    )
                }
            }
            HorizontalDivider(color = BorderHairline)

            if (grouped.groups.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ShoppingBag,
                        contentDescription = null,
                        tint = SubtleText,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Keranjang belanja Anda masih kosong.",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkDark,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tambahkan produk dari katalog untuk mulai berbelanja.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SubtleText,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item { Spacer(modifier = Modifier.height(4.dp)) }
                    items(grouped.groups, key = { it.storeId }) { group ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = CanvasWarm,
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Storefront,
                                        contentDescription = null,
                                        tint = PinePrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = group.storeName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = InkDark,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${group.itemCount} item",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SubtleText,
                                    )
                                }

                                // Free shipping progress bar per store
                                if (group.freeShippingThreshold > 0L) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = if (group.qualifiesFreeShipping) {
                                            "Gratis ongkir dari ${group.storeName} telah aktif!"
                                        } else {
                                            "Tambah ${formatRupiah(group.remainingForFreeShipping)} lagi untuk gratis ongkir"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (group.qualifiesFreeShipping) PinePrimary else MutedText,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { group.progressPercent / 100f },
                                        color = PinePrimary,
                                        trackColor = PineTint,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(MaterialTheme.shapes.small),
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                group.items.forEachIndexed { idx, item ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            color = BorderHairline,
                                            modifier = Modifier.padding(vertical = 8.dp),
                                        )
                                    }
                                    val resolvedImg = productImages[item.productId] ?: item.imageUrl
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        ProductVisual(
                                            name = item.productName,
                                            category = item.category,
                                            imageUrl = resolvedImg,
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(MaterialTheme.shapes.small),
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.productName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = InkDark,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = item.variant,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SubtleText,
                                            )
                                            Text(
                                                text = formatRupiah(item.unitPrice * item.quantity),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = InkDark,
                                            )
                                        }
                                        IconButton(
                                            onClick = { onRemove(item.productId, item.variant) },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Hapus ${item.productName}",
                                                tint = ErrorRed,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = PureWhite,
                                            border = BorderStroke(1.dp, BorderHairline),
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = { onUpdateQty(item.productId, item.variant, -1) },
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Remove,
                                                        contentDescription = "Kurangi",
                                                        tint = InkDark,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                                Text(
                                                    text = item.quantity.toString(),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = InkDark,
                                                    modifier = Modifier.padding(horizontal = 8.dp),
                                                )
                                                IconButton(
                                                    onClick = { onUpdateQty(item.productId, item.variant, 1) },
                                                    enabled = item.quantity < item.maxStock,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Add,
                                                        contentDescription = "Tambah",
                                                        tint = InkDark,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(color = BorderHairline)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Ongkir ${group.storeName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedText,
                                    )
                                    Text(
                                        text = if (group.shippingFee == 0L) "Gratis" else formatRupiah(group.shippingFee),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (group.shippingFee == 0L) PinePrimary else InkDark,
                                    )
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(4.dp)) }
                }

                HorizontalDivider(color = BorderHairline)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureWhite)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Subtotal", style = MaterialTheme.typography.bodyMedium, color = MutedText)
                        Text(formatRupiah(grouped.subtotal), style = MaterialTheme.typography.bodyMedium, color = InkDark)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Total Ongkir", style = MaterialTheme.typography.bodyMedium, color = MutedText)
                        Text(
                            if (grouped.shippingFee == 0L) "Gratis" else formatRupiah(grouped.shippingFee),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (grouped.shippingFee == 0L) PinePrimary else InkDark,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Total", style = MaterialTheme.typography.titleMedium, color = InkDark)
                        Text(
                            formatRupiah(grouped.total),
                            style = MaterialTheme.typography.titleLarge,
                            color = InkDark,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (grouped.groups.size > 1) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Akan dibuat ${grouped.groups.size} pesanan terpisah per toko.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SubtleText,
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onCheckout,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PinePrimary,
                            contentColor = PureWhite,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("cart_checkout_button"),
                    ) {
                        Text(
                            text = "Lanjut ke Pembayaran",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
