package com.baseos.companion.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baseos.companion.ui.theme.BaseOsColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tactile spring-animated button supporting short tap + 550ms long-press (`hold=1`) with haptic feedback.
 */
@Composable
fun TactileKeyButton(
    onTap: () -> Unit,
    onHold: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    height: Dp = 46.dp,
    cornerRadius: Dp = 14.dp,
    containerColor: Color = BaseOsColors.SurfaceCard,
    contentColor: Color = BaseOsColors.InkPrimary,
    borderColor: Color = BaseOsColors.BorderSubtle,
    label: String,
    sublabel: String? = null
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 600f),
        label = "keyScale"
    )

    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .height(height)
            .scale(scale)
            .shadow(
                elevation = if (pressed) 0.5.dp else 2.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.06f),
                spotColor = Color.Black.copy(alpha = 0.08f)
            )
            .pointerInput(onTap, onHold) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        var holdFired = false
                        var holdJob: Job? = null
                        if (onHold != null) {
                            holdJob = scope.launch {
                                delay(550L)
                                holdFired = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onHold()
                            }
                        }
                        val released = tryAwaitRelease()
                        holdJob?.cancel()
                        pressed = false
                        if (released && !holdFired) {
                            onTap()
                        }
                    }
                )
            },
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = if (sublabel == null) 12.5.sp else 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = if (sublabel == null) 0.2.sp else 0.sp
                ),
                color = contentColor,
                maxLines = 1
            )
            if (sublabel != null) {
                Text(
                    text = sublabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (contentColor == Color.White) Color.White.copy(alpha = 0.8f) else BaseOsColors.InkSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Red #DC2626 button reserved strictly for SOS with an animated 1.5-second hold-to-trigger progress fill.
 */
@Composable
fun HoldForSosButton(
    sosActive: Boolean,
    onTriggered: () -> Unit,
    onCancelSos: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    var holding by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (holding) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "sosScale"
    )

    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .height(48.dp)
            .scale(scale)
            .shadow(3.dp, shape, ambientColor = BaseOsColors.SosRed.copy(alpha = 0.25f), spotColor = BaseOsColors.SosRed.copy(alpha = 0.30f))
            .clip(shape)
            .background(if (sosActive) Color(0xFFB91C1C) else BaseOsColors.SosRed)
            .pointerInput(sosActive) {
                detectTapGestures(
                    onPress = {
                        if (sosActive) {
                            val ok = tryAwaitRelease()
                            if (ok) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCancelSos()
                            }
                            return@detectTapGestures
                        }
                        holding = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val job = scope.launch {
                            progress.snapTo(0f)
                            progress.animateTo(1f, tween(durationMillis = 1500, easing = LinearEasing))
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onTriggered()
                            progress.snapTo(0f)
                        }
                        tryAwaitRelease()
                        holding = false
                        if (job.isActive) {
                            job.cancel()
                            scope.launch { progress.animateTo(0f, tween(180)) }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // Animated progress fill sweep
        if (progress.value > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(progress.value)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.28f))
            )
        }
        Text(
            text = when {
                sosActive -> "Tap to Cancel SOS"
                holding -> "Keep Holding…"
                else -> "Hold for SOS"
            },
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White
        )
    }
}

/**
 * Circular tactile D-pad arrow zone used inside the Remote Control wheel.
 */
@Composable
fun DpadArrowTarget(
    symbol: String,
    onTap: () -> Unit,
    onHold: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (pressed) BaseOsColors.ChipNeutral else Color.Transparent)
            .pointerInput(onTap, onHold) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        var held = false
                        val job = scope.launch {
                            delay(550L)
                            held = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onHold()
                        }
                        val ok = tryAwaitRelease()
                        job.cancel()
                        pressed = false
                        if (ok && !held) onTap()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            fontSize = 13.sp,
            color = BaseOsColors.InkPrimary
        )
    }
}
