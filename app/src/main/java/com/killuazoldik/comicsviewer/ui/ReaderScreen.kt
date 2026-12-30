package com.killuazoldik.comicsviewer.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.killuazoldik.comicsviewer.data.Book
import com.killuazoldik.comicsviewer.data.BookDocument
import com.killuazoldik.comicsviewer.data.BookKind
import com.killuazoldik.comicsviewer.data.BookSource
import com.killuazoldik.comicsviewer.data.ComicSession
import com.killuazoldik.comicsviewer.data.INK_TONES
import com.killuazoldik.comicsviewer.data.InkFolioState
import com.killuazoldik.comicsviewer.data.PAPER_TONES
import com.killuazoldik.comicsviewer.data.ReaderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import android.graphics.Color as AndroidColor

@Composable
fun ReaderScreen(state: InkFolioState, book: Book) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val settings = state.settings
    val comic = book.kind == BookKind.COMIC
    val visual = comic || book.source == BookSource.PDF || book.source == BookSource.IMAGES
    // One shared, plain reading frame. This only controls how many pages are shown;
    // it is not an appearance/theme switch.
    val singlePage = settings.singlePage
    // PDF pages are painted, but a PDF can also be a novel. Only comic books use manga direction.
    val rtl = if (comic) settings.comicDirectionRtl else settings.readingDirectionRtl

    var showChrome by remember(book.id) { mutableStateOf(true) }
    var showSettings by remember(book.id) { mutableStateOf(false) }
    var doc by remember(book.id) { mutableStateOf<BookDocument?>(null) }
    var docError by remember(book.id) { mutableStateOf<String?>(null) }
    var session by remember(book.id) { mutableStateOf<ComicSession?>(null) }
    var pageRevision by remember(book.id) { mutableIntStateOf(0) }
    var zoom by remember(book.id) { mutableFloatStateOf(1f) }
    var pan by remember(book.id) { mutableStateOf(Offset.Zero) }
    var currentSpread by remember(book.id) { mutableIntStateOf(0) }
    var savedFraction by remember(book.id) { mutableFloatStateOf(0f) }
    var initialized by remember(book.id) { mutableStateOf(false) }
    // Logical positions used when the layout is recomputed (single/double display, font size,
    // margins, etc.). Image pages keep their page index; flowing text keeps the
    // position in the document instead of a percentage of the old pagination.
    var visualAnchorPage by remember(book.id) { mutableIntStateOf(0) }
    var textAnchorOffset by remember(book.id) { mutableIntStateOf(0) }
    var animating by remember(book.id) { mutableStateOf(false) }
    var flipDir by remember(book.id) { mutableIntStateOf(1) }
    val flip = remember(book.id) { Animatable(1f) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(book.id) {
        if (visual) {
            docError = null
            session = withContext(Dispatchers.IO) { runCatching { ComicSession(state.appContext, book) }.getOrNull() }
        } else {
            runCatching { withContext(Dispatchers.IO) { state.repository.parseNovel(File(book.path), book.source) } }
                .onSuccess { doc = it }.onFailure { docError = it.message ?: "文档解析失败" }
        }
    }
    LaunchedEffect(session, settings.smartSplit, book.id) {
        // Upper/lower splitting is for comic art and comic PDFs. A PDF placed in the novel
        // library is a fixed-layout book: keep each printed page intact in the hardback view.
        session?.applySmartSplit(if (book.kind == BookKind.COMIC) settings.smartSplit else false)
        pageRevision++
    }
    BackHandler(enabled = true) {
        if (showSettings) showSettings = false
        else state.closeReader()
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF101218), Color(0xFF090A0E))))) {
        val stageW = maxWidth
        val stageH = maxHeight
        // Both display modes use the same rounded reading frame and the same usable
        // height. Single-page display gives the one visible page the whole inner area.
        // Double-page display splits that area into two equal rounded page slots.
        val bookW = (stageW - 54.dp).coerceIn(320.dp, 980.dp)
        val bookH = (stageH - 64.dp).coerceIn(300.dp, 670.dp)
        val framePadding = 12.dp
        val pageGap = 12.dp
        val innerW = (bookW - framePadding * 2).coerceAtLeast(120.dp)
        val innerH = (bookH - framePadding * 2).coerceAtLeast(180.dp)
        val pageW = if (singlePage) innerW else ((innerW - pageGap) / 2f).coerceAtLeast(120.dp)
        val pageH = innerH
        val pageWpx = with(density) { pageW.roundToPx() }
        val pageHpx = with(density) { pageH.roundToPx() }

        val textLayout by produceState<TextLayout?>(null, doc, book.id, pageWpx, pageHpx, settings.fontSize, settings.lineSpacing, settings.fontIndex, pageRevision) {
            val document = doc
            value = if (visual || document == null) null else withContext(Dispatchers.Default) {
                runCatching { paginateText(document, book.title, pageWpx, pageHpx, density.density, 1f, settings, state.appContext.assets) }.getOrNull()
            }
        }
        val totalPages = if (visual) (session?.pages?.size ?: 0) else (textLayout?.pages?.size ?: 0)
        if (pageRevision < 0) return@BoxWithConstraints
        // A wide landscape plate always gets its own spread, even when the following
        // page is also landscape. Upper/lower halves stay on consecutive spreads.
        // Everything else pairs normally; single-page display uses one page per spread.
        val spreadGroups: List<List<Int>> = when {
            totalPages <= 0 -> emptyList()
            !visual -> buildTextSpreads(totalPages, singlePage)
            else -> buildVisualSpreads(
                logical = session?.pages.orEmpty().take(totalPages),
                wideAt = { index -> session?.isWideSpread(index) == true },
                singlePage = singlePage,
            )
        }
        val totalSpreads = spreadGroups.size
        val safeSpread = currentSpread.coerceIn(0, max(0, totalSpreads - 1))
        val spreadPages = spreadGroups.getOrElse(safeSpread) { emptyList() }
        val first = spreadPages.firstOrNull() ?: 0
        val second = spreadPages.getOrElse(1) { first }
        val leftIndex = if (spreadPages.size >= 2) {
            if (rtl) spreadPages[1] else spreadPages[0]
        } else {
            if (rtl) -1 else first
        }
        val rightIndex = if (spreadPages.size >= 2) {
            if (rtl) spreadPages[0] else spreadPages[1]
        } else {
            if (rtl) first else -1
        }
        // A visual page that sits alone in double-page display (wide artwork, a split
        // half, or the final odd page) uses the complete inner reading frame. Paired
        // pages always use equal half-width slots. Single-page display uses the full
        // inner area for every page, prose or artwork.
        val fullSpreadPlate = singlePage || (visual && spreadPages.size == 1)
        val loading = if (visual) session == null && docError == null else doc == null || (!visual && doc != null && textLayout == null)

        fun persistProgress(spread: Int) {
            val fraction = if (totalSpreads > 1) spread.toFloat() / (totalSpreads - 1) else 0f
            savedFraction = fraction.coerceIn(0f, 1f)
            if (visual) {
                val page = (spreadGroups.getOrNull(spread)?.firstOrNull() ?: 0).coerceIn(0, max(0, totalPages - 1))
                state.updateProgress(book.id, page)
            } else {
                state.updateProgress(book.id, (fraction * 100f).roundToInt().coerceIn(0, 100))
            }
        }

        fun rememberAnchor(spread: Int) {
            val page = spreadGroups.getOrNull(spread)?.firstOrNull() ?: 0
            if (visual) {
                visualAnchorPage = page.coerceIn(0, max(0, totalPages - 1))
            } else {
                textAnchorOffset = textLayout?.pages?.getOrNull(page)?.startOffset ?: 0
            }
        }

        fun syncProgress(spread: Int) {
            persistProgress(spread)
            rememberAnchor(spread)
        }

        LaunchedEffect(book.id, totalSpreads) {
            if (totalSpreads > 0 && !initialized) {
                val initialFraction = if (visual) {
                    (book.progress.toFloat() / max(1, totalPages).toFloat()).coerceIn(0f, 1f)
                } else (book.progress / 100f).coerceIn(0f, 1f)
                savedFraction = initialFraction
                val initialSpread = (initialFraction * (totalSpreads - 1)).roundToInt().coerceIn(0, totalSpreads - 1)
                currentSpread = initialSpread
                rememberAnchor(initialSpread)
                initialized = true
            }
        }

        // Reflow changes the number and size of pages. Do not preserve the old
        // spread fraction: reopen the new page/spread that contains the saved anchor.
        LaunchedEffect(book.id, initialized, totalSpreads, singlePage, textLayout, session) {
            if (initialized && totalSpreads > 0) {
                val target = if (visual) {
                    spreadGroups.indexOfFirst { visualAnchorPage in it }.let { found ->
                        if (found >= 0) found else totalSpreads - 1
                    }
                } else {
                    val pages = textLayout?.pages.orEmpty()
                    val targetPage = pages.indexOfLast { it.startOffset <= textAnchorOffset }.coerceAtLeast(0)
                    spreadGroups.indexOfFirst { targetPage in it }.let { found ->
                        if (found >= 0) found else (totalSpreads - 1).coerceAtLeast(0)
                    }
                }.coerceIn(0, totalSpreads - 1)
                if (target != currentSpread) {
                    currentSpread = target
                    persistProgress(target)
                }
            }
        }

        fun navigateTo(target: Int) {
            if (animating || totalSpreads <= 0) return
            val clamped = target.coerceIn(0, totalSpreads - 1)
            if (clamped == currentSpread) return
            val direction = if (clamped > currentSpread) 1 else -1
            scope.launch {
                animating = true
                flipDir = direction
                zoom = 1f
                pan = Offset.Zero
                val ms = state.settings.animationMs.coerceIn(160, 1200)
                if (state.settings.pageAnimation) {
                    flip.snapTo(1f)
                    flip.animateTo(0.35f, tween(ms / 2, easing = FastOutSlowInEasing))
                    currentSpread = clamped
                    syncProgress(clamped)
                    flip.animateTo(1f, tween(ms / 2, easing = FastOutSlowInEasing))
                } else {
                    currentSpread = clamped
                    syncProgress(clamped)
                }
                animating = false
            }
        }

        LaunchedEffect(settings.autoPage, settings.autoSeconds, currentSpread, totalSpreads, animating) {
            if (settings.autoPage && totalSpreads > 0 && !animating) {
                delay(settings.autoSeconds.coerceIn(2, 120) * 1000L)
                if (!animating) {
                    if (currentSpread < totalSpreads - 1) navigateTo(currentSpread + 1)
                    else {
                        state.updateSettings { it.copy(autoPage = false) }
                        state.message("已读到全书末页，自动翻页已暂停")
                    }
                }
            }
        }
        LaunchedEffect(Unit) { delay(180); runCatching { focusRequester.requestFocus() } }

        val paper = Color(PAPER_TONES.getOrElse(settings.paperIndex) { PAPER_TONES[1] }.argb.toInt())
        // There is no physical-book skin: both page layouts live in the same quiet,
        // softly rounded translucent frame with independent rounded page surfaces.
        val pageShape = RoundedCornerShape(15.dp)
        val frameShape = RoundedCornerShape(22.dp)
        val flipValue = flip.value
        val delta = 1f - flipValue
        val offsetX = with(density) { (16.dp * flipValue).toPx() }
        val frameModifier = Modifier.shadow(14.dp, frameShape).background(Color(0xE61A1F29), frameShape)
            .border(1.dp, Color(0x1FFFFFFF), frameShape)

        Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 10.dp)
            .focusRequester(focusRequester).onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> { navigateTo(if (rtl) currentSpread + 1 else currentSpread - 1); true }
                    Key.DirectionRight -> { navigateTo(if (rtl) currentSpread - 1 else currentSpread + 1); true }
                    Key.DirectionUp -> { navigateTo(currentSpread - 1); true }
                    Key.DirectionDown, Key.Spacebar, Key.Enter -> { navigateTo(currentSpread + 1); true }
                    Key.Escape -> {
                        if (showSettings) showSettings = false else state.closeReader()
                        true
                    }
                    else -> false
                }
            }.focusable()) {
            if (showChrome) {
                ReaderTopBar(
                    book = book, comic = comic, rtl = rtl, totalPages = totalPages,
                    first = first, second = if (singlePage) first else second,
                    autoOn = settings.autoPage,
                    onBack = { state.closeReader() },
                    onToggleAuto = {
                        val next = !settings.autoPage
                        state.updateSettings { it.copy(autoPage = next) }
                        state.message(if (next) "自动翻页已开启 · 每 ${settings.autoSeconds} 秒翻一页" else "自动翻页已关闭")
                    },
                    onSettings = { showSettings = !showSettings },
                )
                Spacer(Modifier.height(12.dp))
            }
            Box(Modifier.fillMaxSize().offset(y = if (showChrome) (-4).dp else 0.dp)) {
                // Gesture layer: pinch to zoom, drag when magnified, horizontal swipe to turn pages.
                Box(Modifier.fillMaxSize()
                    .pointerInput(book.id, visual, totalSpreads, zoom > 1.01f, animating) {
                        detectTapGestures(
                            onTap = { point ->
                                if (totalSpreads > 1 && !animating) {
                                    // Large, controller/hand-friendly page targets: the outer
                                    // two-fifths of the reading area turn to the previous /
                                    // next page, including the margin beside the paper. The
                                    // centre ribbon remains the toggle for the reading chrome.
                                    val width = size.width.toFloat()
                                    when {
                                        point.x <= width * 0.40f -> navigateTo(currentSpread - 1)
                                        point.x >= width * 0.60f -> navigateTo(currentSpread + 1)
                                        else -> showChrome = !showChrome
                                    }
                                } else {
                                    showChrome = !showChrome
                                }
                            },
                        )
                    }
                    .pointerInput(book.id, visual, totalSpreads, rtl) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var dx = 0f
                            var moved = false
                            var pinched = false
                            var startZoom = zoom
                            var finished = false
                            while (!finished) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.any { it.pressed }
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (pressed && (zoom > 1.01f || abs(zoomChange - 1f) > 0.025f)) {
                                    pinched = pinched || abs(zoomChange - 1f) > 0.025f
                                    val next = (if (pinched) zoom * zoomChange else startZoom).coerceIn(1f, 4f)
                                    if (next > 1f) {
                                        zoom = next
                                        val maxX = (size.width * (zoom - 1f)) / 2f
                                        val maxY = (size.height * (zoom - 1f)) / 2f
                                        pan = Offset((pan.x + panChange.x).coerceIn(-maxX, maxX), (pan.y + panChange.y).coerceIn(-maxY, maxY))
                                        event.changes.forEach { it.consume() }
                                    } else { zoom = 1f; pan = Offset.Zero }
                                } else if (pressed && zoom <= 1.01f) {
                                    dx += panChange.x
                                    if (abs(panChange.x) > 0.5f) moved = true
                                }
                                finished = !pressed
                            }
                            if (moved && !pinched && zoom <= 1.01f && !animating && abs(dx) > size.width * 0.055f) {
                                val next = if (dx < 0) currentSpread + 1 else currentSpread - 1
                                navigateTo(next)
                            }
                        }
                    }) {
                    if (showChrome) {
                        // Fine rule lines give the dark stage a composed, gallery-like depth.
                        ComposeCanvas(Modifier.fillMaxSize()) {
                            val y = size.height * 0.92f
                            drawLine(Color(0x12FFFFFF), Offset(0f, y), Offset(size.width, y), 1f)
                        }
                    }
                    if (totalSpreads > 0) {
                        Box(Modifier.align(Alignment.Center).offset(y = (-8).dp).width(bookW).height(bookH)
                            .graphicsLayer {
                                translationX = -flipDir * delta * offsetX * 0.55f
                                alpha = 0.35f + 0.65f * flipValue
                            }
                            .then(frameModifier)
                            .padding(framePadding)) {
                            Row(
                                Modifier.fillMaxSize().graphicsLayer {
                                    scaleX = zoom; scaleY = zoom
                                    translationX = pan.x; translationY = pan.y
                                    transformOrigin = TransformOrigin.Center
                                },
                                horizontalArrangement = Arrangement.spacedBy(pageGap),
                            ) {
                                if (fullSpreadPlate) {
                                    BookPage(
                                        pageIndex = first, totalPages = totalPages, visual = visual, session = session,
                                        layout = textLayout, settings = settings, book = book, revision = pageRevision,
                                        shape = pageShape, modifier = Modifier.weight(1f).fillMaxHeight(),
                                    )
                                } else {
                                    BookPage(
                                        pageIndex = leftIndex, totalPages = totalPages, visual = visual, session = session,
                                        layout = textLayout, settings = settings, book = book, revision = pageRevision,
                                        shape = pageShape, modifier = Modifier.weight(1f).fillMaxHeight(),
                                    )
                                    BookPage(
                                        pageIndex = rightIndex, totalPages = totalPages, visual = visual, session = session,
                                        layout = textLayout, settings = settings, book = book, revision = pageRevision,
                                        shape = pageShape, modifier = Modifier.weight(1f).fillMaxHeight(),
                                    )
                                }
                            }
                            if (zoom > 1.02f) {
                                // Small viewfinder ticks signal that the reading frame is magnified and draggable.
                                Box(Modifier.align(Alignment.TopEnd).padding(18.dp).clip(RoundedCornerShape(50)).background(Color(0xA622252E)).padding(horizontal = 9.dp, vertical = 4.dp)) {
                                    Txt("${(zoom * 100).roundToInt()}%  ·  拖动查看", size = 10.sp, color = Palette.Cream)
                                }
                            }
                        }
                    }
                    if (loading) {
                        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            GlyphIcon(Glyph.BOOK, Palette.Amber, Modifier.size(30.dp))
                            Spacer(Modifier.height(12.dp))
                            Txt(if (visual) "正在展开画页…" else "正在编排书页…", color = Palette.Muted, size = 13.sp)
                        }
                    }
                    docError?.let { message ->
                        GlassSurface(Modifier.align(Alignment.Center).width(340.dp)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                GlyphIcon(Glyph.INFO, Palette.Amber, Modifier.size(26.dp))
                                Spacer(Modifier.height(10.dp))
                                Txt("无法打开这本书", color = Palette.Cream, size = 16.sp, weight = FontWeight.SemiBold)
                                Spacer(Modifier.height(6.dp))
                                Txt(message, color = Palette.Muted, size = 12.sp, maxLines = 3, align = androidx.compose.ui.text.style.TextAlign.Center)
                                Spacer(Modifier.height(12.dp))
                                PillButton("返回书架", { state.closeReader() })
                            }
                        }
                    }
                }
                if (showChrome && totalSpreads > 0) {
                    ReaderBottomBar(
                        // Sit in the dark lower lip of the book instead of over the paper.
                        // The bar is also slightly denser than the top rail so captions
                        // and page numbers remain readable above it.
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 1.dp),
                        zoom = zoom,
                        onPrev = { navigateTo(currentSpread - 1) },
                        onNext = { navigateTo(currentSpread + 1) },
                        onZoomOut = { zoom = (zoom / 1.22f).coerceAtLeast(1f); if (zoom <= 1.01f) pan = Offset.Zero },
                        onZoomIn = { zoom = (zoom * 1.22f).coerceAtMost(4f) },
                        onFit = { zoom = 1f; pan = Offset.Zero },
                    )
                }
                if (showSettings) {
                    Box(Modifier.fillMaxSize().clickable { showSettings = false })
                    ReaderSettingsPanel(state = state, book = book, modifier = Modifier.align(Alignment.TopEnd).padding(top = if (showChrome) 0.dp else 6.dp), onClose = { showSettings = false })
                }
            }
        }
    }
}

@Composable
private fun ReaderTopBar(
    book: Book, comic: Boolean, rtl: Boolean, totalPages: Int, first: Int, second: Int, autoOn: Boolean,
    onBack: () -> Unit, onToggleAuto: () -> Unit, onSettings: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.CenterVertically) {
        CircleGlyphButton(Glyph.BACK, onBack, size = 38.dp, background = Color(0x18FFFFFF), borderColor = Color(0x1FFFFFFF))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.width(176.dp)) {
            Txt(book.title, color = Palette.Cream, size = 14.sp, weight = FontWeight.SemiBold, maxLines = 1)
            val pageInfo = if (totalPages <= 0) "正在准备书页" else {
                val label = when {
                    second <= first -> "${first + 1}"
                    else -> "${first + 1}–${minOf(second + 1, totalPages)}"
                }
                "${if (comic) "画面" else "书页"} $label  /  $totalPages"
            }
            Txt(pageInfo, color = Palette.Muted, size = 10.sp, letterSpacing = 0.3.sp)
        }
        Spacer(Modifier.weight(1f))
        PillButton(if (autoOn) "自动翻页中" else "自动翻页", onToggleAuto, leading = if (autoOn) Glyph.PAUSE else Glyph.AUTO, primary = autoOn, height = 36.dp)
        Spacer(Modifier.width(8.dp))
        CircleGlyphButton(Glyph.SETTINGS, onSettings, size = 38.dp, background = Color(0x18FFFFFF), borderColor = Color(0x1FFFFFFF))
    }
}

@Composable
private fun ReaderBottomBar(
    modifier: Modifier, zoom: Float, onPrev: () -> Unit, onNext: () -> Unit,
    onZoomOut: () -> Unit, onZoomIn: () -> Unit, onFit: () -> Unit,
) {
    Row(modifier.clip(RoundedCornerShape(50)).background(Color(0xD91D212A)).border(1.dp, Color(0x1AFFFFFF), RoundedCornerShape(50)).padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        CircleGlyphButton(Glyph.LEFT, onPrev, size = 31.dp, background = Color.Transparent, borderColor = Color.Transparent)
        Txt(if (zoom > 1.01f) "${(zoom * 100).roundToInt()}%" else "点两侧翻页", color = Palette.Muted, size = 10.sp, modifier = Modifier.width(68.dp), align = androidx.compose.ui.text.style.TextAlign.Center)
        CircleGlyphButton(Glyph.RIGHT, onNext, size = 31.dp, background = Color.Transparent, borderColor = Color.Transparent)
        Box(Modifier.width(1.dp).height(18.dp).background(Color(0x24FFFFFF)))
        CircleGlyphButton(Glyph.ZOOM_OUT, onZoomOut, size = 31.dp, background = Color.Transparent, borderColor = Color.Transparent)
        CircleGlyphButton(Glyph.ZOOM_IN, onZoomIn, size = 31.dp, background = Color.Transparent, borderColor = Color.Transparent)
        CircleGlyphButton(Glyph.FIT, onFit, size = 31.dp, background = Color.Transparent, borderColor = Color.Transparent)
    }
}

@Composable
private fun BookPage(
    pageIndex: Int, totalPages: Int, visual: Boolean, session: ComicSession?,
    layout: TextLayout?, settings: ReaderSettings, book: Book, revision: Int, shape: RoundedCornerShape, modifier: Modifier,
) {
    val paper = Color(PAPER_TONES.getOrElse(settings.paperIndex) { PAPER_TONES[1] }.argb.toInt())
    val empty = pageIndex < 0 || pageIndex >= totalPages
    // Artwork uses a dark letterbox; prose uses the chosen paper tone. An unoccupied
    // second slot in double-page display stays neutral, never a faux leather page.
    val pageBackground = when {
        empty -> Color(0xFF10151E)
        visual -> Color(0xFF0B0E14)
        else -> paper
    }
    Box(modifier.clip(shape).background(pageBackground)) {
        when {
            empty -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.width(28.dp).height(1.dp).background(Palette.Amber.copy(alpha = 0.25f)))
                        Spacer(Modifier.height(12.dp))
                        Txt("此页留白", color = Palette.Dim, size = 11.sp, letterSpacing = 2.sp, family = FontFamily.Serif)
                        Spacer(Modifier.height(12.dp))
                        Box(Modifier.width(28.dp).height(1.dp).background(Palette.Amber.copy(alpha = 0.25f)))
                    }
                }
            }
            visual -> {
                if (session != null) ComicPageCanvas(session, pageIndex, revision, modifier = Modifier.fillMaxSize())
            }
            layout != null -> TextPageCanvas(layout, pageIndex, book, settings, Modifier.fillMaxSize())
            else -> Unit
        }
    }
}

@Composable
private fun TextPageCanvas(layout: TextLayout, index: Int, book: Book, settings: ReaderSettings, modifier: Modifier) {
    ComposeCanvas(modifier) {
        val page = layout.pages.getOrNull(index) ?: return@ComposeCanvas
        drawIntoCanvas { canvas ->
            drawTextPage(canvas.nativeCanvas, size.width, size.height, page, index, layout.pages.size, layout, book, settings)
        }
    }
}

@Composable
private fun ComicPageCanvas(session: ComicSession, index: Int, revision: Int, modifier: Modifier) {
    val bitmap by produceState<Bitmap?>(initialValue = null, session, index, revision, session.smartSplit) {
        // Never recycle a page bitmap manually: Compose may still hold the previous frame
        // that draws it, which crashes the render thread with "trying to use a recycled bitmap".
        value = withContext(Dispatchers.IO) { runCatching { session.render(index, 1600) }.getOrNull() }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        val image = bitmap
        if (image == null || image.isRecycled) {
            Txt("展开中…", color = Palette.Dim, size = 11.sp)
        } else {
            ComposeCanvas(Modifier.fillMaxSize()) {
                if (image.width <= 0 || image.height <= 0) return@ComposeCanvas
                val fit = fitPage(
                    sourceWidth = image.width, sourceHeight = image.height,
                    containerWidth = size.width.roundToInt(), containerHeight = size.height.roundToInt(),
                )
                if (fit.width <= 0 || fit.height <= 0) return@ComposeCanvas
                drawImage(
                    image = image.asImageBitmap(),
                    srcOffset = IntOffset.Zero, srcSize = IntSize(image.width, image.height),
                    dstOffset = IntOffset(fit.left, fit.top),
                    dstSize = IntSize(fit.width, fit.height), filterQuality = FilterQuality.High,
                )
            }
        }
    }
}
