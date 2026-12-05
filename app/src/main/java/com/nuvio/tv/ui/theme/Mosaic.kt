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

    /** The Majorelle theme's palette (the default Mosaic theme). */
    val Palette: ThemeColorPalette get() = MosaicVariant.MAJORELLE.palette

    internal val GoldRing = listOf(GoldLight, Gold, GoldDeep)

    /** The tint on the menu's glass, in place of upstream's gray: the current Mosaic theme's ink. */
    val MenuTint: Color get() = variant.menuTint

    private val variantState = androidx.compose.runtime.mutableStateOf(MosaicVariant.MAJORELLE)

    /** Which Mosaic theme is in use (Majorelle when none is), for drawing code; set by [NuvioTheme]. */
    var variant: MosaicVariant
        get() = variantState.value
        internal set(value) {
            variantState.value = value
        }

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
                0f to variant.light,
                0.5f to variant.ground,
                1f to variant.deep,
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
    get() = LocalAppTheme.current.mosaicVariant != null

/** The Mosaic theme in use, or Majorelle. */
val mosaicVariant: MosaicVariant
    @Composable
    @ReadOnlyComposable
    get() = LocalAppTheme.current.mosaicVariant ?: MosaicVariant.MAJORELLE

/**
 * Noble fork: the Mosaic family of themes. Each one is the same brand (gold star line and focus, cream titles in
 * Marcellus, the zellige touches, the icon's top-left spotlight); only the ground colour changes.
 */
enum class MosaicVariant(
    /** The spotlight's lit corner, its main colour, and where it settles. */
    val light: Color,
    val ground: Color,
    val deep: Color,
    /** Ink for the menu glass and list selection. */
    val menuTint: Color,
    /** The faint selection glow on list rows. */
    val glow: Color,
    /** The glass panels' body, top to bottom. */
    val glassTop: Color,
    val glassMid: Color,
    val glassBottom: Color,
    /** Cards and surfaces. */
    val card: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val elevated: Color,
    val field: Color,
    val focusBackground: Color
) {
    /** The icon's blue: Majorelle deep lit from the top left. The default. */
    MAJORELLE(
        light = Color(0xFF2C50B4), ground = Color(0xFF16307F), deep = Color(0xFF0A1640),
        menuTint = Color(0xFF0E1636), glow = Color(0xFF3D6FD1),
        glassTop = Color(22, 38, 96, 96), glassMid = Color(12, 22, 62, 80), glassBottom = Color(8, 14, 40, 90),
        card = Color(0xFF111A3C), surface = Color(0xFF0E1531), surfaceVariant = Color(0xFF17224C),
        elevated = Color(0xFF0B1024), field = Color(0xFF131D44), focusBackground = Color(0xFF1C2A5E)
    ),
    /** Night: the intros' black, barely lit, so the gold does all the talking. For a dark room. */
    NIGHT(
        light = Color(0xFF1E2333), ground = Color(0xFF10131C), deep = Color(0xFF06070B),
        menuTint = Color(0xFF12141C), glow = Color(0xFF8C94AA),
        glassTop = Color(44, 48, 62, 96), glassMid = Color(26, 28, 38, 80), glassBottom = Color(14, 15, 22, 90),
        card = Color(0xFF151820), surface = Color(0xFF111319), surfaceVariant = Color(0xFF1B1F2A),
        elevated = Color(0xFF0D0F14), field = Color(0xFF171A23), focusBackground = Color(0xFF262A36)
    ),
    /** Casablanca: deep zellige green. */
    CASABLANCA(
        light = Color(0xFF1F7A62), ground = Color(0xFF0F4A3C), deep = Color(0xFF072620),
        menuTint = Color(0xFF0B2A23), glow = Color(0xFF2FA383),
        glassTop = Color(20, 82, 66, 96), glassMid = Color(11, 52, 42, 80), glassBottom = Color(6, 32, 26, 90),
        card = Color(0xFF0F2F27), surface = Color(0xFF0C2620), surfaceVariant = Color(0xFF14392F),
        elevated = Color(0xFF09201A), field = Color(0xFF113329), focusBackground = Color(0xFF184B3D)
    ),
    /** Chefchaouen: the sky blue of the blue city's walls. */
    CHEFCHAOUEN(
        light = Color(0xFF4A8FD0), ground = Color(0xFF1E5A94), deep = Color(0xFF0B2A4A),
        menuTint = Color(0xFF0E2740), glow = Color(0xFF6FA6E8),
        glassTop = Color(34, 86, 140, 96), glassMid = Color(20, 56, 96, 80), glassBottom = Color(10, 34, 60, 90),
        card = Color(0xFF10304F), surface = Color(0xFF0D2842), surfaceVariant = Color(0xFF163A5E),
        elevated = Color(0xFF0A2138), field = Color(0xFF12334F), focusBackground = Color(0xFF1D4C78)
    ),
    /** Fez: the crimson of the fez hat, a regal red that sits with the gold. Kept red, never purple. */
    FEZ(
        light = Color(0xFF8A2338), ground = Color(0xFF561424), deep = Color(0xFF2A0810),
        menuTint = Color(0xFF2A0C14), glow = Color(0xFFC0485E),
        glassTop = Color(98, 30, 44, 96), glassMid = Color(64, 18, 30, 80), glassBottom = Color(38, 10, 18, 90),
        card = Color(0xFF3A1119), surface = Color(0xFF2F0E15), surfaceVariant = Color(0xFF461722),
        elevated = Color(0xFF260A10), field = Color(0xFF3B121B), focusBackground = Color(0xFF5C1C2B)
    );

    val palette: ThemeColorPalette by lazy {
        ThemeColorPalette(
            secondary = glow,
            secondaryVariant = ground,
            accentGradient = listOf(Mosaic.Gold),
            focusRing = Mosaic.Gold,
            focusRingGradient = Mosaic.GoldRing,
            focusBackground = focusBackground,
            background = Mosaic.Night,
            backgroundElevated = elevated,
            backgroundCard = card,
            surface = surface,
            surfaceVariant = surfaceVariant,
            panel = elevated,
            field = field,
            menu = surface,
            modal = elevated
        )
    }
}

/** The Mosaic theme this app theme is, or null for the other themes. */
val AppTheme.mosaicVariant: MosaicVariant?
    get() = when (this) {
        AppTheme.MOSAIC -> MosaicVariant.MAJORELLE
        AppTheme.MOSAIC_NIGHT -> MosaicVariant.NIGHT
        AppTheme.MOSAIC_CASABLANCA -> MosaicVariant.CASABLANCA
        AppTheme.MOSAIC_CHEFCHAOUEN -> MosaicVariant.CHEFCHAOUEN
        AppTheme.MOSAIC_FEZ -> MosaicVariant.FEZ
        else -> null
    }

/**
 * Noble fork (5 Dec 2026, replacing the 8-point zellige star): the Mosaic star, a five-point star drawn as one line
 * (a pentagram, point up): corner 0 > 2 > 4 > 1 > 3 > back to 0.
 */
internal fun mosaicStarLine(center: Offset, radius: Float): Path = Path().apply {
    val p = mosaicStarCorners(center, radius)
    moveTo(p[0].x, p[0].y)
    for (k in intArrayOf(2, 4, 1, 3)) lineTo(p[k].x, p[k].y)
    close()
}

private fun mosaicStarCorners(center: Offset, radius: Float): List<Offset> = List(5) { k ->
    val a = -PI / 2 + k * 2 * PI / 5
    Offset(center.x + radius * cos(a).toFloat(), center.y + radius * sin(a).toFloat())
}

/** The star's outline: the five-point shape (10 corners, the inner ones 38.2 % out). */
internal fun mosaicStarOutline(center: Offset, radius: Float): Path = Path().apply {
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) radius else radius * 0.382f
        val a = -PI / 2 + i * PI / 5
        val x = center.x + r * cos(a).toFloat()
        val y = center.y + r * sin(a).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/**
 * The Mosaic mark as the icon draws it: the star's line, interlaced (each line passes over one crossing and under
 * the next), in [brush], [width] thick.
 */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMosaicStar(
    center: Offset,
    radius: Float,
    brush: androidx.compose.ui.graphics.Brush,
    width: Float
) {
    val p = mosaicStarCorners(center, radius)
    val order = intArrayOf(0, 2, 4, 1, 3, 0)
    val bounds = androidx.compose.ui.geometry.Rect(center, radius + width * 2)
    drawContext.canvas.saveLayer(bounds, androidx.compose.ui.graphics.Paint())
    drawPath(mosaicStarLine(center, radius), brush, style = Stroke(width = width, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    val len = (p[2] - p[0]).getDistance()
    val h = width * 1.9f / len
    for (i in 0 until 5) {
        val a = p[order[i]]
        val b = p[order[i + 1]]
        fun at(f: Float) = Offset(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)
        drawLine(Color.Black, at(0.382f - h), at(0.382f + h), strokeWidth = width * 2.3f, blendMode = androidx.compose.ui.graphics.BlendMode.Clear)
        drawLine(brush, at(0.382f - h * 1.6f), at(0.382f + h * 1.6f), strokeWidth = width)
    }
    drawContext.canvas.restore()
}

/** The old 8-point zellige outline (16 corners), kept only for the faint page lattice Nabil likes (5 Dec). */
private fun zelligeLatticeStar(center: Offset, radius: Float): Path = Path().apply {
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
        drawPath(mosaicStarOutline(center, this.size.minDimension / 2f), color)
    }
}

/**
 * A very faint zellige lattice behind a page (Mosaic only): 8-point stars on a grid (kept, 5 Dec), cream at a few percent. Drawn once per
 * size into a bitmap, so a frame only copies it.
 */
@Composable
fun Modifier.zelligeWatermark(spacing: Dp = 72.dp, alpha: Float = 0.045f): Modifier {
    if (!isMosaic) return this
    return drawWithCache {
        val bitmap = MosaicPageCache.bitmap(this, spotlight = false, spacing = spacing, latticeAlpha = alpha)
        onDrawBehind { drawImage(bitmap) }
    }
}

/**
 * A page background in the deep Majorelle spotlight with the faint zellige lattice over it.
 *
 * Noble fork (noble.27 profile on the Google TV Streamer, 4 Dec): the TV's GPU took ~65 ms a frame on Home against
 * ~22 ms for stock Echo, and the overdraw view showed every pixel painted 4+ times before any poster. The spotlight
 * was a radial gradient, two full-screen dims and a lattice bitmap (four full-screen passes), and Home drew it twice
 * (its own background and the page wash). Now the whole background is one opaque bitmap, drawn once per frame
 * without blending.
 */
@Composable
fun Modifier.mosaicSpotlight(spacing: Dp = 72.dp, latticeAlpha: Float = MosaicPageLatticeAlpha): Modifier =
    this.then(
        Modifier.drawWithCache {
            val bitmap = MosaicPageCache.bitmap(this, spotlight = true, spacing = spacing, latticeAlpha = latticeAlpha)
            onDrawBehind { drawImage(bitmap, blendMode = androidx.compose.ui.graphics.BlendMode.Src) }
        }
    )

/** Noble fork: the page backgrounds already drawn, by size and theme (a couple of page sizes are in use at once). */
private object MosaicPageCache {
    private data class Key(val w: Int, val h: Int, val spotlight: Boolean, val variant: MosaicVariant, val step: Float, val alpha: Float)
    private const val MAX = 3
    private val entries = LinkedHashMap<Key, androidx.compose.ui.graphics.ImageBitmap>(MAX, 0.75f, true)

    fun bitmap(
        scope: androidx.compose.ui.draw.CacheDrawScope,
        spotlight: Boolean,
        spacing: Dp,
        latticeAlpha: Float
    ): androidx.compose.ui.graphics.ImageBitmap = with(scope) {
        val w = size.width.toInt().coerceAtLeast(1)
        val h = size.height.toInt().coerceAtLeast(1)
        val step = spacing.toPx()
        val key = Key(w, h, spotlight, Mosaic.variant, step, latticeAlpha)
        synchronized(entries) { entries[key] }?.let { return it }
        val bitmap = androidx.compose.ui.graphics.ImageBitmap(w, h)
        val drawSize = androidx.compose.ui.geometry.Size(w.toFloat(), h.toFloat())
        androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
            this, layoutDirection, androidx.compose.ui.graphics.Canvas(bitmap), drawSize
        ) {
            if (spotlight) with(Mosaic) { drawMajorelleSpotlight() }
            val radius = step * 0.36f
            val path = Path()
            var row = 0
            var y = 0f
            while (y < drawSize.height + step) {
                var x = if (row % 2 == 0) 0f else step / 2f
                while (x < drawSize.width + step) {
                    path.addPath(zelligeLatticeStar(Offset(x, y), radius))
                    x += step
                }
                y += step / 2f
                row++
            }
            drawPath(path, Mosaic.Cream, alpha = latticeAlpha, style = Stroke(width = 1.dp.toPx()))
        }
        synchronized(entries) {
            entries[key] = bitmap
            while (entries.size > MAX) entries.remove(entries.keys.first())
        }
        bitmap
    }
}

/** The lattice as Watchlist and Calendar showed it: 4.5 % under their 42 % dim. */
internal const val MosaicPageLatticeAlpha = 0.026f

/** Noble fork: the launcher icon that matches this Mosaic theme, or null for the other themes. */
val AppTheme.mosaicAppIcon: com.nuvio.tv.domain.model.AppIconOption?
    get() = when (this) {
        AppTheme.MOSAIC -> com.nuvio.tv.domain.model.AppIconOption.ORIGINAL
        AppTheme.MOSAIC_NIGHT -> com.nuvio.tv.domain.model.AppIconOption.MOSAIC_NIGHT
        AppTheme.MOSAIC_CASABLANCA -> com.nuvio.tv.domain.model.AppIconOption.MOSAIC_CASABLANCA
        AppTheme.MOSAIC_CHEFCHAOUEN -> com.nuvio.tv.domain.model.AppIconOption.MOSAIC_CHEFCHAOUEN
        AppTheme.MOSAIC_FEZ -> com.nuvio.tv.domain.model.AppIconOption.MOSAIC_FEZ
        else -> null
    }

/** Noble fork: the last Mosaic theme in use, for the launch Portal, which plays before a profile's theme loads. */
object MosaicLastVariant {
    private const val PREFS = "noble_mosaic"
    private const val KEY = "last_variant"

    fun save(context: android.content.Context, variant: MosaicVariant) {
        val prefs = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
        if (prefs.getString(KEY, null) != variant.name) prefs.edit().putString(KEY, variant.name).apply()
    }

    fun load(context: android.content.Context): MosaicVariant {
        val name = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getString(KEY, null)
        return MosaicVariant.entries.firstOrNull { it.name == name } ?: MosaicVariant.MAJORELLE
    }
}
