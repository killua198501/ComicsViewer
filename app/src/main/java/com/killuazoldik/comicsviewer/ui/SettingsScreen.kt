package com.killuazoldik.comicsviewer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.killuazoldik.comicsviewer.data.Book
import com.killuazoldik.comicsviewer.data.BookKind
import com.killuazoldik.comicsviewer.data.INK_TONES
import com.killuazoldik.comicsviewer.data.InkFolioState
import com.killuazoldik.comicsviewer.data.PAPER_TONES
import com.killuazoldik.comicsviewer.data.READER_FONTS
import com.killuazoldik.comicsviewer.data.ReaderSettings
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: InkFolioState,
    onChooseComicRoot: () -> Unit = {},
    onChooseNovelRoot: () -> Unit = {},
    storageGranted: Boolean = true,
) {
    val settings = state.settings
    val scroll = rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val twoColumns = maxWidth >= 620.dp
        if (twoColumns) {
            Row(Modifier.fillMaxSize().verticalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f).padding(bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    RootSettingsCard(state, BookKind.COMIC, onChooseComicRoot, storageGranted)
                    RootSettingsCard(state, BookKind.NOVEL, onChooseNovelRoot, storageGranted)
                    AppearanceSettingsCard(state, settings)
                    TypographyPreviewCard(settings)
                    PaperSettingsCard(state, settings)
                    InkWashCard(state, settings)
                    FontCard(state, settings)
                }
                Column(Modifier.weight(1f).padding(bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    TypographySizeCard(state, settings)
                    RhythmSettingsCard(state, settings)
                    ComicSettingsCard(state, settings)
                    SettingCard(Glyph.INFO, "关于你的阅读空间", "所有藏书索引与偏好只保存在本机") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlyphIcon(Glyph.SPARKLE, Palette.Amber, Modifier.size(19.dp))
                            Spacer(Modifier.width(9.dp))
                            Txt("COMICSVIEWER 1.0  ·  PICO OS 6", color = Palette.Muted, size = 11.sp, letterSpacing = 0.3.sp)
                            Spacer(Modifier.weight(1f))
                            PillButton("恢复默认", { state.updateSettings { ReaderSettings() } }, height = 32.dp)
                        }
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                RootSettingsCard(state, BookKind.COMIC, onChooseComicRoot, storageGranted)
                RootSettingsCard(state, BookKind.NOVEL, onChooseNovelRoot, storageGranted)
                AppearanceSettingsCard(state, settings)
                TypographyPreviewCard(settings)
                PaperSettingsCard(state, settings)
                InkWashCard(state, settings)
                FontCard(state, settings)
                TypographySizeCard(state, settings)
                RhythmSettingsCard(state, settings)
                ComicSettingsCard(state, settings)
                PillButton("恢复默认", { state.updateSettings { ReaderSettings() } }, height = 34.dp)
            }
        }
    }
}

/** Slim, translucent inspector shown over the live book while reading. */
@Composable
fun ReaderSettingsPanel(state: InkFolioState, book: Book, modifier: Modifier = Modifier, onClose: () -> Unit) {
    val settings = state.settings
    val comic = book.kind == com.killuazoldik.comicsviewer.data.BookKind.COMIC
    val visual = comic || book.source == com.killuazoldik.comicsviewer.data.BookSource.PDF || book.source == com.killuazoldik.comicsviewer.data.BookSource.IMAGES
    GlassSurface(modifier = modifier.width(302.dp).fillMaxHeight(), shape = RoundedCornerShape(24.dp), color = Color(0xF21A1E27), borderColor = Color(0x22FFFFFF), contentPadding = PaddingValues(0.dp)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 15.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Txt("阅读设置", color = Palette.Cream, size = 16.sp, weight = FontWeight.Medium, family = FontFamily.Serif, letterSpacing = 1.sp)
                    Txt("即时生效 · 自动保存", color = Palette.Muted, size = 10.sp, letterSpacing = 0.4.sp)
                }
                CircleGlyphButton(Glyph.CLOSE, onClose, size = 32.dp, background = Color(0x16FFFFFF), borderColor = Color(0x18FFFFFF))
            }
            SoftDivider()
            PanelLabel("页面显示")
            PageLayoutChoices(state, settings, compact = true)
            Spacer(Modifier.height(2.dp))
            if (!visual) {
                PanelLabel("纸色")
                PaperSwatches(state, settings)
                PanelLabel("字色")
                InkSwatches(state, settings)
                PanelLabel("字体")
                FontChoices(state, settings)
                SizeSlider(state, settings)
            }
            PanelLabel("节奏")
            RhythmToggles(state, settings, compact = true)
            PanelLabel(if (comic) "漫画阅读" else "阅读方向")
            if (comic) {
                ToggleLine("智能分屏", "PDF 保持整页；仅竖长图片按 1.45 倍切成两页", settings.smartSplit) { on -> state.updateSettings { it.copy(smartSplit = on) } }
                ToggleLine("漫画从右向左", "日漫请开启，国漫与欧美漫画可关闭", settings.comicDirectionRtl) { on -> state.updateSettings { it.copy(comicDirectionRtl = on) } }
            } else {
                ToggleLine("从右向左排版", "适用于阿拉伯语、希伯来语等 RTL 书籍", settings.readingDirectionRtl) { on -> state.updateSettings { it.copy(readingDirectionRtl = on) } }
                if (!visual) {
                    ToggleLine("显示书眉页码", "在纸页顶部与页脚保留雅致细节", settings.showPageNumber) { on -> state.updateSettings { it.copy(showPageNumber = on) } }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun AppearanceSettingsCard(state: InkFolioState, settings: ReaderSettings) {
    SettingCard(Glyph.PAGE, "页面显示", "即时生效 · 自动保存 · 保持阅读位置") {
        PageLayoutChoices(state, settings)
        Spacer(Modifier.height(10.dp))
        Txt(
            if (settings.singlePage) "当前 · 单页显示：一次专注读一页，内容等比适配可用阅读框"
            else "当前 · 双页显示：两页左右并排；跨页画幅与高大分页独自适配",
            color = Palette.Muted, size = 11.sp,
        )
    }
}

@Composable
private fun PageLayoutChoices(state: InkFolioState, settings: ReaderSettings, compact: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Triple("单页显示", "一页占满阅读框", Glyph.PAGE),
            Triple("双页显示", "两页左右并排", Glyph.DUAL),
        ).forEachIndexed { index, (title, detail, glyph) ->
            val singlePage = index == 0
            val selected = settings.singlePage == singlePage
            val shape = RoundedCornerShape(if (compact) 14.dp else 16.dp)
            Column(
                Modifier.weight(1f).clip(shape)
                    .background(if (selected) Palette.Amber.copy(alpha = 0.16f) else Color(0x0FFFFFFF))
                    .border(if (selected) 1.5.dp else 1.dp, if (selected) Palette.Amber.copy(alpha = 0.72f) else Palette.Hairline, shape)
                    .clickable { state.updateSettings { it.copy(singlePage = singlePage) } }
                    .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = if (compact) 8.dp else 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphIcon(glyph, if (selected) Palette.Amber else Palette.Muted, Modifier.size(if (compact) 15.dp else 17.dp))
                    Spacer(Modifier.width(6.dp))
                    Txt(title, color = if (selected) Palette.Amber else Palette.Cream, size = if (compact) 11.sp else 12.sp, weight = FontWeight.Medium)
                    if (selected) {
                        Spacer(Modifier.weight(1f))
                        GlyphIcon(Glyph.CHECK, Palette.Amber, Modifier.size(13.dp), 2f)
                    }
                }
                Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
                Txt(detail, color = Palette.Dim, size = if (compact) 9.sp else 10.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun TypographyPreviewCard(settings: ReaderSettings) {
    val paper = Color(PAPER_TONES.getOrElse(settings.paperIndex) { PAPER_TONES[1] }.argb.toInt())
    val ink = Color(INK_TONES.getOrElse(settings.inkIndex) { INK_TONES[0] }.argb.toInt())
    val family = when (settings.fontIndex) { 0, 1 -> FontFamily.Serif; 2 -> FontFamily.SansSerif; else -> FontFamily.Default }
    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = Color(0xCC1C2029), contentPadding = PaddingValues(12.dp)) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(paper).padding(horizontal = 22.dp, vertical = 20.dp)) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(18.dp).height(1.dp).background(ink.copy(alpha = 0.4f)))
                    Spacer(Modifier.width(8.dp))
                    Txt("纸 间 试 读", color = ink.copy(alpha = 0.55f), size = 9.sp, letterSpacing = 2.sp)
                }
                Spacer(Modifier.height(13.dp))
                Txt("万卷古今消永日，\n一窗昏晓送流年。", color = ink, size = 24.sp, family = family, weight = FontWeight.Medium, lineHeight = 36.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(11.dp))
                Txt("灯下展卷，字句之间，自有一方安静天地。", color = ink.copy(alpha = 0.72f), size = 11.sp, family = family, lineHeight = 19.sp)
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(1.dp).background(ink.copy(alpha = 0.18f)))
                    Spacer(Modifier.width(9.dp))
                    Txt("1  /  12", color = ink.copy(alpha = 0.48f), size = 9.sp, letterSpacing = 1.sp)
                    Spacer(Modifier.width(9.dp))
                    Box(Modifier.weight(1f).height(1.dp).background(ink.copy(alpha = 0.18f)))
                }
            }
        }
    }
}

@Composable
private fun SettingCard(glyph: Glyph, title: String, hint: String = "", content: @Composable () -> Unit) {
    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Color(0xC71B2029), contentPadding = PaddingValues(16.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(glyph, Palette.Amber, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Txt(title, color = Palette.Cream, size = 14.sp, weight = FontWeight.Medium, letterSpacing = 0.3.sp)
                if (hint.isNotBlank()) {
                    Spacer(Modifier.weight(1f))
                    Txt(hint, color = Palette.Dim, size = 10.sp, maxLines = 1)
                }
            }
            Spacer(Modifier.height(13.dp))
            content()
        }
    }
}

@Composable
private fun RootSettingsCard(
    state: InkFolioState,
    kind: BookKind,
    onChoose: () -> Unit,
    storageGranted: Boolean,
) {
    val comic = kind == BookKind.COMIC
    val root = if (comic) state.comicRoot else state.novelRoot
    val scanning = state.scanningKind == kind
    val label = if (comic) "漫画路径" else "小说路径"
    SettingCard(Glyph.FOLDER, label, "自动读取 · 保留原文件名") {
        Column {
            Txt(
                if (root.isBlank()) "尚未设置$label" else "当前 · $root",
                color = if (root.isBlank()) Palette.Muted else Palette.Cream, size = 11.sp, lineHeight = 16.sp,
            )
            Spacer(Modifier.height(5.dp))
            Txt(
                if (comic) {
                    "递归读取该路径下所有子文件夹里的 PDF、CBZ、ZIP 与图片；文件夹名和文件名就是书架标题，并自动生成缩略图。移除或新增文件后点“重新扫描”即可同步。"
                } else {
                    "递归读取该路径下所有子文件夹里的 TXT、MD、HTML、EPUB、DOCX、FB2、RTF 与 PDF；文件名保留原样（含扩展名），PDF 自动生成缩略图。移除或新增文件后点“重新扫描”即可同步。"
                },
                color = Palette.Dim, size = 10.sp, lineHeight = 15.sp,
            )
            if (root.isNotBlank() && !storageGranted) {
                Spacer(Modifier.height(6.dp))
                Txt(
                    "未开启“所有文件访问权限”，无法读取该路径。请点“更换路径”按系统提示授权。",
                    color = Palette.Amber, size = 10.sp, lineHeight = 15.sp,
                )
            }
            Spacer(Modifier.height(11.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PillButton(
                    if (root.isBlank()) "选择路径" else "更换路径",
                    onChoose, leading = Glyph.FOLDER, primary = root.isBlank(), height = 32.dp,
                )
                if (root.isNotBlank()) {
                    PillButton(
                        if (scanning) "扫描中…" else "重新扫描",
                        { if (comic) state.rescanComicRoot(announce = true) else state.rescanNovelRoot(announce = true) },
                        leading = Glyph.REFRESH, enabled = !state.scanning, height = 32.dp,
                    )
                    PillButton("清除", { if (comic) state.clearComicRoot() else state.clearNovelRoot() }, height = 32.dp)
                }
            }
            if (scanning) {
                Spacer(Modifier.height(8.dp))
                Txt(
                    if (comic) "正在扫描漫画文件夹并生成缩略图…" else "正在扫描小说文件夹并生成缩略图…",
                    color = Palette.Amber, size = 10.sp,
                )
            }
        }
    }
}

@Composable
private fun PaperSettingsCard(state: InkFolioState, settings: ReaderSettings) {
    SettingCard(Glyph.PALETTE, "纸张颜色", "像挑选一本装帧考究的纸书") {
        PaperSwatches(state, settings)
        Spacer(Modifier.height(11.dp))
        Txt("当前 · ${PAPER_TONES.getOrElse(settings.paperIndex) { PAPER_TONES[1] }.name}", color = Palette.Muted, size = 11.sp)
    }
}

@Composable
private fun InkWashCard(state: InkFolioState, settings: ReaderSettings) {
    SettingCard(Glyph.PLAY, "字体颜色", "墨色深浅，影响一页纸的气质") {
        InkSwatches(state, settings)
        Spacer(Modifier.height(11.dp))
        Txt("当前 · ${INK_TONES.getOrElse(settings.inkIndex) { INK_TONES[0] }.name}", color = Palette.Muted, size = 11.sp)
    }
}

@Composable
private fun FontCard(state: InkFolioState, settings: ReaderSettings) {
    SettingCard(Glyph.TYPE, "字体", "随内容排版，可随时替换") {
        FontChoices(state, settings)
        Spacer(Modifier.height(10.dp))
        Txt("全部为开源字体或系统自带字体，离线可用。", color = Palette.Dim, size = 10.sp, lineHeight = 15.sp)
    }
}

@Composable
private fun TypographySizeCard(state: InkFolioState, settings: ReaderSettings) {
    SettingCard(Glyph.SUN, "字号与行距", "重新编排整本书，不会丢失阅读位置") {
        SizeSlider(state, settings)
    }
}

@Composable
private fun RhythmSettingsCard(state: InkFolioState, settings: ReaderSettings) {
    SettingCard(Glyph.AUTO, "翻页与节奏", "书页会轻轻翻过，不必抬手") {
        RhythmToggles(state, settings, compact = false)
    }
}

@Composable
private fun ComicSettingsCard(state: InkFolioState, settings: ReaderSettings) {
    SettingCard(Glyph.SPLIT, "漫画阅读", "为条漫与日漫分别准备的细节") {
        ToggleLine("自动分割上下页", "PDF 保持原页；仅高度达到宽度约 1.45 倍的竖长图拆成上下两页", settings.smartSplit) { on -> state.updateSettings { it.copy(smartSplit = on) } }
        Spacer(Modifier.height(4.dp))
        ToggleLine("漫画从右向左", "开启后，右侧画页先读；关闭则为从左向右", settings.comicDirectionRtl) { on -> state.updateSettings { it.copy(comicDirectionRtl = on) } }
        Spacer(Modifier.height(4.dp))
        ToggleLine("小说从右向左排版", "用于 RTL 语言文档", settings.readingDirectionRtl) { on -> state.updateSettings { it.copy(readingDirectionRtl = on) } }
    }
}

@Composable
private fun PaperSwatches(state: InkFolioState, settings: ReaderSettings) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PAPER_TONES.forEachIndexed { index, tone ->
            val color = Color(tone.argb.toInt())
            val selected = settings.paperIndex == index
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(39.dp).clip(CircleShape).background(color)
                    .border(2.dp, if (selected) Palette.Amber else Color(0x22FFFFFF), CircleShape)
                    .clickable { state.updateSettings { it.copy(paperIndex = index) } }, contentAlignment = Alignment.Center) {
                    if (selected) GlyphIcon(Glyph.CHECK, if (index >= 3) Palette.Cream else Palette.Ink, Modifier.size(17.dp), 2.2f)
                }
                Spacer(Modifier.height(6.dp))
                Txt(tone.name, color = if (selected) Palette.Amber else Palette.Muted, size = 10.sp, weight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun InkSwatches(state: InkFolioState, settings: ReaderSettings) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        INK_TONES.forEachIndexed { index, tone ->
            val color = Color(tone.argb.toInt())
            val selected = settings.inkIndex == index
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(39.dp).clip(CircleShape).background(color)
                    .border(2.dp, if (selected) Palette.Amber else Color(0x22FFFFFF), CircleShape)
                    .clickable { state.updateSettings { it.copy(inkIndex = index) } }, contentAlignment = Alignment.Center) {
                    if (selected) GlyphIcon(Glyph.CHECK, if (index >= 3) Palette.Ink else Palette.Cream, Modifier.size(17.dp), 2.2f)
                }
                Spacer(Modifier.height(6.dp))
                Txt(tone.name, color = if (selected) Palette.Amber else Palette.Muted, size = 10.sp, weight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun FontChoices(state: InkFolioState, settings: ReaderSettings) {
    val labels = listOf("文楷", "宋体", "黑体", "系统")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        READER_FONTS.forEachIndexed { index, font ->
            val selected = settings.fontIndex == index
            val shape = RoundedCornerShape(50)
            Box(Modifier.weight(1f).clip(shape).background(if (selected) Palette.Amber.copy(alpha = 0.18f) else Color(0x0FFFFFFF))
                .border(1.dp, if (selected) Palette.Amber.copy(alpha = 0.55f) else Palette.Hairline, shape)
                .clickable { state.updateSettings { it.copy(fontIndex = index) } }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                Txt(labels[index], color = if (selected) Palette.Amber else Palette.Muted, size = 11.sp, weight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SizeSlider(state: InkFolioState, settings: ReaderSettings) {
    InkSlider("字号", "${settings.fontSize.roundToInt()} pt", settings.fontSize, 14f..36f) { value ->
        state.updateSettings { it.copy(fontSize = value) }
    }
    Spacer(Modifier.height(8.dp))
    InkSlider("行距", "${"%.2f".format(settings.lineSpacing)} 倍", settings.lineSpacing, 1.25f..2.25f) { value ->
        state.updateSettings { it.copy(lineSpacing = (value * 100f).roundToInt() / 100f) }
    }
}

@Composable
private fun RhythmToggles(state: InkFolioState, settings: ReaderSettings, compact: Boolean) {
    ToggleLine("翻页动画", if (settings.pageAnimation) "轻巧的书页翻动 · ${settings.animationMs} ms" else "直接切入下一页", settings.pageAnimation) { on ->
        state.updateSettings { it.copy(pageAnimation = on) }
    }
    if (settings.pageAnimation) {
        InkSlider("动画时长", "${settings.animationMs} ms", settings.animationMs.toFloat(), 160f..1000f) { value ->
            state.updateSettings { it.copy(pageAnimation = true, animationMs = (value / 20f).roundToInt() * 20) }
        }
    }
    Spacer(Modifier.height(4.dp))
    ToggleLine("自动翻页", if (settings.autoPage) "每 ${settings.autoSeconds} 秒翻到下一页 · 到卷末自动停下" else "在阅读页顶部也能随时开启", settings.autoPage) { on ->
        state.updateSettings { it.copy(autoPage = on) }
    }
    if (settings.autoPage || !compact) {
        InkSlider("翻页间隔", "${settings.autoSeconds} 秒", settings.autoSeconds.toFloat(), 2f..30f) { value ->
            state.updateSettings { it.copy(autoSeconds = value.roundToInt()) }
        }
    }
}

@Composable
private fun PanelLabel(text: String) {
    Txt(text, color = Palette.Muted, size = 10.sp, letterSpacing = 1.2.sp, weight = FontWeight.Medium)
}

@Composable
private fun ToggleLine(label: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onChange(!checked) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Txt(label, color = Palette.Cream, size = 12.sp, weight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Txt(subtitle, color = Palette.Dim, size = 10.sp, lineHeight = 14.sp)
        }
        MiniToggle(checked) { onChange(it) }
    }
}

@Composable
private fun MiniToggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(50)
    Canvas(Modifier.width(38.dp).height(22.dp).clip(shape).background(if (checked) Palette.Amber else Color(0x2AFFFFFF))
        .border(1.dp, if (checked) Color.Transparent else Color(0x20FFFFFF), shape).clickable { onChange(!checked) }) {
        val radius = size.height / 2f - 3.dp.toPx()
        val cx = if (checked) size.width - radius - 3.dp.toPx() else radius + 3.dp.toPx()
        drawCircle(if (checked) Color(0xFF2A1E13) else Palette.Cream, radius, Offset(cx, size.height / 2f))
    }
}

@Composable
private fun InkSlider(label: String, valueLabel: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(label, color = Palette.Muted, size = 11.sp)
            Spacer(Modifier.weight(1f))
            Txt(valueLabel, color = Palette.Amber, size = 11.sp, weight = FontWeight.Medium)
        }
        val span = range.endInclusive - range.start
        val progress = ((value - range.start) / span).coerceIn(0f, 1f)
        Canvas(Modifier.fillMaxWidth().height(30.dp)
            .pointerInput(range) {
                detectDragGestures(onDragStart = { pos ->
                    onChange((range.start + (pos.x / size.width).coerceIn(0f, 1f) * span))
                }, onDrag = { change, _ ->
                    change.consume()
                    onChange((range.start + (change.position.x / size.width).coerceIn(0f, 1f) * span))
                })
            }
            .pointerInput(range) {
                detectTapGestures { pos ->
                    onChange((range.start + (pos.x / size.width).coerceIn(0f, 1f) * span))
                }
            }) {
            val cy = size.height / 2f
            val trackH = 4.dp.toPx()
            val xStart = 7.dp.toPx()
            val xEnd = size.width - 7.dp.toPx()
            drawRoundRect(Color(0x26FFFFFF), Offset(xStart, cy - trackH / 2f), Size(xEnd - xStart, trackH), CornerRadius(trackH / 2f))
            val thumbX = xStart + (xEnd - xStart) * progress
            drawRoundRect(Palette.Amber, Offset(xStart, cy - trackH / 2f), Size(thumbX - xStart, trackH), CornerRadius(trackH / 2f))
            drawCircle(Color(0x33E7AE72), 10.dp.toPx(), Offset(thumbX, cy))
            drawCircle(Palette.Amber, 6.dp.toPx(), Offset(thumbX, cy))
        }
    }
}
