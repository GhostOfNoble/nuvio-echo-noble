package com.nuvio.tv.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.AppTheme
import com.nuvio.tv.ui.theme.Mosaic
import com.nuvio.tv.ui.theme.MosaicStarMarker
import com.nuvio.tv.ui.theme.MosaicVariant
import com.nuvio.tv.ui.theme.mosaicVariant
import kotlin.math.hypot

/** Noble fork: the five Mosaic themes, in the order Nabil chose. */
internal val MosaicThemeChoices: List<AppTheme> = listOf(
    AppTheme.MOSAIC,
    AppTheme.MOSAIC_NIGHT,
    AppTheme.MOSAIC_CASABLANCA,
    AppTheme.MOSAIC_CHEFCHAOUEN,
    AppTheme.MOSAIC_FEZ
)

private fun AppTheme.mosaicIconRes(): Int = when (this) {
    AppTheme.MOSAIC_NIGHT -> R.mipmap.ic_launcher_mosaic_night
    AppTheme.MOSAIC_CASABLANCA -> R.mipmap.ic_launcher_mosaic_casablanca
    AppTheme.MOSAIC_CHEFCHAOUEN -> R.mipmap.ic_launcher_mosaic_chefchaouen
    AppTheme.MOSAIC_FEZ -> R.mipmap.ic_launcher_mosaic_fez
    else -> R.mipmap.ic_launcher
}

/**
 * Noble fork: Appearance is one choice. Picking a theme changes the colours, the launcher icon,
 * the TV banner, the logo and the Portal intros together (see ThemeSettingsViewModel.selectTheme).
 */
@Composable
internal fun MosaicThemePicker(
    selected: AppTheme,
    names: @Composable (AppTheme) -> String,
    onSelect: (AppTheme) -> Unit,
    modifier: Modifier = Modifier,
    selectedFocusRequesters: List<FocusRequester> = emptyList()
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        MosaicThemeChoices.forEach { theme ->
            val variant = theme.mosaicVariant ?: MosaicVariant.MAJORELLE
            MosaicThemeTile(
                name = names(theme),
                iconRes = theme.mosaicIconRes(),
                variant = variant,
                selected = theme == selected,
                onClick = { onSelect(theme) },
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (theme == selected) {
                            selectedFocusRequesters.fold(Modifier as Modifier) { m, r -> m.focusRequester(r) }
                        } else Modifier
                    )
            )
        }
    }
}

@Composable
private fun MosaicThemeTile(
    name: String,
    iconRes: Int,
    variant: MosaicVariant,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Card(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.82f)
                .onFocusChanged { focused = it.isFocused },
            colors = CardDefaults.colors(containerColor = Color.Transparent, focusedContainerColor = Color.Transparent),
            border = CardDefaults.border(
                border = if (selected) {
                    Border(androidx.compose.foundation.BorderStroke(1.5.dp, Mosaic.Gold.copy(alpha = 0.55f)), shape = shape)
                } else Border.None,
                focusedBorder = Border(
                    androidx.compose.foundation.BorderStroke(3.dp, Brush.linearGradient(Mosaic.GoldRing)),
                    shape = shape
                )
            ),
            shape = CardDefaults.shape(shape),
            scale = CardDefaults.scale(focusedScale = 1.04f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .drawBehind {
                        drawRect(
                            Brush.radialGradient(
                                colorStops = arrayOf(0f to variant.light, 0.55f to variant.ground, 1f to variant.deep),
                                center = Offset(size.width * 0.15f, size.height * 0.05f),
                                radius = hypot(size.width, size.height) * 0.95f
                            )
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth(0.58f).aspectRatio(1f)
                )
                if (selected) {
                    MosaicStarMarker(
                        size = 12.dp,
                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                    )
                }
            }
        }
        Text(
            text = name.uppercase(),
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = Mosaic.TitleFamily,
                fontWeight = FontWeight.Normal,
                letterSpacing = 1.5.sp
            ),
            color = if (selected || focused) Mosaic.Gold else Mosaic.Cream.copy(alpha = 0.8f),
            modifier = Modifier.padding(top = 10.dp)
        )
    }
}
