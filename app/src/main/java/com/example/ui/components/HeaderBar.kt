package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CanvasWarm
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.InkDark
import com.example.ui.theme.PinePrimary
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun HeaderBar(
    cartCount: Int,
    onLogoClick: () -> Unit,
    onCartClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val letters = remember { "JOEMBE".toList() }
    val infiniteTransition = rememberInfiniteTransition(label = "logo_wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(CanvasWarm.copy(alpha = 0.96f))
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Animated JOEMBE wordmark
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clickable(onClick = onLogoClick)
                    .padding(end = 8.dp)
                    .testTag("header_logo_button"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                letters.forEachIndexed { idx, ch ->
                    val dropProgress = remember { Animatable(0f) }
                    LaunchedEffect(Unit) {
                        delay(idx * 70L)
                        dropProgress.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
                    }
                    val waveY = sin(wavePhase - idx * 0.45f) * 2.2f
                    Text(
                        text = ch.toString(),
                        fontFamily = FrauncesFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp,
                        letterSpacing = 1.6.sp,
                        color = InkDark,
                        modifier = Modifier.graphicsLayer {
                            alpha = dropProgress.value
                            translationY = ((1f - dropProgress.value) * -14f) + waveY
                        },
                    )
                }
            }

            // Live Cart button
            Surface(
                onClick = onCartClick,
                shape = MaterialTheme.shapes.small,
                color = PureWhite,
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("header_cart_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ShoppingBag,
                        contentDescription = "Keranjang",
                        tint = InkDark,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Keranjang",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkDark,
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .background(
                                color = if (cartCount > 0) MaterialTheme.colorScheme.primary else BorderHairline,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cartCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (cartCount > 0) PureWhite else InkDark,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
        HorizontalDivider(
            color = BorderHairline,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
