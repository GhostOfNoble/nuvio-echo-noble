@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.genres

import com.nuvio.tv.ui.newlook.underSidebar
import com.nuvio.tv.ui.newlook.NoblePage
import com.nuvio.tv.ui.newlook.NoblePageTitle
import androidx.compose.ui.Alignment
import com.nuvio.tv.ui.newlook.LocalNewLookChrome
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nuvio.tv.ui.screens.search.glassKey
import androidx.compose.foundation.clickable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.LocalContentFocusRequester
import com.nuvio.tv.R
import com.nuvio.tv.core.browse.BrowseMediaMode
import com.nuvio.tv.ui.screens.browse.browseCardWidthToFit
import com.nuvio.tv.ui.screens.browse.browseGridWidth
import com.nuvio.tv.ui.screens.browse.BrowseHeader
import com.nuvio.tv.ui.screens.browse.BrowseInfoPanel
import com.nuvio.tv.ui.screens.browse.BrowseListRow
import com.nuvio.tv.ui.screens.browse.BrowsePill
import com.nuvio.tv.ui.screens.browse.BrowsePosterGrid
import com.nuvio.tv.ui.screens.browse.browseSortLabel
import com.nuvio.tv.ui.screens.browse.scrollFade
import com.nuvio.tv.ui.newlook.glassSurface
import com.nuvio.tv.ui.newlook.home.AmbientPageWash
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.launch

/** Which part has focus; it decides what slides in and out. */
private enum class GenresZone { HEADER, GENRES, ENTRIES, GRID }

/** How much nearer the edge the screen starts when there's no sidebar column (Home: 106 → 24 dp from the edge). */
private val FULL_WIDTH_SHIFT = 24.dp
/** Noble fork: both lists the same width and height, side by side, under the page title (one template). */
private val ListWidth = NoblePage.ListWidth
private val ColumnGap = NoblePage.ColumnGap
private val GridGapFromList = 24.dp
/** Where the grid sits while browsing it, beside the details panel. */
private val GridStartWide = 300.dp
/** The glass the genre and filter lists sit on, as Settings' sidebar does. */
private val ListPanelShape = RoundedCornerShape(20.dp)

@Composable
fun GenresScreen(
    viewModel: GenresViewModel = hiltViewModel(),
    onNavigateToDetail: (itemId: String, itemType: String, addonBaseUrl: String?) -> Unit,
    /** Back from the genre list; null lets Back go on to the menu, as on other pages. */
    onBack: (() -> Unit)? = null,
    /** Noble fork: Search's start page. The search box in the title row opens the keyboard. */
    onOpenSearch: (() -> Unit)? = null,
    /** Coming back from typing: focus starts on the search box. */
    focusSearchBoxOnStart: Boolean = false
) {
    val state by viewModel.uiState.collectAsState()
    var zone by rememberSaveable { mutableStateOf(GenresZone.GENRES) }
    val scope = rememberCoroutineScope()
    // A Kitsu title may need a quick lookup before it opens; ignore repeat presses meanwhile.
    var openingItem by remember { mutableStateOf(false) }
    // The art of the poster in focus, for the page's colours while browsing the grid.
    var focusedArt by remember { mutableStateOf<String?>(null) }

    val searchBoxFocus = remember { FocusRequester() }
    val firstPillFocus = remember { FocusRequester() }
    val genreFocus = remember { FocusRequester() }
    val entryFocus = remember { FocusRequester() }
    val gridFocus = remember { FocusRequester() }
    val firstItemFocus = remember { FocusRequester() }
    val restoreItemFocus = remember { FocusRequester() }
    val gridState = rememberLazyGridState()
    val genreScroll = rememberScrollState()
    val entryScroll = rememberScrollState()

    fun focusAfterLayout(requester: FocusRequester, fallback: FocusRequester? = null) {
        scope.launch {
            repeat(2) { withFrameNanos { } }
            if (runCatching { requester.requestFocus() }.isFailure && fallback != null) {
                runCatching { fallback.requestFocus() }
            }
        }
    }

    // Content version the grid last had focus in: coming back to the same titles returns to the
    // poster you left, new titles start at the first one.
    var gridVisitVersion by rememberSaveable { mutableIntStateOf(-1) }
    fun enterGrid() {
        val committed = viewModel.commitPendingSelection()
        val current = viewModel.uiState.value
        if (current.items.isEmpty() || current.isLoading) return
        val sameTitles = !committed && current.contentVersion == gridVisitVersion
        gridVisitVersion = current.contentVersion
        val target = if (sameTitles) gridFocus else firstItemFocus
        if (committed) {
            // The new posters are composed on the next frame; move in once they are.
            focusAfterLayout(target, fallback = gridFocus)
        } else if (runCatching { target.requestFocus() }.isFailure) {
            runCatching { gridFocus.requestFocus() }
        }
    }

    fun toGenres() {
        zone = GenresZone.GENRES
        focusAfterLayout(genreFocus)
    }

    fun toEntries() {
        zone = GenresZone.ENTRIES
        focusAfterLayout(entryFocus)
    }

    fun toHeader(): Boolean {
        zone = GenresZone.HEADER
        val target = if (onOpenSearch != null) searchBoxFocus else firstPillFocus
        return runCatching { target.requestFocus() }.isSuccess
    }

    // Scroll the grid back to the top whenever its contents are replaced, but not when the screen
    // is merely recomposed after coming back from a details page.
    var seenContentVersion by rememberSaveable { mutableIntStateOf(state.contentVersion) }
    LaunchedEffect(state.contentVersion) {
        if (state.contentVersion != seenContentVersion) {
            seenContentVersion = state.contentVersion
            gridState.scrollToItem(0)
        }
    }

    LaunchedEffect(Unit) {
        when {
            focusSearchBoxOnStart && onOpenSearch != null -> {
                zone = GenresZone.HEADER
                focusAfterLayout(searchBoxFocus, fallback = genreFocus)
            }
            zone == GenresZone.GRID -> focusAfterLayout(restoreItemFocus, fallback = gridFocus)
            zone == GenresZone.ENTRIES -> focusAfterLayout(entryFocus)
            zone == GenresZone.HEADER && onOpenSearch != null -> focusAfterLayout(searchBoxFocus, fallback = genreFocus)
            else -> focusAfterLayout(genreFocus)
        }
    }

    // Noble fork: Back steps left one level at a time (grid, then the lists), then on to the menu.
    BackHandler(enabled = zone == GenresZone.GENRES && onBack != null) { onBack?.invoke() }
    BackHandler(enabled = zone == GenresZone.GRID || zone == GenresZone.ENTRIES) {
        when (zone) {
            GenresZone.GRID -> toEntries()
            GenresZone.ENTRIES -> toGenres()
            else -> Unit
        }
    }

    val slide = tween<androidx.compose.ui.unit.Dp>(durationMillis = 240, easing = FastOutSlowInEasing)
    val fade = tween<Float>(durationMillis = 200)

    // Without a sidebar column (the menu hidden, or on top) the screen starts nearer the edge, as Home does, and the
    // grid takes the width that frees up.
    val edgeShift = if (LocalNewLookChrome.current?.let { it.menuOnTop || it.hideMenu } == true) FULL_WIDTH_SHIFT else 0.dp
    val screenStart = NoblePage.Start - edgeShift
    val gridStartWide = GridStartWide - edgeShift
    val inGrid = zone == GenresZone.GRID
    val inEntries = zone == GenresZone.ENTRIES
    // Noble fork (noble.18 feedback): Right from a genre slides the genres away, so the sorts take their place and the
    // grid moves in to show four columns; into the titles, the sorts go too and the details take their place.
    val genresX = animateDpAsState(
        targetValue = if (inGrid || inEntries) screenStart - ListWidth else screenStart,
        animationSpec = slide, label = "genresX"
    )
    val genresAlpha = animateFloatAsState(if (inGrid || inEntries) 0f else 1f, fade, label = "genresAlpha")
    val entriesX = animateDpAsState(
        targetValue = when {
            inGrid -> screenStart - ListWidth
            inEntries -> screenStart
            else -> screenStart + ListWidth + ColumnGap
        },
        animationSpec = slide, label = "entriesX"
    )
    val entriesAlpha = animateFloatAsState(if (inGrid) 0f else 1f, fade, label = "entriesAlpha")
    val panelAlpha = animateFloatAsState(if (inGrid) 1f else 0f, fade, label = "panelAlpha")
    val gridX = animateDpAsState(
        targetValue = when {
            inGrid -> gridStartWide
            inEntries -> screenStart + ListWidth + GridGapFromList
            else -> screenStart + ListWidth * 2 + ColumnGap + GridGapFromList
        },
        animationSpec = slide, label = "gridX"
    )

    val contentFocusRequester = LocalContentFocusRequester.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(NuvioTheme.colors.Background)
            .focusRequester(contentFocusRequester)
            .focusRestorer()
            .focusGroup()
    ) {
        // The page takes on the colours of what's showing, as Home does: the poster in focus, else the first result.
        AmbientPageWash(
            url = if (inGrid) focusedArt else state.items.firstOrNull()?.backdropUrl,
            modifier = Modifier.fillMaxSize().underSidebar()
        )

        // Title row: the page title, the search box, then Movies / Shows / Anime / All.
        Row(
            modifier = Modifier
                .padding(start = screenStart, top = NoblePage.TitleTop)
                .height(NoblePage.TitleHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NoblePageTitle(
                stringResource(if (onOpenSearch != null) R.string.noble_search_title else R.string.browse_genres_title)
            )
            Spacer(Modifier.width(22.dp))
            if (onOpenSearch != null) {
                com.nuvio.tv.ui.screens.search.NobleSearchBox(
                    query = "",
                    listening = false,
                    focusRequester = searchBoxFocus,
                    canFocus = true,
                    onFocused = { zone = GenresZone.HEADER },
                    onOpen = onOpenSearch,
                    onRight = { runCatching { firstPillFocus.requestFocus() }.isSuccess },
                    onDown = {
                        zone = GenresZone.GENRES
                        runCatching { genreFocus.requestFocus() }.isSuccess
                    }
                )
                Spacer(Modifier.width(12.dp))
            }
            // Noble fork (noble.19 feedback): the same clear glass as the search box beside it, not a grey bar.
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .glassKey(RoundedCornerShape(16.dp), focused = false)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                val modes = buildList {
                    add(BrowseMediaMode.MOVIES to R.string.browse_mode_movies)
                    add(BrowseMediaMode.SHOWS to R.string.browse_mode_shows)
                    // Anime narrows by original language, which only TMDB can do.
                    if (state.usesTmdb) add(BrowseMediaMode.ANIME to R.string.browse_mode_anime)
                    add(BrowseMediaMode.ALL to R.string.browse_mode_all)
                }
                modes.forEachIndexed { index, (mode, label) ->
                    ModePill(
                        text = stringResource(label),
                        selected = state.mode == mode,
                        modifier = Modifier
                            .then(if (index == 0) Modifier.focusRequester(firstPillFocus) else Modifier)
                            .onPreviewKeyEvent { event ->
                                val native = event.nativeKeyEvent
                                if (native.action != AndroidKeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                                when (native.keyCode) {
                                    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                                        zone = GenresZone.GENRES
                                        runCatching { genreFocus.requestFocus() }
                                        true
                                    }
                                    AndroidKeyEvent.KEYCODE_DPAD_UP -> true
                                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> if (index == 0 && onOpenSearch != null) {
                                        runCatching { searchBoxFocus.requestFocus() }
                                        true
                                    } else {
                                        false
                                    }
                                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> index == modes.lastIndex
                                    else -> false
                                }
                            },
                        onFocused = { zone = GenresZone.HEADER },
                        onClick = { viewModel.selectMode(mode) }
                    )
                }
            }
        }

        // List 1: Trending, then the genres.
        ListPanel(
            scroll = genreScroll,
            modifier = Modifier
                .offset { IntOffset(genresX.value.roundToPx(), NoblePage.ContentTop.roundToPx()) }
                .graphicsLayer { alpha = genresAlpha.value }
        ) {
            state.genres.forEachIndexed { index, genre ->
                val selected = index == state.selectedGenreIndex
                BrowseListRow(
                    text = stringResource(genre.labelRes),
                    selected = selected,
                    modifier = Modifier
                        .then(if (selected) Modifier.focusRequester(genreFocus) else Modifier)
                        .focusProperties { canFocus = !inGrid }
                        .onPreviewKeyEvent { event ->
                            val native = event.nativeKeyEvent
                            if (native.action != AndroidKeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                            when (native.keyCode) {
                                AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                                    zone = GenresZone.ENTRIES
                                    runCatching { entryFocus.requestFocus() }
                                    true
                                }
                                AndroidKeyEvent.KEYCODE_DPAD_UP -> if (index == 0) toHeader() || true else false
                                AndroidKeyEvent.KEYCODE_DPAD_DOWN -> index == state.genres.lastIndex
                                else -> false
                            }
                        },
                    // Resting on a genre shows it; no OK needed.
                    onFocused = {
                        zone = GenresZone.GENRES
                        viewModel.selectGenre(index)
                    },
                    onClick = {
                        zone = GenresZone.ENTRIES
                        runCatching { entryFocus.requestFocus() }
                    }
                )
            }
        }

        // List 2: what to show of it (sorts and keywords; for Trending, today or this week).
        ListPanel(
            scroll = entryScroll,
            modifier = Modifier
                .offset { IntOffset(entriesX.value.roundToPx(), NoblePage.ContentTop.roundToPx()) }
                .graphicsLayer { alpha = entriesAlpha.value }
        ) {
            state.entries.forEachIndexed { index, entry ->
                val selected = index == state.selectedEntryIndex
                BrowseListRow(
                    text = entryLabel(entry),
                    selected = selected,
                    modifier = Modifier
                        .then(if (selected) Modifier.focusRequester(entryFocus) else Modifier)
                        .focusProperties { canFocus = !inGrid }
                        .onPreviewKeyEvent { event ->
                            val native = event.nativeKeyEvent
                            if (native.action != AndroidKeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                            when (native.keyCode) {
                                AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                                    toGenres()
                                    true
                                }
                                AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                                    enterGrid()
                                    true
                                }
                                AndroidKeyEvent.KEYCODE_DPAD_UP -> if (index == 0) toHeader() || true else false
                                AndroidKeyEvent.KEYCODE_DPAD_DOWN -> index == state.entries.lastIndex
                                else -> false
                            }
                        },
                    onFocused = {
                        zone = GenresZone.ENTRIES
                        viewModel.selectEntry(index)
                    },
                    onClick = { enterGrid() }
                )
            }
            if (!state.usesTmdb) {
                Text(
                    text = stringResource(R.string.browse_tmdb_key_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = NuvioTheme.colors.TextTertiary,
                    modifier = Modifier.padding(horizontal = NuvioTheme.spacing.sm, vertical = NuvioTheme.spacing.md)
                )
            }
        }

        // Details of the focused poster, in place of the lists while browsing the grid.
        BrowseInfoPanel(
            details = viewModel.focusedDetails.details,
            modifier = Modifier
                .offset { IntOffset(screenStart.roundToPx(), 0) }
                .graphicsLayer { alpha = panelAlpha.value }
                .padding(top = NoblePage.ContentTop, bottom = NoblePage.Bottom)
                .fillMaxHeight()
        )

        // Grid: header and posters. Wider than what is left of the screen while the lists show, so it slides rather
        // than reflowing.
        val cardWidth = browseCardWidthToFit(maxWidth - gridStartWide - 8.dp)
        Column(
            modifier = Modifier
                .offset { IntOffset(gridX.value.roundToPx(), 0) }
                .padding(top = NoblePage.ContentTop - 4.dp)
                .width(browseGridWidth(cardWidth) + 8.dp)
                .fillMaxHeight()
        ) {
            val genreLabel = state.selectedGenre?.let { stringResource(it.labelRes) }
            BrowseHeader(
                title = genreLabel,
                subtitle = state.selectedEntry?.let { entryLabel(it) },
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
            )
            if (state.hasError && state.items.isEmpty()) {
                Column(modifier = Modifier.padding(start = 4.dp, top = NuvioTheme.spacing.xl)) {
                    Text(
                        text = stringResource(R.string.browse_load_failed),
                        style = MaterialTheme.typography.bodyLarge,
                        color = NuvioTheme.colors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(NuvioTheme.spacing.md))
                    BrowsePill(
                        text = stringResource(R.string.browse_retry),
                        selected = false,
                        onClick = { viewModel.retry() }
                    )
                }
            } else {
                BrowsePosterGrid(
                    items = state.items,
                    isLoading = state.isLoading,
                    isLoadingMore = state.isLoadingMore,
                    canLoadMore = state.canLoadMore,
                    gridState = gridState,
                    focusRequester = gridFocus,
                    firstItemFocusRequester = firstItemFocus,
                    restoreIndex = viewModel.lastFocusedItemIndex,
                    restoreFocusRequester = restoreItemFocus,
                    onLoadMore = viewModel::loadMore,
                    onItemClick = { item ->
                        if (!openingItem) {
                            openingItem = true
                            scope.launch {
                                try {
                                    val target = viewModel.resolveForDetails(item)
                                    onNavigateToDetail(target.id, target.apiType, target.sourceAddonBaseUrl)
                                } catch (error: kotlinx.coroutines.CancellationException) {
                                    throw error
                                } catch (error: Throwable) {
                                    // A failed lookup or navigation must not take the app down with it.
                                    android.util.Log.w("Browse", "Opening a title failed: ${error.javaClass.simpleName}")
                                } finally {
                                    openingItem = false
                                }
                            }
                        }
                    },
                    onItemFocused = { index, item ->
                        zone = GenresZone.GRID
                        focusedArt = item.backdropUrl
                        viewModel.onItemFocused(index, item)
                    },
                    onLeftFromFirstColumn = { toEntries() },
                    emptyText = if (state.isLoading) null else stringResource(R.string.browse_empty),
                    cardWidth = cardWidth,
                    modifier = Modifier
                        .fillMaxHeight()
                        .onPreviewKeyEvent { event ->
                            // Up from the first row stays in the grid.
                            val native = event.nativeKeyEvent
                            native.action == AndroidKeyEvent.ACTION_DOWN &&
                                native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_UP &&
                                inGrid &&
                                viewModel.lastFocusedItemIndex < com.nuvio.tv.ui.screens.browse.BrowseGridColumns
                        }
                )
            }
        }
    }
}

@Composable
private fun entryLabel(entry: GenreEntry): String = when (entry) {
    is GenreEntry.Sort -> browseSortLabel(entry.sort)
    is GenreEntry.Keyword -> entry.keyword.label
    is GenreEntry.Window -> stringResource(if (entry.week) R.string.noble_trending_week else R.string.noble_trending_today)
}

/** One of the page's list columns: glass, a fixed width, from under the title to the bottom. */
@Composable
private fun ListPanel(
    scroll: androidx.compose.foundation.ScrollState,
    modifier: Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .width(ListWidth)
            .fillMaxHeight()
            .padding(bottom = NoblePage.ContentTop + NoblePage.Bottom)
            .glassSurface(ListPanelShape, glints = false, shadow = false)
            .padding(10.dp)
            .scrollFade(scroll)
            .verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

/** Noble fork: Movies / Shows / Anime / All, in the search box's clear glass. The chosen one is lit; all read bright. */
@Composable
private fun ModePill(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .fillMaxHeight()
            .then(
                when {
                    focused -> Modifier.glassKey(shape, focused = true)
                    selected -> Modifier.background(Color.White.copy(alpha = 0.16f), shape)
                    else -> Modifier
                }
            )
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = if (focused || selected) Color.White else NuvioTheme.colors.TextPrimary,
            fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else null,
            maxLines = 1
        )
    }
}
