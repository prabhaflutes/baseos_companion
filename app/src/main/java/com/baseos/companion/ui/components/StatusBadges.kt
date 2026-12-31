package com.baseos.companion.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baseos.companion.data.api.ConnectionMode
import com.baseos.companion.ui.theme.BaseOsColors

@Composable
fun ConnectionStatusPill(
    mode: ConnectionMode,
    version: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val (bg, border, dot, text) = when (mode) {
        ConnectionMode.LIVE_CONNECTED -> Quad(
            BaseOsColors.ForestGreenSoft,
            BaseOsColors.MintBannerBorder,
            BaseOsColors.ForestGreen,
            "Connected • v${version.substringBeforeLast('.')}"
        )
        ConnectionMode.LIVE_CALL_PAUSED -> Quad(
            BaseOsColors.MintBannerBg,
            BaseOsColors.MintBannerBorder,
            BaseOsColors.ForestGreen,
            "Call Active"
        )
        ConnectionMode.DEMO -> Quad(
            BaseOsColors.ForestGreenSoft,
            BaseOsColors.MintBannerBorder,
            BaseOsColors.ForestGreen,
            "Demo Mode"
        )
        ConnectionMode.LIVE_UNREACHABLE -> Quad(
            BaseOsColors.AmberBg,
            BaseOsColors.AmberBorder,
            BaseOsColors.AmberFg,
            "Offline"
        )
    }

    val label = if (onClick != null) "$text ▾" else text
    val fg = if (mode == ConnectionMode.LIVE_UNREACHABLE) BaseOsColors.AmberFg else BaseOsColors.ForestGreen

    if (onClick != null) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(999.dp),
            color = bg,
            border = BorderStroke(1.dp, border),
            onClick = onClick
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dot))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
                    color = fg,
                    maxLines = 1
                )
            }
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(999.dp),
            color = bg,
            border = BorderStroke(1.dp, border)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dot))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
                    color = fg,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun NoSdBadge(
    label: String = "No SD",
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = BaseOsColors.AmberBg,
        border = BorderStroke(1.dp, BaseOsColors.AmberBorder)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = BaseOsColors.AmberFg
        )
    }
}

@Composable
fun SdRequiredChip(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = BaseOsColors.AmberBg,
        border = BorderStroke(1.dp, BaseOsColors.AmberBorder)
    ) {
        Text(
            text = "SD Required",
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium, fontSize = 10.sp),
            color = BaseOsColors.AmberFg
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
