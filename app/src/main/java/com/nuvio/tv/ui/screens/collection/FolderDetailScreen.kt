package com.nuvio.tv.ui.screens.collection

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.collectAsState
import com.nuvio.tv.ui.newlook.CustomiseHintBar
import com.nuvio.tv.ui.newlook.CustomiseMenu
import com.nuvio.tv.ui.newlook.customiseMark
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.nuvio.tv.R
import com.nuvio.tv.core.player.BetaFeatures
import com.nuvio.tv.domain.model.CollectionFolder
import com.nuvio.tv.domain.model.FolderViewMode
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.components.LoadingIndicator
import com.nuvio.tv.ui.newlook.Glide
import com.nuvio.tv.ui.newlook.glassSurface
import com.nuvio.tv.ui.newlook.home.AmbientPageWash
import com.nuvio.tv.ui.newlook.home.Artwork
import com.nuvio.tv.ui.newlook.home.DetailsLine
import com.nuvio.tv.ui.newlook.home.HeroSlide
import com.nuvio.tv.ui.newlook.home.HeroWindow
import com.nuvio.tv.ui.newlook.home.LocalNewLookCardRadius
import com.nuvio.tv.ui.newlook.home.NewLookCard
import com.nuvio.tv.ui.newlook.home.NewLookDimens
import com.nuvio.tv.ui.newlook.home.PinToStart
import com.nuvio.tv.ui.newlook.home.PosterCard
import com.nuvio.tv.ui.newlook.home.SkeletonCard
import com.nuvio.tv.ui.newlook.home.WatchedMark
import com.nuvio.tv.ui.screens.browse.BrowseInfoPanel
import com.nuvio.tv.ui.screens.browse.BrowsePill
import com.nuvio.tv.ui.screens.home.HeroBackdropState
import com.nuvio.tv.ui.screens.home.key
import com.nuvio.tv.ui.screens.home.withoutEmoji
import androidx.compose.material.icons.filled.SportsSoccer
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.util.contentTextDirection
import com.nuvio.tv.ui.util.localizedContentType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The folder's sides: rows start here, as Home's do beside its sidebar, and the hero lines up with them. */
private val FolderStart = 48.dp
private val FolderEnd = 40.dp
private val FolderTop = 22.dp
private val FolderHeroHeight = 290.dp
/** Rows: where a focused row's title rests, so its cards and details are on screen with what's above peeking. */
private val FocusedRowTop = 214.dp
private const val HERO_SLIDES = 6
private const val HERO_ADVANCE_MS = 9_000L
/** Load the next page once focus is this close to a row's end. */
private const val LOAD_MORE_AHEAD = 6

/**
 * A collection folder in the new look, laid out as the collection's view mode says: rows (a small Home: a hero of
 * the folder's titles, then a row per source with Home's cards, which open out on focus) or tabs (a tab per source
 * over a grid of its posters, with the focused title's details beside it). The page takes on the colours of
 * whatever has focus.
 */
@Composable
fun FolderDetailScreen(
    viewModel: FolderDetailViewModel = hiltViewModel(),
    onNavigateToDetail: (String, String, String) -> Unit,
    onWatchNow: (String, String, String) -> Unit = onNavigateToDetail,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val folder = uiState.folder

    if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
        return
    }
    if (folder == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.folder_detail_not_found), color = NuvioTheme.colors.TextSecondary)
        }
        return
    }

    val isItemWatched: (MetaPreview) -> Boolean = remember(uiState.movieWatchedStatus) {
        { item -> uiState.movieWatchedStatus[com.nuvio.tv.ui.screens.home.homeItemStatusKey(item.id, item.apiType)] == true }
    }
    val dims = remember(uiState.posterCardCornerRadiusDp) {
        NewLookDimens.of(cornerRadiusDp = uiState.posterCardCornerRadiusDp)
    }
    val open: (MetaPreview, String) -> Unit = { item, addon ->
        HeroBackdropState.update(item.backdropUrl)
        onNavigateToDetail(item.id, item.apiType, addon)
    }

    var washUrl by remember { mutableStateOf<String?>(null) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NuvioTheme.colors.Background)
    ) {
        AmbientPageWash(url = washUrl, modifier = Modifier.fillMaxSize())
        CompositionLocalProvider(LocalNewLookCardRadius provides dims.cardRadius) {
            if (uiState.viewMode == FolderViewMode.TABBED_GRID) {
                FolderTabs(
                    uiState = uiState,
                    folder = folder,
                    viewModel = viewModel,
                    dims = dims,
                    isItemWatched = isItemWatched,
                    onWash = { washUrl = it },
                    onOpen = open
                )
            } else {
                FolderRows(
                    uiState = uiState,
                    folder = folder,
                    viewModel = viewModel,
                    dims = dims,
                    isItemWatched = isItemWatched,
                    onWash = { washUrl = it },
                    onOpen = open,
                    onWatchNow = { item, addon ->
                        HeroBackdropState.update(item.backdropUrl)
                        onWatchNow(item.id, item.apiType, addon)
                    }
                )
            }
        }
    }

    val posterOptionsState by viewModel.posterOptions.state.collectAsStateWithLifecycle()
    com.nuvio.tv.ui.components.posteroptions.PosterOptionsHost(
        state = posterOptionsState,
        controller = viewModel.posterOptions,
        onNavigateToDetail = { id, type, addonBaseUrl -> onNavigateToDetail(id, type, addonBaseUrl) }
    )
}

// ---------------------------------------------------------------------------------------------
// Rows
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderRows(
    uiState: FolderDetailUiState,
    folder: CollectionFolder,
    viewModel: FolderDetailViewModel,
    dims: NewLookDimens,
    isItemWatched: (MetaPreview) -> Boolean,
    onWash: (String?) -> Unit,
    onOpen: (MetaPreview, String) -> Unit,
    onWatchNow: (MetaPreview, String) -> Unit
) {
    val context = LocalContext.current
    val focusState by viewModel.rowsFocus.collectAsStateWithLifecycle()
    val openDelayMs = remember { BetaFeatures.settings(context).posterOpenDelayMs.toLong() }
    val scope = rememberCoroutineScope()

    // One row per source; a source that came back empty is left out.
    val sourceRows = uiState.tabs.filter { tab ->
        !tab.isAllTab && (tab.isLoading || tab.error != null || tab.catalogRow?.items?.isNotEmpty() == true)
    }
    // Noble fork (Customise everywhere): hold OK on any poster for Hide / Move, of it or of its row; saved per profile.
    var customising by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var held by remember { mutableStateOf<Triple<FolderTab, MetaPreview, String>?>(null) }
    val customiseChanges by com.nuvio.tv.core.noble.Customise.changes.collectAsState()
    val rowsScope = "folder:${folder.id}:rows"
    fun customiseKey(tab: FolderTab) = tab.catalogRow?.key() ?: tab.label
    fun itemsScope(tab: FolderTab) = "folder:${folder.id}:row:${customiseKey(tab)}"
    val rows = remember(sourceRows, customiseChanges, customising) {
        com.nuvio.tv.core.noble.Customise.apply(rowsScope, sourceRows, keepHidden = customising) { customiseKey(it) }
            .map { tab ->
                val row = tab.catalogRow ?: return@map tab
                val items = com.nuvio.tv.core.noble.Customise.apply(itemsScope(tab), row.items, keepHidden = customising) { it.id }
                if (items === row.items) tab else tab.copy(catalogRow = row.copy(items = items))
            }
    }
    val swallowOkUp = remember { booleanArrayOf(false) }
    BackHandler(enabled = customising) {
        if (moving != null) moving = null else customising = false
    }

    // The hero: the first few titles with art, taken in turn from each source so every source has a say.
    val heroItems = remember(rows.map { it.catalogRow?.items?.size }) {
        val lists = rows.mapNotNull { row -> row.catalogRow?.items?.filter { !it.background.isNullOrBlank() } }
        buildList<MetaPreview> {
            var i = 0
            while (size < HERO_SLIDES && lists.any { i < it.size }) {
                for (list in lists) {
                    val item = list.getOrNull(i) ?: continue
                    if (size < HERO_SLIDES && none { it.id == item.id }) add(item)
                }
                i++
            }
        }
    }
    val slides = remember(heroItems) { heroItems.map { it.toHeroSlide(context) } }
    var slide by remember { mutableIntStateOf(0) }
    if (slide >= slides.size) slide = 0
    var heroButton by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(slides.size, heroButton) {
        // Turns by itself, but holds still while one of its pills has focus.
        if (slides.size < 2 || heroButton != null) return@LaunchedEffect
        while (true) {
            delay(HERO_ADVANCE_MS)
            slide = (slide + 1) % slides.size
        }
    }

    var focusedItem by remember { mutableStateOf<MetaPreview?>(null) }
    val washUrl = focusedItem?.backdropUrl ?: slides.getOrNull(slide)?.backdrop
    LaunchedEffect(washUrl) { onWash(washUrl) }

    val watchFocus = remember { FocusRequester() }
    val moreFocus = remember { FocusRequester() }
    val itemRequesters = remember { HashMap<String, FocusRequester>() }
    fun requester(rowKey: String, index: Int) = itemRequesters.getOrPut("$rowKey#$index") { FocusRequester() }
    val columnState = rememberLazyListState(
        initialFirstVisibleItemIndex = focusState.pageIndex,
        initialFirstVisibleItemScrollOffset = focusState.pageOffset
    )
    val rowStates = remember { HashMap<String, LazyListState>() }
    val itemsBeforeRows = 1 + if (slides.isNotEmpty()) 1 else 0
    val rowTopPx = with(LocalDensity.current) { FocusedRowTop.roundToPx() }

    /** The page scrolls only where the folder says, as Home's does: the top for the hero, a set place for a row. */
    fun pinRow(rowIndex: Int) {
        val lazyIndex = itemsBeforeRows + rowIndex
        scope.launch {
            val info = columnState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == lazyIndex }
            if (info != null) {
                val distance = (info.offset - rowTopPx).toFloat()
                if (kotlin.math.abs(distance) > 1f) columnState.animateScrollBy(distance, Glide.scroll)
            } else {
                columnState.scrollToItem(lazyIndex, -rowTopPx)
            }
        }
    }
    fun showTop() {
        scope.launch {
            if (columnState.firstVisibleItemIndex > 0 || columnState.firstVisibleItemScrollOffset > 0) {
                columnState.animateScrollToItem(0)
            }
        }
    }

    // Opening: the hero's Watch Now (or the first card when nothing has art). Back from a title: the card it was on.
    val firstRowKey = rows.firstOrNull()?.catalogRow?.key()
    LaunchedEffect(Unit) {
        val saved = focusState.rowKey
        repeat(40) {
            withFrameNanos { }
            val target = when {
                saved != null -> itemRequesters["$saved#${focusState.itemIndex}"]
                slides.isNotEmpty() -> watchFocus
                firstRowKey != null -> itemRequesters["$firstRowKey#0"]
                else -> null
            }
            if (target != null && runCatching { target.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
        }
        // The saved card is gone (the source changed): start from the top instead.
        runCatching {
            if (slides.isNotEmpty()) watchFocus.requestFocus() else firstRowKey?.let { itemRequesters["$it#0"]?.requestFocus() }
        }
    }

    CompositionLocalProvider(LocalBringIntoViewSpec provides NoBringIntoView) {
        LazyColumn(
            state = columnState,
            modifier = Modifier.fillMaxSize().focusRestorer()
                // Noble fork (Customise): moving a poster (Left/Right) or a row (Up/Down); OK or Back drops it.
                .onPreviewKeyEvent { event ->
                    val isOk = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter
                    if (swallowOkUp[0] && isOk && event.type == KeyEventType.KeyUp) {
                        swallowOkUp[0] = false
                        return@onPreviewKeyEvent true
                    }
                    val m = moving ?: return@onPreviewKeyEvent false
                    if (isOk || event.key == Key.Back || event.key == Key.Escape) {
                        if (event.type == KeyEventType.KeyDown) {
                            moving = null
                            if (isOk) swallowOkUp[0] = true
                        }
                        return@onPreviewKeyEvent true
                    }
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent true
                    val tab = rows.firstOrNull { customiseKey(it) == m.first } ?: return@onPreviewKeyEvent true
                    val itemId = m.second
                    if (itemId == null) {
                        val delta = when (event.key) {
                            Key.DirectionUp -> -1
                            Key.DirectionDown -> 1
                            else -> return@onPreviewKeyEvent true
                        }
                        com.nuvio.tv.core.noble.Customise.move(rowsScope, rows.map { customiseKey(it) }, m.first, delta)
                    } else {
                        val delta = when (event.key) {
                            Key.DirectionLeft -> -1
                            Key.DirectionRight -> 1
                            else -> return@onPreviewKeyEvent true
                        }
                        val keys = tab.catalogRow?.items.orEmpty().map { it.id }
                        val to = keys.indexOf(itemId) + delta
                        if (com.nuvio.tv.core.noble.Customise.move(itemsScope(tab), keys, itemId, delta)) {
                            val rowIndex = rows.indexOf(tab)
                            val rowKey = tab.catalogRow?.key() ?: "row_${rowIndex}_${tab.label}"
                            scope.launch {
                                withFrameNanos { }
                                withFrameNanos { }
                                runCatching { requester(rowKey, to).requestFocus() }
                            }
                        }
                    }
                    true
                },
            contentPadding = PaddingValues(top = FolderTop, bottom = 320.dp)
        ) {
            item(key = "header", contentType = "header") {
                FolderTitle(
                    folder = folder,
                    collectionTitle = uiState.collectionTitle,
                    modifier = Modifier.padding(start = FolderStart, end = FolderEnd, bottom = 14.dp)
                )
            }
            if (slides.isNotEmpty()) {
                item(key = "hero", contentType = "hero") {
                    val heroItem = heroItems.getOrNull(slide)
                    HeroWindow(
                        slides = slides,
                        index = slide,
                        focusedButton = heroButton,
                        watchFocus = watchFocus,
                        moreFocus = moreFocus,
                        trailerUrl = null,
                        trailerAudioUrl = null,
                        muted = true,
                        onTrailerEnded = {},
                        onButtonFocused = {
                            heroButton = it
                            focusedItem = null
                            showTop()
                        },
                        onWatchNow = { heroItem?.let { onWatchNow(it, addonFor(rows, it)) } },
                        onMoreInfo = { heroItem?.let { onOpen(it, addonFor(rows, it)) } },
                        modifier = Modifier
                            .padding(start = FolderStart, end = FolderEnd, bottom = 26.dp)
                            .fillMaxWidth()
                            .height(FolderHeroHeight)
                            // Focus leaving the pills: the hero turns again.
                            .onFocusChanged { if (!it.hasFocus) heroButton = null }
                            // Right from More Info turns the carousel, as on Home. Noble fork: Left from Watch Now no
                            // longer turns it back (that trapped focus on the hero, as it did on Home).
                            .onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown || slides.size < 2) return@onPreviewKeyEvent false
                                when {
                                    event.key == Key.DirectionRight && heroButton == 1 -> {
                                        slide = (slide + 1) % slides.size
                                        true
                                    }
                                    else -> false
                                }
                            }
                    )
                }
            }
            rows.forEachIndexed { rowIndex, tab ->
                val catalogRow = tab.catalogRow
                val rowKey = catalogRow?.key() ?: "row_${rowIndex}_${tab.label}"
                item(key = "row_$rowKey", contentType = "row") {
                    val listState = rowStates.getOrPut(rowKey) {
                        // Back from a title: the row it came from starts on its card, so the card can take focus.
                        val start = if (focusState.rowKey == rowKey) focusState.itemIndex else focusState.rowStarts[rowKey] ?: 0
                        LazyListState(firstVisibleItemIndex = start)
                    }
                    // Noble fork: Up/Down go to the card at the start of the next row (where the row keeps its focused
                    // card). Left to the focus search, the wide opened card made Down land on the second card.
                    Box(modifier = Modifier.onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val step = when (event.key) {
                            Key.DirectionDown -> 1
                            Key.DirectionUp -> -1
                            else -> return@onPreviewKeyEvent false
                        }
                        val targetIndex = rowIndex + step
                        if (targetIndex < 0) {
                            return@onPreviewKeyEvent slides.isNotEmpty() &&
                                runCatching { watchFocus.requestFocus() }.getOrDefault(false)
                        }
                        val target = rows.getOrNull(targetIndex) ?: return@onPreviewKeyEvent false
                        val targetKey = target.catalogRow?.key() ?: "row_${targetIndex}_${target.label}"
                        val start = rowStates[targetKey]?.firstVisibleItemIndex ?: 0
                        val requester = itemRequesters["$targetKey#$start"] ?: itemRequesters["$targetKey#0"]
                            ?: return@onPreviewKeyEvent false
                        runCatching { requester.requestFocus() }.getOrDefault(false)
                    }) {
                    FolderRow(
                        title = rowTitle(tab, uiState.catalogTypeSuffixEnabled, context) +
                            if (customising && com.nuvio.tv.core.noble.Customise.isHidden(rowsScope, customiseKey(tab))) "  ·  Hidden" else "",
                        tab = tab,
                        rowHidden = customising && com.nuvio.tv.core.noble.Customise.isHidden(rowsScope, customiseKey(tab)),
                        isHiddenItem = { id -> customising && com.nuvio.tv.core.noble.Customise.isHidden(itemsScope(tab), id) },
                        movingId = moving?.takeIf { it.first == customiseKey(tab) }?.let { it.second ?: MOVING_ROW },
                        rowKey = rowKey,
                        dims = dims,
                        openDelayMs = openDelayMs,
                        listState = listState,
                        requester = ::requester,
                        isItemWatched = isItemWatched,
                        onFocused = { index, item ->
                            focusedItem = item
                            pinRow(rowIndex)
                            viewModel.onItemFocused(item)
                            viewModel.saveRowsFocus(
                                FolderRowsFocus(
                                    rowKey = rowKey,
                                    itemIndex = index,
                                    pageIndex = itemsBeforeRows + rowIndex,
                                    pageOffset = -rowTopPx,
                                    rowStarts = rowStates.mapValues { it.value.firstVisibleItemIndex }
                                )
                            )
                            val row = tab.catalogRow
                            if (row != null && row.hasMore && !row.isLoading && index >= row.items.size - LOAD_MORE_AHEAD) {
                                viewModel.loadMoreForCatalog(row.catalogId, row.addonId, row.apiType)
                            }
                        },
                        onClick = { item -> onOpen(item, catalogRow?.addonBaseUrl.orEmpty()) },
                        onLongClick = { item -> held = Triple(tab, item, catalogRow?.addonBaseUrl.orEmpty()) }
                    )
                    }
                }
            }
        }
    }
    if (customising) {
        Box(Modifier.fillMaxSize().padding(top = 22.dp, end = 32.dp), contentAlignment = Alignment.TopEnd) {
            CustomiseHintBar(moving = moving != null, vertical = moving?.second == null)
        }
    }
    held?.let { (tab, item, addonBase) ->
        val itemsKey = itemsScope(tab)
        val rowKey = customiseKey(tab)
        CustomiseMenu(
            title = item.name,
            image = item.poster,
            hidden = com.nuvio.tv.core.noble.Customise.isHidden(itemsKey, item.id),
            onHide = {
                held = null
                com.nuvio.tv.core.noble.Customise.setHidden(itemsKey, item.id, true)
                customising = true
            },
            onShow = {
                held = null
                com.nuvio.tv.core.noble.Customise.setHidden(itemsKey, item.id, false)
            },
            onMove = {
                held = null
                customising = true
                moving = rowKey to item.id
            },
            onDismiss = { held = null },
            rowLabel = rowTitle(tab, uiState.catalogTypeSuffixEnabled, context),
            rowHidden = com.nuvio.tv.core.noble.Customise.isHidden(rowsScope, rowKey),
            onHideRow = {
                held = null
                com.nuvio.tv.core.noble.Customise.setHidden(rowsScope, rowKey, true)
                customising = true
            },
            onShowRow = {
                held = null
                com.nuvio.tv.core.noble.Customise.setHidden(rowsScope, rowKey, false)
            },
            onMoveRow = {
                held = null
                customising = true
                moving = rowKey to null
            },
            customising = customising,
            anyHidden = remember(customiseChanges) {
                com.nuvio.tv.core.noble.Customise.hiddenCount(rowsScope) > 0 ||
                    sourceRows.any { com.nuvio.tv.core.noble.Customise.hiddenCount(itemsScope(it)) > 0 }
            },
            onShowHidden = {
                held = null
                customising = true
            },
            more = {
                held = null
                viewModel.posterOptions.show(item, addonBase)
            }
        )
    }
}

/** Noble fork (Customise): the whole row is being moved. */
private const val MOVING_ROW = "\u0000row"

/** The page only scrolls where the folder says; focus moving never drags it. */
@OptIn(ExperimentalFoundationApi::class)
private val NoBringIntoView = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}

/**
 * One source as a Home row: its name, then posters that open out after the expand delay while focused, with the
 * focused title's details under the row. The focused card is kept at the row's start, as on Home.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderRow(
    title: String,
    tab: FolderTab,
    rowKey: String,
    dims: NewLookDimens,
    openDelayMs: Long,
    listState: LazyListState,
    requester: (String, Int) -> FocusRequester,
    isItemWatched: (MetaPreview) -> Boolean,
    onFocused: (Int, MetaPreview) -> Unit,
    onClick: (MetaPreview) -> Unit,
    onLongClick: (MetaPreview) -> Unit,
    rowHidden: Boolean = false,
    isHiddenItem: (String) -> Boolean = { false },
    movingId: String? = null
) {
    var focusedIndex by remember { mutableStateOf<Int?>(null) }
    var openIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(focusedIndex) {
        openIndex = null
        val index = focusedIndex ?: return@LaunchedEffect
        if (openDelayMs < 0) return@LaunchedEffect
        if (openDelayMs > 0) delay(openDelayMs)
        openIndex = index
    }
    val titles = tab.catalogRow?.items.orEmpty()
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = dims.rowSpace)) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = FolderStart, end = FolderEnd, bottom = 10.dp)
        )
        val startPx = with(LocalDensity.current) { FolderStart.toPx() }
        val stepPx = with(LocalDensity.current) { (dims.posterWidth + dims.gap).toPx() }
        CompositionLocalProvider(LocalBringIntoViewSpec provides remember(startPx, stepPx) { PinToStart(startPx, stepPx) }) {
            LazyRow(
                state = listState,
                modifier = Modifier.fillMaxWidth().height(dims.posterHeight).focusRestorer(),
                contentPadding = PaddingValues(start = FolderStart, end = FolderEnd),
                horizontalArrangement = Arrangement.spacedBy(dims.gap)
            ) {
                when {
                    tab.isLoading && titles.isEmpty() -> items(6) { index ->
                        SkeletonCard(
                            width = dims.posterWidth,
                            height = dims.posterHeight,
                            onFocusChanged = {},
                            modifier = if (index == 0) Modifier.focusRequester(requester(rowKey, 0)) else Modifier
                        )
                    }
                    tab.error != null && titles.isEmpty() -> item {
                        Box(modifier = Modifier.height(dims.posterHeight), contentAlignment = Alignment.CenterStart) {
                            Text(text = tab.error, color = NuvioTheme.colors.TextSecondary, fontSize = 14.sp)
                        }
                    }
                    else -> itemsIndexed(titles, key = { index, item -> "${item.id}_$index" }) { index, item ->
                        PosterCard(
                            poster = item.poster,
                            posterFallback = item.rawPosterUrl,
                            backdrop = item.background ?: item.landscapePoster,
                            logo = item.logo,
                            title = item.name,
                            watched = isItemWatched(item),
                            open = openIndex == index && focusedIndex == index,
                            dims = dims,
                            onClick = { onClick(item) },
                            onLongClick = { onLongClick(item) },
                            onFocusChanged = { focused ->
                                if (focused) {
                                    focusedIndex = index
                                    onFocused(index, item)
                                } else if (focusedIndex == index) {
                                    focusedIndex = null
                                }
                            },
                            modifier = Modifier
                                .focusRequester(requester(rowKey, index))
                                .customiseMark(
                                    hidden = rowHidden || isHiddenItem(item.id),
                                    moving = movingId == item.id || movingId == MOVING_ROW,
                                    radius = dims.cardRadius
                                )
                        )
                    }
                }
            }
        }
        // The focused title's details, under its row; the space is kept so rows don't jump.
        Box(modifier = Modifier.height(dims.posterMeta).padding(start = FolderStart, top = 8.dp)) {
            val item = focusedIndex?.let { titles.getOrNull(it) }
            if (item != null) {
                val context = LocalContext.current
                DetailsLine(
                    type = localizedContentType(context, item.apiType),
                    genres = item.genres,
                    year = item.releaseInfo,
                    runtime = item.runtime,
                    rating = item.imdbRating?.takeIf { it > 0f }?.let { String.format(java.util.Locale.US, "%.1f", it) },
                    ratingIsImdb = true
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Tabs
// ---------------------------------------------------------------------------------------------

/**
 * Tabbed: the folder's name over the focused title's details on the left; on the right a tab per source (and All,
 * when the collection has it) in a glass capsule, over a grid of that source's posters in Home's cards.
 */
@Composable
private fun FolderTabs(
    uiState: FolderDetailUiState,
    folder: CollectionFolder,
    viewModel: FolderDetailViewModel,
    dims: NewLookDimens,
    isItemWatched: (MetaPreview) -> Boolean,
    onWash: (String?) -> Unit,
    onOpen: (MetaPreview, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tabs = uiState.tabs
    val selected = uiState.selectedTabIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    val tab = tabs.getOrNull(selected)
    val allTitles = tab?.catalogRow?.items.orEmpty()
    // Noble fork (noble.22 test): a list of matches gets a competition picker on top (All, Premier League, La Liga...),
    // like Discover's tabs, made from the competitions in the list.
    val matchBase = tab?.catalogRow?.addonBaseUrl.orEmpty()
    val competitions = remember(allTitles) {
        allTitles.mapNotNull { LiveMatch.of(it, matchBase)?.competition?.takeIf { c -> c.isNotBlank() } }.distinct()
    }
    var competition by remember(selected) { mutableStateOf<String?>(null) }
    val pickedTitles = remember(allTitles, competition) {
        if (competition == null) allTitles
        else allTitles.filter { LiveMatch.of(it, matchBase)?.competition == competition }
    }
    // Noble fork (Customise everywhere): hold OK on any poster or channel to hide or move it; saved per profile for
    // this grid. While customising, hidden ones stay, frosted, so they can be shown again.
    var customising by remember(selected) { mutableStateOf(false) }
    var movingId by remember(selected) { mutableStateOf<String?>(null) }
    var heldItem by remember { mutableStateOf<MetaPreview?>(null) }
    val customiseChanges by com.nuvio.tv.core.noble.Customise.changes.collectAsState()
    val gridScope = "folder:${folder.id}:${tab?.catalogRow?.key() ?: tab?.label.orEmpty()}"
    val titles = remember(pickedTitles, customiseChanges, customising, gridScope) {
        com.nuvio.tv.core.noble.Customise.apply(gridScope, pickedTitles, keepHidden = customising) { it.id }
    }
    val swallowOkUp = remember { booleanArrayOf(false) }
    val showCompetitions = tabs.size <= 1 && competitions.size > 1
    val competitionRequesters = remember(competitions) { List(competitions.size + 1) { FocusRequester() } }

    val tabRequesters = remember(tabs.size) { List(tabs.size) { FocusRequester() } }
    // Noble fork (Customise everywhere): the tabs (Sky Sports, TNT, 4K...) can be hidden and moved too; saved per profile.
    var movingTab by remember { mutableStateOf<String?>(null) }
    var heldTab by remember { mutableStateOf<Int?>(null) }
    val tabOkHeld = remember { booleanArrayOf(false) }
    val tabsScope = "folder:${folder.id}:tabs"
    fun tabCustomiseKey(t: FolderTab) = if (t.isAllTab) "\u0000all" else t.catalogRow?.key() ?: t.label
    val tabsChanges by com.nuvio.tv.core.noble.Customise.changes.collectAsState()
    val tabsCustomising = movingTab != null || heldTab != null
    val shownTabs = remember(tabs, tabsChanges, tabsCustomising) {
        com.nuvio.tv.core.noble.Customise.apply(tabsScope, tabs.indices.toList(), keepHidden = tabsCustomising) { tabCustomiseKey(tabs[it]) }
    }
    val itemRequesters = remember(selected) { HashMap<Int, FocusRequester>() }
    fun requester(index: Int) = itemRequesters.getOrPut(index) { FocusRequester() }
    val restoreIndex = viewModel.tabFocusIndex[selected] ?: 0
    val gridState = rememberLazyGridState(initialFirstVisibleItemIndex = restoreIndex)
    var gridHasFocus by remember { mutableStateOf(false) }
    var focusedArt by remember { mutableStateOf<String?>(null) }
    // Noble fork: IPTV matches show their own panel (kick-off, stadium, live score) and OK sets a reminder.
    var focusedMatch by remember { mutableStateOf<LiveMatch?>(null) }
    var reminderVersion by remember { mutableIntStateOf(0) }
    val reminderKeys = remember(reminderVersion) {
        com.nuvio.tv.core.live.LiveGuide.reminders().map { it.channel.id to it.start }.toHashSet()
    }
    var focusedMatchId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(focusedArt, titles.firstOrNull()?.id) { onWash(focusedArt ?: titles.firstOrNull()?.backdropUrl) }

    // Another tab: its grid starts where it was left (the top for one not visited yet).
    var shownTab by remember { mutableIntStateOf(selected) }
    LaunchedEffect(selected) {
        if (shownTab != selected) {
            shownTab = selected
            gridState.scrollToItem(viewModel.tabFocusIndex[selected] ?: 0)
        }
    }

    // Opening, or back from a title: the poster last focused in this tab (the tab itself while it loads).
    LaunchedEffect(Unit) {
        repeat(40) {
            withFrameNanos { }
            val target = itemRequesters[restoreIndex] ?: tabRequesters.getOrNull(selected)
            if (target != null && runCatching { target.requestFocus() }.getOrDefault(false)) return@LaunchedEffect
        }
    }

    // Noble fork: a folder with one source (Today's Games, Manchester United) has no tab row to hold focus while its list
    // loads, so focus was lost and the panel stayed empty until you left and came back. Once the list is in, the poster
    // last focused (the first one) takes focus.
    LaunchedEffect(selected, titles.isNotEmpty()) {
        if (titles.isEmpty() || tabs.size > 1 || gridHasFocus) return@LaunchedEffect
        repeat(20) {
            withFrameNanos { }
            if (gridHasFocus) return@LaunchedEffect
            if (runCatching { requester(restoreIndex.coerceIn(0, titles.size - 1)).requestFocus() }.getOrDefault(false)) return@LaunchedEffect
        }
    }

    // Back from the grid goes to the tabs first, then leaves.
    BackHandler(enabled = gridHasFocus && tabs.size > 1) {
        runCatching { tabRequesters.getOrNull(selected)?.requestFocus() }
    }
    // With the competition picker, Back from the grid goes to the picker first.
    BackHandler(enabled = gridHasFocus && showCompetitions) {
        runCatching { competitionRequesters[(competitions.indexOf(competition) + 1).coerceAtLeast(0)].requestFocus() }
    }

    // Noble fork (Customise): Back drops a poster being moved, then leaves customising.
    BackHandler(enabled = customising) {
        if (movingId != null) movingId = null else customising = false
    }

    // Noble fork (noble.26 test): a page of live channels (MBC, Rotana...) has nothing to say in the side panel (it was
    // a grey block with the channel's name), so the channels take the whole width.
    val channelGrid = remember(titles, matchBase) {
        titles.isNotEmpty() && titles.all {
            LiveMatch.of(it, matchBase) == null &&
                com.nuvio.tv.core.live.LiveContent.isLive(it.id, it.apiType, it.sourceAddonBaseUrl ?: matchBase)
        }
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val panelWidth = if (channelGrid) 0.dp else 230.dp
        val gap = if (channelGrid) 0.dp else 24.dp
        val gridWidth = maxWidth - FolderStart - panelWidth - gap - FolderEnd
        // Noble fork (noble.30 test): channels are portrait posters like everything else (the poster carries the
        // channel's name); a page of channels just has no side panel, so more of them fit across.
        val columns = if (channelGrid) ((gridWidth + dims.gap) / (ChannelTileWidth + dims.gap)).toInt().coerceAtLeast(4)
        else ((gridWidth + dims.gap) / (dims.posterWidth + dims.gap)).toInt().coerceAtLeast(3)
        val cardWidth = (gridWidth - dims.gap * (columns - 1)) / columns
        Row(modifier = Modifier.fillMaxSize().padding(start = FolderStart, end = FolderEnd, top = FolderTop)) {
            if (!channelGrid) Column(modifier = Modifier.width(panelWidth).fillMaxHeight()) {
                // Noble fork: My Club's page shows the club's crest (the crest in most of its matches) by the title.
                val clubCrest = remember(allTitles) {
                    allTitles.mapNotNull { LiveMatch.of(it, matchBase) }
                        .flatMap { listOfNotNull(it.homeCrest, it.awayCrest) }
                        .groupingBy { it }.eachCount()
                        .maxByOrNull { it.value }
                        ?.takeIf { it.value >= 2 }?.key
                }
                FolderTitle(folder = folder, collectionTitle = uiState.collectionTitle, clubCrest = clubCrest, modifier = Modifier.padding(bottom = 4.dp))
                // Nothing focused yet in a list of matches: the first match fills the panel.
                val addonBaseForPanel = tab?.catalogRow?.addonBaseUrl.orEmpty()
                val firstMatch = remember(titles.firstOrNull()?.id) {
                    titles.firstOrNull()?.let { LiveMatch.of(it, addonBaseForPanel) }
                }
                val match = focusedMatch ?: firstMatch
                if (match != null) {
                    MatchInfoPanel(
                        match = match,
                        reminderSet = match.kickoff != null && ((focusedMatchId ?: titles.firstOrNull()?.id) to match.kickoff) in reminderKeys,
                        modifier = Modifier.fillMaxHeight()
                    )
                } else {
                    BrowseInfoPanel(
                        details = viewModel.focusedDetails.details,
                        modifier = Modifier.padding(bottom = 24.dp).fillMaxHeight()
                    )
                }
            }
            Spacer(modifier = Modifier.width(gap))
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                if (channelGrid) {
                    FolderTitle(folder = folder, collectionTitle = uiState.collectionTitle, clubCrest = null, modifier = Modifier.padding(bottom = 12.dp))
                }
                if (tabs.size > 1) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = gridWidth)
                            .glassSurface(RoundedCornerShape(18.dp), glints = false, shadow = false)
                            .padding(3.dp)
                            .horizontalScroll(rememberScrollState())
                            .focusRestorer(tabRequesters.getOrNull(selected) ?: FocusRequester.Default),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        shownTabs.forEach { index ->
                            val t = tabs[index]
                            val tabKey = tabCustomiseKey(t)
                            BrowsePill(
                                text = if (t.isAllTab) stringResource(R.string.collections_tab_all) else rowTitle(t, uiState.catalogTypeSuffixEnabled, context),
                                selected = index == selected,
                                outlined = false,
                                modifier = Modifier
                                    .focusRequester(tabRequesters[index])
                                    .customiseMark(
                                        hidden = tabsCustomising && com.nuvio.tv.core.noble.Customise.isHidden(tabsScope, tabKey),
                                        moving = movingTab == tabKey,
                                        radius = 14.dp
                                    )
                                    // Noble fork (Customise): hold OK on a tab for Hide / Move; moving: Left/Right,
                                    // OK or Back drops it.
                                    .onPreviewKeyEvent { event ->
                                        val native = event.nativeKeyEvent
                                        val isOk = native.keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
                                            native.keyCode == android.view.KeyEvent.KEYCODE_ENTER
                                        if (movingTab != null) {
                                            if (native.action != android.view.KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent true
                                            when (native.keyCode) {
                                                android.view.KeyEvent.KEYCODE_DPAD_LEFT, android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                                    val delta = if (native.keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1
                                                    val keys = shownTabs.map { tabCustomiseKey(tabs[it]) }
                                                    com.nuvio.tv.core.noble.Customise.move(tabsScope, keys, movingTab!!, delta)
                                                }
                                                android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER -> {
                                                    tabOkHeld[0] = true
                                                    movingTab = null
                                                }
                                                android.view.KeyEvent.KEYCODE_BACK -> movingTab = null
                                            }
                                            return@onPreviewKeyEvent true
                                        }
                                        if (!isOk) return@onPreviewKeyEvent false
                                        if (native.action == android.view.KeyEvent.ACTION_DOWN) {
                                            if ((native.repeatCount > 0 || native.isLongPress) && !tabOkHeld[0]) {
                                                tabOkHeld[0] = true
                                                heldTab = index
                                            }
                                            native.repeatCount > 0 || tabOkHeld[0]
                                        } else if (native.action == android.view.KeyEvent.ACTION_UP && tabOkHeld[0]) {
                                            tabOkHeld[0] = false
                                            true
                                        } else false
                                    },
                                // Resting on a tab shows it, as a TV tab row does.
                                onFocused = {
                                    focusedArt = null
                                    viewModel.selectTab(index)
                                },
                                onClick = {
                                    viewModel.tabFocusIndex[index] = 0
                                    scope.launch {
                                        gridState.scrollToItem(0)
                                        withFrameNanos { }
                                        runCatching { requester(0).requestFocus() }
                                    }
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }
                if (showCompetitions) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = gridWidth)
                            .glassSurface(RoundedCornerShape(18.dp), glints = false, shadow = false)
                            .padding(3.dp)
                            .horizontalScroll(rememberScrollState())
                            .focusRestorer(competitionRequesters[(competitions.indexOf(competition) + 1).coerceAtLeast(0)]),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        (listOf<String?>(null) + competitions).forEachIndexed { index, c ->
                            BrowsePill(
                                text = c ?: stringResource(R.string.collections_tab_all),
                                selected = c == competition,
                                outlined = false,
                                modifier = Modifier.focusRequester(competitionRequesters[index]),
                                // Resting on a pill shows its matches, as the tab row does.
                                onFocused = {
                                    if (competition != c) {
                                        competition = c
                                        focusedMatch = null
                                        viewModel.tabFocusIndex[selected] = 0
                                        scope.launch { gridState.scrollToItem(0) }
                                    }
                                },
                                onClick = {
                                    scope.launch {
                                        withFrameNanos { }
                                        runCatching { requester(0).requestFocus() }
                                    }
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }
                when {
                    tab == null -> Unit
                    tab.isLoading && titles.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
                    tab.error != null && titles.isEmpty() -> Text(text = tab.error, color = NuvioTheme.colors.TextSecondary, fontSize = 14.sp)
                    else -> LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier
                            .fillMaxSize()
                            .onFocusChanged { gridHasFocus = it.hasFocus }
                            .focusRestorer(requester(viewModel.tabFocusIndex[selected] ?: 0))
                            // Noble fork (Customise): moving a poster: Left/Right one place, Up/Down a row; OK drops it.
                            .onPreviewKeyEvent { event ->
                                val isOk = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter
                                if (swallowOkUp[0] && isOk && event.type == KeyEventType.KeyUp) {
                                    swallowOkUp[0] = false
                                    return@onPreviewKeyEvent true
                                }
                                val id = movingId ?: return@onPreviewKeyEvent false
                                if (isOk || event.key == Key.Back || event.key == Key.Escape) {
                                    if (event.type == KeyEventType.KeyDown) {
                                        movingId = null
                                        if (isOk) swallowOkUp[0] = true
                                    }
                                    return@onPreviewKeyEvent true
                                }
                                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent true
                                val delta = when (event.key) {
                                    Key.DirectionLeft -> -1
                                    Key.DirectionRight -> 1
                                    Key.DirectionUp -> -columns
                                    Key.DirectionDown -> columns
                                    else -> return@onPreviewKeyEvent true
                                }
                                val keys = titles.map { it.id }
                                val from = keys.indexOf(id)
                                val to = (from + delta).coerceIn(0, keys.lastIndex)
                                if (from >= 0 && to != from && com.nuvio.tv.core.noble.Customise.move(gridScope, keys, id, to - from)) {
                                    viewModel.tabFocusIndex[selected] = to
                                    scope.launch {
                                        withFrameNanos { }
                                        withFrameNanos { }
                                        runCatching { requester(to).requestFocus() }
                                    }
                                }
                                true
                            },
                        contentPadding = PaddingValues(top = 4.dp, bottom = 48.dp),
                        horizontalArrangement = Arrangement.spacedBy(dims.gap),
                        verticalArrangement = Arrangement.spacedBy(dims.gap + 4.dp)
                    ) {
                        items(titles.size, key = { index -> "${titles[index].id}_$index" }) { index ->
                            val item = titles[index]
                            val addonBase = tab.catalogRow?.addonBaseUrl.orEmpty()
                            val itemMatch = remember(item) { LiveMatch.of(item, addonBase) }
                            FolderGridCard(
                                item = item,
                                width = cardWidth,
                                watched = isItemWatched(item),
                                match = itemMatch,
                                channel = channelGrid,
                                modifier = Modifier
                                    .focusRequester(requester(index))
                                    .customiseMark(
                                        hidden = customising && com.nuvio.tv.core.noble.Customise.isHidden(gridScope, item.id),
                                        moving = item.id == movingId,
                                        radius = dims.cardRadius
                                    ),
                                onClick = {
                                    val programme = itemMatch?.programme()
                                    if (itemMatch != null && !itemMatch.live && programme != null &&
                                        programme.start > com.nuvio.tv.core.live.LiveGuide.nowSec()
                                    ) {
                                        // Not on yet: OK sets (or clears) a reminder; at kick-off the app switches.
                                        val set = com.nuvio.tv.core.live.LiveGuide.toggleReminder(
                                            LiveMatch.channelOf(item, addonBase), programme
                                        )
                                        reminderVersion++
                                        android.widget.Toast.makeText(
                                            context,
                                            context.getString(
                                                if (set) R.string.noble_reminder_set else R.string.noble_reminder_cleared,
                                                itemMatch.title
                                            ),
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        onOpen(item, addonBase)
                                    }
                                },
                                onLongClick = { heldItem = item },
                                onFocused = {
                                    viewModel.tabFocusIndex[selected] = index
                                    focusedMatch = itemMatch
                                    focusedMatchId = item.id
                                    focusedArt = item.backdropUrl
                                    viewModel.focusedDetails.onFocused(item)
                                    viewModel.onItemFocused(item)
                                    val row = tab.catalogRow
                                    if (row != null && row.hasMore && !row.isLoading && index >= titles.size - columns * 2) {
                                        viewModel.loadMoreItems(selected)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
        if (customising) {
            CustomiseHintBar(
                moving = movingId != null,
                vertical = false,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 22.dp, end = 32.dp)
            )
        }
    }
    heldTab?.let { index ->
        val t = tabs.getOrNull(index)
        if (t == null) {
            heldTab = null
            return@let
        }
        val key = tabCustomiseKey(t)
        val hidden = com.nuvio.tv.core.noble.Customise.isHidden(tabsScope, key)
        CustomiseMenu(
            title = if (t.isAllTab) stringResource(R.string.collections_tab_all) else rowTitle(t, uiState.catalogTypeSuffixEnabled, context),
            hidden = hidden,
            onHide = {
                heldTab = null
                com.nuvio.tv.core.noble.Customise.setHidden(tabsScope, key, true)
                // Off the hidden tab, onto the next one shown.
                val next = shownTabs.firstOrNull { it != index && !com.nuvio.tv.core.noble.Customise.isHidden(tabsScope, tabCustomiseKey(tabs[it])) }
                if (next != null) {
                    viewModel.selectTab(next)
                    scope.launch { withFrameNanos { }; runCatching { tabRequesters[next].requestFocus() } }
                }
            },
            onShow = {
                heldTab = null
                com.nuvio.tv.core.noble.Customise.setHidden(tabsScope, key, false)
            },
            onMove = {
                heldTab = null
                movingTab = key
                scope.launch { withFrameNanos { }; runCatching { tabRequesters[index].requestFocus() } }
            },
            onDismiss = { heldTab = null },
            anyHidden = shownTabs.size < tabs.size || tabs.any { com.nuvio.tv.core.noble.Customise.isHidden(tabsScope, tabCustomiseKey(it)) },
            onShowHidden = {
                // Shows every tab again.
                heldTab = null
                tabs.forEach { com.nuvio.tv.core.noble.Customise.setHidden(tabsScope, tabCustomiseKey(it), false) }
            },
            customising = false
        )
    }
    heldItem?.let { item ->
        val addonBase = tab?.catalogRow?.addonBaseUrl.orEmpty()
        CustomiseMenu(
            title = item.name,
            image = item.poster,
            hidden = com.nuvio.tv.core.noble.Customise.isHidden(gridScope, item.id),
            onHide = {
                heldItem = null
                com.nuvio.tv.core.noble.Customise.setHidden(gridScope, item.id, true)
                customising = true
            },
            onShow = {
                heldItem = null
                com.nuvio.tv.core.noble.Customise.setHidden(gridScope, item.id, false)
            },
            onMove = {
                heldItem = null
                customising = true
                movingId = item.id
            },
            onDismiss = { heldItem = null },
            customising = customising,
            anyHidden = remember(customiseChanges, gridScope) { com.nuvio.tv.core.noble.Customise.hiddenCount(gridScope) > 0 },
            onShowHidden = {
                heldItem = null
                customising = true
            },
            more = {
                heldItem = null
                viewModel.posterOptions.show(item, addonBase)
            }
        )
    }
}

/** Noble fork (noble.30 test): how wide a channel tile is in a page of channels (about 7 to a row). */
private val ChannelTileWidth = 104.dp

/** A poster in the tabbed grid: Home's card, without opening out (a grid has no room for it). */
@Composable
private fun FolderGridCard(
    item: MetaPreview,
    width: Dp,
    watched: Boolean,
    match: LiveMatch? = null,
    /** Noble fork (noble.30 test): a live channel: a small portrait tile, its logo whole and its name underneath. */
    channel: Boolean = false,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFocused: () -> Unit
) {
    if (channel) {
        NewLookCard(
            width = width,
            height = width * 1.5f,
            onClick = onClick,
            onLongClick = onLongClick,
            onFocusChanged = { if (it) onFocused() },
            modifier = modifier,
            depth = com.nuvio.tv.domain.model.CardDepthSurface.POSTERS
        ) {
            Column(
                Modifier.fillMaxSize().background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF2A2F3D), Color(0xFF171A22)))
                ).padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // The addon's channel poster is a whole picture; its bare logo fits a small tile better.
                val logo = item.poster?.takeIf { "/channel.svg?" in it }?.replace("/channel.svg?", "/channel-logo.svg?")
                    ?: item.logo ?: item.poster
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (logo != null) {
                        AsyncImage(
                            model = logo,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().aspectRatio(1.4f)
                        )
                    }
                }
                Text(
                    text = item.name.withoutEmoji(),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 14.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp),
                )
            }
        }
        return
    }
    NewLookCard(
        width = width,
        height = width * 1.5f,
        onClick = onClick,
        onLongClick = onLongClick,
        onFocusChanged = { if (it) onFocused() },
        modifier = modifier,
        depth = com.nuvio.tv.domain.model.CardDepthSurface.POSTERS
    ) {
        // Noble fork: matches are drawn by the app (one layout for every tile); the addon's poster is only for other apps.
        if (match != null) MatchTileTitle(match, Modifier.fillMaxSize())
        else Artwork(item.poster ?: item.backdropUrl, Modifier.fillMaxSize(), fallbackTitle = item.name, fallbackUrl = item.rawPosterUrl)
        if (watched) WatchedMark(Modifier.align(Alignment.TopEnd).padding(8.dp))
        if (match != null) MatchBadge(match, Modifier.align(Alignment.TopCenter).padding(top = 12.dp))
    }
}

// ---------------------------------------------------------------------------------------------
// Shared
// ---------------------------------------------------------------------------------------------

/** The folder's cover (image or emoji) and name, with the collection it belongs to above it. */
@Composable
private fun FolderTitle(folder: CollectionFolder, collectionTitle: String, modifier: Modifier = Modifier, clubCrest: String? = null) {
    // Noble fork: the addon's live tiles (Today's Games, My Club) are portrait pictures; cropped to a square they
    // show nothing. Today's Games gets a football and My Club its club's crest instead. Emojis are never shown.
    val liveTile = folder.coverImageUrl?.takeIf { "/tile.svg?" in it }
    val isToday = liveTile != null && Regex("""[?&]k=today\b""").containsMatchIn(liveTile)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (liveTile != null) {
            Box(
                Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                if (isToday || clubCrest == null) {
                    androidx.tv.material3.Icon(
                        androidx.compose.material.icons.Icons.Filled.SportsSoccer,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    AsyncImage(model = clubCrest, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(28.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
        } else if (!folder.coverImageUrl.isNullOrBlank()) {
            AsyncImage(
                model = folder.coverImageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column {
            if (collectionTitle.isNotBlank()) {
                Text(
                    text = collectionTitle.uppercase(),
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    maxLines = 1
                )
            }
            Text(
                text = folder.title.withoutEmoji(),
                style = androidx.compose.ui.text.TextStyle(textDirection = folder.title.contentTextDirection()),
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** A source's name, with its type when the collection shows types. */
private fun rowTitle(tab: FolderTab, typeSuffix: Boolean, context: android.content.Context): String {
    val type = localizedContentType(context, tab.rawType)
    // Noble fork (noble.30 test): the addon names its rows "Sports channels › Sky Sports"; on a pill only the last
    // part is wanted ("Sky Sports"), or the tab row reads like a long breadcrumb.
    val label = tab.label.substringAfterLast(" › ").trim().ifEmpty { tab.label }
    return if (typeSuffix && tab.label != tab.typeLabel && type.isNotEmpty()) "$label · $type" else label
}

/** The addon a hero title came from, for its details page to ask first. */
private fun addonFor(rows: List<FolderTab>, item: MetaPreview): String =
    rows.firstOrNull { tab -> tab.catalogRow?.items?.any { it.id == item.id } == true }?.catalogRow?.addonBaseUrl.orEmpty()

private fun MetaPreview.toHeroSlide(context: android.content.Context): HeroSlide = HeroSlide(
    key = id,
    title = name,
    backdrop = backdropUrl,
    logo = logo,
    typeLabel = localizedContentType(context, apiType),
    genre = genres.firstOrNull(),
    year = releaseInfo,
    rating = imdbRating?.takeIf { it > 0f }?.let { String.format(java.util.Locale.US, "%.1f", it) },
    ratingIsImdb = true,
    description = description,
    tag = null,
    tagSeason = null
)
