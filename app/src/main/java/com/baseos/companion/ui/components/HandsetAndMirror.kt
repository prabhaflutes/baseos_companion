package com.baseos.companion.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Bitmap
import com.baseos.companion.ui.theme.BaseOsColors
import com.baseos.companion.util.TimeFormat

/**
 * Vector illustration of the retro BaseOS handset matching PDF Page 1 Hero Card.
 */
@Composable
fun HandsetIllustration(
    modifier: Modifier = Modifier,
    clockText: String = remember { TimeFormat.clockNow() },
    sosActive: Boolean = false
) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier = modifier.size(width = 76.dp, height = 114.dp)) {
        val w = size.width
        val h = size.height

        // Subtle shadow
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.08f),
            topLeft = Offset(3f, 6f),
            size = Size(w - 4f, h - 4f),
            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
        )
        // Outer warm-grey handset shell
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFE7E4DB), Color(0xFFD2CEC3))),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(17.dp.toPx(), 17.dp.toPx())
        )
        // Screen area
        val screenBrush = if (sosActive) {
            Brush.verticalGradient(listOf(Color(0xFFDC2626), Color(0xFFB91C1C)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFF4F46E5), Color(0xFF6D3FC7)))
        }
        val screenTop = h * 0.11f
        val screenHeight = h * 0.42f
        val screenPad = w * 0.12f
        drawRoundRect(
            brush = screenBrush,
            topLeft = Offset(screenPad, screenTop),
            size = Size(w - screenPad * 2f, screenHeight),
            cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
        )

        // Clock readout
        val textLayout = measurer.measure(
            text = if (sosActive) "SOS" else clockText,
            style = TextStyle(
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            )
        )
        drawText(
            textLayoutResult = textLayout,
            topLeft = Offset(
                (w - textLayout.size.width) / 2f,
                screenTop + (screenHeight - textLayout.size.height) / 2f
            )
        )

        // D-pad + action dots
        val midY = h * 0.67f
        drawCircle(color = Color(0xFF6A6861), radius = w * 0.13f, center = Offset(w / 2f, midY))
        drawCircle(color = Color(0xFF15803D), radius = w * 0.065f, center = Offset(w * 0.24f, midY))
        drawCircle(color = Color(0xFF7C3A2D), radius = w * 0.065f, center = Offset(w * 0.76f, midY))

        // Tiny keypad matrix dots (2 rows x 3)
        val dotR = w * 0.048f
        val cols = listOf(w * 0.28f, w * 0.5f, w * 0.72f)
        val rows = listOf(h * 0.81f, h * 0.90f)
        for (ry in rows) {
            for (cx in cols) {
                drawCircle(color = Color(0xFF9C998F), radius = dotR, center = Offset(cx, ry))
            }
        }
    }
}

/**
 * Displays the live 240x240 RGB565 handset frame with crisp nearest-neighbor scaling
 * inside a subtle Dieter Rams hardware bezel.
 */
@Composable
fun MirrorCanvas(
    bitmap: Bitmap?,
    modifier: Modifier = Modifier,
    bezelPadding: Dp = 8.dp,
    cornerRadius: Dp = 18.dp,
    overlayContent: @Composable () -> Unit = {}
) {
    Box(
        modifier = modifier
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(cornerRadius),
                ambientColor = Color.Black.copy(alpha = 0.09f),
                spotColor = Color.Black.copy(alpha = 0.12f)
            )
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.verticalGradient(listOf(BaseOsColors.BezelOuter, Color(0xFFCFCAC0)))
            )
            .border(1.5.dp, BaseOsColors.BezelInner, RoundedCornerShape(cornerRadius))
            .padding(bezelPadding),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape((cornerRadius - 6.dp).coerceAtLeast(8.dp)))
                .background(Color(0xFF4B45C6)),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "${com.baseos.companion.BrandConfig.OS_NAME} live screen mirror",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds,
                    filterQuality = FilterQuality.None
                )
            }
            overlayContent()
        }
    }
}
