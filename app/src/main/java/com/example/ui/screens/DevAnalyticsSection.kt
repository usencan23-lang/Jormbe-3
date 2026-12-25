package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyAnalyticsUiState
import com.example.data.model.VisitorSessionRecord
import com.example.ui.components.ProductVisual
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CanvasWarm
import com.example.ui.theme.ErrorBg
import com.example.ui.theme.ErrorBorder
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.InkDark
import com.example.ui.theme.MutedText
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SubtleText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val ONLINE_WINDOW_MS = 180_000L // 3 minutes window for 60s heartbeat
private val OnlineGreen = Color(0xFF16A34A)
private val OnlineGreenBg = Color(0xFFECFDF3)
private val OfflineSlate = Color(0xFF78716C)

private enum class VisitorFilter(val label: String) {
    ALL("Semua"),
    ONLINE("Online"),
    OFFLINE("Offline"),
}

private fun isVisitorCurrentlyOnline(
    visitor: VisitorSessionRecord,
    isToday: Boolean,
    nowMs: Long,
): Boolean {
    if (!isToday || !visitor.online) return false
    val lastMs = visitor.lastSeenAtMs
    if (lastMs <= 0L) return true
    return (nowMs - lastMs) <= ONLINE_WINDOW_MS
}

private fun formatAnalyticsDateLabel(dateKey: String, todayDateKey: String): String {
    if (dateKey.isBlank()) return "Hari Ini"
    return try {
        val tz = TimeZone.getTimeZone("Asia/Makassar")
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
        val outFmt = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).apply { timeZone = tz }
        val parsed = inFmt.parse(dateKey) ?: return dateKey
        val formatted = outFmt.format(parsed)
        if (dateKey == todayDateKey) "Hari Ini · $formatted" else formatted
    } catch (_: Exception) {
        dateKey
    }
}

private fun formatWitaTime(epochMs: Long): String {
    if (epochMs <= 0L) return "—"
    return try {
        val fmt = SimpleDateFormat("HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Makassar")
        }
        "${fmt.format(Date(epochMs))} WITA"
    } catch (_: Exception) {
        "—"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DevAnalyticsSection(
    analytics: DailyAnalyticsUiState,
    productImages: Map<String, String>,
    onRefresh: () -> Unit,
    onShiftDate: (Int) -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val nowMs = remember(analytics.lastRefreshedMs, analytics.visitors) { System.currentTimeMillis() }
    val isToday = analytics.selectedDateKey.isBlank() || analytics.selectedDateKey == analytics.todayDateKey

    val onlineVisitors = remember(analytics.visitors, isToday, nowMs) {
        analytics.visitors.filter { isVisitorCurrentlyOnline(it, isToday, nowMs) }
    }
    val offlineVisitors = remember(analytics.visitors, isToday, nowMs) {
        analytics.visitors.filterNot { isVisitorCurrentlyOnline(it, isToday, nowMs) }
    }
    val totalViews = remember(analytics.productViews) {
        analytics.productViews.sumOf { it.views }
    }
    val topViewCount = remember(analytics.productViews) {
        analytics.productViews.maxOfOrNull { it.views } ?: 1L
    }

    var visitorFilter by remember { mutableStateOf(VisitorFilter.ALL) }
    val visibleVisitors = remember(visitorFilter, analytics.visitors, onlineVisitors, offlineVisitors) {
        when (visitorFilter) {
            VisitorFilter.ALL -> analytics.visitors
            VisitorFilter.ONLINE -> onlineVisitors
            VisitorFilter.OFFLINE -> offlineVisitors
        }
    }

    Surface(
        color = PureWhite,
        border = BorderStroke(1.dp, BorderHairline),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Analytics,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                    Column {
                        Text(
                            text = "Statistik Pengunjung & Produk Harian",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkDark,
                        )
                        Text(
                            text = "Pantau pengunjung online/offline dan produk paling sering diklik",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedText,
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !analytics.loading,
                    modifier = Modifier.testTag("dev_analytics_refresh_button"),
                ) {
                    if (analytics.loading) {
                        CircularProgressIndicator(
                            color = accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Muat ulang statistik harian",
                            tint = InkDark,
                        )
                    }
                }
            }

            // Date selector bar
            Surface(
                color = CanvasWarm,
                border = BorderStroke(1.dp, BorderHairline),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = { onShiftDate(-1) },
                        enabled = !analytics.loading,
                        modifier = Modifier.testTag("dev_analytics_prev_day"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronLeft,
                            contentDescription = "Hari sebelumnya",
                            tint = InkDark,
                        )
                    }
                    Text(
                        text = formatAnalyticsDateLabel(analytics.selectedDateKey, analytics.todayDateKey),
                        style = MaterialTheme.typography.labelLarge,
                        color = InkDark,
                        fontWeight = FontWeight.SemiBold,
                    )
                    IconButton(
                        onClick = { onShiftDate(1) },
                        enabled = !analytics.loading && !isToday,
                        modifier = Modifier.testTag("dev_analytics_next_day"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = "Hari berikutnya",
                            tint = if (isToday) BorderHairline else InkDark,
                        )
                    }
                }
            }

            if (analytics.error.isNotBlank()) {
                Surface(
                    color = ErrorBg,
                    border = BorderStroke(1.dp, ErrorBorder),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = analytics.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // 2x2 Summary KPI cards
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AnalyticsStatCard(
                        label = "Sedang Online",
                        value = onlineVisitors.size.toString(),
                        dotColor = OnlineGreen,
                        valueColor = OnlineGreen,
                        modifier = Modifier.weight(1f),
                    )
                    AnalyticsStatCard(
                        label = "Offline",
                        value = offlineVisitors.size.toString(),
                        dotColor = OfflineSlate,
                        valueColor = InkDark,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AnalyticsStatCard(
                        label = "Total Pengunjung",
                        value = analytics.visitors.size.toString(),
                        dotColor = accent,
                        valueColor = InkDark,
                        modifier = Modifier.weight(1f),
                    )
                    AnalyticsStatCard(
                        label = "Total Klik Produk",
                        value = totalViews.toString(),
                        dotColor = accent,
                        valueColor = accent,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            HorizontalDivider(color = BorderHairline)

            // Ranked Most Viewed Products
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.Visibility, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Text(
                    text = "Produk Paling Banyak Dilihat (${analytics.productViews.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkDark,
                )
            }

            if (analytics.productViews.isEmpty() && !analytics.loading) {
                Text(
                    text = "Belum ada data klik atau lihat produk pada tanggal ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SubtleText,
                )
            } else {
                analytics.productViews.take(30).forEachIndexed { index, item ->
                    val rank = index + 1
                    val ratio = (item.views.toFloat() / topViewCount.toFloat()).coerceIn(0.05f, 1f)
                    val resolvedImg = productImages[item.productId] ?: item.imageUrl
                    Surface(
                        color = CanvasWarm,
                        border = BorderStroke(1.dp, BorderHairline),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    color = if (rank <= 3) accent else PureWhite,
                                    border = if (rank <= 3) null else BorderStroke(1.dp, BorderHairline),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "#$rank",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (rank <= 3) PureWhite else InkDark,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                ProductVisual(
                                    name = item.productName,
                                    category = item.category,
                                    imageUrl = resolvedImg,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(MaterialTheme.shapes.small),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.productName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkDark,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val meta = listOfNotNull(
                                        item.storeName.takeIf { it.isNotBlank() },
                                        item.category.takeIf { it.isNotBlank() },
                                    ).joinToString(" · ")
                                    if (meta.isNotBlank()) {
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Surface(
                                    color = accent.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text(
                                        text = "${item.views}×",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(BorderHairline),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(accent),
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = BorderHairline)

            // Visitor History List
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.Group, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Text(
                    text = "Riwayat Pengunjung (${visibleVisitors.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkDark,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VisitorFilter.entries.forEach { filter ->
                    val selected = visitorFilter == filter
                    val count = when (filter) {
                        VisitorFilter.ALL -> analytics.visitors.size
                        VisitorFilter.ONLINE -> onlineVisitors.size
                        VisitorFilter.OFFLINE -> offlineVisitors.size
                    }
                    Surface(
                        onClick = { visitorFilter = filter },
                        shape = MaterialTheme.shapes.small,
                        color = if (selected) accent else CanvasWarm,
                        border = BorderStroke(1.dp, if (selected) accent else BorderHairline),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("dev_visitor_filter_${filter.name.lowercase()}"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${filter.label} ($count)",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) PureWhite else InkDark,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }

            if (visibleVisitors.isEmpty() && !analytics.loading) {
                Text(
                    text = "Belum ada riwayat pengunjung untuk filter ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SubtleText,
                )
            } else {
                visibleVisitors.take(50).forEach { visitor ->
                    val onlineNow = isVisitorCurrentlyOnline(visitor, isToday, nowMs)
                    val sourceLabel = if (visitor.source == "web") "Web" else "Aplikasi"
                    Surface(
                        color = if (onlineNow) OnlineGreenBg else CanvasWarm,
                        border = BorderStroke(1.dp, if (onlineNow) OnlineGreen.copy(alpha = 0.35f) else BorderHairline),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (onlineNow) OnlineGreen else OfflineSlate),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = visitor.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkDark,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$sourceLabel · ${formatWitaTime(visitor.lastSeenAtMs)} · ${visitor.viewCount} produk dilihat",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedText,
                                )
                            }
                            Surface(
                                color = if (onlineNow) OnlineGreen else PureWhite,
                                border = if (onlineNow) null else BorderStroke(1.dp, BorderHairline),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = if (onlineNow) "Online" else "Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (onlineNow) PureWhite else MutedText,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsStatCard(
    label: String,
    value: String,
    dotColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = CanvasWarm,
        border = BorderStroke(1.dp, BorderHairline),
        shape = MaterialTheme.shapes.small,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = SubtleText,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = valueColor,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
