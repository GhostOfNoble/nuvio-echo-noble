@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.theme.NuvioTheme

/**
 * Noble fork: asks before installing an addon opened from a stremio:// or nuvio:// link,
 * so a link from anywhere can't add an addon silently. Cancel has focus first.
 */
@Composable
fun AddonInstallConfirmationDialog(
    manifestUrl: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val cancelFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { cancelFocusRequester.requestFocus() }

    val host = remember(manifestUrl) {
        runCatching { java.net.URI(manifestUrl).host }.getOrNull()?.takeIf { it.isNotBlank() } ?: manifestUrl
    }

    NuvioDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.noble_addon_install_confirm_title),
        subtitle = stringResource(R.string.noble_addon_install_confirm_subtitle, host),
        suppressFirstKeyUp = false
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
        ) {
            Button(
                onClick = onDismiss,
                modifier = Modifier.weight(1f).focusRequester(cancelFocusRequester),
                colors = ButtonDefaults.colors(
                    containerColor = NuvioTheme.colors.BackgroundCard,
                    contentColor = NuvioTheme.colors.TextPrimary
                )
            ) { Text(stringResource(R.string.action_cancel)) }
            Button(
                onClick = onConfirm,
                modifier = Modifier.weight(1f)
            ) { Text(stringResource(R.string.noble_addon_install_confirm_action)) }
        }
    }
}
