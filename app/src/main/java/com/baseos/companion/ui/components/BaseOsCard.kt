package com.baseos.companion.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.baseos.companion.ui.theme.BaseOsColors

/**
 * Signature Dieter Rams companion card: crisp #FFFFFF surface, soft ambient shadow,
 * and a subtle 1dp warm hairline border.
 */
@Composable
fun BaseOsCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    borderColor: Color = BaseOsColors.BorderSubtle,
    containerColor: Color = BaseOsColors.SurfaceCard,
    elevation: Dp = 2.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val shadowModifier = if (elevation > 0.dp) {
        modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.06f),
            spotColor = Color.Black.copy(alpha = 0.08f)
        )
    } else {
        modifier
    }

    Surface(
        modifier = if (onClick != null) shadowModifier.clickable(onClick = onClick) else shadowModifier,
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/**
 * Circular hairline icon button matching the top bar back/gear/screenshot/text buttons in the PDF.
 */
@Composable
fun BaseOsCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    containerColor: Color = BaseOsColors.SurfaceCard,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .size(size)
            .shadow(1.5.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.06f)),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, BaseOsColors.BorderSubtle),
        onClick = onClick
    ) {
        androidx.compose.foundation.layout.Box(
            contentAlignment = androidx.compose.ui.Alignment.Center
        ) {
            content()
        }
    }
}
