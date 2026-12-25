package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.StageNeutral
import com.example.ui.theme.SubtleText
import com.example.ui.theme.TeakFill
import com.example.ui.theme.TeakGrain
import com.example.ui.theme.TeakInner
import com.example.ui.theme.TeakMid
import com.example.ui.theme.TeakStroke
import com.example.util.decodeDataUrlToBitmapCached
import com.example.util.getCachedDataUrlBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun resolveBundledDrawable(imageUrl: String): Int? = when {
    imageUrl.contains("hero_karsa_living") -> R.drawable.hero_karsa_living
    imageUrl.contains("prod_ceramic_pourover") -> R.drawable.prod_ceramic_pourover
    imageUrl.contains("prod_stoneware_mug") -> R.drawable.prod_stoneware_mug
    imageUrl.contains("prod_leather_tote") -> R.drawable.prod_leather_tote
    imageUrl.contains("prod_canvas_pouch") -> R.drawable.prod_canvas_pouch
    imageUrl.contains("prod_botanical_candle") -> R.drawable.prod_botanical_candle
    else -> null
}

@Composable
fun ProductVisual(
    name: String,
    category: String,
    imageUrl: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    maxDecodePx: Int = 420,
) {
    val cleanUrl = imageUrl.trim()
    val bundledRes = remember(cleanUrl) { resolveBundledDrawable(cleanUrl) }
    val isDataUrl = remember(cleanUrl) { cleanUrl.startsWith("data:image/") }
    val cachedBitmap = remember(cleanUrl, maxDecodePx) {
        if (isDataUrl) getCachedDataUrlBitmap(cleanUrl, maxDecodePx) else null
    }
    val decodedBitmap by produceState(initialValue = cachedBitmap, key1 = cleanUrl, key2 = maxDecodePx) {
        if (!isDataUrl) {
            value = null
        } else if (value == null) {
            value = withContext(Dispatchers.Default) {
                decodeDataUrlToBitmapCached(cleanUrl, maxDecodePx)
            }
        }
    }
    var remoteFailed by remember(cleanUrl) { mutableStateOf(false) }

    val showTeakSchematic = category == "Kayu & Rumah" ||
        name.contains("nampan", ignoreCase = true) ||
        name.contains("kayu", ignoreCase = true)

    val bmp = decodedBitmap
    Box(
        modifier = modifier.background(StageNeutral),
        contentAlignment = Alignment.Center,
    ) {
        when {
            bundledRes != null -> {
                Image(
                    painter = painterResource(bundledRes),
                    contentDescription = name,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            bmp != null -> {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = name,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            (cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) && !remoteFailed -> {
                AsyncImage(
                    model = cleanUrl,
                    contentDescription = name,
                    contentScale = contentScale,
                    onError = { remoteFailed = true },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            showTeakSchematic -> {
                TeakTraySchematic(modifier = Modifier.fillMaxSize())
            }
            else -> {
                Icon(
                    imageVector = Icons.Outlined.Inventory2,
                    contentDescription = name,
                    tint = SubtleText,
                    modifier = Modifier.size(36.dp),
                )
            }
        }
    }
}

@Composable
private fun TeakTraySchematic(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.background(StageNeutral)) {
        val sx = size.width / 400f
        val sy = size.height / 400f
        val s = minOf(sx, sy)
        val ox = (size.width - 400f * s) / 2f
        val oy = (size.height - 400f * s) / 2f

        // Soft cast shadow
        drawOval(
            color = TeakGrain.copy(alpha = 0.25f),
            topLeft = Offset(ox + 70f * s, oy + 266f * s),
            size = Size(260f * s, 28f * s),
        )
        // Outer tray
        drawRoundRect(
            color = TeakFill,
            topLeft = Offset(ox + 68f * s, oy + 128f * s),
            size = Size(264f * s, 140f * s),
            cornerRadius = CornerRadius(12f * s, 12f * s),
        )
        drawRoundRect(
            color = TeakStroke,
            topLeft = Offset(ox + 68f * s, oy + 128f * s),
            size = Size(264f * s, 140f * s),
            cornerRadius = CornerRadius(12f * s, 12f * s),
            style = Stroke(width = 2.4f * s),
        )
        // Inner recess
        drawRoundRect(
            color = TeakInner,
            topLeft = Offset(ox + 84f * s, oy + 144f * s),
            size = Size(232f * s, 108f * s),
            cornerRadius = CornerRadius(8f * s, 8f * s),
        )
        drawRoundRect(
            color = TeakMid,
            topLeft = Offset(ox + 84f * s, oy + 144f * s),
            size = Size(232f * s, 108f * s),
            cornerRadius = CornerRadius(8f * s, 8f * s),
            style = Stroke(width = 1.4f * s),
        )
        // Wood grain lines
        drawLine(TeakGrain, Offset(ox + 100f * s, oy + 172f * s), Offset(ox + 286f * s, oy + 170f * s), 1.4f * s)
        drawLine(TeakGrain, Offset(ox + 108f * s, oy + 196f * s), Offset(ox + 298f * s, oy + 198f * s), 1.2f * s)
        drawLine(TeakGrain, Offset(ox + 98f * s, oy + 224f * s), Offset(ox + 280f * s, oy + 222f * s), 1.4f * s)
        // Handles
        drawRoundRect(
            color = TeakStroke,
            topLeft = Offset(ox + 58f * s, oy + 180f * s),
            size = Size(14f * s, 36f * s),
            cornerRadius = CornerRadius(4f * s, 4f * s),
            style = Stroke(width = 2f * s),
        )
        drawRoundRect(
            color = TeakStroke,
            topLeft = Offset(ox + 328f * s, oy + 180f * s),
            size = Size(14f * s, 36f * s),
            cornerRadius = CornerRadius(4f * s, 4f * s),
            style = Stroke(width = 2f * s),
        )
        // Dimension line
        drawLine(TeakMid, Offset(ox + 68f * s, oy + 312f * s), Offset(ox + 332f * s, oy + 312f * s), 1.2f * s)
        drawLine(TeakMid, Offset(ox + 68f * s, oy + 304f * s), Offset(ox + 68f * s, oy + 320f * s), 1.2f * s)
        drawLine(TeakMid, Offset(ox + 332f * s, oy + 304f * s), Offset(ox + 332f * s, oy + 320f * s), 1.2f * s)

        val paint = Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#66635B")
            textSize = 11f * s
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
        }
        drawContext.canvas.nativeCanvas.drawText("42 cm × 26 cm · Solid Teak", ox + 200f * s, oy + 336f * s, paint)
    }
}
