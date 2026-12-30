package com.killuazoldik.comicsviewer.ui

import android.os.Environment
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.killuazoldik.comicsviewer.data.BookKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val pickerImageExt = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif", "avif")
private val pickerNovelExt = setOf("txt", "md", "markdown", "html", "htm", "xhtml", "epub", "docx", "fb2", "rtf", "pdf")
private val pickerComicExt = pickerImageExt + setOf("pdf", "cbz", "zip")

private data class StorageEntry(
    val file: File,
    val isDirectory: Boolean,
) {
    val name: String get() = file.name
    val ext: String get() = file.extension.lowercase(Locale.ROOT)
}

private fun storageRoot(): File = runCatching { Environment.getExternalStorageDirectory().canonicalFile }
    .getOrElse { File("/sdcard").canonicalFile }

private fun listStorage(dir: File, kind: BookKind, foldersOnly: Boolean = false): List<StorageEntry> {
    val accepted = if (kind == BookKind.COMIC) pickerComicExt else pickerNovelExt
    val children = dir.listFiles() ?: throw SecurityException("没有读取权限，请开启“所有文件访问权限”")
    val files = children.mapNotNull { file ->
        val name = file.name
        if (name.startsWith(".")) return@mapNotNull null
        when {
            file.isDirectory -> return@mapNotNull runCatching {
                if (file.canRead()) StorageEntry(file, true) else null
            }.getOrNull()
            !foldersOnly && file.isFile && file.extension.lowercase(Locale.ROOT) in accepted -> StorageEntry(file, false)
            else -> null
        }
    }
    // Folders first, then natural filename order. This makes large PICO folders easy to scan
    // with a controller ray while keeping numbered comic pages in a predictable order.
    return files.sortedWith { a, b ->
        if (a.isDirectory != b.isDirectory) (if (a.isDirectory) -1 else 1)
        else naturalNameCompare(a.name, b.name)
    }
}

private fun naturalNameCompare(a: String, b: String): Int {
    val ca = a.lowercase(Locale.ROOT)
    val cb = b.lowercase(Locale.ROOT)
    val partsA = Regex("\\d+|\\D+").findAll(ca).map { it.value }.toList()
    val partsB = Regex("\\d+|\\D+").findAll(cb).map { it.value }.toList()
    for (i in 0 until minOf(partsA.size, partsB.size)) {
        val x = partsA[i]
        val y = partsB[i]
        val nx = x.toBigIntegerOrNull()
        val ny = y.toBigIntegerOrNull()
        val compared = if (nx != null && ny != null) nx.compareTo(ny) else x.compareTo(y)
        if (compared != 0) return compared
    }
    return if (partsA.size != partsB.size) partsA.size.compareTo(partsB.size) else ca.compareTo(cb)
}

private fun readableSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024f * 1024f))
    bytes >= 1024L -> String.format(Locale.ROOT, "%.0f KB", bytes / 1024f)
    else -> "$bytes B"
}

/**
 * An in-window, controller-friendly view of the PICO shared storage. Importing from here
 * records the real file path, so the selected source stays in place and is never copied.
 */
@Composable
fun BoxScope.PicoStoragePicker(
    initialKind: BookKind,
    busy: Boolean,
    onPickPath: (String, BookKind) -> Unit,
    onClose: () -> Unit,
    folderOnly: Boolean = false,
) {
    val root = remember { storageRoot() }
    var kind by remember(initialKind) { mutableStateOf(initialKind) }
    var currentDir by remember { mutableStateOf(root) }
    var entries by remember { mutableStateOf(emptyList<StorageEntry>()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentDir, kind, folderOnly) {
        loading = true
        error = null
        runCatching { withContext(Dispatchers.IO) { listStorage(currentDir, kind, folderOnly) } }
            .onSuccess { entries = it }
            .onFailure {
                entries = emptyList()
                error = it.message ?: "无法读取这个文件夹"
            }
        loading = false
    }

    val parent = currentDir.parentFile?.takeIf { it == root || runCatching { it.canonicalPath.startsWith(root.canonicalPath + File.separator) }.getOrDefault(false) }
    val relative = runCatching { currentDir.relativeTo(root).invariantSeparatorsPath }.getOrElse { "" }
    val displayPath = if (relative.isBlank() || relative == ".") "/" else "/$relative"
    val canImportFolder = !busy && currentDir != root
    val kindLabel = if (kind == BookKind.COMIC) "漫画" else "小说"

    GlassSurface(
        Modifier.align(Alignment.Center).widthIn(max = 840.dp).fillMaxWidth(0.94f).heightIn(min = 420.dp, max = 600.dp),
        shape = RoundedCornerShape(28.dp), color = Color(0xFF1D212A), contentPadding = PaddingValues(22.dp),
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(Palette.Amber.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) { GlyphIcon(Glyph.FOLDER, Palette.Amber, Modifier.size(20.dp)) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Txt(
                        if (folderOnly) "选择${kindLabel}路径" else "选择 PICO 存储位置",
                        size = 21.sp, weight = FontWeight.Medium, letterSpacing = 0.5.sp,
                    )
                    Txt(
                        if (folderOnly) "进入${kindLabel}根目录后确认；将递归读取所有子文件夹，原文件留在原处"
                        else "点选文件直接读取，或进入文件夹后整册读取；原文件留在原处",
                        size = 10.5.sp, color = Palette.Muted, maxLines = 1,
                    )
                }
                if (!folderOnly) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        PickerKindChip("按小说", Glyph.BOOK, kind == BookKind.NOVEL) { kind = BookKind.NOVEL }
                        PickerKindChip("按漫画", Glyph.COMIC, kind == BookKind.COMIC) { kind = BookKind.COMIC }
                    }
                }
                Spacer(Modifier.width(10.dp))
                CircleGlyphButton(Glyph.CLOSE, onClose, size = 34.dp, tint = Palette.Muted)
            }
            Spacer(Modifier.height(14.dp))

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF151820))
                    .border(1.dp, Palette.Hairline, RoundedCornerShape(16.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleGlyphButton(
                    Glyph.BACK, { parent?.let { currentDir = it } }, size = 32.dp,
                    tint = if (parent != null) Palette.Cream else Palette.Dim.copy(alpha = 0.4f),
                    background = Color(0x12FFFFFF), borderColor = Color(0x16FFFFFF),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Txt("PICO 存储  ›  当前文件夹", size = 9.sp, color = Palette.Amber, letterSpacing = 0.5.sp)
                    Spacer(Modifier.height(2.dp))
                    Txt(displayPath, size = 13.sp, color = Palette.Cream, weight = FontWeight.Medium, maxLines = 1)
                }
                Txt(if (loading) "读取中" else "${entries.size} 项", size = 10.sp, color = Palette.Muted)
            }
            Spacer(Modifier.height(10.dp))

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading -> PickerNotice("正在查看这个文件夹…")
                    error != null -> PickerNotice("无法读取：${error.orEmpty()}")
                    entries.isEmpty() -> PickerNotice(
                        if (folderOnly) "这里没有子文件夹；可直接选择当前文件夹作为${kindLabel}路径。"
                        else if (kind == BookKind.COMIC) "这里没有可读取的漫画、图片或 PDF。请返回上一级文件夹。"
                        else "这里没有可读取的小说、文档或 PDF。请返回上一级文件夹。"
                    )
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(220.dp),
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(entries, key = { it.file.absolutePath }) { entry ->
                            StorageEntryCard(entry, enabled = !busy) {
                                if (entry.isDirectory) {
                                    currentDir = entry.file
                                } else {
                                    onPickPath(entry.file.absolutePath, kind)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            SoftDivider()
            Spacer(Modifier.height(11.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Txt(
                        if (folderOnly) {
                            if (kind == BookKind.COMIC) "漫画路径：自动读取所有子文件夹中的 PDF、CBZ、ZIP 与图片"
                            else "小说路径：自动读取所有子文件夹中的 TXT、EPUB、DOCX、PDF 等"
                        }
                        else if (kind == BookKind.COMIC) "漫画模式：图片、PDF、CBZ、ZIP" else "小说模式：TXT、EPUB、DOCX、PDF 等",
                        size = 10.sp, color = Palette.Cream.copy(alpha = 0.82f),
                    )
                    Spacer(Modifier.height(3.dp))
                    Txt(
                        if (currentDir == root) {
                            if (folderOnly) "请先进入一个文件夹，再设为${kindLabel}路径" else "请先进入一个文件夹，再选择整册读取"
                        } else if (folderOnly) {
                            "递归读取 ${displayPath} 及其所有子文件夹，不复制到应用私有目录"
                        } else {
                            "读取 ${displayPath} 中的全部内容，不复制到应用私有目录"
                        },
                        size = 9.5.sp, color = Palette.Muted, maxLines = 1,
                    )
                }
                Spacer(Modifier.width(12.dp))
                PillButton(
                    if (busy) "正在读取…" else if (folderOnly) "设为${kindLabel}路径" else "读取当前文件夹",
                    { onPickPath(currentDir.absolutePath, kind) },
                    leading = Glyph.CHECK, primary = true, enabled = canImportFolder, height = 36.dp,
                )
            }
        }
    }
}

@Composable
private fun PickerKindChip(text: String, glyph: Glyph, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val tint = if (selected) Color(0xFF2A1E13) else Palette.Muted
    Row(
        Modifier.clip(shape).background(if (selected) Palette.Amber else Color(0x12FFFFFF))
            .border(1.dp, if (selected) Color.Transparent else Palette.Hairline, shape)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(glyph, tint, Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Txt(text, color = tint, size = 11.sp, weight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun PickerNotice(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GlyphIcon(Glyph.FOLDER, Palette.Dim, Modifier.size(28.dp))
            Spacer(Modifier.height(10.dp))
            Txt(text, color = Palette.Muted, size = 12.sp)
        }
    }
}

@Composable
private fun StorageEntryCard(entry: StorageEntry, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(15.dp)
    val tint = if (entry.isDirectory) Palette.Amber else Palette.Blue
    Row(
        Modifier.fillMaxWidth().height(54.dp).clip(shape).background(Color(0x0FFFFFFF))
            .border(1.dp, Palette.Hairline, shape).clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) { GlyphIcon(if (entry.isDirectory) Glyph.FOLDER else Glyph.PAGE, tint, Modifier.size(17.dp)) }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Txt(entry.name, color = Palette.Cream, size = 12.sp, weight = FontWeight.Medium, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Txt(
                if (entry.isDirectory) "文件夹 · 点按进入"
                else "${entry.ext.uppercase(Locale.ROOT)} · ${readableSize(entry.file.length())} · 点按原位读取",
                color = Palette.Muted, size = 9.5.sp, maxLines = 1,
            )
        }
        GlyphIcon(if (entry.isDirectory) Glyph.CHEVRON else Glyph.IMPORT, tint.copy(alpha = 0.86f), Modifier.size(16.dp))
    }
}
