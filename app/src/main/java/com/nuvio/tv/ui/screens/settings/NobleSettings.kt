package com.nuvio.tv.ui.screens.settings

// Noble fork: Noble's own options (Live TV and Mum mode), in a Settings section of their own.

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nuvio.tv.R
import com.nuvio.tv.core.live.LiveChannels
import com.nuvio.tv.core.mum.SimpleMode
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.launch

/**
 * Noble fork (1 Dec, Nabil's picks): options he doesn't use are left out of Settings. Their saved values stay as they
 * are; false brings them all back.
 */
internal const val NobleTrimSettings = true

@Composable
internal fun NobleSettingsContent(
    initialFocusRequester: FocusRequester?,
    /** Noble fork (1 Dec): Mum mode and her Home rows sit in Accessibility; Live TV and the speed check in Live TV. */
    accessibility: Boolean = false
) {
    val context = LocalContext.current
    // Noble fork (noble.22 test): the section title and description stay put; only the rows scroll.
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
    ) {
        SettingsDetailHeader(
            title = stringResource(if (accessibility) R.string.noble_accessibility_title else R.string.noble_settings_title),
            subtitle = stringResource(if (accessibility) R.string.noble_accessibility_subtitle else R.string.noble_settings_subtitle)
        )
        val scroll = rememberScrollState()
        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().weight(1f)) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
        ) {
        if (accessibility) {

        // Mum mode, for the profile on screen (kept on this TV). Everything below is per profile except open on boot.
        val simpleProfiles by SimpleMode.profiles.collectAsState()
        val profileId = SimpleMode.activeProfileId
        SettingsGroupCard(
            modifier = Modifier.fillMaxWidth(),
            title = stringResource(R.string.noble_mum_mode_label)
        ) {
            SettingsToggleRow(
                title = stringResource(R.string.noble_simple_mode),
                subtitle = stringResource(R.string.noble_simple_mode_sub),
                checked = profileId in simpleProfiles,
                onToggle = { SimpleMode.set(profileId, profileId !in simpleProfiles) },
                modifier = if (initialFocusRequester != null) Modifier.focusRequester(initialFocusRequester) else Modifier
            )
            var openOnBoot by remember { mutableStateOf(SimpleMode.openOnBoot) }
            SettingsToggleRow(
                title = stringResource(R.string.noble_open_on_boot),
                subtitle = stringResource(R.string.noble_open_on_boot_sub),
                checked = openOnBoot,
                onToggle = {
                    openOnBoot = !openOnBoot
                    SimpleMode.openOnBoot = openOnBoot
                    if (openOnBoot &&
                        android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q &&
                        !android.provider.Settings.canDrawOverlays(context)
                    ) {
                        // Ask for "display over other apps"; some TVs have no screen for it (then it's granted over adb).
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    android.net.Uri.parse("package:" + context.packageName)
                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure {
                            android.widget.Toast.makeText(
                                context,
                                context.getString(R.string.noble_open_on_boot_no_permission_screen),
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            )
            // Mum mode's Home rows (per profile), in the same group (noble.19 feedback: one Mum mode section).
            var showFavourites by remember { mutableStateOf(LiveChannels.showFavouritesRow) }
            SettingsToggleRow(
                title = stringResource(R.string.noble_row_favourites),
                subtitle = stringResource(R.string.noble_show_favourites_sub),
                checked = showFavourites,
                onToggle = {
                    showFavourites = !showFavourites
                    LiveChannels.showFavouritesRow = showFavourites
                }
            )
            var showMostWatched by remember { mutableStateOf(LiveChannels.showMostWatchedRow) }
            SettingsToggleRow(
                title = stringResource(R.string.noble_row_most_watched),
                subtitle = stringResource(R.string.noble_show_most_watched_sub),
                checked = showMostWatched,
                onToggle = {
                    showMostWatched = !showMostWatched
                    LiveChannels.showMostWatchedRow = showMostWatched
                }
            )
        }

        // Noble fork (noble.33 test): Nuvio's Remember Last Profile was hidden with the Startup section. Each TV keeps
        // its own last profile, so Who's watching isn't asked every time.
        // (No Hilt in the screenshot tests: the card is left out there.)
        val profileManager = remember {
            runCatching {
                dagger.hilt.android.EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    NobleProfileManagerEntryPoint::class.java
                ).profileManager()
            }.getOrNull()
        }
        if (profileManager != null) {
            val rememberLastProfile by profileManager.rememberLastProfileEnabled.collectAsState()
            val profileScope = androidx.compose.runtime.rememberCoroutineScope()
            SettingsGroupCard(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.advanced_section_startup)
            ) {
                SettingsToggleRow(
                    title = stringResource(R.string.advanced_remember_last_profile),
                    subtitle = stringResource(R.string.advanced_remember_last_profile_subtitle),
                    checked = rememberLastProfile,
                    onToggle = {
                        profileScope.launch { profileManager.setRememberLastProfileEnabled(!rememberLastProfile) }
                    }
                )
            }
        }

        } else {
        // Live TV options (per profile).
        SettingsGroupCard(
            modifier = Modifier.fillMaxWidth(),
            title = stringResource(R.string.noble_live_channels_label)
        ) {
            var startInLast by remember { mutableStateOf(LiveChannels.startInLastChannel) }
            SettingsToggleRow(
                title = stringResource(R.string.noble_start_in_last_channel),
                subtitle = stringResource(R.string.noble_start_in_last_channel_sub),
                checked = startInLast,
                modifier = if (initialFocusRequester != null) Modifier.focusRequester(initialFocusRequester) else Modifier,
                onToggle = {
                    startInLast = !startInLast
                    LiveChannels.startInLastChannel = startInLast
                }
            )
            var liveCushion by remember { mutableStateOf(LiveChannels.adaptiveBuffer) }
            SettingsToggleRow(
                title = stringResource(R.string.noble_live_cushion),
                subtitle = stringResource(R.string.noble_live_cushion_sub),
                checked = liveCushion,
                onToggle = {
                    liveCushion = !liveCushion
                    LiveChannels.adaptiveBuffer = liveCushion
                }
            )
        }

        // Speed pass (this TV).
        SettingsGroupCard(
            modifier = Modifier.fillMaxWidth(),
            title = stringResource(R.string.noble_speed_label)
        ) {
            var timerOn by remember { mutableStateOf(com.nuvio.tv.core.noble.PlayTimer.enabled) }
            SettingsToggleRow(
                title = stringResource(R.string.noble_play_timer),
                subtitle = stringResource(R.string.noble_play_timer_sub),
                checked = timerOn,
                onToggle = {
                    timerOn = !timerOn
                    com.nuvio.tv.core.noble.PlayTimer.enabled = timerOn
                }
            )
        }
        }
        }
        SettingsVerticalScrollIndicators(state = scroll)
        }
    }
}

@dagger.hilt.EntryPoint
@dagger.hilt.InstallIn(dagger.hilt.components.SingletonComponent::class)
internal interface NobleProfileManagerEntryPoint {
    fun profileManager(): com.nuvio.tv.core.profile.ProfileManager
}
