package com.nuvio.tv.ui.screens.player

import androidx.compose.ui.graphics.toArgb
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import android.view.ViewGroup
import com.nuvio.tv.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Noble fork: the Mosaic intros, on a 1600 x 900 stage scaled to cover the screen.
 *
 * 5 Dec 2026 (Nabil signed off star-A-fly-v2, replacing the 8-point zellige star): the five-point Moroccan star. One
 * gold line draws the interlaced star in a single stroke, weaving over and under as it goes.
 * - [night] false, "Portal" (app launch, 5.19 s): on the theme's deep colour. As the line closes (1.95 s) MOSAIC snaps
 *   in with the G1 sting's first hit; the logo holds; then the camera flies into the star while the whole picture
 *   fades to black.
 * - [night] true, "Night Portal" (first play of a film or show, 2.4 s): on black, no word. The line closes on the first
 *   hit (1.05 s), holds, then flies through to black.
 * Design source: noble-mosaic-reskin/motifs/star5/star5-anim.html (1280 x 720, scaled 1.25 onto this stage).
 *
 * Both end on pure black. [totalMs] stretches or shrinks the design to the intro's length.
 */
internal class PortalRenderer(
    resources: Resources,
    private val night: Boolean,
    private val totalMs: Float = if (night) NIGHT_MS else LAUNCH_MS,
    /** Noble fork (noble.23 test): the intros take the chosen Mosaic theme's colours. */
    private val variant: com.nuvio.tv.ui.theme.MosaicVariant = com.nuvio.tv.ui.theme.Mosaic.variant
) : IntroFrame {
    private val designMs = if (night) NIGHT_MS else LAUNCH_MS
    private val marcellus: Typeface? = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
        runCatching { resources.getFont(R.font.marcellus_regular) }.getOrNull()
    } else null

    private val blackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK }

    // The launch star (5 Dec). Stage = the design's 1280 x 720 times 1.25.
    private val starPoints: Array<FloatArray> = Array(5) { k ->
        val a = Math.toRadians(-90.0 + 72.0 * k)
        floatArrayOf(800f + STAR_R * cos(a).toFloat(), STAR_CY + STAR_R * sin(a).toFloat())
    }
    /** The pentagram's five lines, in drawing order: point 0 > 2 > 4 > 1 > 3 > 0. */
    private val starSegments: Array<FloatArray> = Array(5) { i ->
        val a = starPoints[(2 * i) % 5]
        val b = starPoints[(2 * i + 2) % 5]
        floatArrayOf(a[0], a[1], b[0], b[1])
    }
    private val starLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFFE8B54E.toInt()
        strokeWidth = STAR_LW
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val starOver = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFFE8B54E.toInt()
        strokeWidth = STAR_LW
        strokeCap = Paint.Cap.BUTT
    }
    /** Cuts the gap where a line passes under another. */
    private val starGap = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = STAR_LW * 2.3f
        strokeCap = Paint.Cap.BUTT
        xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
    }
    private val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val starWordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF4EFE4.toInt()
        textSize = 80f
        letterSpacing = 27.5f / 80f
        textAlign = Paint.Align.CENTER
        marcellus?.let { typeface = it }
    }
    private val starBgPaint = Paint().apply {
        val centre = androidx.compose.ui.graphics.lerp(variant.light, variant.ground, 0.5f).toArgb()
        shader = RadialGradient(
            800f, STAR_CY, 950f,
            intArrayOf(centre, variant.deep.toArgb(), android.graphics.Color.BLACK),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    private val linePath = Path()

    override fun draw(canvas: Canvas, t: Float) {
        val time = t * designMs / totalMs
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        // The stage covers the screen, centred (preserveAspectRatio slice).
        val s = max(w / 1600f, h / 900f)
        val ox = (w - 1600f * s) / 2f
        val oy = (h - 900f * s) / 2f

        if (night) drawStarPortal(canvas, time, s, ox, oy, drawEnd = NIGHT_CLOSE, wordIn = null, flyStart = NIGHT_FLY_START, flyMs = NIGHT_FLY_MS)
        else drawStarPortal(canvas, time, s, ox, oy, drawEnd = STAR_CLOSE, wordIn = WORD_IN, flyStart = FLY_START, flyMs = FLY_MS)
        // Pure black at the very end, whatever the screen.
        if (time >= designMs - 100f) canvas.drawColor(android.graphics.Color.BLACK)
    }

    /** The five-point Portal (5 Dec), on the design's clock in ms. [wordIn] null: no MOSAIC (the Night Portal). */
    private fun drawStarPortal(
        canvas: Canvas, t: Float, s: Float, ox: Float, oy: Float,
        drawEnd: Float, wordIn: Float?, flyStart: Float, flyMs: Float
    ) {
        canvas.drawColor(if (night) 0xFF050608.toInt() else android.graphics.Color.BLACK)
        // The fly-through: zoom into the star's centre while its centre drifts to the middle of the screen.
        val u = ((t - flyStart) / flyMs).coerceIn(0f, 1f)
        val z = kotlin.math.exp(kotlin.math.ln(26f) * u * u)
        val fy = STAR_CY + (450f - STAR_CY) * smoother(u)
        canvas.save()
        canvas.translate(ox, oy)
        canvas.scale(s, s)
        canvas.translate(800f, fy)
        canvas.scale(z, z)
        canvas.translate(-800f, -STAR_CY)
        if (!night) canvas.drawRect(-1600f, -900f, 3200f, 1800f, starBgPaint)

        // The line: one stroke from 350 ms to the close, weaving as it passes each crossing.
        val drawStart = if (night) NIGHT_DRAW_START else 350f
        val k = smooth((t - drawStart) / (drawEnd - drawStart)) * 5f
        if (k > 0f) {
            val layer = canvas.saveLayer(null, null)
            linePath.reset()
            linePath.moveTo(starSegments[0][0], starSegments[0][1])
            for (i in 0 until 5) {
                val tt = (k - i).coerceIn(0f, 1f)
                if (tt <= 0f) break
                val g = starSegments[i]
                linePath.lineTo(g[0] + (g[2] - g[0]) * tt, g[1] + (g[3] - g[1]) * tt)
            }
            canvas.drawPath(linePath, starLine)
            val len = kotlin.math.hypot(starSegments[0][2] - starSegments[0][0], starSegments[0][3] - starSegments[0][1])
            val h = STAR_LW * 1.9f / len
            for (i in 0 until 5) {
                if (k < i + 0.382f + h) continue
                val g = starSegments[i]
                fun px(f: Float) = g[0] + (g[2] - g[0]) * f
                fun py(f: Float) = g[1] + (g[3] - g[1]) * f
                canvas.drawLine(px(0.382f - h), py(0.382f - h), px(0.382f + h), py(0.382f + h), starGap)
                val t0 = max(0f, 0.382f - h * 1.6f)
                val t1 = minOf(k - i, 0.382f + h * 1.6f)
                canvas.drawLine(px(t0), py(t0), px(t1), py(t1), starOver)
            }
            if (k < 5f) {
                val i = k.toInt()
                val g = starSegments[i]
                val f = k - i
                val tx = g[0] + (g[2] - g[0]) * f
                val ty = g[1] + (g[3] - g[1]) * f
                glintPaint.shader = RadialGradient(tx, ty, 42.5f, 0xF2FFF0C8.toInt(), 0x00FFDC96, Shader.TileMode.CLAMP)
                canvas.drawRect(tx - 50f, ty - 50f, tx + 50f, ty + 50f, glintPaint)
            }
            canvas.restoreToCount(layer)
        }

        // MOSAIC: fully in on the frame the line closes (with the sting's first hit), gone early in the fly-through.
        val word = if (wordIn == null) 0f else smoother((t - wordIn) / 70f) * (1f - smoother(u / 0.35f))
        if (word > 0f) {
            starWordPaint.alpha = (255 * word).toInt()
            canvas.drawText("MOSAIC", 800f + 13.75f, 622.5f, starWordPaint)
        }
        canvas.restore()

        // The whole picture fades to black as we fly in.
        val dark = smoother(u)
        if (dark > 0f) {
            blackPaint.alpha = (255 * dark).toInt()
            canvas.drawRect(0f, 0f, canvas.width.toFloat(), canvas.height.toFloat(), blackPaint)
        }
    }

    private fun smooth(v: Float): Float { val x = v.coerceIn(0f, 1f); return x * x * (3 - 2 * x) }
    private fun smoother(v: Float): Float { val x = v.coerceIn(0f, 1f); return x * x * x * (x * (x * 6 - 15) + 10) }

    private companion object {
        /** The five-point launch Portal (5 Dec): ends on black at 5190 ms. */
        const val LAUNCH_MS = 5190f
        const val STAR_CY = 375f
        const val STAR_R = 187.5f
        const val STAR_LW = 15f
        /** The line closes: MOSAIC is in and the sting's first hit lands. */
        const val STAR_CLOSE = 1950f
        const val WORD_IN = 1890f
        /** The logo holds 1.9 s after MOSAIC, then the 1.4 s fly-through. */
        const val FLY_START = 3790f
        const val FLY_MS = 1400f
        /** The Night Portal (5 Dec): designed at its own 2.4 s. */
        const val NIGHT_MS = 2400f
        const val NIGHT_DRAW_START = 150f
        /** The line closes on the sting's first hit. */
        const val NIGHT_CLOSE = 1050f
        const val NIGHT_FLY_START = 1600f
        const val NIGHT_FLY_MS = 800f
    }
}

/** Noble fork: Mosaic's launch intro ("Portal"), once each time the app starts. Any key skips it. */
object LaunchIntroState {
    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active.asStateFlow()

    @Volatile
    private var played = false

    /** Starts the intro the first time the app's screen is up in this run of the app. */
    fun startOnce() {
        if (played) return
        played = true
        _active.value = true
    }

    fun finish() {
        _active.value = false
        com.nuvio.tv.core.noble.StartupTimer.onPortalDone()
    }
}

@Composable
fun LaunchIntroHost() {
    LaunchedEffect(Unit) { LaunchIntroState.startOnce() }
    val active by LaunchIntroState.active.collectAsState()
    if (!active) return
    LaunchedEffect(Unit) {
        delay(PortalLaunchMs.toLong() + 2_500L)
        LaunchIntroState.finish()
    }
    Box(Modifier.fillMaxSize().background(Color.Black))
    val hostView = LocalView.current
    DisposableEffect(Unit) {
        val content = hostView.rootView.findViewById<ViewGroup>(android.R.id.content)
        val intro = IntroSurfaceView(
            context = hostView.context,
            totalMs = PortalLaunchMs,
            // Noble fork (5 Dec, five-point star): the G1 sting starts 1.85 s in, so its first hit (about 0.1 s into
            // the file) lands as the line closes and MOSAIC snaps in (1.95 s); it fades over the fly-through.
            soundRes = com.nuvio.tv.R.raw.mosaic_sting,
            soundDelayMs = 1850L,
            soundFadeFromMs = 3790f,
            soundFadeToMs = 5190f,
            makeRenderer = { PortalRenderer(it, night = false, variant = com.nuvio.tv.ui.theme.MosaicLastVariant.load(hostView.context)) }
        ) { LaunchIntroState.finish() }
        content?.addView(intro, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        onDispose { content?.removeView(intro) }
    }
}

internal const val PortalLaunchMs = 5190f
/** Noble fork (5 Dec): the Night Portal, 2.4 s. */
internal const val NightPortalMs = 2400f
/** The Night Portal's fly-through to black (1600-2400 ms): the sound fades over the same window. */
internal const val NightPortalFadeFromMs = 1600f
internal const val NightPortalFadeToMs = 2400f
