package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Product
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
import com.example.ui.theme.WhatsAppGreen
import com.example.util.buildProductInquiryWhatsAppUrl
import com.example.util.formatRupiah

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProductDetailSheet(
    product: Product,
    imageUrl: String,
    storeName: String,
    storeWhatsApp: String,
    onDismiss: () -> Unit,
    onOpenStore: () -> Unit,
    onAddToCart: (variant: String, quantity: Int) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val variants = remember(product.id) { product.variants.ifEmpty { listOf("Standar") } }
    var selectedVariant by remember(product.id) { mutableStateOf(variants.first()) }
    var quantity by remember(product.id) { mutableIntStateOf(1) }
    var waErrorMessage by remember(product.id) { mutableStateOf("") }
    val outOfStock = product.stock <= 0L
    val maxQty = product.stock.toInt().coerceAtLeast(1)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureWhite,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${product.category.uppercase()} · ${product.material}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SubtleText,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_product_detail_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Tutup detail produk",
                        tint = MutedText,
                    )
                }
            }

            ProductVisual(
                name = product.name,
                category = product.category,
                imageUrl = imageUrl,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(MaterialTheme.shapes.small),
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Store link
            Surface(
                onClick = {
                    onDismiss()
                    onOpenStore()
                },
                shape = MaterialTheme.shapes.small,
                color = CanvasWarm,
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("detail_store_link"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Storefront,
                        contentDescription = null,
                        tint = PinePrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = storeName,
                        style = MaterialTheme.typography.labelLarge,
                        color = PinePrimary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = product.name,
                style = MaterialTheme.typography.headlineMedium,
                color = InkDark,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = formatRupiah(product.price),
                style = MaterialTheme.typography.titleLarge,
                color = InkDark,
                fontWeight = FontWeight.SemiBold,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = product.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MutedText,
            )

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = BorderHairline)
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Pilih Varian",
                style = MaterialTheme.typography.titleSmall,
                color = InkDark,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                variants.forEach { variant ->
                    val selected = variant == selectedVariant
                    Surface(
                        onClick = { selectedVariant = variant },
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) PineTintSoft else PureWhite,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) PinePrimary else BorderHairline,
                        ),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = variant,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) PinePrimary else InkDark,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Jumlah",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkDark,
                    )
                    Text(
                        text = if (outOfStock) "Stok habis" else "Stok tersedia: ${product.stock}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (outOfStock) ErrorRed else SubtleText,
                    )
                }

                // 48dp touch-target stepper
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = PureWhite,
                    border = BorderStroke(1.dp, BorderHairline),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (quantity > 1) quantity -= 1 },
                            enabled = !outOfStock && quantity > 1,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Remove,
                                contentDescription = "Kurangi jumlah",
                                tint = InkDark,
                            )
                        }
                        Text(
                            text = quantity.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            color = InkDark,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                        IconButton(
                            onClick = { if (quantity < maxQty) quantity += 1 },
                            enabled = !outOfStock && quantity < maxQty,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Tambah jumlah",
                                tint = InkDark,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = {
                    onAddToCart(selectedVariant, quantity)
                    onDismiss()
                },
                enabled = !outOfStock,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PinePrimary,
                    contentColor = PureWhite,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("detail_add_to_cart_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ShoppingBag,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (outOfStock) "Stok Habis" else "Tambah ke Keranjang · ${formatRupiah(product.price * quantity)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = {
                    val waUrl = buildProductInquiryWhatsAppUrl(
                        whatsappNumber = storeWhatsApp,
                        productName = product.name,
                        price = product.price,
                        storeName = storeName,
                    )
                    if (waUrl == null) {
                        val msg = "Nomor WhatsApp penjual belum tersedia"
                        waErrorMessage = msg
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    } else {
                        waErrorMessage = ""
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl))
                        try {
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            Toast.makeText(
                                context,
                                "Tidak ada aplikasi WhatsApp atau browser yang tersedia.",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                },
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = WhatsAppGreen,
                    contentColor = PureWhite,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("detail_ask_whatsapp_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Tanya via WhatsApp",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (waErrorMessage.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = ErrorBg,
                    border = BorderStroke(1.dp, ErrorBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = waErrorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }
    }
}
