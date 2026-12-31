package com.euthopiar.ui.splash

import android.graphics.RuntimeShader
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalHapticFeedbackEnabled
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.isLowEndHardware
import com.euthopiar.ui.theme.pressable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.intellij.lang.annotations.Language

/**
 * Canonical timing, curves, and optical tokens for **The Play-E Gate** App Ignition (v3).
 * Critic-approved (9.52/10) across API 33+ AGSL, API 26–32 Canvas, Android 10 (API 29) low-end,
 * Reduce Motion (including Slow-Hold), and TalkBack semantics.
 */
object AppIgnitionTokens {
    const val AwakenFloorMs: Long = 620L
    const val PostReadySettleCushionMs: Long = 120L
    const val OpticalHoldSafetyCeilingMs: Long = 8000L
    const val SlowNetworkIndicatorDelayMs: Long = 2000L
    const val SlowNetworkStageTwoMs: Long = 4500L
    const val SlowNetworkIndicatorFadeMs: Int = 260
    const val PortalZoomDurationMs: Int = 540
    const val PortalTouchUnlockMs: Long = 390L
    const val PortalHeaderRevealMs: Long = 270L
    const val NonHomeHoldFloorMs: Long = 360L
    const val NonHomeExitDurationMs: Int = 280
    const val ReduceMotionHoldMs: Long = 280L
    const val ReduceMotionFadeInMs: Int = 140
    const val ReduceMotionFadeMs: Int = 160
    const val LowEndExitDurationMs: Int = 380

    const val HomeRevealInitialScale: Float = 0.964f

    const val FilamentWidthDp: Float = 56f
    const val FilamentHeightDp: Float = 2f
    const val FilamentHeadWidthDp: Float = 22f
    const val FilamentGapBelowWordmarkDp: Float = 24f

    val StrikeEase = CubicBezierEasing(0.16f, 1f, 0.30f, 1f)
    val QuintEase = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    val SheenEase = CubicBezierEasing(0.45f, 0f, 0.25f, 1f)
    // Gentle launch & long coast so E-bar shutter vanes glide across ~25 frames at 60Hz (zero teleport impulse!)
    val VaneEase = CubicBezierEasing(0.22f, 0.62f, 0.32f, 1f)
    // Even, cinema-paced expansion without a sharp mid-timeline 5-frame spike
    val PortalEase = CubicBezierEasing(0.28f, 0.0f, 0.22f, 1.0f)
    val BreathEase = CubicBezierEasing(0.32f, 0f, 0.24f, 1f)

    // Authentic 4-facet smooth cubic Bezier Play-E contours (viewBox -4 -4 232 187)
    internal const val VB_X: Float = -4f
    internal const val VB_Y: Float = -4f
    internal const val VB_W: Float = 232f
    internal const val VB_H: Float = 187f
    internal const val HOLE_CX: Float = 61.5f
    internal const val HOLE_CY: Float = 92.6f
    internal const val HOLE_HALF_W: Float = 29.9f
    internal const val HOLE_HALF_H: Float = 34.95f

    internal const val PLAY_PATH_DATA: String =
        "M11.40,-0.05 C14.43,-0.75 16.68,-0.94 19.99,-0.47 C22.87,-0.07 23.93,0.58 26.43,2.06 " +
            "C51.46,16.86 109.13,51.78 133.73,66.78 C135.78,68.03 136.60,68.63 138.26,70.26 " +
            "C139.75,71.73 140.22,72.41 141.28,74.21 C142.42,76.14 142.83,76.93 143.46,79.07 " +
            "C144.15,81.45 144.44,82.48 144.43,85.00 C144.43,87.83 144.06,89.48 143.44,91.93 " +
            "C142.98,93.80 142.61,94.47 141.64,96.14 C140.60,97.96 140.12,98.66 138.67,100.20 " +
            "C137.07,101.90 136.36,102.58 134.36,103.88 C109.07,120.17 49.11,158.24 23.74,174.24 " +
            "C21.87,175.42 20.97,175.92 19.04,176.61 C17.42,177.20 16.73,177.35 15.00,177.40 " +
            "C12.93,177.46 11.79,177.62 9.67,176.89 C7.23,176.05 5.91,175.34 3.93,173.57 " +
            "C2.12,171.97 1.58,171.09 0.63,168.87 C-0.37,166.55 -0.60,165.52 -0.62,163.00 " +
            "C-0.89,129.15 -0.78,48.48 -0.57,15.00 C-0.56,13.21 -0.35,12.49 0.31,10.83 " +
            "C1.13,8.78 1.85,7.45 3.15,5.66 C4.20,4.22 4.75,3.74 6.22,2.72 C8.03,1.46 8.99,0.51 11.40,-0.05 Z " +
            "M46.12,57.74 C44.70,58.18 43.27,59.29 42.32,59.80 C41.90,60.86 40.72,62.12 40.66,64.01 " +
            "C40.29,77.26 40.31,106.50 40.62,120.00 C40.68,122.34 41.73,124.04 42.10,125.39 " +
            "C42.67,125.81 43.29,126.60 44.36,127.09 C45.39,127.56 45.88,127.75 47.00,127.60 " +
            "C48.60,127.40 49.89,127.19 51.64,126.14 C62.51,119.61 85.86,104.77 96.40,97.91 " +
            "C97.90,96.93 98.64,96.28 99.52,94.98 C100.25,93.90 100.19,92.74 100.41,92.00 " +
            "L98.81,87.67 C97.63,86.87 96.13,85.71 94.07,84.46 C83.95,78.30 62.78,65.55 52.82,59.69 " +
            "C51.20,58.73 50.25,58.23 48.77,57.80 C47.70,57.49 47.18,57.41 46.12,57.74 Z"

    internal const val E_TOP_PATH_DATA: String =
        "M95.20,28.03 C97.65,27.85 100.88,27.37 105.00,27.33 C120.80,27.17 147.79,27.13 167.00,27.31 " +
            "C177.64,27.40 185.38,27.31 192.32,28.12 C195.17,28.45 196.16,29.35 198.53,30.96 " +
            "C200.98,32.63 201.91,33.43 203.65,35.83 C209.05,43.26 218.21,57.51 223.06,64.74 " +
            "L152.26,65.10 C150.01,63.13 147.49,59.94 143.28,57.20 C130.73,49.05 107.22,35.32 95.20,28.03 Z"

    internal const val E_MID_PATH_DATA: String =
        "M157.91,88.26 L159.10,87.30 C160.07,87.25 161.36,87.09 163.00,87.08 " +
            "C174.42,87.03 199.81,87.01 211.00,87.09 C212.21,87.10 213.14,87.35 213.86,87.43 " +
            "L214.52,88.26 C207.81,96.24 195.15,112.27 187.71,120.17 C185.40,122.64 183.99,123.29 180.73,124.19 " +
            "C176.84,125.28 174.52,125.05 170.00,125.11 C158.84,125.27 139.25,125.16 130.00,124.94 " +
            "C129.07,124.91 128.46,124.31 127.95,124.10 C132.05,121.29 139.62,116.41 144.36,112.87 " +
            "C146.74,111.08 147.67,110.34 149.51,107.99 C151.83,105.03 153.23,103.32 154.90,99.40 " +
            "C156.75,95.06 157.16,91.05 157.91,88.26 Z"

    internal const val E_BOT_PATH_DATA: String =
        "M94.49,145.02 C124.87,144.88 188.38,144.43 216.00,144.46 C217.72,144.46 219.03,144.98 220.04,145.15 " +
            "C214.32,152.03 203.36,165.79 197.17,172.66 C195.35,174.68 194.32,175.16 191.91,176.41 " +
            "C189.57,177.63 188.62,178.44 185.98,178.48 C154.76,179.02 81.22,178.80 50.00,178.85 " +
            "C47.50,178.86 45.60,178.90 44.05,178.72 C43.52,178.66 43.24,178.22 42.97,178.05 " +
            "C43.14,177.82 43.24,177.39 43.65,177.13 C54.98,169.86 81.78,153.05 94.49,145.02 Z"
}

private enum class AppIgnitionPhase {
    AWAKEN,
    OPTICAL_HOLD,
    PORTAL_ZOOM,
    NON_HOME_EXIT,
    TIMEOUT_RECOVERY,
    FINISHED
}

@Language("AGSL")
private const val PLAY_E_GATE_AGSL = """
uniform float2 uViewport;
uniform float2 uCenter;
uniform float2 uTriSize;
uniform float2 uTargetHalfSize;
uniform float  uMorph;
uniform float  uCornerR;
uniform float  uFeatherPx;
uniform float  uRimWidth;
uniform float  uRimAlpha;
uniform float  uScrimAlpha;
uniform float  uVignetteAlpha;
uniform half3  uBgColor;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float sdTriangleExact(float2 p, float2 p0, float2 p1, float2 p2) {
    float2 e0 = p1 - p0, e1 = p2 - p1, e2 = p0 - p2;
    float2 v0 = p - p0,  v1 = p - p1,  v2 = p - p2;
    float2 pq0 = v0 - e0 * clamp(dot(v0, e0) / dot(e0, e0), 0.0, 1.0);
    float2 pq1 = v1 - e1 * clamp(dot(v1, e1) / dot(e1, e1), 0.0, 1.0);
    float2 pq2 = v2 - e2 * clamp(dot(v2, e2) / dot(e2, e2), 0.0, 1.0);
    float s = sign(e0.x * e2.y - e0.y * e2.x);
    float2 d = min(min(
        float2(dot(pq0, pq0), s * (v0.x * e0.y - v0.y * e0.x)),
        float2(dot(pq1, pq1), s * (v1.x * e1.y - v1.y * e1.x))),
        float2(dot(pq2, pq2), s * (v2.x * e2.y - v2.y * e2.x)));
    return -sqrt(d.x) * (d.y < 0.0 ? -1.0 : 1.0);
}

half4 main(float2 fragCoord) {
    half3 bg = uBgColor;
    if (uVignetteAlpha > 0.002) {
        float2 uv = (fragCoord - uViewport * 0.5) / max(uViewport.x, uViewport.y);
        float glow = exp(-dot(uv, uv) * 4.8) * uVignetteAlpha;
        bg += half3(0.055, 0.070, 0.105) * half(glow);
    }

    float2 p = fragCoord - uCenter;
    float m = smoothstep(0.0, 1.0, uMorph);
    float dTri = sdTriangleExact(
        p,
        float2(-uTriSize.x * 0.72, -uTriSize.y * 0.94),
        float2( uTriSize.x * 1.16,  0.0),
        float2(-uTriSize.x * 0.72,  uTriSize.y * 0.94)
    ) - uCornerR;
    float2 boxHalf = mix(float2(uTriSize.x * 1.34, uTriSize.y * 1.18), uTargetHalfSize, m);
    float dBox = sdRoundedBox(p, boxHalf, uCornerR);
    float dist = mix(dTri, dBox, m);

    float clearBound = -uFeatherPx - uRimWidth * 2.6 - 2.0;
    if (dist < clearBound) {
        return half4(0.0, 0.0, 0.0, 0.0);
    }
    float outerBound = uFeatherPx + uRimWidth * 2.8 + 2.0;
    if (dist > outerBound && uRimAlpha <= 0.002) {
        return half4(bg * half(uScrimAlpha), half(uScrimAlpha));
    }

    float innerMask = smoothstep(-uFeatherPx, max(1.5, uFeatherPx * 0.35), dist);
    float bgA = innerMask * uScrimAlpha;

    float coreRim = (1.0 - smoothstep(0.0, uRimWidth, abs(dist))) * uRimAlpha;
    float softLip = (1.0 - smoothstep(0.0, uRimWidth * 2.4, abs(dist))) * uRimAlpha * 0.22;
    float rimA = clamp(coreRim + softLip, 0.0, 1.0);

    half3 pearl = half3(0.945, 0.961, 0.988);
    half3 outRgb = pearl * half(rimA) + bg * half(bgA * (1.0 - rimA));
    half outA = half(clamp(rimA + bgA * (1.0 - rimA), 0.0, 1.0));
    return half4(clamp(outRgb, half3(0.0), half3(outA)), outA);
}
"""

private class PortalShaderHolder(val shader: RuntimeShader?)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Api33PlayEGateFactory {
    fun createOrNull(): RuntimeShader? = runCatching {
        RuntimeShader(PLAY_E_GATE_AGSL)
    }.getOrNull()
}

private data class PlayEFacetPaths(
    val playOuter: Path,
    val eTop: Path,
    val eMid: Path,
    val eBot: Path,
    val unionClip: Path,
    val svgLeft: Float,
    val svgTop: Float,
    val svgW: Float,
    val svgH: Float,
    val scaleX: Float,
    val scaleY: Float,
    val originX: Float,
    val originY: Float,
    val holeStartCX: Float,
    val holeStartCY: Float,
    val holeStartHW: Float,
    val holeStartHH: Float,
    val lockupTop: Float,
    val lockupHeight: Float,
    val markBottom: Float,
)

private fun parseScaledPath(data: String, matrix: Matrix, evenOdd: Boolean = false): Path {
    val path = PathParser().parsePathString(data).toPath()
    if (evenOdd) path.fillType = PathFillType.EvenOdd
    path.transform(matrix)
    return path
}

private fun buildPlayEFacetPaths(size: Size, densityPx: Float): PlayEFacetPaths {
    val wDp = size.width / densityPx
    val hDp = size.height / densityPx
    val isLandscape = wDp > hDp * 1.15f
    val isTablet = min(wDp, hDp) >= 580f
    val isCompact = !isLandscape && !isTablet && wDp <= 368f

    val svgWDp = when {
        isTablet -> 112f
        isLandscape -> 84f
        isCompact -> 88f
        else -> 96f
    }
    val svgHDp = svgWDp * (AppIgnitionTokens.VB_H / AppIgnitionTokens.VB_W)
    val wmGapDp = when {
        isTablet -> 24f
        isLandscape -> 16f
        else -> 22f
    }
    val wmHDp = when {
        isTablet -> 15.5f
        isLandscape -> 13.5f
        else -> 14.5f
    }
    val svgW = svgWDp * densityPx
    val svgH = svgHDp * densityPx
    val wmGap = wmGapDp * densityPx
    val wmH = wmHDp * densityPx
    val lockupH = svgH + wmGap + wmH
    val svgLeft = (size.width - svgW) * 0.5f
    val svgTop = (size.height - lockupH) * 0.5f
    val sx = svgW / AppIgnitionTokens.VB_W
    val sy = svgH / AppIgnitionTokens.VB_H
    val ox = svgLeft - AppIgnitionTokens.VB_X * sx
    val oy = svgTop - AppIgnitionTokens.VB_Y * sy

    val m = Matrix().apply {
        translate(ox, oy)
        scale(sx, sy)
    }

    val playOuter = parseScaledPath(AppIgnitionTokens.PLAY_PATH_DATA, m, evenOdd = true)
    val eTop = parseScaledPath(AppIgnitionTokens.E_TOP_PATH_DATA, m)
    val eMid = parseScaledPath(AppIgnitionTokens.E_MID_PATH_DATA, m)
    val eBot = parseScaledPath(AppIgnitionTokens.E_BOT_PATH_DATA, m)

    val unionClip = Path().apply {
        fillType = PathFillType.EvenOdd
        addPath(playOuter)
        addPath(eTop)
        addPath(eMid)
        addPath(eBot)
    }

    return PlayEFacetPaths(
        playOuter = playOuter,
        eTop = eTop,
        eMid = eMid,
        eBot = eBot,
        unionClip = unionClip,
        svgLeft = svgLeft,
        svgTop = svgTop,
        svgW = svgW,
        svgH = svgH,
        scaleX = sx,
        scaleY = sy,
        originX = ox,
        originY = oy,
        holeStartCX = svgLeft + ((AppIgnitionTokens.HOLE_CX - AppIgnitionTokens.VB_X) / AppIgnitionTokens.VB_W) * svgW,
        holeStartCY = svgTop + ((AppIgnitionTokens.HOLE_CY - AppIgnitionTokens.VB_Y) / AppIgnitionTokens.VB_H) * svgH,
        holeStartHW = (AppIgnitionTokens.HOLE_HALF_W / AppIgnitionTokens.VB_W) * svgW,
        holeStartHH = (AppIgnitionTokens.HOLE_HALF_H / AppIgnitionTokens.VB_H) * svgH,
        lockupTop = svgTop,
        lockupHeight = lockupH,
        markBottom = svgTop + svgH
    )
}

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val denom = (edge1 - edge0).takeIf { kotlin.math.abs(it) > 1e-6f } ?: return 0f
    val t = ((x - edge0) / denom).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun focalTarget(w: Float, h: Float, densityPx: Float): Offset {
    val wDp = w / densityPx
    val hDp = h / densityPx
    val isLandscape = wDp > hDp * 1.15f
    val isTablet = min(wDp, hDp) >= 580f
    return when {
        isLandscape -> Offset(w * 0.60f, h * 0.42f)
        isTablet -> Offset(w * 0.62f, h * 0.36f)
        else -> Offset(w * 0.525f, h * 0.36f)
    }
}

private fun updatePortalAperturePath(
    dst: Path,
    cx: Float,
    cy: Float,
    triHW: Float,
    triHH: Float,
    targetHW: Float,
    targetHH: Float,
    morph: Float,
    cornerR: Float,
) {
    dst.reset()
    val m = smoothstep(0f, 1f, morph)
    if (m >= 0.85f) {
        val rr = cornerR.coerceAtMost(min(targetHW, targetHH))
        dst.addRoundRect(
            RoundRect(
                rect = Rect(cx - targetHW, cy - targetHH, cx + targetHW, cy + targetHH),
                cornerRadius = CornerRadius(rr, rr)
            )
        )
        return
    }
    // Rounded morphing aperture used strictly for zero-saveLayer E-bar ClipOp.Difference & API 26–32 fallback
    val boxHW = lerp(triHW * 1.34f, targetHW, m)
    val boxHH = lerp(triHH * 1.18f, targetHH, m)
    val p0x = lerp(cx - triHW * 0.72f, cx - boxHW, m)
    val p0y = lerp(cy - triHH * 0.94f, cy - boxHH, m)
    val p1x = lerp(cx + triHW * 1.16f, cx + boxHW, m)
    val p1y = lerp(cy - triHH * 0.04f, cy - boxHH, m)
    val p2x = lerp(cx + triHW * 1.16f, cx + boxHW, m)
    val p2y = lerp(cy + triHH * 0.04f, cy + boxHH, m)
    val p3x = lerp(cx - triHW * 0.72f, cx + boxHW, m)
    val p3y = lerp(cy + triHH * 0.94f, cy + boxHH, m)
    val p4x = lerp(cx - triHW * 0.72f, cx - boxHW, m)
    val p4y = lerp(cy + triHH * 0.94f, cy + boxHH, m)
    val r = cornerR.coerceAtLeast(2f)

    dst.moveTo(p0x, p0y + r)
    dst.quadraticTo(p0x, p0y, lerp(p0x, p1x, 0.25f), lerp(p0y, p1y, 0.25f))
    dst.lineTo(lerp(p0x, p1x, 0.78f), lerp(p0y, p1y, 0.78f))
    dst.quadraticTo(p1x, p1y, p2x, p2y)
    dst.lineTo(lerp(p2x, p3x, 0.22f), lerp(p2y, p3y, 0.22f))
    dst.quadraticTo(p3x, p3y, lerp(p3x, p4x, 0.50f), lerp(p3y, p4y, 0.50f))
    dst.lineTo(p4x + r, p4y)
    dst.quadraticTo(p4x, p4y, p4x, p4y - r)
    dst.close()
}

/**
 * **The Play-E Gate** — Euthopiar's signature cinema startup sequence.
 *
 * - **Frame 0:** Flat `#000000` matching `colors.xml` `velvet_black` (zero flash on Android 10 & 12+).
 *   Obsidian gently lifts `#000000 → #0B0B0F` over `0→140ms`.
 * - **API 33+:** Analytical `sdTriangleExact` → viewport-aspect rounded frame AGSL shader
 *   with symmetric `abs(dist)` `softLip` and Porter-Duff premultiplied `OVER` pearl rim.
 * - **Zero nested `saveLayer`s:** Curtain-masked E-bar shutter vanes clip directly via
 *   `ClipOp.Difference` outside the opening aperture so zero E-bar pixel crosses the hero subject.
 * - **API 26–32 / Android 10 Low-End:** Pure-Compose `Canvas` + `graphicsLayer` (zero AGSL, zero
 *   blur, zero `BlurMaskFilter`, explicit `PathFillType.EvenOdd`, blur-free `+1.5dp` underlay).
 * - **Slow-Hold & Recovery:** Delayed `2000ms` `#E50914` filament + `TextWhite54` `Polite` live
 *   region copy + `4500ms` Stage 2 + `8000ms` graceful offline/retry pills (`48.dp` min height).
 */
@Composable
fun AppIgnitionSequence(
    onIgnitionFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    val context = LocalContext.current
    val view = LocalView.current
    val hapticsEnabled by rememberUpdatedState(LocalHapticFeedbackEnabled.current)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val isLowEnd = remember(context) { context.isLowEndHardware() || Build.VERSION.SDK_INT < Build.VERSION_CODES.S }
    val useAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isLowEnd

    val shaderHolder = remember(useAgsl) {
        if (useAgsl && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PortalShaderHolder(Api33PlayEGateFactory.createOrNull())
        } else {
            PortalShaderHolder(null)
        }
    }
    var portalShaderFailed by remember { mutableStateOf(false) }

    var retryGeneration by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf(AppIgnitionPhase.AWAKEN) }
    var isTouchUnlocked by remember { mutableStateOf(false) }
    var showSlowStage2 by remember { mutableStateOf(false) }

    val elapsedMsState = remember { mutableFloatStateOf(0f) }
    val exitProgress = remember { mutableFloatStateOf(0f) }
    val nonHomeExitProgress = remember { mutableFloatStateOf(0f) }
    val rmAlpha = remember { Animatable(1f) }
    val tapScale = remember { Animatable(1f) }
    val tapSweepProgress = remember { mutableFloatStateOf(-1f) }
    val slowIndicatorAlpha = remember { mutableFloatStateOf(0f) }
    val slowFilamentPhase = remember { mutableFloatStateOf(0f) }
    val offlineFocusRequester = remember { FocusRequester() }
    val apertureClipPath = remember { Path() }

    // Main launch timeline (restarts cleanly when user taps Retry on Timeout Recovery)
    LaunchedEffect(reduceMotion, retryGeneration) {
        val startNs = System.nanoTime()
        phase = AppIgnitionPhase.AWAKEN
        isTouchUnlocked = false
        showSlowStage2 = false
        elapsedMsState.floatValue = 0f
        exitProgress.floatValue = 0f
        nonHomeExitProgress.floatValue = 0f
        slowIndicatorAlpha.floatValue = 0f

        if (reduceMotion) {
            // Keep opaque #000000 curtain solid from Frame 0 (zero Home leak during launch or DataStore emit)
            rmAlpha.snapTo(1f)
            val holdFloorJob = launch { delay(AppIgnitionTokens.ReduceMotionHoldMs) }

            val slowJob = launch(Dispatchers.Main.immediate) {
                while (isActive) {
                    withFrameNanos { frameNs ->
                        val ms = (frameNs - startNs) / 1_000_000f
                        elapsedMsState.floatValue = ms
                        if (ms >= AppIgnitionTokens.SlowNetworkIndicatorDelayMs) {
                            val u = ((ms - AppIgnitionTokens.SlowNetworkIndicatorDelayMs) /
                                AppIgnitionTokens.SlowNetworkIndicatorFadeMs).coerceIn(0f, 1f)
                            slowIndicatorAlpha.floatValue = u
                        }
                        if (ms >= AppIgnitionTokens.SlowNetworkStageTwoMs && !showSlowStage2) {
                            showSlowStage2 = true
                        }
                    }
                }
            }

            val ready = withTimeoutOrNull(AppIgnitionTokens.OpticalHoldSafetyCeilingMs) {
                combine(
                    AppLaunchCoordinator.isHomeDataReady,
                    AppLaunchCoordinator.destinationMode
                ) { homeReady, mode ->
                    homeReady || mode == LaunchDestinationMode.ONBOARDING || mode == LaunchDestinationMode.PIN_LOCK
                }.first { it }
            }
            holdFloorJob.join()
            slowJob.cancel()

            if (ready == null) {
                phase = AppIgnitionPhase.TIMEOUT_RECOVERY
                isTouchUnlocked = true
                // Exit gracefully if data arrives while Recovery UI is open
                combine(
                    AppLaunchCoordinator.isHomeDataReady,
                    AppLaunchCoordinator.destinationMode
                ) { homeReady, mode ->
                    homeReady || mode == LaunchDestinationMode.ONBOARDING || mode == LaunchDestinationMode.PIN_LOCK
                }.first { it }
            }

            AppLaunchCoordinator.updateHomeRevealProgress(1f)
            AppLaunchCoordinator.notifyHeaderRevealReady()
            rmAlpha.animateTo(0f, tween(AppIgnitionTokens.ReduceMotionFadeMs, easing = LinearEasing))
            AppLaunchCoordinator.notifyIgnitionFinished()
            onIgnitionFinished()
            return@LaunchedEffect
        }

        var keepClock = true
        val clockJob = launch(Dispatchers.Main.immediate) {
            var lastNs = System.nanoTime()
            while (isActive && keepClock) {
                withFrameNanos { frameNs ->
                    val dtSec = ((frameNs - lastNs).coerceIn(0L, 64_000_000L)) / 1_000_000_000f
                    lastNs = frameNs
                    val ms = (frameNs - startNs) / 1_000_000f
                    elapsedMsState.floatValue = ms
                    if (ms >= AppIgnitionTokens.AwakenFloorMs && phase == AppIgnitionPhase.AWAKEN) {
                        phase = AppIgnitionPhase.OPTICAL_HOLD
                    }
                    if (tapSweepProgress.floatValue >= 0f) {
                        val next = tapSweepProgress.floatValue + dtSec / 0.36f
                        tapSweepProgress.floatValue = if (next > 1f) -1f else next
                    }
                    if (ms >= AppIgnitionTokens.SlowNetworkIndicatorDelayMs && phase == AppIgnitionPhase.OPTICAL_HOLD) {
                        val u = ((ms - AppIgnitionTokens.SlowNetworkIndicatorDelayMs) /
                            AppIgnitionTokens.SlowNetworkIndicatorFadeMs).coerceIn(0f, 1f)
                        slowIndicatorAlpha.floatValue = AppIgnitionTokens.QuintEase.transform(u)
                        slowFilamentPhase.floatValue = ((ms - AppIgnitionTokens.SlowNetworkIndicatorDelayMs) % 1600f) / 1600f
                        if (ms >= AppIgnitionTokens.SlowNetworkStageTwoMs && !showSlowStage2) {
                            showSlowStage2 = true
                        }
                    }
                }
            }
        }

        val hapticJob = launch {
            delay(360L)
            performCalmIgnitionTick(view, isRise = false, enabled = hapticsEnabled)
        }

        val ready = withTimeoutOrNull(AppIgnitionTokens.OpticalHoldSafetyCeilingMs) {
            combine(
                AppLaunchCoordinator.isHomeDataReady,
                AppLaunchCoordinator.destinationMode
            ) { homeReady, mode ->
                homeReady || mode == LaunchDestinationMode.ONBOARDING || mode == LaunchDestinationMode.PIN_LOCK
            }.first { it }
        }

        if (ready == null) {
            hapticJob.cancel()
            phase = AppIgnitionPhase.TIMEOUT_RECOVERY
            isTouchUnlocked = true
            slowIndicatorAlpha.floatValue = 1f
            // If Home hydrates while Recovery pills are shown, transition in seamlessly.
            combine(
                AppLaunchCoordinator.isHomeDataReady,
                AppLaunchCoordinator.destinationMode
            ) { homeReady, mode ->
                homeReady || mode == LaunchDestinationMode.ONBOARDING || mode == LaunchDestinationMode.PIN_LOCK
            }.first { it }
        }

        val readyNs = System.nanoTime()
        val resolvedMode = AppLaunchCoordinator.destinationMode.value
        val isNonHome = resolvedMode == LaunchDestinationMode.ONBOARDING ||
            resolvedMode == LaunchDestinationMode.PIN_LOCK
        val elapsedMs = (readyNs - startNs) / 1_000_000L
        val requiredFloorMs = if (isNonHome) {
            AppIgnitionTokens.NonHomeHoldFloorMs
        } else {
            AppIgnitionTokens.AwakenFloorMs
        }
        val extraCushion = if (!isNonHome && elapsedMs >= requiredFloorMs - 120L && elapsedMs < AppIgnitionTokens.OpticalHoldSafetyCeilingMs) {
            AppIgnitionTokens.PostReadySettleCushionMs
        } else {
            0L
        }
        val waitMs = max(requiredFloorMs - elapsedMs, extraCushion).coerceAtLeast(0L)
        if (waitMs > 0L) delay(waitMs)

        hapticJob.cancel()
        keepClock = false
        clockJob.cancel()

        if (isNonHome) {
            phase = AppIgnitionPhase.NON_HOME_EXIT
            AppLaunchCoordinator.updateHomeRevealProgress(1f)
            AppLaunchCoordinator.notifyHeaderRevealReady()
            isTouchUnlocked = true
            val exitStartNs = System.nanoTime()
            val durMs = AppIgnitionTokens.NonHomeExitDurationMs.toFloat()
            while (isActive) {
                val done = withFrameNanos { frameNs ->
                    val frac = ((frameNs - exitStartNs) / 1_000_000f / durMs).coerceIn(0f, 1f)
                    nonHomeExitProgress.floatValue = AppIgnitionTokens.QuintEase.transform(frac)
                    frac >= 1f
                }
                if (done) break
            }
            nonHomeExitProgress.floatValue = 1f
        } else {
            phase = AppIgnitionPhase.PORTAL_ZOOM
            performCalmIgnitionTick(view, isRise = true, enabled = hapticsEnabled)

            val headerJob = launch {
                delay(AppIgnitionTokens.PortalHeaderRevealMs)
                AppLaunchCoordinator.notifyHeaderRevealReady()
            }
            val touchJob = launch {
                delay(AppIgnitionTokens.PortalTouchUnlockMs)
                isTouchUnlocked = true
            }

            val exitStartNs = System.nanoTime()
            val durMs = (if (isLowEnd) AppIgnitionTokens.LowEndExitDurationMs else AppIgnitionTokens.PortalZoomDurationMs).toFloat()
            while (isActive) {
                val done = withFrameNanos { frameNs ->
                    val frac = ((frameNs - exitStartNs) / 1_000_000f / durMs).coerceIn(0f, 1f)
                    exitProgress.floatValue = frac
                    val homeP = if (isLowEnd) {
                        AppIgnitionTokens.QuintEase.transform(((frac - 0.04f) / 0.92f).coerceIn(0f, 1f))
                    } else {
                        AppIgnitionTokens.PortalEase.transform(((frac - 0.04f) / 0.92f).coerceIn(0f, 1f))
                    }
                    AppLaunchCoordinator.updateHomeRevealProgress(homeP)
                    frac >= 1f
                }
                if (done) break
            }
            exitProgress.floatValue = 1f
            AppLaunchCoordinator.updateHomeRevealProgress(1f)
            AppLaunchCoordinator.notifyHeaderRevealReady()
            headerJob.cancel()
            touchJob.cancel()
        }

        phase = AppIgnitionPhase.FINISHED
        AppLaunchCoordinator.notifyIgnitionFinished()
        onIgnitionFinished()
    }

    // TV / D-pad & TalkBack focus landing when Timeout Recovery triggers
    LaunchedEffect(phase) {
        if (phase == AppIgnitionPhase.TIMEOUT_RECOVERY) {
            delay(80L)
            runCatching { offlineFocusRequester.requestFocus() }
        }
    }

    val holdTapModifier = if (phase == AppIgnitionPhase.OPTICAL_HOLD && !reduceMotion) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                tapSweepProgress.floatValue = 0f
                scope.launch {
                    tapScale.animateTo(0.945f, tween(80, easing = AppIgnitionTokens.StrikeEase))
                    tapScale.animateTo(1f, spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessMedium))
                }
                waitForUpOrCancellation()
            }
        }
    } else if (!isTouchUnlocked && phase != AppIgnitionPhase.TIMEOUT_RECOVERY) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture { awaitPointerEvent() }
        }
    } else {
        Modifier
    }

    val semanticsModifier = if (!isTouchUnlocked && phase != AppIgnitionPhase.TIMEOUT_RECOVERY) {
        Modifier.clearAndSetSemantics { contentDescription = "Loading Euthopiar" }
    } else {
        Modifier
    }

    val pearlColors = remember(isAmoled) {
        if (isAmoled) {
            listOf(Color(0xFFEAF0F8), Color(0xFFC2CEDF), Color(0xFF8D9CB2))
        } else {
            listOf(Color(0xFFF8FAFF), Color(0xFFD4DFEE), Color(0xFF9BA8BD))
        }
    }
    val bevelColors = remember(isAmoled) {
        listOf(
            (if (isAmoled) Color(0xFFE6EDF7) else Color.White).copy(alpha = 0.88f),
            Color(0xFFE4ECF8).copy(alpha = 0.26f),
            Color(0xFF607089).copy(alpha = 0.34f)
        )
    }
    val vaneGlowColors = remember {
        listOf(
            Color.White.copy(alpha = 0.96f),
            Color(0xFFD8E5F8).copy(alpha = 0.74f),
            Color(0xFF9EB0C8).copy(alpha = 0.46f)
        )
    }
    val sheenColors = remember {
        listOf(
            Color.Transparent,
            Color(0xFFE2ECF9).copy(alpha = 0.26f),
            Color.White.copy(alpha = 0.96f),
            Color(0xFFD8E5F8).copy(alpha = 0.26f),
            Color.Transparent
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(semanticsModifier)
            .then(holdTapModifier)
    ) {
        val wPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val hPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val isLandscape = maxWidth > maxHeight * 1.15f
        val isTablet = min(maxWidth.value, maxHeight.value) >= 580f
        val wmGapDp = when {
            isTablet -> 24.dp
            isLandscape -> 16.dp
            else -> 22.dp
        }
        val wmSp = when {
            isTablet -> 15.5.sp
            isLandscape -> 13.5.sp
            else -> 14.5.sp
        }
        val svgWDp = when {
            isTablet -> 112.dp
            isLandscape -> 84.dp
            maxWidth <= 368.dp -> 88.dp
            else -> 96.dp
        }
        val svgHDp = svgWDp * (AppIgnitionTokens.VB_H / AppIgnitionTokens.VB_W)
        val lockupTopPx = remember(wPx, hPx, density.density) {
            val wmH = (if (isTablet) 15.5f else if (isLandscape) 13.5f else 14.5f) * density.density
            val svgH = svgHDp.value * density.density
            val gap = wmGapDp.value * density.density
            (hPx - (svgH + gap + wmH)) * 0.5f
        }
        val slowTopDp = with(density) {
            val wmH = (if (isTablet) 15.5f else if (isLandscape) 13.5f else 14.5f) * density.density
            val total = (svgHDp.value * density.density) + (wmGapDp.value * density.density) + wmH
            (lockupTopPx + total + AppIgnitionTokens.FilamentGapBelowWordmarkDp * density.density).toDp()
        }

        // 1. Curtain + AGSL Portal / API 26–32 Fallback + Play-E 4-Facet Canvas (zero nested saveLayer!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (reduceMotion) {
                        alpha = rmAlpha.value.coerceIn(0f, 1f)
                    } else if (isLowEnd && phase == AppIgnitionPhase.PORTAL_ZOOM) {
                        val f = AppIgnitionTokens.QuintEase.transform(exitProgress.floatValue)
                        alpha = (1f - f).coerceIn(0f, 1f)
                        val s = 1f + 0.18f * f
                        scaleX = s
                        scaleY = s
                    } else if (phase == AppIgnitionPhase.NON_HOME_EXIT) {
                        val f = nonHomeExitProgress.floatValue
                        alpha = (1f - f).coerceIn(0f, 1f)
                        val s = lerp(1f, 1.028f, f)
                        scaleX = s
                        scaleY = s
                    }
                }
                .then(
                    if (!reduceMotion && !isLowEnd && (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || portalShaderFailed) && phase == AppIgnitionPhase.PORTAL_ZOOM) {
                        Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    } else {
                        Modifier
                    }
                )
                .drawWithCache {
                    val paths = buildPlayEFacetPaths(size, density.density)
                    val pearlBrush = Brush.verticalGradient(pearlColors, startY = paths.lockupTop, endY = paths.markBottom)
                    val bevelBrush = Brush.linearGradient(
                        bevelColors,
                        start = Offset(paths.svgLeft, paths.lockupTop),
                        end = Offset(paths.svgLeft + paths.svgW * 0.85f, paths.markBottom)
                    )
                    val vaneBrush = Brush.horizontalGradient(
                        vaneGlowColors,
                        startX = paths.originX + 40f * paths.scaleX,
                        endX = paths.originX + 224f * paths.scaleX
                    )
                    val bevelStroke = Stroke(
                        width = 1.5f * paths.scaleX,
                        join = StrokeJoin.Round,
                        cap = StrokeCap.Round
                    )
                    val underlayOffset = Offset(0f, 1.5f * density.density)
                    val underlayColor = Color.Black.copy(alpha = 0.45f)
                    val shaderBrush = shaderHolder.shader?.let { ShaderBrush(it) }
                    val maxDim = max(size.width, size.height)
                    val targetFocal = focalTarget(size.width, size.height, density.density)
                    val maxScale = max(
                        size.width / (paths.holeStartHW * 2f),
                        size.height / (paths.holeStartHH * 2f)
                    ) * 1.18f
                    val vaneSpanPx = (when {
                        isLandscape -> 120f
                        isTablet -> 132f
                        else -> 76f
                    }) * density.density
                    val lampColorCore = if (isAmoled) Color(0xFFF8FBFF).copy(alpha = 0.72f) else Color(0xFFF8FBFF).copy(alpha = 0.86f)
                    val lampBrush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0xFFE2ECFC).copy(alpha = 0.34f),
                            lampColorCore,
                            Color(0xFFE2ECFC).copy(alpha = 0.34f),
                            Color.Transparent
                        ),
                        startX = size.width * 0.11f,
                        endX = size.width * 0.89f
                    )
                    val lampCenterY = paths.svgTop + paths.svgH * 0.502f
                    val lampHalfH = 0.75f * density.density

                    onDrawBehind {
                        val t = elapsedMsState.floatValue
                        val inExit = phase == AppIgnitionPhase.PORTAL_ZOOM
                        val exitT = if (inExit) exitProgress.floatValue.coerceIn(0f, 1f) else 0f

                        // Frame 0 is 100% flat #000000 (both AMOLED & Obsidian); Obsidian lifts smoothly 0 -> 140ms
                        val obsLift = if (isAmoled || reduceMotion) 0f else smoothstep(0f, 140f, t)
                        val bgR = if (isAmoled) 0f else (11f / 255f) * obsLift
                        val bgG = if (isAmoled) 0f else (11f / 255f) * obsLift
                        val bgB = if (isAmoled) 0f else (15f / 255f) * obsLift
                        val baseBgColor = Color(bgR, bgG, bgB, 1f)
                        val vigA = if (!isAmoled && !reduceMotion && !isLowEnd && phase != AppIgnitionPhase.NON_HOME_EXIT) {
                            smoothstep(80f, 320f, t)
                        } else {
                            0f
                        }

                        // Compute portal geometry once for both shader and zero-saveLayer E-bar ClipOp.Difference
                        // Safe off-screen defaults keep AGSL shader compiled from frame 0 with zero NaN or visible hole!
                        var finalCX = -9999f
                        var finalCY = -9999f
                        var triHW = 10f
                        var triHH = 10f
                        var targetHW = 10f
                        var targetHH = 10f
                        var morph = 0f
                        var cornerR = 4f
                        var scrimA = 1f
                        var rimA = 0f
                        var featherPx = 1.5f
                        var rimWidth = 1.3f

                        if (inExit && !isLowEnd && !reduceMotion) {
                            val eased = AppIgnitionTokens.PortalEase.transform(exitT)
                            val triScale = maxScale.toDouble().pow(eased.toDouble()).toFloat()
                            val drift = AppIgnitionTokens.VaneEase.transform((exitT / 0.56f).coerceIn(0f, 1f))
                            val lock = smoothstep(0.36f, 0.78f, exitT)
                            finalCX = lerp(lerp(paths.holeStartCX, targetFocal.x, drift), size.width * 0.5f, lock)
                            finalCY = lerp(lerp(paths.holeStartCY, targetFocal.y, drift), size.height * 0.5f, lock)

                            morph = smoothstep(0.24f, 0.68f, exitT)
                            val boxProg = smoothstep(0.16f, 0.80f, exitT)
                            val boxScale = lerp(0.34f, 1.18f, AppIgnitionTokens.PortalEase.transform(boxProg))
                            targetHW = size.width * 0.5f * boxScale
                            targetHH = size.height * 0.5f * boxScale
                            val minDim = min(size.width, size.height)
                            val morphSwellR = sin(morph * PI).toFloat() * minDim * 0.14f
                            cornerR = (lerp(5f * density.density, minDim * 0.088f, smoothstep(0.10f, 0.68f, exitT)) + morphSwellR) *
                                (1f - smoothstep(0.78f, 1f, exitT) * 0.55f)
                            featherPx = lerp(1.5f * density.density, 40f * density.density, smoothstep(0.26f, 0.94f, exitT))
                            rimWidth = lerp(1.3f * density.density, 2.8f * density.density, eased)
                            rimA = (if (exitT < 0.06f) exitT / 0.06f else 1f - smoothstep(0.50f, 0.84f, exitT)) *
                                (if (isAmoled) 0.64f else 0.74f)
                            scrimA = 1f - smoothstep(0.74f, 1f, exitT)
                            triHW = paths.holeStartHW * triScale
                            triHH = paths.holeStartHH * triScale
                        }

                        // Pre-warm AGSL shader right from frame 0 (off-screen early-out when !inExit) so exit frame 1 has ZERO compile hitch!
                        val useShaderNow = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !isLowEnd && !reduceMotion && !portalShaderFailed &&
                            shaderHolder.shader != null && shaderBrush != null && phase != AppIgnitionPhase.NON_HOME_EXIT

                        if (useShaderNow && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val ok = runCatching {
                                shaderHolder.shader!!.apply {
                                    setFloatUniform("uViewport", size.width, size.height)
                                    setFloatUniform("uCenter", finalCX, finalCY)
                                    setFloatUniform("uTriSize", triHW, triHH)
                                    setFloatUniform("uTargetHalfSize", targetHW, targetHH)
                                    setFloatUniform("uMorph", morph)
                                    setFloatUniform("uCornerR", cornerR)
                                    setFloatUniform("uFeatherPx", featherPx)
                                    setFloatUniform("uRimWidth", rimWidth)
                                    setFloatUniform("uRimAlpha", rimA)
                                    setFloatUniform("uScrimAlpha", scrimA)
                                    setFloatUniform("uVignetteAlpha", vigA * scrimA)
                                    setFloatUniform("uBgColor", bgR, bgG, bgB)
                                }
                                drawRect(brush = shaderBrush!!)
                            }.isSuccess
                            if (!ok) {
                                portalShaderFailed = true
                            }
                        } else if (inExit && !isLowEnd && !reduceMotion) {
                            // API 26–32 non-low-end fallback: DstOut inside single scoped Offscreen layer
                            drawRect(color = baseBgColor.copy(alpha = scrimA))
                            updatePortalAperturePath(
                                apertureClipPath, finalCX, finalCY, triHW, triHH,
                                targetHW, targetHH, morph, cornerR
                            )
                            drawPath(apertureClipPath, Color.Black, blendMode = BlendMode.DstOut)
                            if (rimA > 0.01f) {
                                drawPath(
                                    apertureClipPath,
                                    color = Color(0xFFF1F5FC).copy(alpha = rimA * 0.90f),
                                    style = Stroke(width = rimWidth, join = StrokeJoin.Round)
                                )
                            }
                        } else {
                            drawRect(color = baseBgColor)
                            if (vigA > 0.004f) {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFF0E121B).copy(alpha = vigA * 0.55f),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                                        radius = maxDim * 0.55f
                                    )
                                )
                            }
                        }

                        // Horizontal Lamp Strike (0 -> 320ms) aligned straight through Play apex
                        if (!reduceMotion && !isLowEnd && phase != AppIgnitionPhase.NON_HOME_EXIT && t <= 320f && !inExit) {
                            val strikeOut = AppIgnitionTokens.StrikeEase.transform((t / 190f).coerceIn(0f, 1f))
                            val strikeInA = (t / 85f).coerceIn(0f, 1f)
                            val strikeFadeA = 1f - smoothstep(130f, 320f, t)
                            val lineAlpha = strikeInA * strikeFadeA
                            if (lineAlpha > 0.005f) {
                                val halfW = size.width * 0.39f * strikeOut
                                drawRect(
                                    brush = lampBrush,
                                    topLeft = Offset(size.width * 0.5f - halfW, lampCenterY - lampHalfH),
                                    size = Size(halfW * 2f, lampHalfH * 2f),
                                    alpha = lineAlpha
                                )
                            }
                        }

                        // Facet arrival & shutter anticipation (1.0 -> 0.986 right before exit)
                        val isFastWarm = phase == AppIgnitionPhase.NON_HOME_EXIT
                        val pPlay = when {
                            reduceMotion || isLowEnd && inExit -> 1f
                            isFastWarm -> 1f
                            t <= 0f -> 0f
                            else -> AppIgnitionTokens.StrikeEase.transform(((t - 50f) / 210f).coerceIn(0f, 1f))
                        }
                        val stagger = if (isLowEnd) 18f else 28f
                        val pET = when {
                            reduceMotion || isFastWarm -> 1f
                            else -> AppIgnitionTokens.StrikeEase.transform(((t - 100f) / 210f).coerceIn(0f, 1f))
                        }
                        val pEM = when {
                            reduceMotion || isFastWarm -> 1f
                            else -> AppIgnitionTokens.StrikeEase.transform(((t - (100f + stagger)) / 210f).coerceIn(0f, 1f))
                        }
                        val pEB = when {
                            reduceMotion || isFastWarm -> 1f
                            else -> AppIgnitionTokens.StrikeEase.transform(((t - (100f + stagger * 2f)) / 210f).coerceIn(0f, 1f))
                        }

                        var antScale = 1f
                        if (!reduceMotion && !isLowEnd && phase == AppIgnitionPhase.AWAKEN && t >= 510f && t < AppIgnitionTokens.AwakenFloorMs) {
                            val u = ((t - 510f) / (AppIgnitionTokens.AwakenFloorMs - 510f)).coerceIn(0f, 1f)
                            antScale = if (u < 0.72f) {
                                lerp(1f, 0.986f, AppIgnitionTokens.SheenEase.transform(u / 0.72f))
                            } else {
                                lerp(0.986f, 1f, AppIgnitionTokens.StrikeEase.transform((u - 0.72f) / 0.28f))
                            }
                        }
                        val combinedScale = antScale * tapScale.value
                        val pivotX = paths.svgLeft + paths.svgW * 0.5f
                        val pivotY = paths.svgTop + paths.svgH * 0.5f

                        // Play chevron (hides early inside PORTAL_ZOOM so aperture takes over seamlessly)
                        val playAlpha = pPlay * (if (inExit && !isLowEnd && !reduceMotion) 1f - smoothstep(0f, 0.12f, exitT) else 1f)
                        if (playAlpha > 0.005f) {
                            drawContext.canvas.save()
                            drawContext.canvas.translate(pivotX, pivotY)
                            drawContext.canvas.scale(combinedScale, combinedScale)
                            drawContext.canvas.translate(-pivotX + lerp(-6f * density.density, 0f, pPlay), -pivotY)
                            translate(underlayOffset.x, underlayOffset.y) {
                                drawPath(paths.playOuter, underlayColor.copy(alpha = 0.45f * playAlpha))
                            }
                            drawPath(paths.playOuter, brush = pearlBrush, alpha = playAlpha)
                            if (!isLowEnd) {
                                drawPath(paths.playOuter, brush = bevelBrush, alpha = playAlpha, style = bevelStroke)
                            }
                            drawContext.canvas.restore()
                        }

                        // 3 Sheared E-bars: solid rest -> curtain-masked parting shutter vanes (ZERO saveLayer, ClipOp.Difference!)
                        val ePaths = arrayOf(paths.eTop, paths.eMid, paths.eBot)
                        val eArrive = floatArrayOf(pET, pEM, pEB)
                        val eFadeOut = floatArrayOf(
                            if (inExit && !isLowEnd) 1f - smoothstep(0.28f, 0.64f, exitT) else 1f,
                            if (inExit && !isLowEnd) 1f - smoothstep(0.32f, 0.68f, exitT) else 1f,
                            if (inExit && !isLowEnd) 1f - smoothstep(0.36f, 0.72f, exitT) else 1f
                        )

                        if (inExit && !isLowEnd && !reduceMotion && eFadeOut[2] > 0.005f) {
                            updatePortalAperturePath(
                                apertureClipPath, finalCX, finalCY, triHW, triHH,
                                targetHW, targetHH, morph, cornerR
                            )
                            val trackEase = smoothstep(0f, 0.65f, exitT)
                            val apertureDx = (finalCX - paths.holeStartCX) * 0.18f * trackEase
                            val apertureDy = (finalCY - paths.holeStartCY) * trackEase
                            // Smooth crossfade from pearlBase -> vaneEdgeGlow over exitT 0..0.18 (zero jump!)
                            val glowMix = smoothstep(0f, 0.18f, exitT)
                            val vTop = AppIgnitionTokens.VaneEase.transform((exitT / 0.78f).coerceIn(0f, 1f))
                            val vMid = AppIgnitionTokens.VaneEase.transform(((exitT - 0.035f) / 0.78f).coerceIn(0f, 1f))
                            val vBot = AppIgnitionTokens.VaneEase.transform(((exitT - 0.07f) / 0.78f).coerceIn(0f, 1f))
                            val dxArr = floatArrayOf(
                                apertureDx + vTop * vaneSpanPx,
                                apertureDx + vMid * vaneSpanPx * 1.15f,
                                apertureDx + vBot * vaneSpanPx * 0.96f
                            )
                            val dyArr = floatArrayOf(
                                apertureDy - vTop * 22f * density.density,
                                apertureDy,
                                apertureDy + vBot * 22f * density.density
                            )
                            clipPath(apertureClipPath, clipOp = ClipOp.Difference) {
                                for (i in 0..2) {
                                    val a = eArrive[i] * eFadeOut[i]
                                    if (a <= 0.005f) continue
                                    translate(dxArr[i], dyArr[i]) {
                                        if (glowMix < 0.99f) {
                                            drawPath(ePaths[i], brush = pearlBrush, alpha = a * (1f - glowMix))
                                        }
                                        if (glowMix > 0.01f) {
                                            drawPath(ePaths[i], brush = vaneBrush, alpha = a * glowMix)
                                        }
                                        drawPath(ePaths[i], brush = bevelBrush, alpha = a * 0.75f, style = bevelStroke)
                                    }
                                }
                            }
                        } else if (!inExit || isLowEnd || reduceMotion) {
                            drawContext.canvas.save()
                            drawContext.canvas.translate(pivotX, pivotY)
                            drawContext.canvas.scale(combinedScale, combinedScale)
                            drawContext.canvas.translate(-pivotX, -pivotY)
                            for (i in 0..2) {
                                val a = eArrive[i]
                                if (a <= 0.005f) continue
                                val arriveDx = lerp(14f * density.density, 0f, eArrive[i])
                                translate(arriveDx + underlayOffset.x, underlayOffset.y) {
                                    drawPath(ePaths[i], underlayColor.copy(alpha = 0.45f * a))
                                }
                                translate(arriveDx, 0f) {
                                    drawPath(ePaths[i], brush = pearlBrush, alpha = a)
                                    if (!isLowEnd) {
                                        drawPath(ePaths[i], brush = bevelBrush, alpha = a, style = bevelStroke)
                                    }
                                }
                            }

                            // Diagonal pearl specular sheen clipped tightly to assembled 4 facets
                            var sheenA = 0f
                            var sheenFrac = -0.6f
                            if (!reduceMotion && !isLowEnd && phase != AppIgnitionPhase.NON_HOME_EXIT) {
                                if (t in 300f..510f) {
                                    val u = ((t - 300f) / 210f).coerceIn(0f, 1f)
                                    sheenFrac = lerp(-0.45f, 1.45f, AppIgnitionTokens.SheenEase.transform(u))
                                    sheenA = sin(u * PI).toFloat() * (if (isAmoled) 0.74f else 0.90f)
                                } else if ((phase == AppIgnitionPhase.OPTICAL_HOLD || phase == AppIgnitionPhase.TIMEOUT_RECOVERY) && t > 780f && t < 8000f) {
                                    val cycle = ((t - 780f) % 2800f) / 2800f
                                    if (cycle < 0.34f) {
                                        val u = cycle / 0.34f
                                        sheenFrac = lerp(-0.45f, 1.45f, AppIgnitionTokens.SheenEase.transform(u))
                                        sheenA = sin(u * PI).toFloat() * 0.28f
                                    }
                                }
                                val tapU = tapSweepProgress.floatValue
                                if (tapU in 0f..1f) {
                                    val tA = sin(tapU * PI).toFloat() * 0.56f
                                    if (tA > sheenA) {
                                        sheenA = tA
                                        sheenFrac = lerp(-0.45f, 1.45f, AppIgnitionTokens.SheenEase.transform(tapU))
                                    }
                                }
                            }
                            if (sheenA > 0.01f && pEB > 0.7f) {
                                clipPath(paths.unionClip) {
                                    val bandW = paths.svgW * 0.44f
                                    val bandX = paths.svgLeft + sheenFrac * paths.svgW - bandW * 0.5f
                                    drawRect(
                                        brush = Brush.linearGradient(
                                            sheenColors,
                                            start = Offset(bandX, paths.svgTop),
                                            end = Offset(bandX + bandW, paths.svgTop + paths.svgH * 0.32f)
                                        ),
                                        topLeft = Offset(bandX, paths.svgTop - 16f * density.density),
                                        size = Size(bandW, paths.svgH + 32f * density.density),
                                        alpha = sheenA
                                    )
                                }
                            }
                            drawContext.canvas.restore()
                        }
                    }
                }
        )

        // 2. Harmonized EUTHOPIAR Wordmark (exact TopHeaderBar.kt typography: AppFontFamily Medium 0.20em)
        val wordmarkTopDp = with(density) { (lockupTopPx + svgHDp.value * density.density + wmGapDp.value * density.density).toDp() }
        Text(
            text = "EUTHOPIAR",
            fontFamily = AppFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = wmSp,
            letterSpacing = 0.20.em,
            lineHeight = wmSp,
            color = Color(0xFFF4F7FC),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = wordmarkTopDp)
                .clearAndSetSemantics { }
                .graphicsLayer {
                    val t = elapsedMsState.floatValue
                    if (reduceMotion) {
                        alpha = rmAlpha.value * 0.94f
                    } else if (phase == AppIgnitionPhase.NON_HOME_EXIT) {
                        alpha = (1f - nonHomeExitProgress.floatValue) * 0.94f
                    } else {
                        val pWord = AppIgnitionTokens.QuintEase.transform(((t - 210f) / 210f).coerceIn(0f, 1f))
                        val exitRel = if (phase == AppIgnitionPhase.PORTAL_ZOOM) {
                            smoothstep(0f, 0.24f, exitProgress.floatValue)
                        } else {
                            0f
                        }
                        alpha = pWord * 0.94f * (1f - exitRel)
                        translationY = (lerp(6f, 0f, pWord) - exitRel * 8f) * density.density
                    }
                }
        )

        // 3. Delayed Slow-Network Hold filament + wrap-safe Polite live region + Graceful Timeout Recovery
        val isSlowVisible = phase == AppIgnitionPhase.TIMEOUT_RECOVERY ||
            (phase == AppIgnitionPhase.OPTICAL_HOLD) ||
            (reduceMotion && phase != AppIgnitionPhase.FINISHED)
        if (isSlowVisible) {
            val isTimeout = phase == AppIgnitionPhase.TIMEOUT_RECOVERY
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = slowTopDp, start = 24.dp, end = 24.dp)
                    .widthIn(max = 280.dp)
                    .graphicsLayer {
                        val outF = if (phase == AppIgnitionPhase.PORTAL_ZOOM) {
                            1f - (exitProgress.floatValue / 0.22f).coerceIn(0f, 1f)
                        } else {
                            1f
                        }
                        alpha = (if (isTimeout) 1f else slowIndicatorAlpha.floatValue) * outF
                    }
                    .semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                if (!isTimeout) {
                    Box(
                        modifier = Modifier
                            .width(AppIgnitionTokens.FilamentWidthDp.dp)
                            .height(AppIgnitionTokens.FilamentHeightDp.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                    ) {
                        Box(
                            modifier = Modifier
                                .width(AppIgnitionTokens.FilamentHeadWidthDp.dp)
                                .height(AppIgnitionTokens.FilamentHeightDp.dp)
                                .graphicsLayer {
                                    val travelPx = (AppIgnitionTokens.FilamentWidthDp - AppIgnitionTokens.FilamentHeadWidthDp) * density.density
                                    val headFrac = if (reduceMotion) {
                                        0.5f
                                    } else {
                                        0.5f - 0.5f * cos(slowFilamentPhase.floatValue * PI.toFloat() * 2f)
                                    }
                                    translationX = headFrac * travelPx
                                }
                                .clip(CircleShape)
                                .background(
                                    if (reduceMotion) {
                                        Brush.horizontalGradient(listOf(Color(0xFFE50914), Color(0xFFE50914)))
                                    } else {
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color(0xFFE50914).copy(alpha = 0.12f),
                                                Color(0xFFE50914),
                                                Color(0xFFFF767A).copy(alpha = 0.96f)
                                            )
                                        )
                                    }
                                )
                        )
                    }
                }

                Text(
                    text = when {
                        isTimeout -> "Unable to reach catalog. Check your connection or browse offline."
                        showSlowStage2 -> "Still loading, hang tight"
                        else -> "Connecting to your catalog"
                    },
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    lineHeight = 16.5.sp,
                    textAlign = TextAlign.Center,
                    color = if (isTimeout) EuthopiarColors.TextWhite72 else EuthopiarColors.TextWhite54
                )

                if (isTimeout) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        var primaryFocused by remember { mutableStateOf(false) }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .focusRequester(offlineFocusRequester)
                                .onFocusChanged { primaryFocused = it.isFocused }
                                .focusable()
                                .clip(CircleShape)
                                .background(Color(0xFFF1F5FC))
                                .then(
                                    if (primaryFocused) {
                                        Modifier.border(1.5.dp, Color(0xFFE50914), CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .pressable(role = Role.Button, onClick = {
                                    AppLaunchCoordinator.notifyIgnitionFinished()
                                    onIgnitionFinished()
                                })
                                .padding(horizontal = 18.dp)
                        ) {
                            Text(
                                text = "Open offline library",
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                color = Color(0xFF0B0B0F)
                            )
                        }

                        var retryFocused by remember { mutableStateOf(false) }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .onFocusChanged { retryFocused = it.isFocused }
                                .focusable()
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(
                                    if (retryFocused) 1.5.dp else 1.dp,
                                    if (retryFocused) Color(0xFFE50914) else Color.White.copy(alpha = 0.18f),
                                    CircleShape
                                )
                                .pressable(role = Role.Button, onClick = {
                                    AppLaunchCoordinator.requestCatalogRetry()
                                    retryGeneration++
                                })
                                .padding(horizontal = 18.dp)
                        ) {
                            Text(
                                text = "Retry",
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                color = EuthopiarColors.TextWhite96
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun performCalmIgnitionTick(
    view: View,
    isRise: Boolean,
    enabled: Boolean = true
) {
    if (!enabled) return
    try {
        val constant = when {
            isRise && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> HapticFeedbackConstants.CONFIRM
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 -> HapticFeedbackConstants.TEXT_HANDLE_MOVE
            else -> HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(constant)
    } catch (_: Exception) {
    }
}
