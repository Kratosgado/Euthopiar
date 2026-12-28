package com.euthopiar.ui.tv

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.data.tv.TvPairUriData
import com.euthopiar.data.tv.TvPairUriParser
import com.euthopiar.data.tv.TvRemoteMode
import com.euthopiar.ui.components.EuthopiarSegmentOption
import com.euthopiar.ui.components.EuthopiarSegmentShape
import com.euthopiar.ui.components.EuthopiarSegmentSize
import com.euthopiar.ui.components.EuthopiarSegmentedControl
import com.euthopiar.ui.icons.LucideIcons
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.tabularNumbers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class DPadZone(val command: String) {
    UP("dpad_up"),
    DOWN("dpad_down"),
    LEFT("dpad_left"),
    RIGHT("dpad_right"),
    CENTER("dpad_center")
}

internal fun resolveDPadZone(
    dx: Float,
    dy: Float,
    centerRadiusPx: Float,
    outerRadiusPx: Float
): DPadZone? {
    val distance = hypot(dx, dy)
    if (distance > outerRadiusPx) return null
    if (distance <= centerRadiusPx) return DPadZone.CENTER

    val angleDeg = atan2(dy.toDouble(), dx.toDouble()) * (180.0 / PI)
    return when {
        angleDeg >= -45.0 && angleDeg < 45.0 -> DPadZone.RIGHT
        angleDeg >= 45.0 && angleDeg < 135.0 -> DPadZone.DOWN
        angleDeg >= -135.0 && angleDeg < -45.0 -> DPadZone.UP
        else -> DPadZone.LEFT
    }
}

@Composable
fun SculptedCircularDPad(
    onDirection: (String) -> Unit,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    val coroutineScope = rememberCoroutineScope()

    val currentOnDirection by rememberUpdatedState(onDirection)
    val currentOnSelect by rememberUpdatedState(onSelect)

    val outerDiameter = 228.dp
    val centerDiameter = 84.dp
    val density = LocalDensity.current
    val centerRadiusPx = with(density) { (centerDiameter / 2).toPx() }

    var activeZone by remember { mutableStateOf<DPadZone?>(null) }
    var lastDirectionalZone by remember { mutableStateOf<DPadZone?>(null) }

    val isDirectionalActive = activeZone != null && activeZone != DPadZone.CENTER
    val wedgeAlpha by animateFloatAsState(
        targetValue = if (isDirectionalActive) 1f else 0f,
        animationSpec = if (reduceMotion) {
            snap()
        } else {
            tween(
                durationMillis = if (isDirectionalActive) 85 else 160,
                easing = Motion.EaseOutQuint
            )
        },
        label = "dpadWedgeAlpha"
    )
    val okScale by animateFloatAsState(
        targetValue = if (activeZone == DPadZone.CENTER && !reduceMotion) 0.93f else 1f,
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringPress,
        label = "dpadOkScale"
    )

    // Machined dark rim gradient anchored to V3 slab (#1C1C1E) & recessed well (#121214)
    val rimBrush = remember(isAmoled) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF252528),
                SettingsV3Tokens.slab(isAmoled),
                SettingsV3Tokens.well(isAmoled)
            )
        )
    }
    val rimBorderBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.05f),
                Color.Black.copy(alpha = 0.32f)
            )
        )
    }
    val okDiscBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xFFEBEBF0)
            )
        )
    }

    fun startRepeatJob(zone: DPadZone): Job = coroutineScope.launch {
        delay(360L)
        while (isActive) {
            currentOnDirection(zone.command)
            try {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } catch (_: Exception) {}
            delay(130L)
        }
    }

    Box(
        modifier = modifier
            .size(outerDiameter)
            .clip(CircleShape)
            .background(rimBrush, CircleShape)
            .border(1.dp, rimBorderBrush, CircleShape)
            .pointerInput(centerRadiusPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val actualOuterRadiusPx = minOf(size.width, size.height) / 2f
                    val downZone = resolveDPadZone(
                        dx = down.position.x - cx,
                        dy = down.position.y - cy,
                        centerRadiusPx = centerRadiusPx,
                        outerRadiusPx = actualOuterRadiusPx
                    ) ?: return@awaitEachGesture

                    down.consume()
                    var currentZone = downZone
                    var movedFromDownZone = false
                    var releasedNormally = false
                    activeZone = downZone

                    if (downZone == DPadZone.CENTER) {
                        try {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        } catch (_: Exception) {}
                    } else {
                        lastDirectionalZone = downZone
                        try {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        } catch (_: Exception) {}
                        currentOnDirection(downZone.command)
                    }

                    var repeatJob: Job? = if (downZone != DPadZone.CENTER) {
                        startRepeatJob(downZone)
                    } else null

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val pointer = event.changes.firstOrNull { it.id == down.id }
                            if (pointer == null) break
                            if (!pointer.pressed) {
                                releasedNormally = true
                                break
                            }
                            pointer.consume()
                            val dx = pointer.position.x - cx
                            val dy = pointer.position.y - cy
                            val dist = hypot(dx, dy)
                            if (dist > actualOuterRadiusPx * 1.30f) break

                            // Drag-slide across zones seamlessly without locking to the initial down zone
                            val nextZone = resolveDPadZone(
                                dx = dx,
                                dy = dy,
                                centerRadiusPx = centerRadiusPx,
                                outerRadiusPx = actualOuterRadiusPx * 1.30f
                            ) ?: break

                            if (nextZone != currentZone) {
                                repeatJob?.cancel()
                                repeatJob = null
                                movedFromDownZone = true
                                currentZone = nextZone
                                activeZone = nextZone
                                try {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } catch (_: Exception) {}

                                if (nextZone != DPadZone.CENTER) {
                                    lastDirectionalZone = nextZone
                                    currentOnDirection(nextZone.command)
                                    repeatJob = startRepeatJob(nextZone)
                                }
                            }
                        }

                        if (
                            releasedNormally &&
                            downZone == DPadZone.CENTER &&
                            currentZone == DPadZone.CENTER &&
                            !movedFromDownZone
                        ) {
                            try {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } catch (_: Exception) {}
                            currentOnSelect()
                        }
                    } finally {
                        repeatJob?.cancel()
                        activeZone = null
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Recessed hardware ring detail, subtle diagonal sector ticks, and active quadrant arc
        Canvas(modifier = Modifier.fillMaxSize()) {
            val outerR = minOf(size.width, size.height) / 2f
            val innerR = centerRadiusPx.coerceAtMost(outerR * 0.6f)
            val trackWidth = (outerR - innerR).coerceAtLeast(1f)
            val midR = (outerR + innerR) / 2f
            val grooveR = innerR + 4.dp.toPx()

            // Subtle inner top bevel around outer rim
            drawCircle(
                color = Color.White.copy(alpha = 0.045f),
                radius = outerR - 1.5.dp.toPx(),
                style = Stroke(width = 1.dp.toPx())
            )

            // Active quadrant annular illumination
            val z = if (isDirectionalActive) activeZone else lastDirectionalZone
            if (z != null && z != DPadZone.CENTER && wedgeAlpha > 0.005f) {
                val startAngle = when (z) {
                    DPadZone.RIGHT -> -45f
                    DPadZone.DOWN -> 45f
                    DPadZone.LEFT -> 135f
                    DPadZone.UP -> -135f
                    DPadZone.CENTER -> 0f
                }
                drawArc(
                    color = Color.White.copy(alpha = 0.14f * wedgeAlpha),
                    startAngle = startAngle,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(size.width / 2f - midR, size.height / 2f - midR),
                    size = Size(midR * 2f, midR * 2f),
                    style = Stroke(width = trackWidth, cap = StrokeCap.Butt)
                )
            }

            // Quiet milled diagonal sector lines (45° / 135° / 225° / 315°)
            val lineInner = grooveR + 8.dp.toPx()
            val lineOuter = outerR - 14.dp.toPx()
            val center = Offset(size.width / 2f, size.height / 2f)
            if (lineOuter > lineInner) {
                val angles = doubleArrayOf(45.0, 135.0, 225.0, 315.0)
                for (deg in angles) {
                    val rad = Math.toRadians(deg)
                    val start = Offset(
                        x = center.x + (cos(rad) * lineInner).toFloat(),
                        y = center.y + (sin(rad) * lineInner).toFloat()
                    )
                    val end = Offset(
                        x = center.x + (cos(rad) * lineOuter).toFloat(),
                        y = center.y + (sin(rad) * lineOuter).toFloat()
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.045f),
                        start = start,
                        end = end,
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Recessed concentric dark socket ring around OK disc
            drawCircle(
                color = Color.Black.copy(alpha = 0.45f),
                radius = grooveR,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = grooveR + 1.5.dp.toPx(),
                style = Stroke(width = 0.75.dp.toPx())
            )
        }

        // Directional Chevrons at N / S / E / W (decorative; TalkBack uses semantic overlays below)
        DPadChevron(
            icon = Icons.Outlined.KeyboardArrowUp,
            active = activeZone == DPadZone.UP,
            reduceMotion = reduceMotion,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 18.dp)
        )
        DPadChevron(
            icon = Icons.Outlined.KeyboardArrowDown,
            active = activeZone == DPadZone.DOWN,
            reduceMotion = reduceMotion,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp)
        )
        DPadChevron(
            icon = Icons.Outlined.KeyboardArrowLeft,
            active = activeZone == DPadZone.LEFT,
            reduceMotion = reduceMotion,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 18.dp)
        )
        DPadChevron(
            icon = Icons.Outlined.KeyboardArrowRight,
            active = activeZone == DPadZone.RIGHT,
            reduceMotion = reduceMotion,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 18.dp)
        )

        // Recessed socket shadow under the raised pure white OK disc
        Box(
            modifier = Modifier
                .size(centerDiameter + 4.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.34f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(centerDiameter)
                    .graphicsLayer {
                        scaleX = okScale
                        scaleY = okScale
                    }
                    .clip(CircleShape)
                    .background(okDiscBrush, CircleShape)
                    .border(
                        width = 1.dp,
                        color = Color.Black.copy(alpha = 0.14f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "OK",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 0.2.sp,
                        color = SettingsV3Tokens.DarkInk
                    ),
                    modifier = Modifier.clearAndSetSemantics {}
                )
            }
        }

        // TalkBack semantic buttons (do not intercept touch events from drag-slide pointerInput)
        DPadSemanticZone(
            label = "Up",
            actionLabel = "Move up",
            onActivate = { currentOnDirection(DPadZone.UP.command) },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 4.dp)
                .size(64.dp)
        )
        DPadSemanticZone(
            label = "Down",
            actionLabel = "Move down",
            onActivate = { currentOnDirection(DPadZone.DOWN.command) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp)
                .size(64.dp)
        )
        DPadSemanticZone(
            label = "Left",
            actionLabel = "Move left",
            onActivate = { currentOnDirection(DPadZone.LEFT.command) },
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 4.dp)
                .size(64.dp)
        )
        DPadSemanticZone(
            label = "Right",
            actionLabel = "Move right",
            onActivate = { currentOnDirection(DPadZone.RIGHT.command) },
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 4.dp)
                .size(64.dp)
        )
        DPadSemanticZone(
            label = "OK, select",
            actionLabel = "Select",
            onActivate = { currentOnSelect() },
            modifier = Modifier
                .align(Alignment.Center)
                .size(centerDiameter)
        )
    }
}

@Composable
private fun DPadSemanticZone(
    label: String,
    actionLabel: String,
    onActivate: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.semantics {
            contentDescription = label
            role = Role.Button
            onClick(label = actionLabel) {
                onActivate()
                true
            }
        }
    )
}

@Composable
private fun DPadChevron(
    icon: ImageVector,
    active: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val tint by animateColorAsState(
        targetValue = if (active) SettingsV3Tokens.IconTint else SettingsV3Tokens.IconTint.copy(alpha = 0.80f),
        animationSpec = if (reduceMotion) snap() else tween(110, easing = Motion.EaseOutQuint),
        label = "dpadChevronTint"
    )
    val scale by animateFloatAsState(
        targetValue = if (active && !reduceMotion) 1.14f else 1f,
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringPress,
        label = "dpadChevronScale"
    )
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = modifier
            .size(28.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    )
}

@Composable
fun GestureTrackpadSurface(
    onDirection: (String) -> Unit,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    val density = LocalDensity.current
    val stepPx = with(density) { 44.dp.toPx() }

    val currentOnDirection by rememberUpdatedState(onDirection)
    val currentOnSelect by rememberUpdatedState(onSelect)

    var lastPulseDirection by remember { mutableStateOf<DPadZone?>(null) }
    val shape = RoundedCornerShape(20.dp)
    val fillBrush = remember(isAmoled) {
        Brush.verticalGradient(
            colors = listOf(
                SettingsV3Tokens.well(isAmoled),
                Color(0xFF151518)
            )
        )
    }

    val hintAlpha by animateFloatAsState(
        targetValue = if (lastPulseDirection != null) 0.40f else 1f,
        animationSpec = if (reduceMotion) snap() else tween(160, easing = Motion.EaseOutQuint),
        label = "trackpadHintAlpha"
    )

    LaunchedEffect(lastPulseDirection) {
        if (lastPulseDirection != null) {
            delay(180L)
            lastPulseDirection = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(228.dp)
            .clip(shape)
            .background(fillBrush, shape)
            .border(1.dp, SettingsV3Tokens.HairlineStrong, shape)
            .semantics {
                contentDescription = "TV touchpad. Double tap to select."
                role = Role.Button
                onClick(label = "Select") {
                    currentOnSelect()
                    true
                }
                customActions = listOf(
                    CustomAccessibilityAction("Move up") {
                        currentOnDirection(DPadZone.UP.command)
                        true
                    },
                    CustomAccessibilityAction("Move down") {
                        currentOnDirection(DPadZone.DOWN.command)
                        true
                    },
                    CustomAccessibilityAction("Move left") {
                        currentOnDirection(DPadZone.LEFT.command)
                        true
                    },
                    CustomAccessibilityAction("Move right") {
                        currentOnDirection(DPadZone.RIGHT.command)
                        true
                    }
                )
            }
            .pointerInput(stepPx) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val downPos = down.position
                    var movedBeyondSlop = false
                    var accX = 0f
                    var accY = 0f

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val pointer = event.changes.firstOrNull { it.id == down.id }
                        if (pointer == null || !pointer.pressed) break
                        val delta = pointer.positionChange()
                        pointer.consume()

                        if (!movedBeyondSlop) {
                            val totalDx = pointer.position.x - downPos.x
                            val totalDy = pointer.position.y - downPos.y
                            if (hypot(totalDx, totalDy) > touchSlop) {
                                movedBeyondSlop = true
                                accX = totalDx
                                accY = totalDy
                            }
                        } else {
                            accX += delta.x
                            accY += delta.y
                        }

                        if (movedBeyondSlop) {
                            while (abs(accX) >= stepPx || abs(accY) >= stepPx) {
                                if (abs(accX) >= abs(accY)) {
                                    if (accX > 0f) {
                                        accX -= stepPx
                                        lastPulseDirection = DPadZone.RIGHT
                                        currentOnDirection(DPadZone.RIGHT.command)
                                    } else {
                                        accX += stepPx
                                        lastPulseDirection = DPadZone.LEFT
                                        currentOnDirection(DPadZone.LEFT.command)
                                    }
                                    accY *= 0.35f
                                } else {
                                    if (accY > 0f) {
                                        accY -= stepPx
                                        lastPulseDirection = DPadZone.DOWN
                                        currentOnDirection(DPadZone.DOWN.command)
                                    } else {
                                        accY += stepPx
                                        lastPulseDirection = DPadZone.UP
                                        currentOnDirection(DPadZone.UP.command)
                                    }
                                    accX *= 0.35f
                                }
                                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                            }
                        }
                    }

                    if (!movedBeyondSlop) {
                        lastPulseDirection = DPadZone.CENTER
                        try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                        currentOnSelect()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Minimal directional affordance micro-dots
        TrackpadPulseDot(
            active = lastPulseDirection == DPadZone.UP,
            baseSize = 4.dp,
            activeSize = 7.dp,
            inactiveColor = SettingsV3Tokens.TextMuted.copy(alpha = 0.7f),
            reduceMotion = reduceMotion,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp)
        )
        TrackpadPulseDot(
            active = lastPulseDirection == DPadZone.DOWN,
            baseSize = 4.dp,
            activeSize = 7.dp,
            inactiveColor = SettingsV3Tokens.TextMuted.copy(alpha = 0.7f),
            reduceMotion = reduceMotion,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        )
        TrackpadPulseDot(
            active = lastPulseDirection == DPadZone.LEFT,
            baseSize = 4.dp,
            activeSize = 7.dp,
            inactiveColor = SettingsV3Tokens.TextMuted.copy(alpha = 0.7f),
            reduceMotion = reduceMotion,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 16.dp)
        )
        TrackpadPulseDot(
            active = lastPulseDirection == DPadZone.RIGHT,
            baseSize = 4.dp,
            activeSize = 7.dp,
            inactiveColor = SettingsV3Tokens.TextMuted.copy(alpha = 0.7f),
            reduceMotion = reduceMotion,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp)
        )

        // Quiet center hint + tap pulse dot so the touchpad feels intentional, never blank
        Box(contentAlignment = Alignment.Center) {
            TrackpadPulseDot(
                active = lastPulseDirection == DPadZone.CENTER,
                baseSize = 6.dp,
                activeSize = 18.dp,
                inactiveColor = Color.Transparent,
                reduceMotion = reduceMotion
            )
            Text(
                text = "Swipe to move · Tap to select",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = SettingsV3Tokens.TextMuted
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = Dimens.spacing24)
                    .graphicsLayer { alpha = hintAlpha }
                    .clearAndSetSemantics {}
            )
        }
    }
}

@Composable
private fun TrackpadPulseDot(
    active: Boolean,
    baseSize: Dp,
    activeSize: Dp,
    inactiveColor: Color,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val dotColor by animateColorAsState(
        targetValue = if (active) Color.White else inactiveColor,
        animationSpec = if (reduceMotion) snap() else tween(140, easing = Motion.EaseOutQuint),
        label = "trackpadDotColor"
    )
    val scale by animateFloatAsState(
        targetValue = if (active && !reduceMotion) (activeSize / baseSize) else 1f,
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringPress,
        label = "trackpadDotScale"
    )
    Box(
        modifier = modifier
            .size(baseSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(dotColor)
    )
}

@Composable
fun TvRemoteModeToggle(
    mode: TvRemoteMode,
    onModeSelected: (TvRemoteMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = remember {
        listOf(
            EuthopiarSegmentOption(value = TvRemoteMode.DPAD, label = "D-Pad"),
            EuthopiarSegmentOption(value = TvRemoteMode.TOUCHPAD, label = "Touchpad")
        )
    }
    EuthopiarSegmentedControl(
        options = options,
        selectedValue = mode,
        onSelect = onModeSelected,
        modifier = modifier.width(208.dp),
        shape = EuthopiarSegmentShape.PILL,
        size = EuthopiarSegmentSize.REGULAR,
        equalWidth = true,
        selectionRole = Role.Tab
    )
}

@Composable
fun TvVolumeRockerBar(
    onCommand: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isAmoled = LocalAmoledMode.current

    Row(
        modifier = modifier
            .height(52.dp)
            .clip(CircleShape)
            .background(SettingsV3Tokens.slab(isAmoled), CircleShape)
            .border(1.dp, SettingsV3Tokens.HairlineStrong, CircleShape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RepeatableVolumeSegment(
            icon = LucideIcons.VolumeDown,
            label = "Vol -",
            contentDescription = "Volume Down",
            repeatable = true,
            onTrigger = { onCommand("volume_down") },
            modifier = Modifier.weight(1f).fillMaxHeight()
        )
        Box(
            modifier = Modifier
                .width(0.75.dp)
                .height(22.dp)
                .background(SettingsV3Tokens.Divider)
        )
        RepeatableVolumeSegment(
            icon = LucideIcons.VolumeMute,
            label = "Mute",
            contentDescription = "Mute TV",
            repeatable = false,
            onTrigger = { onCommand("volume_mute") },
            modifier = Modifier.weight(0.9f).fillMaxHeight()
        )
        Box(
            modifier = Modifier
                .width(0.75.dp)
                .height(22.dp)
                .background(SettingsV3Tokens.Divider)
        )
        RepeatableVolumeSegment(
            icon = LucideIcons.VolumeUp,
            label = "Vol +",
            contentDescription = "Volume Up",
            repeatable = true,
            onTrigger = { onCommand("volume_up") },
            modifier = Modifier.weight(1f).fillMaxHeight()
        )
    }
}

@Composable
private fun RepeatableVolumeSegment(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    repeatable: Boolean,
    onTrigger: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val currentOnTrigger by rememberUpdatedState(onTrigger)
    var pressed by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
            .background(if (pressed) Color.White.copy(alpha = 0.10f) else Color.Transparent)
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
                role = Role.Button
                onClick(label = contentDescription) {
                    currentOnTrigger()
                    true
                }
            }
            .pointerInput(repeatable) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                    currentOnTrigger()
                    val job = if (repeatable) {
                        coroutineScope.launch {
                            delay(320L)
                            while (isActive) {
                                currentOnTrigger()
                                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                delay(140L)
                            }
                        }
                    } else null
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val p = event.changes.firstOrNull { it.id == down.id }
                            if (p == null || !p.pressed) break
                            p.consume()
                        }
                    } finally {
                        job?.cancel()
                        pressed = false
                    }
                }
            },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SettingsV3Tokens.IconTint,
            modifier = Modifier.size(Dimens.iconS)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                color = SettingsV3Tokens.TextPrimary
            ),
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}

@Composable
fun TvPinOtpInput(
    pin: String,
    onPinChange: (String) -> Unit,
    onComplete: (String) -> Unit,
    onQrUriPasted: (TvPairUriData) -> Unit,
    autoFocus: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isAmoled = LocalAmoledMode.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            delay(120L)
            runCatching { focusRequester.requestFocus() }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.minTouchTarget)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "Enter 6-digit TV pairing PIN",
                onClick = { runCatching { focusRequester.requestFocus() } }
            )
    ) {
        // Hidden input field captures keyboard + paste cleanly with full TalkBack semantics
        BasicTextField(
            value = pin,
            onValueChange = { raw ->
                val uriParsed = TvPairUriParser.parse(raw)
                if (uriParsed != null) {
                    onQrUriPasted(uriParsed)
                    return@BasicTextField
                }
                val digits = raw.filter { it.isDigit() }.take(6)
                onPinChange(digits)
                if (digits.length == 6 && digits != pin) {
                    onComplete(digits)
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (pin.length == 6) onComplete(pin)
                }
            ),
            cursorBrush = SolidColor(Color.Transparent),
            modifier = Modifier
                .size(1.dp)
                .alpha(0f)
                .focusRequester(focusRequester)
                .semantics {
                    contentDescription = "6-digit TV pairing PIN"
                    stateDescription = "${pin.length} of 6 digits entered"
                }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (index in 0 until 6) {
                if (index == 3) {
                    Spacer(modifier = Modifier.width(Dimens.spacing4))
                }
                val ch = pin.getOrNull(index)?.toString().orEmpty()
                val isCurrent = index == pin.length.coerceAtMost(5)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(SettingsV3Tokens.ControlShape)
                        .background(
                            if (ch.isNotEmpty()) Color.White.copy(alpha = 0.08f)
                            else SettingsV3Tokens.well(isAmoled)
                        )
                        .border(
                            width = 1.dp,
                            color = when {
                                isCurrent -> Color.White.copy(alpha = 0.65f)
                                ch.isNotEmpty() -> SettingsV3Tokens.HairlineStrong
                                else -> SettingsV3Tokens.Hairline
                            },
                            shape = SettingsV3Tokens.ControlShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = ch.ifEmpty { "·" },
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp,
                            color = if (ch.isNotEmpty()) SettingsV3Tokens.TextPrimary else SettingsV3Tokens.TextMuted
                        ).tabularNumbers()
                    )
                }
            }
        }
    }
}
