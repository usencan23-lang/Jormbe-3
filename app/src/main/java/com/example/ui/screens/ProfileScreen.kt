package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ErrorBg
import com.example.ui.theme.ErrorBorder
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.InkDark
import com.example.ui.theme.MutedText
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StageNeutral
import com.example.ui.theme.SubtleText
import com.example.viewmodel.MainUiState

@Composable
fun ProfileScreen(
    state: MainUiState,
    onBackToCatalog: () -> Unit,
    onOpenSeller: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenDevPanel: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBackToCatalog)

    val user = state.currentUser
    val accent = MaterialTheme.colorScheme.primary
    val ownedStore = state.seller.ownStore ?: user?.uid?.let { uid ->
        state.stores.firstOrNull { it.ownerId == uid }
    }

    val roleLabel = when {
        user == null -> null
        state.isDev -> "Akun Dev"
        state.isAdmin -> "Admin"
        ownedStore != null -> "Pemilik Toko"
        else -> "Pembeli"
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Section Heading
            Text(
                text = "Profil",
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FrauncesFontFamily),
                color = InkDark,
            )

            // Account Card
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = PureWhite,
                border = BorderStroke(1.dp, BorderHairline),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.08f),
                                    PureWhite,
                                ),
                            ),
                        )
                        .padding(20.dp),
                ) {
                    if (user != null) {
                        val displayName = user.displayName?.takeIf { it.isNotBlank() }
                            ?: user.email?.substringBefore("@").orEmpty().ifBlank { "Pengguna JOEMBE" }
                        val email = user.email.orEmpty()
                        val photoUrl = user.photoUrl

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (photoUrl != null) {
                                    AsyncImage(
                                        model = photoUrl,
                                        contentDescription = "Foto profil $displayName",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    val initials = displayName
                                        .split(" ")
                                        .filter { it.isNotBlank() }
                                        .take(2)
                                        .joinToString("") { it.first().uppercaseChar().toString() }
                                        .ifBlank { "J" }
                                    Text(
                                        text = initials,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = accent,
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = InkDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (email.isNotBlank()) {
                                    Text(
                                        text = email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (roleLabel != null) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (state.isDev) InkDark else accent.copy(alpha = 0.12f),
                                    ) {
                                        Text(
                                            text = roleLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = if (state.isDev) PureWhite else accent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(StageNeutral),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = MutedText,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "Belum Masuk",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = InkDark,
                                    )
                                    Text(
                                        text = "Masuk dengan akun Google untuk melihat pesanan dan mengelola toko Anda.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedText,
                                    )
                                }
                            }
                            Button(
                                onClick = onSignIn,
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = PureWhite,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("sign_in_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Login,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Masuk dengan Google")
                            }
                        }
                    }
                }
            }

            // Menu Section Label
            Text(
                text = "Menu Akun & Toko",
                style = MaterialTheme.typography.labelLarge,
                color = MutedText,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            // Action Rows Card
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = PureWhite,
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ProfileMenuRow(
                        icon = Icons.Outlined.Storefront,
                        iconTint = accent,
                        iconBg = accent.copy(alpha = 0.1f),
                        title = if (user != null) "Kelola Akun Toko" else "Buka / Kelola Toko",
                        subtitle = when {
                            ownedStore != null -> ownedStore.storeName
                            user != null -> "Buka toko baru, atur produk & stok"
                            else -> "Masuk untuk mulai berjualan di JOEMBE"
                        },
                        onClick = onOpenSeller,
                        testTag = "open_seller_dashboard_button",
                    )

                    HorizontalDivider(
                        color = BorderHairline,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    ProfileMenuRow(
                        icon = Icons.Outlined.ReceiptLong,
                        iconTint = accent,
                        iconBg = accent.copy(alpha = 0.1f),
                        title = "Pesanan Saya",
                        subtitle = "Riwayat belanja dan status pengiriman",
                        onClick = onOpenOrders,
                        testTag = "open_orders_button",
                    )

                    if (state.isDev) {
                        HorizontalDivider(
                            color = BorderHairline,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )

                        ProfileMenuRow(
                            icon = Icons.Outlined.AdminPanelSettings,
                            iconTint = PureWhite,
                            iconBg = InkDark,
                            title = "Panel Dev",
                            subtitle = "Tampilan aplikasi, statistik pengunjung & moderasi",
                            onClick = onOpenDevPanel,
                            testTag = "open_dev_panel_button",
                        )
                    }
                }
            }

            // Sign Out button when logged in
            if (user != null) {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, ErrorBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = ErrorBg,
                        contentColor = ErrorRed,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sign_out_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = null,
                        tint = ErrorRed,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Keluar", color = ErrorRed, fontWeight = FontWeight.Medium)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "JOEMBE · Jualen Online Etam Muara Bengkal",
                style = MaterialTheme.typography.labelSmall,
                color = SubtleText,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(MaterialTheme.shapes.small)
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = InkDark,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MutedText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = SubtleText,
            modifier = Modifier.size(22.dp),
        )
    }
}
