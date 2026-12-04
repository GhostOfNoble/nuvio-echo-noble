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

        // The whole picture fades to black.
        val fade = ((time - fadeStart) / (fadeEnd - fadeStart)).coerceIn(0f, 1f)
        if (fade > 0f) {
            blackPaint.alpha = (255 * fade).toInt()
            canvas.drawRect(0f, 0f, w, h, blackPaint)
        }
        // Pure black at the very end, whatever the screen.
        if (time >= designMs - 100f) canvas.drawColor(android.graphics.Color.BLACK)
    }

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
        const val LAUNCH_MS = 3800f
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
            // Noble fork (4 Dec, Nabil picked G1): the two-hit sting (hits 0.10 s and 0.25 s into the file) lands on the
            // play button's pop (1.60 s) and MOSAIC rising (1.75 s). scripts/intro/mosaic/twohit4.py, g1.
            soundRes = com.nuvio.tv.R.raw.mosaic_sting,
            soundDelayMs = 1500L,
            soundFadeFromMs = 2700f,
            soundFadeToMs = 3700f,
            makeRenderer = { PortalRenderer(it, night = false, variant = com.nuvio.tv.ui.theme.MosaicLastVariant.load(hostView.context)) }
        ) { LaunchIntroState.finish() }
        content?.addView(intro, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        onDispose { content?.removeView(intro) }
    }
}

internal const val PortalLaunchMs = 3800f
/** Noble fork (1 Dec): the Night Portal's design (3.8 s) played faster, at 2.4 s. */
internal const val NightPortalMs = 2400f
/** The Night Portal's fade to black (design 2300-3500 ms) on the 2.4 s clock: the sound fades over the same window. */
internal const val NightPortalFadeFromMs = 2300f * NightPortalMs / 3800f
internal const val NightPortalFadeToMs = 3500f * NightPortalMs / 3800f
