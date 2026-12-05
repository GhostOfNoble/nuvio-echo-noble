package com.nuvio.tv.ui.screens.player

import androidx.compose.ui.graphics.toArgb
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.view.animation.PathInterpolator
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
import kotlin.math.sqrt

/**
 * Noble fork (1 Dec 2026): the Mosaic intros, drawn from the brand sheet (mosaic-brand-final.html) on a 1600 x 900
 * stage scaled to the screen.
 *
 * - [night] false, "Portal" (app launch, 3.8 s): on Majorelle deep, a gold line draws two squares that lock into an
 *   8-point star, the play button pops, MOSAIC rises beneath, then the whole picture fades to black.
 * - [night] true, "Night Portal" (first play of a film or show, designed at 3.8 s, played at 2.4 s): on black, the star
 *   draws, fills Majorelle deep and shows the play button, glints, then fades to black.
 *
 * Noble fork (4 Dec, Nabil picked the G1 two-hit sting): the sting's two hits land on the play button's pop and on
 * MOSAIC rising (launch) or the glint (Night). The logo no longer flies out or closes like an iris; the picture fades
 * to black instead, and the sound fades with it.
 *
 * Noble fork (5 Dec, Nabil signed off star-A-fly-v2): the launch Portal is now the five-point Moroccan star. One gold
 * line draws the interlaced star in a single stroke (weaving over and under as it goes); as it closes, MOSAIC snaps in
 * with the sting's first hit; the logo holds; then the camera flies into the star while the whole picture fades to
 * black. Design source: noble-mosaic-reskin/motifs/star5/star5-anim.html (1280 x 720, scaled 1.25 onto this stage).
 * The Night Portal keeps its 8-point design for now.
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
    private val fadeStart = if (night) NIGHT_FADE_START else LAUNCH_FADE_START
    private val fadeEnd = if (night) NIGHT_FADE_END else LAUNCH_FADE_END
    private val cy = if (night) 450f else 400f
    private val marcellus: Typeface? = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
        runCatching { resources.getFont(R.font.marcellus_regular) }.getOrNull()
    } else null

    private val easeInOutCss = PathInterpolator(0.42f, 0f, 0.58f, 1f)
    private val eOut = PathInterpolator(0.2f, 0.7f, 0.2f, 1f)
    private val eInOut = PathInterpolator(0.65f, 0f, 0.35f, 1f)
    private val eBack = PathInterpolator(0.3f, 1.5f, 0.5f, 1f)

    private val square = Path().apply {
        moveTo(800f - H, cy - H)
        lineTo(800f + H, cy - H)
        lineTo(800f + H, cy + H)
        lineTo(800f - H, cy + H)
        close()
    }
    private val squareMeasure = PathMeasure(square, false)
    private val squareLength = squareMeasure.length
    private val segment = Path()

    private val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 13f
        strokeJoin = Paint.Join.MITER
        shader = LinearGradient(0f, cy - H, 0f, cy + H, 0xFFFFE59A.toInt(), 0xFFCC921E.toInt(), Shader.TileMode.CLAMP)
    }
    private val playPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL_AND_STROKE
        strokeJoin = Paint.Join.ROUND
    }
    private val wordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF4EFE4.toInt()
        textSize = 96f
        letterSpacing = 30f / 96f
        textAlign = Paint.Align.CENTER
        marcellus?.let { typeface = it }
    }
    private val bgPaint = Paint().apply {
        // Launch: Majorelle deep radial, centred at 50% / 40% of the stage, 80% of its size.
        val centre = androidx.compose.ui.graphics.lerp(variant.light, variant.ground, 0.5f).toArgb()
        val shader = RadialGradient(0f, 0f, 1f, centre, variant.deep.toArgb(), Shader.TileMode.CLAMP)
        shader.setLocalMatrix(Matrix().apply {
            setScale(0.8f * 1600f, 0.8f * 900f)
            postTranslate(800f, 360f)
        })
        this.shader = shader
    }
    private val starFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        // Night: the star's fill, Majorelle deep lit from its top left (35% / 25% of its box, 90% of its size).
        val r = H * SQRT2
        val shader = RadialGradient(
            0f, 0f, 1f,
            intArrayOf(variant.light.toArgb(), variant.ground.toArgb(), variant.deep.toArgb()),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        shader.setLocalMatrix(Matrix().apply {
            setScale(0.9f * 2 * r, 0.9f * 2 * r)
            postTranslate(800f - r + 0.35f * 2 * r, cy - r + 0.25f * 2 * r)
        })
        this.shader = shader
    }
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
    private val starPath = Path()
    private val playPath = Path()

    override fun draw(canvas: Canvas, t: Float) {
        val time = t * designMs / totalMs
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        // The stage covers the screen, centred (preserveAspectRatio slice).
        val s = max(w / 1600f, h / 900f)
        val ox = (w - 1600f * s) / 2f
        val oy = (h - 900f * s) / 2f

        if (!night) {
            drawStarLaunch(canvas, time, s, ox, oy)
            if (time >= designMs - 100f) canvas.drawColor(android.graphics.Color.BLACK)
            return
        }
        if (night) canvas.drawColor(0xFF050608.toInt()) else {
            canvas.save()
            canvas.translate(ox, oy)
            canvas.scale(s, s)
            canvas.drawRect(0f, 0f, 1600f, 900f, bgPaint)
            canvas.restore()
        }

        canvas.save()
        canvas.translate(ox, oy)
        canvas.scale(s, s)
        if (night) drawNight(canvas, time) else drawLaunch(canvas, time)
        canvas.restore()

        // The whole picture fades to black.
        val fade = ((time - fadeStart) / (fadeEnd - fadeStart)).coerceIn(0f, 1f)
        if (fade > 0f) {
            blackPaint.alpha = (255 * fade).toInt()
            canvas.drawRect(0f, 0f, w, h, blackPaint)
        }
        // Pure black at the very end, whatever the screen.
        if (time >= designMs - 100f) canvas.drawColor(android.graphics.Color.BLACK)
    }

    /** The five-point launch Portal (5 Dec), on the design's clock in ms. */
    private fun drawStarLaunch(canvas: Canvas, t: Float, s: Float, ox: Float, oy: Float) {
        canvas.drawColor(android.graphics.Color.BLACK)
        // The fly-through: zoom into the star's centre while its centre drifts to the middle of the screen.
        val u = ((t - FLY_START) / FLY_MS).coerceIn(0f, 1f)
        val z = kotlin.math.exp(kotlin.math.ln(26f) * u * u)
        val fy = STAR_CY + (450f - STAR_CY) * smoother(u)
        canvas.save()
        canvas.translate(ox, oy)
        canvas.scale(s, s)
        canvas.translate(800f, fy)
        canvas.scale(z, z)
        canvas.translate(-800f, -STAR_CY)
        canvas.drawRect(-1600f, -900f, 3200f, 1800f, starBgPaint)

        // The line: one stroke from 350 ms to the close, weaving as it passes each crossing.
        val k = smooth((t - 350f) / (STAR_CLOSE - 350f)) * 5f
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
        val word = smoother((t - WORD_IN) / 70f) * (1f - smoother(u / 0.35f))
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

    private fun drawLaunch(canvas: Canvas, t: Float) {
        drawLock(canvas, t, glowAt = 2050f, glowMs = 650f, alpha = 1f)
        // Hit 1: the play button pops (1600 ms).
        drawPlay(canvas, eBack.at(t, 1600f, 380f), size = 92f, alpha = 1f)
        // Hit 2: MOSAIC rises in (1750 ms, 500 ms) and stays until the fade.
        val wordIn = eOut.at(t, 1750f, 500f)
        if (wordIn > 0f) {
            wordPaint.alpha = (255 * wordIn).toInt()
            canvas.drawText("MOSAIC", 812f, 748f + 24f * (1f - wordIn), wordPaint)
        }
    }

    private fun drawNight(canvas: Canvas, t: Float) {
        val fill = eOut.at(t, 1500f, 450f)
        if (fill > 0f) {
            star(starPath, 800f, cy, H * SQRT2)
            starFillPaint.alpha = (255 * fill).toInt()
            canvas.drawPath(starPath, starFillPaint)
        }
        // Hit 2: the glint (2000 ms).
        drawLock(canvas, t, glowAt = 2000f, glowMs = 600f, alpha = 1f)
        // Hit 1: the play button pops (1750 ms).
        drawPlay(canvas, eBack.at(t, 1750f, 380f), size = 96f, alpha = 1f)
    }

    /** The two squares: the first draws from its start, the second back from its end, then turns 45° to lock. */
    private fun drawLock(canvas: Canvas, t: Float, glowAt: Float, glowMs: Float, alpha: Float) {
        val a = easeInOutCss.at(t, 0f, 800f)
        val b = easeInOutCss.at(t, 200f, 800f)
        val turn = eInOut.at(t, 1050f, 650f)
        // The glow: up to 22 px and back.
        val g = ((t - glowAt) / glowMs).coerceIn(0f, 1f)
        val glow = if (g <= 0f || g >= 1f) 0f else eOut.getInterpolation(if (g < 0.5f) g * 2 else (1f - g) * 2)
        if (glow > 0f) gold.setShadowLayer(22f * glow, 0f, 0f, 0xFFFFD887.toInt()) else gold.clearShadowLayer()
        gold.alpha = (255 * alpha).toInt()
        if (a > 0f) {
            segment.reset()
            squareMeasure.getSegment(0f, squareLength * a, segment, true)
            canvas.drawPath(segment, gold)
        }
        if (b > 0f) {
            segment.reset()
            squareMeasure.getSegment(squareLength * (1f - b), squareLength, segment, true)
            canvas.save()
            canvas.rotate(45f * turn, 800f, cy)
            canvas.drawPath(segment, gold)
            canvas.restore()
        }
    }

    private fun drawPlay(canvas: Canvas, pop: Float, size: Float, alpha: Float) {
        if (pop <= 0f) return
        val x = 806f
        playPath.reset()
        playPath.moveTo(x - size * 0.42f, cy - size * 0.55f)
        playPath.lineTo(x + size * 0.6f, cy)
        playPath.lineTo(x - size * 0.42f, cy + size * 0.55f)
        playPath.close()
        playPaint.strokeWidth = size * 0.2f
        playPaint.alpha = (255 * alpha).toInt()
        // Scaled about the triangle's own centre.
        val centreX = x + size * 0.09f
        canvas.save()
        canvas.scale(pop, pop, centreX, cy)
        canvas.drawPath(playPath, playPaint)
        canvas.restore()
    }

    private fun PathInterpolator.at(t: Float, start: Float, duration: Float): Float {
        val x = ((t - start) / duration).coerceIn(0f, 1f)
        return getInterpolation(x)
    }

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
        const val NIGHT_MS = 3800f
        /** The fade to black, on each design's own clock. */
        const val LAUNCH_FADE_START = 2700f
        const val LAUNCH_FADE_END = 3700f
        const val NIGHT_FADE_START = 2300f
        const val NIGHT_FADE_END = 3500f
        /** Half a square's side on the stage. */
        const val H = 150f
        val SQRT2 = sqrt(2f)

        /** The zellige star: 16 points, every other one 76.5% in, the first straight up. */
        fun star(path: Path, cx: Float, cy: Float, r: Float) {
            path.reset()
            for (k in 0 until 16) {
                val rr = if (k % 2 == 1) r * 0.765f else r
                val a = Math.toRadians((k * 22.5 - 90.0))
                val x = cx + rr * cos(a).toFloat()
                val y = cy + rr * sin(a).toFloat()
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }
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
/** Noble fork (1 Dec): the Night Portal's design (3.8 s) played faster, at 2.4 s. */
internal const val NightPortalMs = 2400f
/** The Night Portal's fade to black (design 2300-3500 ms) on the 2.4 s clock: the sound fades over the same window. */
internal const val NightPortalFadeFromMs = 2300f * NightPortalMs / 3800f
internal const val NightPortalFadeToMs = 3500f * NightPortalMs / 3800f
