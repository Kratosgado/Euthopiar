package com.euthopiar.ui.gifts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private val EaseOutQuint = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
private val EasePop = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
private val VaultCardShape = RoundedCornerShape(14.dp)
private val MintEmerald = Color(0xFF34D399)
private val MintSoft = Color(0xFF6EE7B7)
private val IceTint = Color(0xFFBAE6FD)
private val ConfettiPalette = listOf(
    Color(0xFF34D399),
    Color(0xFF6EE7B7),
    Color(0xFF7DD3FC),
    Color(0xFFFFFFFF),
    Color(0xFFC4B5FD),
    Color(0xFFFDE047),
)

private enum class VaultGiftPhase { IDLE, HOLDING, BURST, OPENED }

class VaultConfettiParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val g: Float,
    val drag: Float,
    val w: Float,
    val h: Float,
    var rot: Float,
    val vrot: Float,
    var flip: Float,
    val vflip: Float,
    val maxLife: Float,
    val color: Color,
    val shape: Int, // 0 = ribbon, 1 = diamond, 2 = 4-pt spark, 3 = dot
    var life: Float = 0f,
)

/**
 * Shared overlay controller so confetti ribbons, diamonds, stars & spark dots escape freely
 * outside the 88dp gift card and arc cleanly across the full Settings screen.
 */
class VaultGiftBurstController {
    internal val particles = mutableStateListOf<VaultConfettiParticle>()
    internal var tick by mutableIntStateOf(0)
        private set
    private var running = false

    fun trigger(cubeOriginPx: Offset, discOriginPx: Offset, density: Float) {
        particles.clear()
        val rng = Random(System.nanoTime())
        // 36 ballistic ribbons, diamonds & 4-pt stars arching across the dark OLED screen
        for (i in 0 until 36) {
            val r1 = rng.nextFloat()
            val r2 = rng.nextFloat()
            val r3 = rng.nextFloat()
            val angle = (-PI * 0.66 + r1 * PI * 0.54).toFloat()
            val speed = (220f + r2 * 330f) * density
            val shape = when {
                i % 6 == 0 -> 2
                i % 4 == 0 -> 1
                else -> 0
            }
            particles.add(
                VaultConfettiParticle(
                    x = cubeOriginPx.x + (r3 - 0.5f) * 16f * density,
                    y = cubeOriginPx.y,
                    vx = cos(angle) * speed * (0.9f + r3 * 0.35f),
                    vy = sin(angle) * speed - 95f * density,
                    g = (520f + r2 * 180f) * density,
                    drag = 0.982f,
                    w = (if (shape == 0) 8.5f + r3 * 4.5f else if (shape == 2) 9.5f else 6.5f) * density,
                    h = (if (shape == 0) 3.8f + r1 * 1.4f else if (shape == 2) 9.5f else 6.5f) * density,
                    rot = r1 * 360f,
                    vrot = (r2 - 0.5f) * 520f,
                    flip = r3 * 6.28f,
                    vflip = 8f + r1 * 10f,
                    maxLife = 0.85f + r2 * 0.45f,
                    color = ConfettiPalette[i % ConfettiPalette.size],
                    shape = shape,
                )
            )
        }
        // 14 radial mint/white/ice sparks exploding off the emerald tick circle
        for (j in 0 until 14) {
            val ang = (j / 14f) * (2f * PI.toFloat()) + rng.nextFloat() * 0.25f
            val spd = (115f + if (j % 2 == 0) 78f else 34f) * density
            particles.add(
                VaultConfettiParticle(
                    x = discOriginPx.x,
                    y = discOriginPx.y,
                    vx = cos(ang) * spd,
                    vy = sin(ang) * spd,
                    g = 110f * density,
                    drag = 0.92f,
                    w = (if (j % 2 == 0) 5.0f else 3.4f) * density,
                    h = (if (j % 2 == 0) 5.0f else 3.4f) * density,
                    rot = ang * 57.2958f,
                    vrot = 180f,
                    flip = 0f,
                    vflip = 0f,
                    maxLife = 0.56f,
                    color = when {
                        j % 3 == 0 -> Color.White
                        j % 2 == 0 -> MintEmerald
                        else -> Color(0xFF7DD3FC)
                    },
                    shape = if (j % 3 == 0) 2 else 3,
                )
            )
        }
        tick++
    }

    internal suspend fun runPhysicsLoop() {
        if (running) return
        running = true
        try {
            var lastNs = 0L
            while (particles.isNotEmpty()) {
                val frameNs = withFrameNanos { it }
                if (lastNs == 0L) {
                    lastNs = frameNs
                    continue
                }
                val dt = ((frameNs - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNs = frameNs
                val iter = particles.listIterator()
                while (iter.hasNext()) {
                    val q = iter.next()
                    q.life += dt
                    if (q.life >= q.maxLife) {
                        iter.remove()
                    } else {
                        val dragStep = q.drag.pow(dt * 60f)
                        q.vx *= dragStep
                        q.vy = q.vy * dragStep + q.g * dt
                        q.x += q.vx * dt
                        q.y += q.vy * dt
                        q.rot += q.vrot * dt
                        q.flip += q.vflip * dt
                    }
                }
                tick++
            }
        } finally {
            running = false
        }
    }
}

@Composable
fun rememberVaultGiftBurstController(): VaultGiftBurstController = remember { VaultGiftBurstController() }

/**
 * Full-screen non-interactive confetti overlay. Mount at the Settings root `Box` so particles
 * erupt out of the gift card freely across the banner and header.
 */
@Composable
fun VaultGiftConfettiOverlay(
    controller: VaultGiftBurstController,
    modifier: Modifier = Modifier,
) {
    val activeCount = controller.particles.size
    LaunchedEffect(activeCount > 0) {
        if (activeCount > 0) controller.runPhysicsLoop()
    }
    if (activeCount == 0) return

    Canvas(modifier = modifier.fillMaxSize()) {
        @Suppress("UNUSED_EXPRESSION")
        controller.tick
        for (q in controller.particles) {
            val k = (q.life / q.maxLife).coerceIn(0f, 1f)
            val alpha = if (k < 0.10f) k / 0.10f else (1f - ((k - 0.10f) / 0.90f).pow(1.7f)).coerceIn(0f, 1f)
            translate(left = q.x, top = q.y) {
                rotate(degrees = q.rot, pivot = Offset.Zero) {
                    when (q.shape) {
                        0 -> {
                            val sy = abs(cos(q.flip)).coerceAtLeast(0.24f)
                            scale(scaleX = 1f, scaleY = sy, pivot = Offset.Zero) {
                                drawRect(
                                    color = q.color.copy(alpha = alpha),
                                    topLeft = Offset(-q.w * 0.5f, -q.h * 0.5f),
                                    size = Size(q.w, q.h),
                                )
                            }
                        }
                        1 -> {
                            val path = Path().apply {
                                moveTo(0f, -q.h * 0.72f)
                                lineTo(q.w * 0.58f, 0f)
                                lineTo(0f, q.h * 0.72f)
                                lineTo(-q.w * 0.58f, 0f)
                                close()
                            }
                            drawPath(path = path, color = q.color.copy(alpha = alpha))
                        }
                        2 -> {
                            val r = q.w * 0.55f
                            val ri = r * 0.24f
                            val path = Path().apply {
                                moveTo(0f, -r); lineTo(ri, -ri); lineTo(r, 0f); lineTo(ri, ri)
                                lineTo(0f, r); lineTo(-ri, ri); lineTo(-r, 0f); lineTo(-ri, -ri)
                                close()
                            }
                            drawPath(path = path, color = q.color.copy(alpha = alpha))
                        }
                        else -> drawCircle(
                            color = q.color.copy(alpha = alpha),
                            radius = q.w * 0.5f,
                            center = Offset.Zero,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Quiet obsidian 3D Vault Gift Card shown ONLY when [unopenedCount] > 0.
 *
 * Design & motion parity with approved v6 spec:
 * - Strict 2-line sentence-case copy (`New gift` / `2 new gifts`, `Hold to open` -> `Keep holding` -> `Almost open` -> `Opened`).
 * - Single progression indicator: orbital progress arc around lock -> open-lock (72%) -> drawn emerald tick (100%).
 * - Smoked-glass 3D isometric cube with recessed cavity, glowing Play+E crest, squash/rattle, lid flip escape,
 *   3-ring emerald shockwave, diagonal enamel sheen, 8 radial needles, Android haptics, and physics confetti.
 */
@Composable
fun VaultGiftDropCard(
    unopenedCount: Int,
    burstController: VaultGiftBurstController,
    onHoldActiveChanged: (Boolean) -> Unit,
    onOpenGiftBox: () -> Unit,
    modifier: Modifier = Modifier,
    rootOffsetPx: Offset = Offset.Zero,
) {
    val reduceMotion = LocalReduceMotion.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var phase by remember { mutableStateOf(VaultGiftPhase.IDLE) }
    var latched by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val burstProgress = remember { Animatable(0f) }
    val tickDrawProgress = remember { Animatable(0f) }
    val discScale = remember { Animatable(1f) }
    val lidNudge = remember { Animatable(0f) }
    val rattleClock = remember { Animatable(0f) }

    var cubeCenterInRoot by remember { mutableStateOf(Offset.Zero) }
    var discCenterInRoot by remember { mutableStateOf(Offset.Zero) }

    // Quiet directional rim glint every 7s (pauses during hold / reduced motion)
    val rimProgress = if (reduceMotion || phase != VaultGiftPhase.IDLE) {
        0f
    } else {
        val inf = rememberInfiniteTransition(label = "vaultRimGlint")
        val v by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart),
            label = "vaultRimSweep",
        )
        v
    }

    fun triggerUnwrap() {
        if (phase == VaultGiftPhase.BURST || phase == VaultGiftPhase.OPENED || unopenedCount <= 0) return
        phase = VaultGiftPhase.BURST
        onHoldActiveChanged(false)
        try { haptic.performHapticFeedback(HapticFeedbackType.Confirm) } catch (_: Throwable) {}

        scope.launch {
            progress.snapTo(1f)
            if (!reduceMotion) {
                burstController.trigger(
                    cubeOriginPx = cubeCenterInRoot - rootOffsetPx,
                    discOriginPx = discCenterInRoot - rootOffsetPx,
                    density = density.density,
                )
                launch {
                    discScale.snapTo(0.76f)
                    discScale.animateTo(1.26f, tween(170, easing = EasePop))
                    discScale.animateTo(0.92f, tween(120, easing = EaseOutQuint))
                    discScale.animateTo(1.0f, tween(160, easing = EaseOutQuint))
                }
                launch {
                    tickDrawProgress.snapTo(0f)
                    delay(85)
                    tickDrawProgress.animateTo(1f, tween(290, easing = EaseOutQuint))
                }
                burstProgress.snapTo(0f)
                burstProgress.animateTo(1f, tween(680, easing = EaseOutQuint))
            } else {
                tickDrawProgress.snapTo(1f)
                burstProgress.snapTo(1f)
                delay(180)
            }
            phase = VaultGiftPhase.OPENED
            delay(if (reduceMotion) 120L else 280L)
            onOpenGiftBox()
            // Reset cleanly after handing off so returning with remaining gifts shows a fresh sealed box
            delay(350L)
            phase = VaultGiftPhase.IDLE
            latched = false
            progress.snapTo(0f)
            burstProgress.snapTo(0f)
            tickDrawProgress.snapTo(0f)
            discScale.snapTo(1f)
        }
    }

    AnimatedVisibility(
        visible = unopenedCount > 0,
        enter = if (reduceMotion) fadeIn(snap()) else {
            expandVertically(tween(240, easing = EaseOutQuint)) + fadeIn(tween(180, easing = EaseOutQuint))
        },
        exit = if (reduceMotion) fadeOut(snap()) else {
            shrinkVertically(tween(220, easing = EaseOutQuint)) + fadeOut(tween(160, easing = EaseOutQuint))
        },
        modifier = modifier.fillMaxWidth(),
    ) {
        val p = progress.value.coerceIn(0f, 1f)
        val bp = burstProgress.value.coerceIn(0f, 1f)
        val isHolding = phase == VaultGiftPhase.HOLDING
        val isBurstOrOpen = phase == VaultGiftPhase.BURST || phase == VaultGiftPhase.OPENED

        val cardScale = when {
            reduceMotion -> 1f
            phase == VaultGiftPhase.BURST -> {
                if (bp < 0.16f) 0.968f + (bp / 0.16f) * 0.048f
                else if (bp < 0.42f) 1.016f - ((bp - 0.16f) / 0.26f) * 0.020f
                else 0.996f + ((bp - 0.42f) / 0.58f) * 0.004f
            }
            isHolding -> 1f - (p * 4.5f).coerceAtMost(1f) * 0.022f
            else -> 1f
        }

        val titleText = when {
            isBurstOrOpen -> "Opened"
            unopenedCount == 1 -> "New gift"
            else -> "$unopenedCount new gifts"
        }
        val subtitleText = when {
            isBurstOrOpen -> if (unopenedCount > 1) "${unopenedCount - 1} left" else "Ready to view"
            reduceMotion -> "Tap to open"
            latched -> "Almost open"
            isHolding -> "Keep holding"
            else -> "Hold to open"
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                    clip = false
                }
                .semantics {
                    role = Role.Button
                    contentDescription = if (unopenedCount == 1) "New gift. Open." else "$unopenedCount new gifts. Open."
                    onClick(label = "Open gift") {
                        triggerUnwrap()
                        true
                    }
                }
                .then(
                    if (reduceMotion) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { triggerUnwrap() },
                        )
                    } else {
                        Modifier.pointerInput(unopenedCount, phase) {
                            if (phase == VaultGiftPhase.BURST || phase == VaultGiftPhase.OPENED) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                                val downTime = System.currentTimeMillis()
                                val startPos = down.position
                                phase = VaultGiftPhase.HOLDING
                                onHoldActiveChanged(true)
                                val holdJob = scope.launch {
                                    val startP = progress.value
                                    val remainingMs = ((1f - startP) * 580f).toInt().coerceAtLeast(60)
                                    launch {
                                        rattleClock.snapTo(0f)
                                        rattleClock.animateTo(1f, tween(remainingMs, easing = LinearEasing))
                                    }
                                    progress.animateTo(1f, tween(remainingMs, easing = LinearEasing)) {
                                        if (value >= 0.72f && !latched) {
                                            latched = true
                                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                                            launch {
                                                discScale.animateTo(1.16f, tween(110, easing = EasePop))
                                                discScale.animateTo(1.0f, tween(110, easing = EaseOutQuint))
                                            }
                                        }
                                    }
                                    if (progress.value >= 0.999f) {
                                        triggerUnwrap()
                                    }
                                }

                                var cancelledByMove = false
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) break
                                    if (abs(change.position.y - startPos.y) > with(density) { 48.dp.toPx() }) {
                                        cancelledByMove = true
                                        break
                                    }
                                }

                                if (phase == VaultGiftPhase.HOLDING) {
                                    holdJob.cancel()
                                    onHoldActiveChanged(false)
                                    val heldMs = System.currentTimeMillis() - downTime
                                    if (heldMs < 185L && !cancelledByMove) {
                                        phase = VaultGiftPhase.IDLE
                                        latched = false
                                        scope.launch {
                                            progress.animateTo(0f, tween(120, easing = EaseOutQuint))
                                        }
                                        scope.launch {
                                            lidNudge.snapTo(0f)
                                            lidNudge.animateTo(1f, tween(120, easing = EaseOutQuint))
                                            lidNudge.animateTo(0f, tween(180, easing = EaseOutQuint))
                                        }
                                    } else {
                                        phase = VaultGiftPhase.IDLE
                                        scope.launch {
                                            progress.animateTo(0f, tween(200, easing = EaseOutQuint)) {
                                                if (value < 0.72f && latched) latched = false
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                )
        ) {
            // Card surface layer (clips background glow & rim glint only; cube & halos escape freely!)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(VaultCardShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF17181F), Color(0xFF0D0E12), Color(0xFF131319))
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = when {
                            isBurstOrOpen -> MintEmerald.copy(alpha = 0.44f)
                            latched -> IceTint.copy(alpha = 0.42f)
                            isHolding -> Color.White.copy(alpha = 0.24f)
                            else -> Color.White.copy(alpha = 0.12f)
                        },
                        shape = VaultCardShape,
                    )
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val glowStrength = if (isBurstOrOpen) 0.56f else 0.26f + p * 0.40f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFD2E4FF).copy(alpha = glowStrength * 0.42f), Color.Transparent),
                            center = Offset(44.dp.toPx(), size.height * 0.5f),
                            radius = 96.dp.toPx(),
                        ),
                        radius = 96.dp.toPx(),
                        center = Offset(44.dp.toPx(), size.height * 0.5f),
                    )
                    if (isBurstOrOpen) {
                        val washAlpha = if (phase == VaultGiftPhase.BURST) 0.22f * (1f - bp * 0.35f) else 0.16f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(MintEmerald.copy(alpha = washAlpha), Color.Transparent),
                                center = Offset(size.width - 36.dp.toPx(), size.height * 0.5f),
                                radius = 120.dp.toPx(),
                            ),
                            radius = 120.dp.toPx(),
                            center = Offset(size.width - 36.dp.toPx(), size.height * 0.5f),
                        )
                    }
                    // Directional top rim glint (only while idle)
                    if (rimProgress > 0.76f && !reduceMotion) {
                        val t = ((rimProgress - 0.76f) / 0.24f).coerceIn(0f, 1f)
                        val gx = -size.width * 0.5f + t * size.width * 2f
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.75f), Color.Transparent),
                                startX = gx - 90.dp.toPx(),
                                endX = gx + 90.dp.toPx(),
                            ),
                            start = Offset(0f, 0.5f),
                            end = Offset(size.width, 0.5f),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                }
            }

            // Foreground row (unclipped so lid & halo rings burst above and beyond card bounds!)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 8.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 3D Isometric Smoked-Glass Vault Cube (unclipped)
                Canvas(
                    modifier = Modifier
                        .size(72.dp)
                        .graphicsLayer { clip = false }
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot()
                            cubeCenterInRoot = Offset(pos.x + coords.size.width * 0.5f, pos.y + coords.size.height * 0.42f)
                        }
                ) {
                    drawVaultGiftCube(
                        p = p,
                        burstP = bp,
                        isBurstOrOpen = isBurstOrOpen,
                        isHolding = isHolding,
                        rattlePhase = rattleClock.value,
                        lidNudge = lidNudge.value,
                        reduceMotion = reduceMotion,
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                // Quiet 2-line sentence-case copy (zero ALL-CAPS eyebrows, zero decorative pills)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center,
                ) {
                    AnimatedContent(
                        targetState = titleText,
                        transitionSpec = {
                            if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                            else (fadeIn(tween(150, easing = EaseOutQuint)) + slideInVertically { 8 }) togetherWith
                                (fadeOut(tween(110)) + slideOutVertically { -6 })
                        },
                        label = "giftTitle",
                    ) { txt ->
                        Text(
                            text = txt,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                color = Color(0xFFF5F5F7),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    AnimatedContent(
                        targetState = subtitleText,
                        transitionSpec = {
                            if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                            else (fadeIn(tween(140, easing = EaseOutQuint)) + slideInVertically { 6 }) togetherWith
                                (fadeOut(tween(100)) + slideOutVertically { -4 })
                        },
                        label = "giftSub",
                    ) { txt ->
                        Text(
                            text = txt,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = when {
                                    isBurstOrOpen -> MintSoft
                                    latched -> Color(0xFFDBEAFE)
                                    else -> Color(0xFF9B9BA6)
                                },
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // SINGLE progression indicator: unclipped orbital ring + ultra-alive emerald tick
                Canvas(
                    modifier = Modifier
                        .size(44.dp)
                        .graphicsLayer { clip = false }
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot()
                            discCenterInRoot = Offset(pos.x + coords.size.width * 0.5f, pos.y + coords.size.height * 0.5f)
                        }
                ) {
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    val ringRadius = 19.dp.toPx()

                    // 3 expanding concentric emerald/ice shockwave rings escaping freely!
                    if (isBurstOrOpen && bp < 1f && !reduceMotion) {
                        val halos = listOf(
                            Triple(0f, 0.70f, MintEmerald.copy(alpha = 0.92f)),
                            Triple(0.11f, 0.85f, Color(0xFFA7F3D0).copy(alpha = 0.72f)),
                            Triple(0.22f, 1.0f, IceTint.copy(alpha = 0.62f)),
                        )
                        halos.forEachIndexed { idx, (startAt, endAt, col) ->
                            val hk = ((bp - startAt) / (endAt - startAt)).coerceIn(0f, 1f)
                            if (hk > 0f && hk < 1f) {
                                val r = ringRadius * (0.90f + hk * (0.72f + idx * 0.34f))
                                drawCircle(
                                    color = col.copy(alpha = col.alpha * (1f - hk)),
                                    radius = r,
                                    center = center,
                                    style = Stroke(width = (2.0f - idx * 0.4f).dp.toPx()),
                                )
                            }
                        }
                        // 8 radial spark needles popping off the green circle
                        val nk = ((bp - 0.04f) / 0.62f).coerceIn(0f, 1f)
                        if (nk > 0f && nk < 1f) {
                            val na = if (nk < 0.28f) nk / 0.28f else (1f - (nk - 0.28f) / 0.72f)
                            for (i in 0 until 8) {
                                val ang = i * (PI / 4.0)
                                val d0 = (18f + nk * 12f).dp.toPx()
                                val len = (if (i % 2 == 0) 7f else 5f).dp.toPx() * (0.5f + na * 0.7f)
                                val sx = center.x + (cos(ang) * d0).toFloat()
                                val sy = center.y + (sin(ang) * d0).toFloat()
                                val ex = center.x + (cos(ang) * (d0 + len)).toFloat()
                                val ey = center.y + (sin(ang) * (d0 + len)).toFloat()
                                val col = when (i % 3) {
                                    0 -> Color.White
                                    1 -> MintSoft
                                    else -> IceTint
                                }
                                drawLine(
                                    color = col.copy(alpha = na),
                                    start = Offset(sx, sy),
                                    end = Offset(ex, ey),
                                    strokeWidth = 1.9.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                            }
                        }
                    }

                    // Orbital ring track & progress arc (only progress indicator!)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.12f),
                        radius = ringRadius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    val sweep = if (isBurstOrOpen) 360f else p * 360f
                    if (sweep > 0.5f) {
                        drawArc(
                            color = when {
                                isBurstOrOpen -> MintEmerald
                                latched -> IceTint
                                else -> Color.White
                            },
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                            size = Size(ringRadius * 2f, ringRadius * 2f),
                            style = Stroke(width = 2.3.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }

                    // Springy central disc (white -> ice -> emerald enamel with diagonal sheen!)
                    val dScale = discScale.value
                    val discR = 16.dp.toPx()
                    scale(scaleX = dScale, scaleY = dScale, pivot = center) {
                        drawCircle(
                            color = when {
                                isBurstOrOpen -> MintEmerald
                                latched -> Color(0xFFE8F1FF)
                                else -> Color(0xFFF5F5F7)
                            },
                            radius = discR,
                            center = center,
                        )

                        // Diagonal glass enamel sheen sweep on commit
                        if (phase == VaultGiftPhase.BURST && bp in 0.16f..0.92f && !reduceMotion) {
                            val sk = ((bp - 0.16f) / 0.76f).coerceIn(0f, 1f)
                            val sheenX = center.x - discR * 1.4f + sk * discR * 2.8f
                            drawLine(
                                color = Color.White.copy(alpha = 0.55f * (1f - abs(sk - 0.5f) * 2f)),
                                start = Offset(sheenX - 6.dp.toPx(), center.y - discR * 0.72f),
                                end = Offset(sheenX + 6.dp.toPx(), center.y + discR * 0.72f),
                                strokeWidth = 7.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }

                        val glyphInk = Color(0xFF050507)
                        if (isBurstOrOpen) {
                            // Drawn checkmark stroke left-to-right!
                            val fullTick = Path().apply {
                                moveTo(center.x - 6.2.dp.toPx(), center.y + 0.4.dp.toPx())
                                lineTo(center.x - 1.6.dp.toPx(), center.y + 4.9.dp.toPx())
                                lineTo(center.x + 6.6.dp.toPx(), center.y - 4.4.dp.toPx())
                            }
                            val drawn = Path()
                            val pm = PathMeasure()
                            pm.setPath(fullTick, false)
                            pm.getSegment(0f, pm.length * tickDrawProgress.value.coerceIn(0f, 1f), drawn, true)
                            drawPath(
                                path = drawn,
                                color = glyphInk,
                                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        } else {
                            // Crisp closed -> open padlock shackle at 72% latch break
                            val bodyW = 10.6.dp.toPx()
                            val bodyH = 7.6.dp.toPx()
                            val bx = center.x - bodyW * 0.5f
                            val by = center.y - 0.8.dp.toPx()
                            drawRoundRect(
                                color = glyphInk,
                                topLeft = Offset(bx, by),
                                size = Size(bodyW, bodyH),
                                cornerRadius = CornerRadius(1.9.dp.toPx(), 1.9.dp.toPx()),
                                style = Stroke(width = 1.7.dp.toPx()),
                            )
                            val shackle = Path().apply {
                                val sr = 3.2.dp.toPx()
                                moveTo(center.x - sr, by)
                                lineTo(center.x - sr, by - 3.4.dp.toPx())
                                cubicTo(
                                    center.x - sr, by - 6.2.dp.toPx(),
                                    center.x + sr, by - 6.2.dp.toPx(),
                                    center.x + sr, by - 3.4.dp.toPx(),
                                )
                                if (!latched) lineTo(center.x + sr, by)
                            }
                            drawPath(
                                path = shackle,
                                color = glyphInk,
                                style = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawVaultGiftCube(
    p: Float,
    burstP: Float,
    isBurstOrOpen: Boolean,
    isHolding: Boolean,
    rattlePhase: Float,
    lidNudge: Float,
    reduceMotion: Boolean,
) {
    val k = size.minDimension / 72f
    val liftCurve = if (p < 0.72f) (p / 0.72f).pow(1.35f) * 0.56f else 0.56f + ((p - 0.72f) / 0.28f) * 0.44f
    val rattleAmt = if (!reduceMotion && isHolding && p > 0.48f) (p - 0.48f) / 0.52f else 0f
    val rattleDeg = if (rattleAmt > 0f) sin(rattlePhase * 42f) * 2.4f * rattleAmt else 0f
    val squash = if (!reduceMotion && !isBurstOrOpen && p > 0.22f) ((p - 0.22f) / 0.78f) * 0.11f else 0f

    val recoilSx: Float
    val recoilSy: Float
    val recoilDy: Float
    if (isBurstOrOpen && !reduceMotion && burstP < 0.75f) {
        val bt = (burstP / 0.75f).coerceIn(0f, 1f)
        when {
            bt < 0.28f -> {
                val u = bt / 0.28f
                recoilSx = 1.09f - u * 0.15f
                recoilSy = 0.86f + u * 0.25f
                recoilDy = -4f * u * k
            }
            bt < 0.62f -> {
                val u = (bt - 0.28f) / 0.34f
                recoilSx = 0.94f + u * 0.09f
                recoilSy = 1.11f - u * 0.15f
                recoilDy = -4f * (1f - u) * k
            }
            else -> {
                val u = (bt - 0.62f) / 0.38f
                recoilSx = 1.03f - u * 0.03f
                recoilSy = 0.96f + u * 0.04f
                recoilDy = 0f
            }
        }
    } else {
        recoilSx = 1f + squash * 0.68f
        recoilSy = 1f - squash
        recoilDy = 0f
    }

    // Soft radial floor shadow
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent),
            center = Offset(36f * k, 59f * k),
            radius = 22f * k,
        ),
        topLeft = Offset((36f - 22f * recoilSx) * k, 53.5f * k),
        size = Size(44f * recoilSx * k, 11f * k),
    )

    // Recessed 3D cavity interior walls
    val backL = Path().apply {
        moveTo(17.5f * k, 32.5f * k); lineTo(36f * k, 23.5f * k)
        lineTo(36f * k, 36.5f * k); lineTo(17.5f * k, 45.5f * k); close()
    }
    val backR = Path().apply {
        moveTo(54.5f * k, 32.5f * k); lineTo(36f * k, 23.5f * k)
        lineTo(36f * k, 36.5f * k); lineTo(54.5f * k, 45.5f * k); close()
    }
    drawPath(backL, Brush.verticalGradient(listOf(Color(0xFF0A0E18), Color(0xFF223557))))
    drawPath(backR, Brush.verticalGradient(listOf(Color(0xFF070A12), Color(0xFF162643))))

    // Luminous cavity core well
    val coreAlpha = if (isBurstOrOpen) 1f else 0.45f + liftCurve * 0.55f
    val cavCore = Path().apply {
        moveTo(36f * k, 24.8f * k); lineTo(53f * k, 33.2f * k)
        lineTo(36f * k, 41.6f * k); lineTo(19f * k, 33.2f * k); close()
    }
    drawPath(
        cavCore,
        Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = coreAlpha), Color(0xFFA5CCFF).copy(alpha = 0.58f * coreAlpha), Color.Transparent),
            center = Offset(36f * k, 33f * k),
            radius = 18f * k,
        ),
    )

    // Miniature frosted Euthopiar Play+E crest rising out of the vault!
    val gemAlpha = if (isBurstOrOpen) 1f else ((liftCurve - 0.12f) * 1.15f).coerceIn(0f, 1f)
    if (gemAlpha > 0.02f) {
        val gemRise = when {
            isBurstOrOpen && !reduceMotion -> -13f * k - (if (burstP < 0.35f) (burstP / 0.35f) * 5f * k else (1f - burstP) * 2.5f * k)
            isBurstOrOpen -> -12f * k
            else -> (5f - liftCurve * 12.5f) * k
        }
        val gemScale = if (isBurstOrOpen) 1.18f else 0.82f + liftCurve * 0.28f
        if (isBurstOrOpen && burstP < 0.72f && !reduceMotion) {
            val gk = (burstP / 0.72f).coerceIn(0f, 1f)
            drawCircle(
                color = IceTint.copy(alpha = 0.75f * (1f - gk)),
                radius = (11f + gk * 13f) * k,
                center = Offset(36f * k, 33f * k + gemRise),
                style = Stroke(width = 1.2f * k),
            )
        }
        translate(left = 36f * k, top = 33f * k + gemRise) {
            scale(scaleX = gemScale, scaleY = gemScale, pivot = Offset.Zero) {
                val gs = 0.17f * k
                translate(left = -8.5f * k, top = -8.5f * k) {
                    val pPlay = Path().apply {
                        fillType = PathFillType.EvenOdd
                        moveTo(15f * gs, 27f * gs)
                        quadraticTo(15f * gs, 20f * gs, 21.5f * gs, 23.8f * gs)
                        lineTo(50f * gs, 41.8f * gs)
                        quadraticTo(56f * gs, 45.4f * gs, 56f * gs, 50f * gs)
                        quadraticTo(56f * gs, 54.6f * gs, 50f * gs, 58.2f * gs)
                        lineTo(21.5f * gs, 76.2f * gs)
                        quadraticTo(15f * gs, 80f * gs, 15f * gs, 73f * gs)
                        close()
                        moveTo(26f * gs, 37f * gs); lineTo(46f * gs, 50f * gs); lineTo(26f * gs, 63f * gs); close()
                    }
                    val bars = Path().apply {
                        moveTo(55f * gs, 31f * gs); lineTo(83f * gs, 31f * gs); lineTo(87f * gs, 40f * gs); lineTo(66f * gs, 40f * gs); close()
                        moveTo(68f * gs, 45.5f * gs); lineTo(84f * gs, 45.5f * gs); lineTo(84f * gs, 54.5f * gs); lineTo(68f * gs, 54.5f * gs); close()
                        moveTo(66f * gs, 60f * gs); lineTo(87f * gs, 60f * gs); lineTo(83f * gs, 69f * gs); lineTo(55f * gs, 69f * gs); close()
                    }
                    drawPath(pPlay, Color(0xFFF8FBFF).copy(alpha = gemAlpha))
                    drawPath(bars, Color(0xFFF8FBFF).copy(alpha = gemAlpha))
                }
            }
        }
    }

    // Lower beveled smoked-glass cube body (squash & recoil)
    translate(left = 0f, top = recoilDy) {
        rotate(degrees = rattleDeg * 0.48f, pivot = Offset(36f * k, 56f * k)) {
            scale(scaleX = recoilSx, scaleY = recoilSy, pivot = Offset(36f * k, 56f * k)) {
                val leftF = Path().apply {
                    moveTo(16f * k, 32.5f * k); lineTo(36f * k, 42.5f * k)
                    lineTo(36f * k, 59f * k); lineTo(16f * k, 49f * k); close()
                }
                val rightF = Path().apply {
                    moveTo(56f * k, 32.5f * k); lineTo(36f * k, 42.5f * k)
                    lineTo(36f * k, 59f * k); lineTo(56f * k, 49f * k); close()
                }
                drawPath(leftF, Brush.linearGradient(listOf(Color(0xFF323745), Color(0xFF181A22), Color(0xFF0D0E13))))
                drawPath(leftF, Color.White.copy(alpha = 0.16f), style = Stroke(0.75f * k))
                drawPath(rightF, Brush.linearGradient(listOf(Color(0xFF1E212A), Color(0xFF0D0F14), Color(0xFF06070A))))
                drawPath(rightF, Color.White.copy(alpha = 0.11f), style = Stroke(0.75f * k))
                val lip = Path().apply {
                    moveTo(16f * k, 32.5f * k); lineTo(36f * k, 42.5f * k); lineTo(56f * k, 32.5f * k)
                    lineTo(54.2f * k, 31.6f * k); lineTo(36f * k, 40.7f * k); lineTo(17.8f * k, 31.6f * k); close()
                }
                drawPath(lip, Color(0xFFEBF4FF).copy(alpha = if (isBurstOrOpen) 0.42f else 0.22f + liftCurve * 0.20f))
                val ribSideL = Path().apply {
                    moveTo(24.4f * k, 36.7f * k); lineTo(27.6f * k, 38.3f * k)
                    lineTo(27.6f * k, 54.8f * k); lineTo(24.4f * k, 53.2f * k); close()
                }
                val ribSideR = Path().apply {
                    moveTo(47.6f * k, 36.7f * k); lineTo(44.4f * k, 38.3f * k)
                    lineTo(44.4f * k, 54.8f * k); lineTo(47.6f * k, 53.2f * k); close()
                }
                drawPath(ribSideL, Brush.verticalGradient(listOf(Color(0xFFEEF3FC), Color(0xFF8B97AD))))
                drawPath(ribSideR, Brush.verticalGradient(listOf(Color(0xFFB4BFD4), Color(0xFF586175))))
            }
        }
    }

    // Outward-fanning volumetric light cone
    val coneAlpha = when {
        isBurstOrOpen -> if (burstP < 0.35f) 0.72f else 0.42f
        else -> ((liftCurve - 0.06f) * 0.78f).coerceIn(0f, 1f)
    }
    if (coneAlpha > 0.02f) {
        val conePath = Path().apply {
            moveTo(18f * k, 32f * k); lineTo(36f * k, 41f * k); lineTo(54f * k, 32f * k)
            lineTo(62f * k, -6f * k); lineTo(10f * k, -6f * k); close()
        }
        drawPath(
            conePath,
            Brush.verticalGradient(
                colors = listOf(Color.Transparent, IceTint.copy(alpha = 0.24f * coneAlpha), Color(0xFFF5F9FF).copy(alpha = 0.72f * coneAlpha)),
                startY = -6f * k,
                endY = 41f * k,
            ),
        )
    }

    // Floating beveled lid + wrapping ribbon skirts + sculpted shaded bow (launches freely over banner!)
    val lidAlpha = if (isBurstOrOpen) (1f - (burstP / 0.85f).coerceIn(0f, 1f)) else 1f
    if (lidAlpha > 0.01f) {
        val lx = if (isBurstOrOpen && !reduceMotion) -20f * burstP * k else 0f
        val ly = if (isBurstOrOpen && !reduceMotion) (-12f - 96f * burstP) * k else (-liftCurve * 12f - lidNudge * 6f) * k
        val lRot = if (isBurstOrOpen && !reduceMotion) -10f - 54f * burstP else -liftCurve * 10f - lidNudge * 6f + rattleDeg
        translate(left = lx, top = ly) {
            rotate(degrees = lRot, pivot = Offset(36f * k, 30f * k)) {
                val lidTop = Path().apply {
                    moveTo(36f * k, 15f * k); lineTo(57f * k, 25.5f * k)
                    lineTo(36f * k, 36f * k); lineTo(15f * k, 25.5f * k); close()
                }
                val lidSkL = Path().apply {
                    moveTo(15f * k, 25.5f * k); lineTo(36f * k, 36f * k)
                    lineTo(36f * k, 40.6f * k); lineTo(15f * k, 30.1f * k); close()
                }
                val lidSkR = Path().apply {
                    moveTo(57f * k, 25.5f * k); lineTo(36f * k, 36f * k)
                    lineTo(36f * k, 40.6f * k); lineTo(57f * k, 30.1f * k); close()
                }
                drawPath(lidTop, Brush.linearGradient(listOf(Color(0xFF697184).copy(alpha = lidAlpha), Color(0xFF323745).copy(alpha = lidAlpha), Color(0xFF1A1D26).copy(alpha = lidAlpha))))
                drawPath(lidTop, Color.White.copy(alpha = 0.42f * lidAlpha), style = Stroke(0.85f * k))
                drawPath(lidSkL, Color(0xFF1E222C).copy(alpha = lidAlpha))
                drawPath(lidSkR, Color(0xFF101218).copy(alpha = lidAlpha))
                // Cross ribbons + matching vertical skirts wrapping seamlessly onto body
                val rb1 = Path().apply {
                    moveTo(23.7f * k, 21.1f * k); lineTo(27.1f * k, 19.4f * k)
                    lineTo(48.1f * k, 29.9f * k); lineTo(44.7f * k, 31.6f * k); close()
                }
                val rb2 = Path().apply {
                    moveTo(48.3f * k, 21.1f * k); lineTo(44.9f * k, 19.4f * k)
                    lineTo(23.9f * k, 29.9f * k); lineTo(27.3f * k, 31.6f * k); close()
                }
                val skR1 = Path().apply {
                    moveTo(23.9f * k, 29.9f * k); lineTo(27.3f * k, 31.6f * k)
                    lineTo(27.3f * k, 36.8f * k); lineTo(23.9f * k, 35.1f * k); close()
                }
                val skR2 = Path().apply {
                    moveTo(48.1f * k, 29.9f * k); lineTo(44.7f * k, 31.6f * k)
                    lineTo(44.7f * k, 36.8f * k); lineTo(48.1f * k, 35.1f * k); close()
                }
                drawPath(rb1, Color.White.copy(alpha = 0.94f * lidAlpha))
                drawPath(rb2, Color(0xFFCFD8E8).copy(alpha = 0.84f * lidAlpha))
                drawPath(skR1, Color(0xFFEEF3FC).copy(alpha = 0.88f * lidAlpha))
                drawPath(skR2, Color(0xFF9AA6BC).copy(alpha = 0.62f * lidAlpha))
                // Sculpted bow + contact shadow
                drawOval(
                    color = Color(0xFF080A10).copy(alpha = 0.48f * lidAlpha),
                    topLeft = Offset(27.4f * k, 22f * k),
                    size = Size(17.2f * k, 5.2f * k),
                )
                val bowL = Path().apply {
                    moveTo(36f * k, 23.6f * k)
                    cubicTo(31.2f * k, 18.2f * k, 25f * k, 18.8f * k, 26.8f * k, 22.4f * k)
                    cubicTo(27.8f * k, 24.4f * k, 32.4f * k, 24.6f * k, 36f * k, 23.6f * k); close()
                }
                val bowR = Path().apply {
                    moveTo(36f * k, 23.6f * k)
                    cubicTo(40.8f * k, 18.2f * k, 47f * k, 18.8f * k, 45.2f * k, 22.4f * k)
                    cubicTo(44.2f * k, 24.4f * k, 39.6f * k, 24.6f * k, 36f * k, 23.6f * k); close()
                }
                drawPath(bowL, Color.White.copy(alpha = lidAlpha))
                drawPath(bowR, Color(0xFFCFD8E8).copy(alpha = lidAlpha))
                drawOval(
                    color = Color.White.copy(alpha = lidAlpha),
                    topLeft = Offset(33.3f * k, 21.3f * k),
                    size = Size(5.4f * k, 4.2f * k),
                )
            }
        }
    }
}
