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
 * - [night] false, "Portal" (app launch, 4.2 s): on Majorelle deep, a gold line draws two squares that lock into an
 *   8-point star, the play button pops, MOSAIC fades in beneath, then the star opens to black.
 * - [night] true, "Night Portal" (first play of a film or show, 3.8 s): on black, the star draws, fills Majorelle deep
 *   and shows the play button, then closes like an iris to a gold spark and goes to black.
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
    private val cy = if (night) 450f else 400f
    private val marcellus: Typeface? = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
        runCatching { resources.getFont(R.font.marcellus_regular) }.getOrNull()
    } else null

    private val easeInOutCss = PathInterpolator(0.42f, 0f, 0.58f, 1f)
    private val easeOutCss = PathInterpolator(0f, 0f, 0.58f, 1f)
    private val eOut = PathInterpolator(0.2f, 0.7f, 0.2f, 1f)
    private val eInOut = PathInterpolator(0.65f, 0f, 0.35f, 1f)
    private val eIn = PathInterpolator(0.6f, 0f, 0.9f, 0.4f)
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
    private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            0f, 0f, 60f,
            intArrayOf(0xFFFFF4D0.toInt(), 0xFFFFD887.toInt(), 0x00FFD887),
            floatArrayOf(0f, 0.4f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    private val blackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK }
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

        if (!night) drawFilm(canvas, time, w, h, s, oy)
        // Pure black at the very end, whatever the screen.
        if (time >= designMs - 100f) canvas.drawColor(android.graphics.Color.BLACK)
    }

    private fun drawLaunch(canvas: Canvas, t: Float) {
        // The logo flies out: bigger, turning, fading (3150 ms, 900 ms).
        val out = eIn.at(t, 3150f, 900f)
        val logoAlpha = 1f - out
        if (logoAlpha > 0f) {
            canvas.save()
            canvas.translate(800f, cy)
            canvas.rotate(22f * out)
            canvas.scale(1f + 2.2f * out, 1f + 2.2f * out)
            canvas.translate(-800f, -cy)
            drawLock(canvas, t, glowAt = 2050f, glowMs = 650f, alpha = logoAlpha)
            drawPlay(canvas, eBack.at(t, 1600f, 380f), size = 92f, alpha = logoAlpha)
            canvas.restore()
        }
        // MOSAIC rises in (1750 ms, 700 ms) and fades (3000 ms, 350 ms).
        val wordIn = eOut.at(t, 1750f, 700f)
        val wordOut = eOut.at(t, 3000f, 350f)
        val wordAlpha = wordIn * (1f - wordOut)
        if (wordAlpha > 0f) {
            wordPaint.alpha = (255 * wordAlpha).toInt()
            canvas.drawText("MOSAIC", 812f, 748f + 24f * (1f - wordIn), wordPaint)
        }
    }

    private fun drawNight(canvas: Canvas, t: Float) {
        // The logo closes like an iris: smaller, turning back (2550 ms, 750 ms).
        val close = eIn.at(t, 2550f, 750f)
        val scale = 1f - close
        if (scale > 0.001f) {
            canvas.save()
            canvas.translate(800f, cy)
            canvas.rotate(-135f * close)
            canvas.scale(scale, scale)
            canvas.translate(-800f, -cy)
            val fill = eOut.at(t, 1500f, 450f)
            if (fill > 0f) {
                star(starPath, 800f, cy, H * SQRT2)
                starFillPaint.alpha = (255 * fill).toInt()
                canvas.drawPath(starPath, starFillPaint)
            }
            drawLock(canvas, t, glowAt = 2000f, glowMs = 600f, alpha = 1f)
            drawPlay(canvas, eBack.at(t, 1750f, 380f), size = 96f, alpha = 1f)
            canvas.restore()
        }
        // The gold spark (3150 ms, 700 ms): up to 1.4x and bright at 35%, then down to nothing.
        val sp = ((t - 3150f) / 700f)
        if (sp in 0f..1f) {
            val e = easeOutCss.getInterpolation(sp)
            val (sc, op) = if (e < 0.35f) {
                val k = e / 0.35f
                1.4f * k to k
            } else {
                val k = (e - 0.35f) / 0.65f
                (1.4f + (0.2f - 1.4f) * k) to (1f - k)
            }
            canvas.save()
            canvas.translate(800f, cy)
            canvas.scale(sc, sc)
            sparkPaint.alpha = (255 * op.coerceIn(0f, 1f)).toInt()
            canvas.drawCircle(0f, 0f, 60f, sparkPaint)
            canvas.restore()
        }
        if (t >= 3600f) canvas.drawColor(android.graphics.Color.BLACK)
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

    /** Portal's end: black through a star that opens from the logo's centre until it covers the screen. */
    private fun drawFilm(canvas: Canvas, t: Float, w: Float, h: Float, s: Float, oy: Float) {
        val p = (t - 3100f) / 1000f
        if (p < 0f) return
        val e = eIn.getInterpolation(p.coerceIn(0f, 1f))
        val r0 = H * SQRT2 * s
        val (r, opacity) = if (e < 0.08f) {
            val k = e / 0.08f
            (r0 * (0.2f + 0.1f * k)) to k
        } else {
            val k = (e - 0.08f) / 0.92f
            (r0 * 0.3f + (w * 1.6f - r0 * 0.3f) * k) to 1f
        }
        star(starPath, w / 2f, oy + cy * s, r)
        blackPaint.alpha = (255 * opacity.coerceIn(0f, 1f)).toInt()
        canvas.drawPath(starPath, blackPaint)
    }

    private fun PathInterpolator.at(t: Float, start: Float, duration: Float): Float {
        val x = ((t - start) / duration).coerceIn(0f, 1f)
        return getInterpolation(x)
    }

    private companion object {
        const val LAUNCH_MS = 4200f
        const val NIGHT_MS = 3800f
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
            // Noble fork (Nabil signed off L1, 1 Dec): the long oud run; its strike (2.95 s into the file) lands as the
            // logo flies out (3.15 s). scripts/intro/mosaic/long_sting.py.
            soundRes = com.nuvio.tv.R.raw.mosaic_launch,
            soundDelayMs = 200L,
            makeRenderer = { PortalRenderer(it, night = false, variant = com.nuvio.tv.ui.theme.MosaicLastVariant.load(hostView.context)) }
        ) { LaunchIntroState.finish() }
        content?.addView(intro, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        onDispose { content?.removeView(intro) }
    }
}

internal const val PortalLaunchMs = 4200f
/** Noble fork (1 Dec): the Night Portal's design (3.8 s) played faster, at 2.4 s, with the short N1 sting. */
internal const val NightPortalMs = 2400f
