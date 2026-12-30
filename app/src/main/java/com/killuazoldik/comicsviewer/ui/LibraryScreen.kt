package com.killuazoldik.comicsviewer.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.killuazoldik.comicsviewer.data.Book
import com.killuazoldik.comicsviewer.data.BookKind
import com.killuazoldik.comicsviewer.data.InkFolioState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LibraryScreen(state: InkFolioState) {
    var filter by remember { mutableStateOf("全部") }
    var query by remember { mutableStateOf("") }
    var rootPickerKind by remember { mutableStateOf<BookKind?>(null) }
    var pendingRootKind by remember { mutableStateOf<BookKind?>(null) }
    var storageGranted by remember { mutableStateOf(Environment.isExternalStorageManager()) }
    val storageGrantLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val granted = Environment.isExternalStorageManager()
        storageGranted = granted
        val requested = pendingRootKind
        pendingRootKind = null
        if (granted && requested != null) {
            rootPickerKind = requested
        } else if (requested != null) {
            state.message("尚未开启“所有文件访问权限”，无法读取文件夹")
        }
    }
    fun chooseRoot(kind: BookKind) {
        if (Environment.isExternalStorageManager()) {
            storageGranted = true
            rootPickerKind = kind
            return
        }
        pendingRootKind = kind
        val appContext = state.appContext
        val opened = runCatching {
            storageGrantLauncher.launch(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${appContext.packageName}"))
            )
            true
        }.getOrElse {
            runCatching {
                storageGrantLauncher.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }.isSuccess
        }
        state.message(
            if (opened) "请在系统设置中开启“所有文件访问权限”，授权后会自动选择路径"
            else "请在系统设置中允许 ComicsViewer 访问存储"
        )
    }
    val shown = state.books.filter { b ->
        val kindOk = filter == "全部" || (filter == "小说" && b.kind == BookKind.NOVEL) || (filter == "漫画" && b.kind == BookKind.COMIC)
        val queryOk = query.isBlank() || b.title.contains(query.trim(), true) || b.author.contains(query.trim(), true)
        kindOk && queryOk
    }.sortedByDescending { it.addedAt }

    ScreenBackdrop {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 18.dp)) {
            val compact = maxWidth < 850.dp
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(
                            Brush.linearGradient(listOf(Palette.Amber, Palette.AmberDeep))), contentAlignment = Alignment.Center) {
                            GlyphIcon(Glyph.BOOK, Color(0xFF2B2117), Modifier.size(20.dp), 1.8f)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Txt("COMICSVIEWER", size = 16.sp, weight = FontWeight.SemiBold, letterSpacing = 1.8.sp, family = FontFamily.Serif)
                            Txt("纸 间 · 阅 读 空 间", size = 9.sp, color = Palette.Muted, letterSpacing = 1.1.sp)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    InkTextField(query, { query = it }, "搜索书名或作者", Modifier.width(if (compact) 150.dp else 200.dp), Glyph.SEARCH)
                    Spacer(Modifier.width(10.dp))
                    CircleGlyphButton(Glyph.REFRESH, {
                        if (state.comicRoot.isNotBlank()) state.rescanComicRoot(announce = true)
                        if (state.novelRoot.isNotBlank()) state.rescanNovelRoot(announce = true)
                        if (state.comicRoot.isBlank() && state.novelRoot.isBlank()) {
                            state.message("书库已刷新 · ${state.books.size} 本藏书")
                        }
                    }, size = 38.dp, tint = Palette.Muted)
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxSize()) {
                    LibraryRail(state, compact)
                    Spacer(Modifier.width(20.dp))
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Txt(if (state.screen == "settings") "偏好设置" else "我的书架", size = 31.sp, weight = FontWeight.Medium, family = FontFamily.Serif, letterSpacing = 0.8.sp)
                                    Spacer(Modifier.width(10.dp))
                                    Txt("LIBRARY", size = 9.sp, color = Palette.Amber, letterSpacing = 2.1.sp, modifier = Modifier.padding(bottom = 6.dp))
                                }
                                Txt(if (state.screen == "settings") "让每一本书，都合你的心意。" else "在纸页之间，留一盏灯。", size = 12.sp, color = Palette.Muted, letterSpacing = 0.5.sp)
                            }
                            if (state.screen != "settings") {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    listOf("全部" to "${state.books.size}", "小说" to "小说", "漫画" to "漫画").forEach { (key, label) ->
                                        val selected = filter == key
                                        Box(Modifier.clip(RoundedCornerShape(50)).background(if (selected) Palette.Amber.copy(alpha = 0.16f) else Color.Transparent)
                                            .clickable { filter = key }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                            Txt(label, color = if (selected) Palette.Amber else Palette.Muted, size = 11.sp, weight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        if (state.screen == "settings") {
                            SettingsScreen(
                                state,
                                onChooseComicRoot = { chooseRoot(BookKind.COMIC) },
                                onChooseNovelRoot = { chooseRoot(BookKind.NOVEL) },
                                storageGranted = storageGranted,
                            )
                        } else {
                            if (shown.isEmpty()) {
                                EmptyLibrary(query.isNotBlank()) { query = ""; filter = "全部" }
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(132.dp),
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.spacedBy(15.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    items(shown, key = { it.id }) { book ->
                                        BookCard(state, book, { state.openBook(book) }, {
                                            state.removeBook(book)
                                            state.message("已从书架移除《${book.title}》，原文件未被删除")
                                        })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        state.toast?.let { Toast(it, Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp)) }
        rootPickerKind?.let { pickerKind ->
            Box(Modifier.fillMaxSize().background(Color(0xB3080A0F)).clickable { rootPickerKind = null })
            PicoStoragePicker(
                initialKind = pickerKind,
                busy = state.busy || state.scanning,
                onPickPath = { raw, _ ->
                    rootPickerKind = null
                    if (pickerKind == BookKind.COMIC) state.selectComicRoot(raw) else state.selectNovelRoot(raw)
                },
                onClose = { rootPickerKind = null },
                folderOnly = true,
            )
        }
    }
}

@Composable
private fun LibraryRail(state: InkFolioState, compact: Boolean) {
    GlassSurface(Modifier.width(if (compact) 68.dp else 186.dp).fillMaxHeight(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(if (compact) 9.dp else 12.dp)) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = if (compact) Alignment.CenterHorizontally else Alignment.Start) {
            Txt(if (compact) "书" else "书 房", color = Palette.Dim, size = 10.sp, letterSpacing = 1.6.sp, modifier = Modifier.padding(start = if (compact) 0.dp else 8.dp, top = 4.dp, bottom = 10.dp))
            RailItem(Glyph.GRID, "我的书架", state.screen == "library", compact) { state.screen = "library" }
            Spacer(Modifier.height(6.dp))
            RailItem(Glyph.SETTINGS, "偏好设置", state.screen == "settings", compact) { state.screen = "settings" }
            Spacer(Modifier.weight(1f))
            if (!compact) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(
                    Brush.linearGradient(listOf(Color(0xFF35302B), Color(0xFF25272C)))).padding(14.dp)) {
                    Column {
                        GlyphIcon(Glyph.SPARKLE, Palette.Amber, Modifier.size(19.dp))
                        Spacer(Modifier.height(8.dp))
                        Txt("慢读 · 深读", size = 13.sp, family = FontFamily.Serif, weight = FontWeight.Medium, letterSpacing = 1.sp)
                        Spacer(Modifier.height(5.dp))
                        Txt("把喧嚣留在书页之外。", color = Palette.Muted, size = 10.sp, lineHeight = 16.sp)
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.width(5.dp).height(5.dp).clip(CircleShape).background(Palette.Amber))
                            Spacer(Modifier.width(6.dp))
                            Txt("${state.books.count { it.kind == BookKind.NOVEL }} 本小说 · ${state.books.count { it.kind == BookKind.COMIC }} 本漫画", size = 10.sp, color = Palette.Muted)
                        }
                    }
                }
            } else {
                GlyphIcon(Glyph.BOOK, Palette.Dim, Modifier.size(20.dp).padding(bottom = 4.dp))
            }
        }
    }
}

@Composable
private fun RailItem(glyph: Glyph, label: String, selected: Boolean, compact: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(15.dp)
    val tint = if (selected) Palette.Amber else Palette.Muted
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (selected) Palette.Amber.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = if (compact) 0.dp else 11.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (compact) Arrangement.Center else Arrangement.Start,
    ) {
        GlyphIcon(glyph, tint, Modifier.size(20.dp), if (selected) 1.9f else 1.6f)
        if (!compact) { Spacer(Modifier.width(10.dp)); Txt(label, color = if (selected) Palette.Cream else Palette.Muted, size = 13.sp, weight = if (selected) FontWeight.Medium else FontWeight.Normal) }
    }
}

@Composable
private fun BookCard(state: InkFolioState, book: Book, onClick: () -> Unit, onRemove: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(145.dp).clip(RoundedCornerShape(17.dp))) {
            BookCover(state, book, Modifier.fillMaxSize())
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Tag(book.kind.label, if (book.kind == BookKind.NOVEL) Palette.Blue else Palette.Amber)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(26.dp).clip(CircleShape).background(Color(0x66101217)).border(1.dp, Color(0x22FFFFFF), CircleShape)
                    .clickable(onClick = onRemove), contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.TRASH, Palette.Cream.copy(alpha = 0.8f), Modifier.size(13.dp))
                }
            }
            Column(Modifier.align(Alignment.BottomStart).padding(13.dp)) {
                if (book.demo) {
                    Txt("EDITOR'S PICK", size = 8.sp, color = Palette.Cream.copy(alpha = 0.7f), letterSpacing = 1.3.sp, modifier = Modifier.padding(bottom = 5.dp))
                }
                Txt(book.title, color = Palette.Cream, size = if (book.title.length > 7) 18.sp else 23.sp,
                    weight = FontWeight.Medium, family = FontFamily.Serif, lineHeight = 25.sp, maxLines = 2, letterSpacing = 0.5.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Txt(book.title, color = Palette.Cream, size = 12.sp, weight = FontWeight.Medium, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Txt("${book.author} · ${book.format}", color = Palette.Dim, size = 10.sp, maxLines = 1)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val fraction = when {
                book.kind == BookKind.NOVEL -> (book.progress / 100f).coerceIn(0f, 1f)
                book.pageCount > 0 -> (book.progress.toFloat() / book.pageCount).coerceIn(0f, 1f)
                else -> 0f
            }
            Box(Modifier.weight(1f).height(2.5.dp).clip(RoundedCornerShape(50)).background(Color(0x24FFFFFF))) {
                Box(Modifier.fillMaxWidth(fraction.coerceAtLeast(if (book.progress > 0) 0.04f else 0f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(Palette.Amber.copy(alpha = 0.85f)))
            }
            Spacer(Modifier.width(7.dp))
            Txt(when {
                book.progress <= 0 -> "未读"
                book.kind == BookKind.NOVEL -> "${book.progress}%"
                else -> "P${book.progress + 1}"
            }, color = Palette.Dim, size = 9.sp)
        }
    }
}

@Composable
private fun BookCover(state: InkFolioState, book: Book, modifier: Modifier = Modifier) {
    val accent = Color(book.accent)
    val seed = (book.id.hashCode() and 0x7fffffff) % 100
    val cover by produceState<ImageBitmap?>(null, book.id, book.path, book.sizeBytes, book.pageCount) {
        value = withContext(Dispatchers.IO) {
            runCatching { state.repository.coverBitmap(book)?.asImageBitmap() }.getOrNull()
        }
    }
    Box(modifier.background(Brush.linearGradient(listOf(accent.copy(alpha = 0.95f), accent.copy(alpha = 0.56f), Color(0xFF171920))))) {
        val bitmap = cover
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = book.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                if (book.kind == BookKind.COMIC) {
                    drawCircle(Color.White.copy(alpha = 0.18f), w * 0.27f, Offset(w * 0.73f, h * 0.42f))
                    drawCircle(Color(0xFF1B2330).copy(alpha = 0.35f), w * 0.36f, Offset(w * 0.88f, h * 0.62f))
                    val path = Path().apply { moveTo(0f, h * 0.78f); lineTo(w * 0.34f, h * 0.48f); lineTo(w * 0.63f, h * 0.64f); lineTo(w, h * 0.24f); lineTo(w, h); lineTo(0f, h); close() }
                    drawPath(path, Color(0xFF17202D).copy(alpha = 0.38f))
                    for (i in 0..3) drawLine(Color.White.copy(alpha = 0.13f), Offset(w * (0.1f + i * 0.22f), h * 0.15f), Offset(w * (0.62f + i * 0.12f), h * 0.72f), 1.3f, StrokeCap.Round)
                    drawArc(Color.White.copy(alpha = 0.34f), 190f, 115f, false, Offset(w * 0.49f, h * 0.04f), Size(w * 0.46f, w * 0.46f), style = Stroke(1.6f))
                } else {
                    drawCircle(Color.White.copy(alpha = 0.13f), w * 0.33f, Offset(w * 0.72f, h * 0.35f))
                    drawArc(Color.White.copy(alpha = 0.32f), 155f, 150f, false, Offset(w * 0.26f, h * 0.04f), Size(w * 0.86f, w * 0.86f), style = Stroke(1.4f))
                    drawArc(Color(0xFFF5D4A7).copy(alpha = 0.38f), 20f, 75f, false, Offset(w * 0.1f, h * 0.03f), Size(w * 0.78f, w * 0.78f), style = Stroke(1.2f))
                    for (i in 0..6) {
                        val x = w * (0.14f + ((seed * (i + 3) * 17) % 70) / 100f)
                        val y = h * (0.1f + ((seed * (i + 2) * 11) % 50) / 100f)
                        drawCircle(Color.White.copy(alpha = 0.4f + (i % 2) * 0.25f), if (i % 2 == 0) 2f else 1.1f, Offset(x, y))
                    }
                }
                drawLine(Color.White.copy(alpha = 0.28f), Offset(w * 0.14f, 0f), Offset(w * 0.14f, h), 1f)
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x22101217), Color(0xAA111318)))))
        Box(Modifier.width(3.dp).fillMaxHeight().background(Color.Black.copy(alpha = 0.15f)))
    }
}

@Composable
private fun BoxScope.Toast(text: String, modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(50)).background(Color(0xF02B303B)).border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(50))
        .padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(Palette.Amber))
        Spacer(Modifier.width(9.dp))
        Txt(text, color = Palette.Cream, size = 12.sp)
    }
}

@Composable
private fun EmptyLibrary(searching: Boolean, clear: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(top = 52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(66.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF242A35)).border(1.dp, Palette.Hairline, RoundedCornerShape(22.dp)), contentAlignment = Alignment.Center) {
            GlyphIcon(if (searching) Glyph.SEARCH else Glyph.BOOK, Palette.Amber, Modifier.size(28.dp))
        }
        Spacer(Modifier.height(16.dp))
        Txt(if (searching) "没有找到这本书" else "这一格书架空着", size = 19.sp, family = FontFamily.Serif, color = Palette.Cream)
        Spacer(Modifier.height(6.dp))
        Txt(if (searching) "换一个关键词，或者回到全部藏书。" else "到偏好设置里设置小说或漫画路径，开始你的下一段阅读。", size = 12.sp, color = Palette.Muted)
        Spacer(Modifier.height(14.dp))
        if (searching) PillButton("清除搜索", clear, leading = Glyph.CLOSE)
    }
}
