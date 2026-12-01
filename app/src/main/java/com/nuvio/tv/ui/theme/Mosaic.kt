package com.nuvio.tv.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.AppTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Noble fork: the Mosaic brand theme. The six colours from the brand sheet, the theme's palette, and the quiet
 * Moroccan touches (the zellige star as a marker, a loader and a faint background lattice). Everything here only
 * shows when the Mosaic theme is the one in use, so the other themes look exactly as before.
 */
object Mosaic {
    /** Backgrounds; every intro ends here. */
    val Night = Color(0xFF06070B)
    /** The main brand blue: icon, intros, banner. */
    val Majorelle = Color(0xFF16307F)
    /** The glow and highlights. */
    val Glow = Color(0xFF3D6FD1)
    /** Soft highlights. */
    val Sky = Color(0xFF6FA6E8)
    /** The star line, and the focus ring. */
    val Gold = Color(0xFFE8B54E)
    /** The name, and page titles. */
    val Cream = Color(0xFFF4EFE4)

    private val GoldLight = Color(0xFFFFD887)
    private val GoldDeep = Color(0xFFC98E1A)

    val Palette = ThemeColorPalette(
        secondary = Glow,
        secondaryVariant = Majorelle,
        accentGradient = listOf(Gold),
        focusRing = Gold,
        focusRingGradient = listOf(GoldLight, Gold, GoldDeep),
        focusBackground = Color(0xFF1C2A5E),
        background = Night,
        backgroundElevated = Color(0xFF0B1024),
        backgroundCard = Color(0xFF111A3C),
        surface = Color(0xFF0E1531),
        surfaceVariant = Color(0xFF17224C),
        panel = Color(0xFF0B1024),
        field = Color(0xFF131D44),
        menu = Color(0xFF0E1531),
        modal = Color(0xFF0B1024)
    )

    /** The tint on the menu's glass, in place of upstream's gray. */
    val MenuTint = Color(0xFF0E1636)

    /**
     * Whether Mosaic is the theme in use, for drawing code that can't read the composition (set by [NuvioTheme]).
     * Composables use [isMosaic].
     */
    private val activeState = androidx.compose.runtime.mutableStateOf(false)

    /**
     * Snapshot state, so drawing code that cached a brush from it (drawWithCache) rebuilds when the theme is switched
     * live in Settings, rather than keeping the old theme's glass until the screen is rebuilt.
     */
    var active: Boolean
        get() = activeState.value
        internal set(value) {
            activeState.value = value
        }

    /**
     * The icon's "soft light": Majorelle lit from the top left (#2C50B4 → #16307F → #0A1640), the one gradient
     * Mosaic uses for page backgrounds. Every page stays in the brand blue, whatever artwork is on screen.
     */
    fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMajorelleSpotlight() {
        val reach = kotlin.math.hypot(size.width, size.height) * 0.95f
        drawRect(
            androidx.compose.ui.graphics.Brush.radialGradient(
                0f to Color(0xFF2C50B4),
                0.5f to Majorelle,
                1f to Color(0xFF0A1640),
                center = Offset(size.width * 0.15f, size.height * 0.05f),
                radius = reach
            )
        )
        // Noble fork: the deepest Majorelle, as Watchlist and Calendar had it in noble.22 (their 0.42 black over
        // Settings' 0.35 night), now on every page (Nabil, noble.22 test).
        drawRect(Night.copy(alpha = 0.35f))
        drawRect(Color.Black.copy(alpha = 0.42f))
    }

    /** The carved capitals of the MOSAIC wordmark, used for page titles only. */
    val TitleFamily = FontFamily(Font(R.font.marcellus_regular))
}

/** True when the Mosaic theme is in use. */
val isMosaic: Boolean
    @Composable
    @ReadOnlyComposable
    get() = LocalAppTheme.current == AppTheme.MOSAIC

/** One square of the zellige star: [turn] 0 for the straight one, π/4 for the one turned 45°. */
internal fun zelligeSquare(center: Offset, radius: Float, turn: Double): Path = Path().apply {
    for (i in 0..3) {
        val a = turn + i * PI / 2 - PI / 2
        val x = center.x + radius * cos(a).toFloat()
        val y = center.y + radius * sin(a).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** The two squares of the zellige star, as the icon draws them. */
internal fun zelligeSquares(center: Offset, radius: Float): List<Path> =
    listOf(zelligeSquare(center, radius, 0.0), zelligeSquare(center, radius, PI / 4))

/** The star's outline: the 8-point shape the two squares make together (16 corners). */
internal fun zelligeStarOutline(center: Offset, radius: Float): Path = Path().apply {
    // Where the two squares' edges cross: r·cos45°/cos22.5°.
    val inner = radius * 0.7654f
    for (i in 0 until 16) {
        val r = if (i % 2 == 0) radius else inner
        val a = i * PI / 8 - PI / 2
        val x = center.x + r * cos(a).toFloat()
        val y = center.y + r * sin(a).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** A small filled gold star: Mosaic's marker for "this is the one you're on". */
@Composable
fun MosaicStarMarker(size: Dp = 8.dp, modifier: Modifier = Modifier, color: Color = Mosaic.Gold) {
    Canvas(modifier.size(size)) {
        drawPath(zelligeStarOutline(center, this.size.minDimension / 2f), color)
    }
}

/**
 * A very faint zellige lattice behind a page (Mosaic only): stars on a grid, cream at a few percent. Built once per
 * size as a single path (drawWithCache), so it costs one draw call a frame.
 */
@Composable
fun Modifier.zelligeWatermark(spacing: Dp = 72.dp, alpha: Float = 0.045f): Modifier {
    if (!isMosaic) return this
    return drawWithCache {
        val step = spacing.toPx()
        val radius = step * 0.36f
        val path = Path()
        var row = 0
        var y = 0f
        while (y < size.height + step) {
            var x = if (row % 2 == 0) 0f else step / 2f
            while (x < size.width + step) {
                path.addPath(zelligeStarOutline(Offset(x, y), radius))
                x += step
            }
            y += step / 2f
            row++
        }
        val stroke = Stroke(width = 1.dp.toPx())
        onDrawBehind { drawPath(path, Mosaic.Cream, alpha = alpha, style = stroke) }
    }
}

/** A page background in the deep Majorelle spotlight with the faint zellige lattice over it. */
@Composable
fun Modifier.mosaicSpotlight(): Modifier = this.then(
    Modifier.drawBehind { with(Mosaic) { drawMajorelleSpotlight() } }
).zelligeWatermark(alpha = MosaicPageLatticeAlpha)

/** The lattice as Watchlist and Calendar showed it: 4.5 % under their 42 % dim. */
internal const val MosaicPageLatticeAlpha = 0.026f
