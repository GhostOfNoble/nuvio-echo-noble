@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.search

import com.nuvio.tv.ui.newlook.LocalNewLookChrome
import com.nuvio.tv.ui.newlook.glassSurface
import com.nuvio.tv.ui.newlook.home.AmbientPageWash
import com.nuvio.tv.ui.newlook.underSidebar
import com.nuvio.tv.ui.screens.browse.scrollFade
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.Alignment
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.LocalContentFocusRequester
import com.nuvio.tv.R
import com.nuvio.tv.core.browse.BrowseMediaMode
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.screens.browse.BrowseGridColumns
import com.nuvio.tv.ui.screens.browse.browseCardWidthToFit
import com.nuvio.tv.ui.screens.browse.browseGridWidth
import com.nuvio.tv.ui.screens.browse.BrowseHeader
import com.nuvio.tv.ui.screens.browse.BrowseInfoPanel
import com.nuvio.tv.ui.screens.browse.BrowseListRow
import com.nuvio.tv.ui.screens.browse.BrowsePill
import com.nuvio.tv.ui.screens.browse.BrowsePosterGrid
import com.nuvio.tv.ui.screens.browse.BrowseSubColumnWidth
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.launch

private val ScreenStart = com.nuvio.tv.ui.newlook.NoblePage.Start
/** How much nearer the edge the screen starts when there's no sidebar column (Home: 106 → 24 dp from the edge). */
private val FULL_WIDTH_SHIFT = 24.dp
private val GridStart = com.nuvio.tv.ui.newlook.NoblePage.Start + com.nuvio.tv.ui.newlook.NoblePage.ListWidth + 24.dp
private val TopInset = 28.dp
private val KeyHeight = 30.dp
private val KeyGap = 4.dp
/** Noble fork: a QWERTY keyboard, ten keys a row, in a pop-up this wide (inside its padding). */
private const val KEY_COLUMNS = 10
private val KeyboardWidth = 300.dp
/** How far the posters slide right while the keyboard is up, so it doesn't cover them. */
private val KeyboardGridShift = KeyboardWidth + 20.dp - com.nuvio.tv.ui.newlook.NoblePage.ListWidth
private const val MAX_KEYWORD_ROWS = 12
/** Noble fork: rows in the left list (Trending, recent searches, genres, or keyword suggestions). */
private const val MAX_LIST_ROWS = 48
private val ListPanelShape = RoundedCornerShape(20.dp)

/** Noble fork: one line of the left list; a heading is a label that takes no focus. */
private data class LeftRow(val label: String, val selected: Boolean = false, val heading: Boolean = false, val onPick: () -> Unit = {})

private sealed interface KeyboardKey {
    data class Character(val char: Char) : KeyboardKey
    data object Voice : KeyboardKey
    data object Space : KeyboardKey
    data object Backspace : KeyboardKey
    data object Options : KeyboardKey
    /** Noble fork: switches between letters and numbers/accents. */
    data object SwitchPage : KeyboardKey
    /** Noble fork: done typing: on to the results. */
    data object Done : KeyboardKey
    /** Noble fork: empties the box in one press. */
    data object Clear : KeyboardKey
}

/**
 * Noble fork: QWERTY, ten keys a row. Letters on the first page; numbers, punctuation and accented letters on the
 * second, reached with the "123" key (the same key, "ABC" there, comes back). Spans add up to ten in every row.
 */
private fun chars(text: String) = text.map { KeyboardKey.Character(it) to 1 }
private val letterRows: List<List<Pair<KeyboardKey, Int>>> = listOf(
    chars("qwertyuiop"),
    chars("asdfghjkl'"),
    listOf(KeyboardKey.SwitchPage to 1) + chars("zxcvbnm") + listOf(KeyboardKey.Backspace to 2),
    listOf(KeyboardKey.Voice to 1, KeyboardKey.Clear to 2, KeyboardKey.Space to 4, KeyboardKey.Done to 3)
)
private val symbolRows: List<List<Pair<KeyboardKey, Int>>> = listOf(
    chars("1234567890"),
    chars("-&:.,!?()+"),
    listOf(KeyboardKey.SwitchPage to 1) + chars("éèàçôüñ") + listOf(KeyboardKey.Backspace to 2),
    listOf(KeyboardKey.Voice to 1, KeyboardKey.Clear to 2, KeyboardKey.Space to 4, KeyboardKey.Done to 3)
)
private val maxKeys = maxOf(letterRows.sumOf { it.size }, symbolRows.sumOf { it.size })

/**
 * WuPlay-style search: an on-screen keyboard with keyword suggestions on the left, recent searches
 * and a five-column grid on the right. The grid shows today's trending titles until something is
 * typed or a keyword is picked. Results come from the same addon search as the classic screen.
 */
@Composable
fun KeyboardSearchScreen(
    searchViewModel: SearchViewModel,
    viewModel: KeyboardSearchViewModel = hiltViewModel(),
    /** Noble fork: the browse page Search opens on (Trending, then genres). */
    genresViewModel: com.nuvio.tv.ui.screens.genres.GenresViewModel = hiltViewModel(),
    onNavigateToDetail: (itemId: String, itemType: String, addonBaseUrl: String?) -> Unit,
    /** Noble fork: a "Browse by genre" tile opens the Genres screen at that genre. */
    onOpenGenre: (genreId: String) -> Unit = {}
) {
    val searchState by searchViewModel.uiState.collectAsState()
    val state by viewModel.uiState.collectAsState()
    val watchedMovieIds by searchViewModel.watchedMovieIds.collectAsState()
    val watchedSeriesIds by searchViewModel.watchedSeriesIds.collectAsState()
    val scope = rememberCoroutineScope()

    var gridHasFocus by rememberSaveable { mutableStateOf(false) }
    var showOptions by remember { mutableStateOf(false) }
    var lastKeyIndex by rememberSaveable { mutableIntStateOf(0) }
    /** Keyword row that last had focus, or -1 when it was a key; Left from the grid returns there. */
    var lastKeywordIndex by rememberSaveable { mutableIntStateOf(-1) }
    val keywordRequesters = remember { List(MAX_LIST_ROWS) { FocusRequester() } }
    // Noble fork: the keyboard is a pop-up, opened from the search box; until then the left side is a list like Genres.
    // Never open on arrival (even coming back from a title): only OK on the search box opens it.
    var keyboardOpen by remember { mutableStateOf(false) }
    val searchBoxFocus = remember { FocusRequester() }
    val keyRequesters = remember { List(maxKeys) { FocusRequester() } }
    var symbolsPage by remember { mutableStateOf(false) }
    val keyboardRows = if (symbolsPage) symbolRows else letterRows
    val gridFocus = remember { FocusRequester() }
    val firstItemFocus = remember { FocusRequester() }
    val restoreItemFocus = remember { FocusRequester() }
    val gridState = rememberLazyGridState()

    val query = searchState.query
    val trimmedQuery = query.trim()
    val showingKeyword = state.selectedKeyword
    val showingResults = showingKeyword == null && trimmedQuery.length >= MIN_SEARCH_QUERY_LENGTH

    val rankedTitles = if (state.rankedForQuery == trimmedQuery) state.rankedTitles else emptyList()
    val results = remember(searchState.catalogRows, trimmedQuery, state.resultFilter, rankedTitles) {
        if (trimmedQuery.length >= MIN_SEARCH_QUERY_LENGTH) {
            SearchResultsMerger.merge(searchState.catalogRows, trimmedQuery, state.resultFilter, rankedTitles)
        } else {
            emptyList()
        }
    }
    val gridItems = if (showingResults) results else state.browseItems
    val gridLoading = if (showingResults) {
        results.isEmpty() && (searchState.isSearching || searchState.submittedQuery.trim() != trimmedQuery)
    } else {
        state.browseLoading
    }

    fun setQuery(newQuery: String) {
        searchViewModel.onEvent(SearchEvent.QueryChanged(newQuery))
        viewModel.onQueryChanged(newQuery)
    }

    // Keys can arrive faster than the screen recomposes (hardware keyboards, pasted text), so each
    // one builds on the view model's query rather than the copy this composition was drawn with.
    fun type(key: KeyboardKey) {
        val current = searchViewModel.uiState.value.query
        when (key) {
            is KeyboardKey.Character -> setQuery(current + key.char)
            KeyboardKey.Space -> if (current.isNotBlank() && !current.endsWith(' ')) setQuery("$current ")
            KeyboardKey.Backspace -> if (current.isNotEmpty()) setQuery(current.dropLast(1))
            KeyboardKey.Clear -> if (current.isNotEmpty()) setQuery("")
            KeyboardKey.Voice, KeyboardKey.Options, KeyboardKey.SwitchPage, KeyboardKey.Done -> Unit
        }
    }

    val voice = rememberVoiceSearch { recognized ->
        setQuery(recognized)
        searchViewModel.onEvent(SearchEvent.SubmitSearch)
    }

    // New grid contents start from the top.
    val gridVersion = if (showingResults) "q:$trimmedQuery:${state.resultFilter}" else "b:${state.browseVersion}"
    // The set focus last went into the grid for.
    var enteredGridVersion by rememberSaveable { mutableStateOf(gridVersion) }

    fun focusAfterLayout(requester: FocusRequester, fallback: FocusRequester? = null) {
        scope.launch {
            repeat(2) { withFrameNanos { } }
            if (runCatching { requester.requestFocus() }.isFailure && fallback != null) {
                runCatching { fallback.requestFocus() }
            }
        }
    }

    fun enterGrid(): Boolean {
        // Not while a new set of titles is about to replace what's shown.
        if (gridItems.isEmpty() || gridLoading) return false
        if (showingResults) searchViewModel.onEvent(SearchEvent.RememberSearchFromTextInput)
        // A set not entered before (a new query, filter or keyword) starts at its first title; coming back to the
        // same set returns to where focus was.
        if (gridVersion != enteredGridVersion) {
            enteredGridVersion = gridVersion
            viewModel.lastFocusedItemIndex = 0
            scope.launch {
                gridState.scrollToItem(0)
                withFrameNanos { }
                if (!runCatching { firstItemFocus.requestFocus() }.getOrDefault(false)) runCatching { gridFocus.requestFocus() }
            }
            return true
        }
        return runCatching { gridFocus.requestFocus() }.isSuccess
    }

    fun backToKeyboard() {
        gridHasFocus = false
        val keywordRequester = keywordRequesters.getOrNull(lastKeywordIndex)
        when {
            keyboardOpen -> focusAfterLayout(keyRequesters[lastKeyIndex], fallback = searchBoxFocus)
            keywordRequester != null -> focusAfterLayout(keywordRequester, fallback = searchBoxFocus)
            else -> focusAfterLayout(searchBoxFocus)
        }
    }

    fun openKeyboard() {
        keyboardOpen = true
        lastKeywordIndex = -1
        focusAfterLayout(keyRequesters[lastKeyIndex])
    }

    /** [firstRow]: the list row to focus (the first one that isn't a heading), or -1 for the search box. */
    fun closeKeyboard(firstRow: Int = -1) {
        keyboardOpen = false
        if (firstRow >= 0) {
            lastKeywordIndex = firstRow
            focusAfterLayout(keywordRequesters[firstRow], fallback = searchBoxFocus)
        } else {
            lastKeywordIndex = -1
            focusAfterLayout(searchBoxFocus)
        }
    }

    // Noble fork: until something is typed (or the keyboard is up), Search is the browse page: Trending first, then
    // the genres, with the search box in the title row. OK on that box opens the keyboard here.
    val searchMode = keyboardOpen || query.isNotEmpty() || showingKeyword != null
    var cameBackFromSearch by remember { mutableStateOf(false) }
    if (!searchMode) {
        com.nuvio.tv.ui.screens.genres.GenresScreen(
            viewModel = genresViewModel,
            onNavigateToDetail = onNavigateToDetail,
            onOpenSearch = { openKeyboard() },
            focusSearchBoxOnStart = cameBackFromSearch
        )
        LaunchedEffect(Unit) { cameBackFromSearch = false }
        return
    }
    SideEffect { cameBackFromSearch = true }

    var seenGridVersion by rememberSaveable { mutableStateOf(gridVersion) }
    LaunchedEffect(gridVersion) {
        if (gridVersion != seenGridVersion) {
            seenGridVersion = gridVersion
            gridState.scrollToItem(0)
        }
    }

    LaunchedEffect(Unit) {
        if (gridHasFocus) {
            focusAfterLayout(restoreItemFocus, fallback = gridFocus)
        } else {
            backToKeyboard()
        }
    }

    BackHandler(enabled = gridHasFocus || keyboardOpen || query.isNotEmpty() || showingKeyword != null) {
        when {
            gridHasFocus -> {
                if (gridState.firstVisibleItemIndex > 0) {
                    scope.launch {
                        gridState.scrollToItem(0)
                        repeat(2) { withFrameNanos { } }
                        runCatching { firstItemFocus.requestFocus() }
                    }
                } else {
                    backToKeyboard()
                }
            }
            keyboardOpen -> closeKeyboard()
            query.isNotEmpty() -> setQuery("")
            else -> viewModel.selectKeyword(null)
        }
    }

    val leftAlpha = animateFloatAsState(if (gridHasFocus) 0f else 1f, tween(200), label = "keyboardAlpha")

    // Without a sidebar column (the menu hidden, or on top) the screen starts nearer the edge, as Home does, and the
    // grid takes the width that frees up.
    val edgeShift = if (LocalNewLookChrome.current?.let { it.menuOnTop || it.hideMenu } == true) FULL_WIDTH_SHIFT else 0.dp
    val screenStart = ScreenStart - edgeShift
    val gridStartBase = GridStart - edgeShift
    val gridShift = animateDpAsState(
        targetValue = if (keyboardOpen && !gridHasFocus) KeyboardGridShift else 0.dp,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "gridShift"
    )
    // Browsing the grid, it moves over beside the details panel (as on the browse page).
    val gridStart by animateDpAsState(
        targetValue = if (gridHasFocus) 300.dp - edgeShift else gridStartBase,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "gridStart"
    )
    val leftX = animateDpAsState(
        targetValue = if (gridHasFocus) screenStart - BrowseSubColumnWidth / 2 else screenStart,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "keyboardX"
    )
    val panelAlpha = animateFloatAsState(if (gridHasFocus) 1f else 0f, tween(200), label = "panelAlpha")

    val contentFocusRequester = LocalContentFocusRequester.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(NuvioTheme.colors.Background)
            .focusRequester(contentFocusRequester)
            .focusRestorer()
            .focusGroup()
            .onPreviewKeyEvent { event ->
                // Hardware keyboards and remotes with number keys type straight into the query.
                val native = event.nativeKeyEvent
                if (gridHasFocus || native.action != AndroidKeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                when {
                    native.keyCode == AndroidKeyEvent.KEYCODE_DEL -> {
                        type(KeyboardKey.Backspace)
                        true
                    }
                    native.keyCode == AndroidKeyEvent.KEYCODE_SPACE -> {
                        type(KeyboardKey.Space)
                        true
                    }
                    else -> {
                        val char = native.unicodeChar.takeIf { it > 0 }?.toChar()?.lowercaseChar()
                        if (char != null && char.isLetterOrDigit()) {
                            type(KeyboardKey.Character(char))
                            true
                        } else {
                            false
                        }
                    }
                }
            }
    ) {
        // The page takes on the colours of what's showing, as Genres does.
        AmbientPageWash(
            url = if (gridHasFocus) gridItems.getOrNull(viewModel.lastFocusedItemIndex)?.backdropUrl
            else gridItems.firstOrNull()?.backdropUrl,
            modifier = Modifier.fillMaxSize().underSidebar()
        )

        // Left: the search box, then a list like Genres: Trending, recent searches and genres, or, once something is
        // typed, keyword suggestions. The keyboard pops up over the list when the search box is picked.
        val leftRows: List<LeftRow> = buildList {
            val searching = showingResults || showingKeyword != null || trimmedQuery.isNotEmpty()
            if (searching) {
                val labels: List<Pair<String, () -> Unit>> = if (state.usesTmdb) {
                    state.keywords.map { keyword -> keyword.label to { viewModel.selectKeyword(keyword) } }
                } else {
                    searchState.suggestions.map { title ->
                        title to {
                            setQuery(title)
                            searchViewModel.onEvent(SearchEvent.SubmitSearch)
                        }
                    }
                }
                // Noble fork: what the old keyboard's settings key held: results for films, shows or both.
                if (showingResults) {
                    add(LeftRow(stringResource(R.string.search_kb_show_results_for), heading = true))
                    listOf(
                        BrowseMediaMode.ALL to R.string.browse_mode_all,
                        BrowseMediaMode.MOVIES to R.string.browse_mode_movies,
                        BrowseMediaMode.SHOWS to R.string.browse_mode_shows
                    ).forEach { (mode, label) ->
                        add(LeftRow(stringResource(label), selected = state.resultFilter == mode, onPick = { viewModel.setResultFilter(mode) }))
                    }
                }
                if (labels.isNotEmpty()) {
                    add(LeftRow(stringResource(if (state.usesTmdb) R.string.search_kb_suggested_keywords else R.string.search_kb_suggestions), heading = true))
                    labels.take(MAX_KEYWORD_ROWS).forEachIndexed { index, (label, onPick) ->
                        val keyword = state.keywords.getOrNull(index)
                        add(LeftRow(label, selected = state.usesTmdb && keyword != null && keyword.key == showingKeyword?.key, onPick = onPick))
                    }
                }
            } else {
                if (searchState.recentSearches.isNotEmpty()) {
                    add(LeftRow(stringResource(R.string.search_kb_recent), heading = true))
                    searchState.recentSearches.take(5).forEach { recent ->
                        add(LeftRow(recent, onPick = {
                            viewModel.selectKeyword(null)
                            setQuery(recent)
                            searchViewModel.onEvent(SearchEvent.SubmitSearch)
                        }))
                    }
                }
            }
        }
        val listScroll = rememberScrollState()
        // Title row, as on every page: the title, then the search box.
        Row(
            modifier = Modifier
                .padding(start = screenStart, top = com.nuvio.tv.ui.newlook.NoblePage.TitleTop)
                .height(com.nuvio.tv.ui.newlook.NoblePage.TitleHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            com.nuvio.tv.ui.newlook.NoblePageTitle(stringResource(R.string.noble_search_title))
            Spacer(Modifier.width(22.dp))
            NobleSearchBox(
                query = query,
                listening = voice.isListening,
                focusRequester = searchBoxFocus,
                canFocus = !gridHasFocus && !keyboardOpen,
                onFocused = {
                    gridHasFocus = false
                    lastKeywordIndex = -1
                },
                onOpen = { openKeyboard() },
                onRight = { enterGrid() },
                onDown = {
                    val first = leftRows.indexOfFirst { !it.heading }
                    first >= 0 && runCatching { keywordRequesters[first].requestFocus() }.isSuccess
                },
                modifier = Modifier.widthIn(max = com.nuvio.tv.ui.newlook.NoblePage.ListWidth)
            )
        }
        Column(
            modifier = Modifier
                .offset { IntOffset(leftX.value.roundToPx(), com.nuvio.tv.ui.newlook.NoblePage.ContentTop.roundToPx()) }
                .graphicsLayer { alpha = leftAlpha.value }
                .width(com.nuvio.tv.ui.newlook.NoblePage.ListWidth)
                .fillMaxHeight()
                .padding(bottom = com.nuvio.tv.ui.newlook.NoblePage.ContentTop)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = com.nuvio.tv.ui.newlook.NoblePage.Bottom)
                    .glassSurface(ListPanelShape, glints = false, shadow = false)
                    .padding(10.dp)
                    .scrollFade(listScroll)
                    .verticalScroll(listScroll),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                leftRows.take(MAX_LIST_ROWS).forEachIndexed { index, row ->
                    if (row.heading) {
                        Text(
                            text = row.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = NuvioTheme.colors.TextTertiary,
                            modifier = Modifier.padding(start = NuvioTheme.spacing.sm, top = if (index == 0) 2.dp else 10.dp, bottom = 2.dp)
                        )
                    } else {
                        BrowseListRow(
                            text = row.label,
                            selected = row.selected,
                            modifier = Modifier
                                .focusRequester(keywordRequesters[index])
                                .focusProperties { canFocus = !gridHasFocus && !keyboardOpen }
                                .onPreviewKeyEvent { event ->
                                    val native = event.nativeKeyEvent
                                    if (native.action != AndroidKeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                                    when (native.keyCode) {
                                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                                            enterGrid()
                                            true
                                        }
                                        AndroidKeyEvent.KEYCODE_DPAD_UP -> if (leftRows.subList(0, index).none { !it.heading }) {
                                            runCatching { searchBoxFocus.requestFocus() }
                                            true
                                        } else {
                                            false
                                        }
                                        else -> false
                                    }
                                },
                            onFocused = {
                                gridHasFocus = false
                                lastKeywordIndex = index
                            },
                            onClick = row.onPick
                        )
                    }
                }
            }
        }

        // The keyboard pops up under the search box, over the list, while typing.
        if (keyboardOpen) {
            Column(
                modifier = Modifier
                    .offset { IntOffset((leftX.value - 10.dp).roundToPx(), (com.nuvio.tv.ui.newlook.NoblePage.ContentTop - 4.dp).roundToPx()) }
                    .graphicsLayer { alpha = leftAlpha.value }
                    .width(KeyboardWidth + 20.dp)
                    .background(NuvioTheme.colors.Background, RoundedCornerShape(18.dp))
                    .glassSurface(RoundedCornerShape(18.dp), glints = false, shadow = true)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(KeyGap)
            ) {
                var keyIndex = 0
                keyboardRows.forEachIndexed { rowIndex, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                        var column = 0
                        row.forEach { (key, span) ->
                            val index = keyIndex++
                            val endsRow = column + span == KEY_COLUMNS
                            column += span
                            KeyboardKeyView(
                                key = key,
                                span = span,
                                focusRequester = keyRequesters[index],
                                canFocus = !gridHasFocus,
                                onFocused = {
                                    lastKeyIndex = index
                                    lastKeywordIndex = -1
                                    gridHasFocus = false
                                },
                                onRight = if (endsRow) ({ enterGrid() }) else null,
                                // Up from the top row closes the keyboard, back to the search box.
                                onUp = if (rowIndex == 0) ({ closeKeyboard(); true }) else null,
                                // Down from the bottom row closes it too, into the keyword suggestions.
                                onDown = if (rowIndex == keyboardRows.lastIndex) ({
                                    closeKeyboard(firstRow = leftRows.indexOfFirst { !it.heading })
                                    true
                                }) else null,
                                onPress = {
                                    when (key) {
                                        KeyboardKey.Voice -> voice.start()
                                        KeyboardKey.Options -> showOptions = true
                                        // Same key, same place on the other page: focus stays on it.
                                        KeyboardKey.SwitchPage -> symbolsPage = !symbolsPage
                                        // Done: the keyboard goes and focus moves onto the results.
                                        KeyboardKey.Done -> if (!enterGrid()) closeKeyboard()
                                        else -> type(key)
                                    }
                                },
                                onLongPress = if (key == KeyboardKey.Backspace) ({ setQuery("") }) else null,
                                symbolsPage = symbolsPage
                            )
                        }
                    }
                }
            }
        }

        // Details of the focused poster while browsing the grid.
        BrowseInfoPanel(
            details = viewModel.focusedDetails.details,
            modifier = Modifier
                .offset { IntOffset(screenStart.roundToPx(), 0) }
                .graphicsLayer { alpha = panelAlpha.value }
                .padding(top = com.nuvio.tv.ui.newlook.NoblePage.ContentTop, bottom = com.nuvio.tv.ui.newlook.NoblePage.Bottom)
                .fillMaxHeight()
        )

        // Right: recent searches, header and grid. Posters are as wide as fits: the usual 128 dp with the classic
        // sidebar, a little narrower in the new look, whose menu keeps its inset (the fifth column was cut off).
        val cardWidth = browseCardWidthToFit(maxWidth - (300.dp - edgeShift) - 8.dp)
        Column(
            modifier = Modifier
                .offset { IntOffset((gridStart + gridShift.value).roundToPx(), 0) }
                .padding(top = com.nuvio.tv.ui.newlook.NoblePage.ContentTop - 4.dp)
                .width(browseGridWidth(cardWidth) + 8.dp)
                .fillMaxHeight()
        ) {
            val header = when {
                showingKeyword != null -> showingKeyword.label
                showingResults -> "“$trimmedQuery”"
                state.usesTmdb -> stringResource(R.string.noble_trending)
                else -> stringResource(R.string.search_kb_popular)
            }
            BrowseHeader(
                title = null,
                subtitle = header,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
            )
            val browseFailed = !showingResults && state.browseError && state.browseItems.isEmpty()
            if (browseFailed) {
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
                        onClick = { viewModel.retryBrowse() }
                    )
                }
            } else {
                BrowsePosterGrid(
                    items = gridItems,
                    isLoading = gridLoading,
                    isLoadingMore = if (showingResults) false else state.browseLoadingMore,
                    canLoadMore = if (showingResults) false else state.browseCanLoadMore,
                    // Results are up but more catalogs are still answering (or the next page is loading).
                    loadingTail = if (showingResults) searchState.isSearching && results.isNotEmpty() else state.browseLoadingMore,
                    gridState = gridState,
                    focusRequester = gridFocus,
                    firstItemFocusRequester = firstItemFocus,
                    restoreIndex = viewModel.lastFocusedItemIndex,
                    restoreFocusRequester = restoreItemFocus,
                    onLoadMore = viewModel::loadMoreBrowse,
                    onItemClick = { item ->
                        if (showingResults) searchViewModel.onEvent(SearchEvent.RememberSearchFromTextInput)
                        onNavigateToDetail(item.id, item.apiType, item.sourceAddonBaseUrl)
                    },
                    onItemFocused = { index, item ->
                        gridHasFocus = true
                        viewModel.onItemFocused(index, item)
                    },
                    onLeftFromFirstColumn = { backToKeyboard() },
                    // Cards keyed by position everywhere: as search results stream in and re-rank, focus stays where
                    // it is (the top stays the top). Keyed by title, focus followed its title down the grid as better
                    // matches arrived above it ("dun" then "dune": focus ended rows below Dune).
                    reuseCardsAcrossSets = true,
                    cardWidth = cardWidth,
                    emptyText = when {
                        showingResults -> stringResource(R.string.search_kb_no_results, trimmedQuery)
                        else -> stringResource(R.string.browse_empty)
                    },
                    isWatched = { item ->
                        if (item.apiType == "series" || item.apiType == "tv") item.id in watchedSeriesIds else item.id in watchedMovieIds
                    },
                    modifier = Modifier
                        .fillMaxHeight()
                        .onPreviewKeyEvent { event ->
                            // Up from the first row stays in the grid (nothing sits above it now).
                            val native = event.nativeKeyEvent
                            native.action == AndroidKeyEvent.ACTION_DOWN &&
                                native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_UP &&
                                gridHasFocus &&
                                viewModel.lastFocusedItemIndex < BrowseGridColumns
                        }
                )
            }
        }
    }

    if (showOptions) {
        SearchOptionsDialog(
            filter = state.resultFilter,
            hasRecent = searchState.recentSearches.isNotEmpty(),
            onFilter = viewModel::setResultFilter,
            onClearRecent = { searchViewModel.onEvent(SearchEvent.ClearRecentSearches) },
            onDismiss = { showOptions = false }
        )
    }
}

/** Noble fork: the search box. OK opens the pop-up keyboard; it shows what's typed, or "Search". */
@Composable
internal fun NobleSearchBox(
    query: String,
    listening: Boolean,
    focusRequester: FocusRequester,
    canFocus: Boolean,
    onFocused: () -> Unit,
    onOpen: () -> Unit,
    onRight: () -> Boolean,
    onDown: () -> Boolean,
    modifier: Modifier = Modifier,
    onUp: () -> Boolean = { true }
) {
    var focused by remember { mutableStateOf(false) }
    val colors = NuvioTheme.colors
    // Noble fork (noble.19 feedback): no "Search" in the box, as the page title says it. Empty, it's a circle just big
    // enough for the icon; with something typed (or while listening) it grows to show it.
    val text = when {
        listening -> stringResource(R.string.search_kb_listening)
        else -> query
    }
    val iconOnly = text.isEmpty()
    Row(
        modifier = modifier
            .height(32.dp)
            .then(if (iconOnly) Modifier.width(32.dp) else Modifier)
            .glassKey(RoundedCornerShape(16.dp), focused)
            .focusRequester(focusRequester)
            .focusProperties { this.canFocus = canFocus }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .onPreviewKeyEvent { event ->
                val native = event.nativeKeyEvent
                val isSelect = native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
                    native.keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
                    native.keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
                when {
                    isSelect && native.action == AndroidKeyEvent.ACTION_UP -> {
                        onOpen()
                        true
                    }
                    isSelect -> true
                    native.action != AndroidKeyEvent.ACTION_DOWN -> false
                    native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        onRight()
                        true
                    }
                    native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_DOWN -> onDown()
                    native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_UP -> onUp()
                    else -> false
                }
            }
            .focusable()
            .then(if (iconOnly) Modifier else Modifier.padding(horizontal = 14.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (iconOnly) Arrangement.Center else Arrangement.Start
    ) {
        Icon(
            imageVector = if (listening) Icons.Default.Mic else Icons.Default.Search,
            contentDescription = null,
            // Noble fork: bright at rest too (it read as greyed out).
            tint = if (focused || listening) Color.White else colors.TextPrimary,
            modifier = Modifier.size(16.dp)
        )
        if (!iconOnly) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                color = when {
                    focused -> Color.White
                    else -> colors.TextPrimary
                },
                maxLines = 1,
                overflow = TextOverflow.StartEllipsis
            )
        }
    }
}

@Composable
private fun KeyboardKeyView(
    key: KeyboardKey,
    span: Int,
    focusRequester: FocusRequester,
    canFocus: Boolean,
    onFocused: () -> Unit,
    onRight: (() -> Boolean)?,
    onUp: (() -> Boolean)?,
    onDown: (() -> Boolean)? = null,
    onPress: () -> Unit,
    onLongPress: (() -> Unit)?,
    symbolsPage: Boolean = false
) {
    var focused by remember { mutableStateOf(false) }
    var longPressFired by remember { mutableStateOf(false) }
    val colors = NuvioTheme.colors
    val unitWidth = (KeyboardWidth - KeyGap * (KEY_COLUMNS - 1)) / KEY_COLUMNS
    val width: Dp = unitWidth * span + KeyGap * (span - 1)
    val content = if (focused) Color.White else colors.TextPrimary
    Box(
        modifier = Modifier
            .size(width, KeyHeight)
            .glassKey(RoundedCornerShape(NuvioTheme.radii.sm), focused)
            .focusRequester(focusRequester)
            .focusProperties { this.canFocus = canFocus }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .onPreviewKeyEvent { event ->
                val native = event.nativeKeyEvent
                val isSelect = native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
                    native.keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
                    native.keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
                when {
                    isSelect && native.action == AndroidKeyEvent.ACTION_DOWN -> {
                        // Holding OK repeats the key down; keys with a long-press action fire it once.
                        if (native.repeatCount > 0 && onLongPress != null && !longPressFired) {
                            longPressFired = true
                            onLongPress()
                        }
                        true
                    }
                    isSelect && native.action == AndroidKeyEvent.ACTION_UP -> {
                        if (!longPressFired) onPress()
                        longPressFired = false
                        true
                    }
                    native.action == AndroidKeyEvent.ACTION_DOWN && native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_RIGHT ->
                        onRight?.invoke() ?: false
                    native.action == AndroidKeyEvent.ACTION_DOWN && native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_UP ->
                        onUp?.invoke() ?: false
                    native.action == AndroidKeyEvent.ACTION_DOWN && native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_DOWN ->
                        onDown?.invoke() ?: false
                    else -> false
                }
            }
            .focusable(),
        contentAlignment = Alignment.Center
    ) {
        when (key) {
            is KeyboardKey.Character -> Text(
                text = key.char.toString(),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = content
            )
            // Noble fork: the usual space-bar mark, not a word.
            KeyboardKey.Space -> KeyIcon(Icons.Default.SpaceBar, R.string.search_kb_space, content)
            KeyboardKey.Clear -> Text(
                text = stringResource(R.string.noble_search_clear),
                style = MaterialTheme.typography.labelLarge,
                color = content
            )
            KeyboardKey.Voice -> KeyIcon(Icons.Default.Mic, R.string.search_kb_voice, content)
            KeyboardKey.Backspace -> KeyIcon(Icons.AutoMirrored.Filled.Backspace, R.string.search_kb_delete, content)
            KeyboardKey.Options -> KeyIcon(Icons.Default.Settings, R.string.search_kb_options, content)
            KeyboardKey.SwitchPage -> Text(
                text = if (symbolsPage) "ABC" else "?123",
                // One key wide: small enough to sit on one line.
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                color = content,
                maxLines = 1,
                softWrap = false
            )
            KeyboardKey.Done -> Text(
                text = stringResource(R.string.noble_search_done),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = content
            )
        }
    }
}

@Composable
private fun KeyIcon(icon: ImageVector, descriptionRes: Int, tint: Color) {
    Icon(
        imageVector = icon,
        contentDescription = stringResource(descriptionRes),
        tint = tint,
        modifier = Modifier.size(15.dp)
    )
}

@Composable
private fun SearchOptionsDialog(
    filter: BrowseMediaMode,
    hasRecent: Boolean,
    onFilter: (BrowseMediaMode) -> Unit,
    onClearRecent: () -> Unit,
    onDismiss: () -> Unit
) {
    NuvioDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.search_kb_options),
        width = 420.dp
    ) {
        Text(
            text = stringResource(R.string.search_kb_show_results_for),
            style = MaterialTheme.typography.titleSmall,
            color = NuvioTheme.colors.TextSecondary
        )
        val firstFocus = remember { FocusRequester() }
        Row(horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)) {
            listOf(
                BrowseMediaMode.ALL to R.string.browse_mode_all,
                BrowseMediaMode.MOVIES to R.string.browse_mode_movies,
                BrowseMediaMode.SHOWS to R.string.browse_mode_shows
            ).forEachIndexed { index, (mode, label) ->
                BrowsePill(
                    text = stringResource(label),
                    selected = filter == mode,
                    modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                    onClick = { onFilter(mode) }
                )
            }
        }
        if (hasRecent) {
            BrowsePill(
                text = stringResource(R.string.search_kb_clear_recent),
                selected = false,
                onClick = {
                    onClearRecent()
                    onDismiss()
                }
            )
        }
        LaunchedEffect(Unit) {
            repeat(2) { withFrameNanos { } }
            runCatching { firstFocus.requestFocus() }
        }
    }
}

/**
 * The keyboard's keys are clear liquid glass whatever colour theme is picked: a faint body with a lit top rim, and on
 * focus a brighter body and rim. No blur, so it costs the same on every TV.
 */
internal fun Modifier.glassKey(shape: Shape, focused: Boolean): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val body = if (focused) {
        Brush.verticalGradient(0f to Color.White.copy(alpha = 0.34f), 1f to Color.White.copy(alpha = 0.22f))
    } else {
        Brush.verticalGradient(0f to Color.White.copy(alpha = 0.09f), 1f to Color.White.copy(alpha = 0.05f))
    }
    val rim = Brush.verticalGradient(
        0f to Color.White.copy(alpha = if (focused) 0.85f else 0.22f),
        0.5f to Color.White.copy(alpha = if (focused) 0.30f else 0.05f),
        1f to Color.White.copy(alpha = if (focused) 0.55f else 0.12f)
    )
    val stroke = Stroke(width = 1.dp.toPx())
    onDrawBehind {
        drawOutline(outline, body)
        drawOutline(outline, rim, style = stroke)
    }
}
