package com.killuazoldik.comicsviewer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

object Palette {
    val Night = Color(0xFF111319)
    val NightSoft = Color(0xFF181B23)
    val Panel = Color(0xFF20242E)
    val PanelHigh = Color(0xFF2A2F3C)
    val Paper = Color(0xFFF4EEDF)
    val Cream = Color(0xFFEDE4D2)
    val Ink = Color(0xFF22252B)
    val Muted = Color(0xFFA6A7B1)
    val Dim = Color(0xFF747986)
    val Amber = Color(0xFFE7AE72)
    val AmberDeep = Color(0xFFC78A52)
    val Sage = Color(0xFF9CB6A2)
    val Blue = Color(0xFF8BA6C9)
    val Rose = Color(0xFFD49B9B)
    val Hairline = Color(0x1FFFFFFF)
}

enum class Glyph {
    BACK, LEFT, RIGHT, SETTINGS, IMPORT, GRID, BOOK, DUAL, COMIC, AUTO, PALETTE, SPLIT, GAUSSIAN,
    PLUS, CHECK, CLOSE, TRASH, FOLDER, PLAY, PAUSE, SEARCH, ZOOM_OUT, ZOOM_IN, TYPE, SUN,
    PAGE, LINK, REFRESH, SPARKLE, INFO, CHEVRON, LIST, LINK_OFF, FIT,
}

@Composable
fun Txt(
    text: String, modifier: Modifier = Modifier, size: TextUnit = 14.sp,
    color: Color = Color.White, weight: FontWeight = FontWeight.Normal,
    family: FontFamily = FontFamily.Default, lineHeight: TextUnit = TextUnit.Unspecified,
    letterSpacing: TextUnit = 0.sp, align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE, overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    BasicText(
        text = text, modifier = modifier,
        style = TextStyle(color = color, fontSize = size, fontWeight = weight, fontFamily = family,
            lineHeight = lineHeight, letterSpacing = letterSpacing, textAlign = align),
        maxLines = maxLines, overflow = overflow,
    )
}

@Composable
fun GlyphIcon(glyph: Glyph, tint: Color, modifier: Modifier = Modifier, stroke: Float = 1.65f) {
    if (glyph == Glyph.TYPE) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Txt("Aa", size = 13.sp, color = tint, weight = FontWeight.SemiBold, letterSpacing = (-0.6).sp)
        }
        return
    }
    Canvas(modifier) {
        val u = size.minDimension / 24f
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        val sw = stroke * u
        val strokeStyle = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(tint, p(x1, y1), p(x2, y2), sw, StrokeCap.Round)
        fun circle(x: Float, y: Float, r: Float, filled: Boolean = false) =
            drawCircle(tint, r * u, p(x, y), style = if (filled) androidx.compose.ui.graphics.drawscope.Fill else strokeStyle)
        fun round(x: Float, y: Float, w: Float, h: Float, r: Float = 2f) =
            drawRoundRect(tint, p(x, y), Size(w * u, h * u), CornerRadius(r * u), strokeStyle)
        when (glyph) {
            Glyph.BACK -> { line(14f, 5.5f, 7.5f, 12f); line(7.5f, 12f, 14f, 18.5f) }
            Glyph.LEFT -> { line(15f, 5f, 8f, 12f); line(8f, 12f, 15f, 19f) }
            Glyph.RIGHT, Glyph.CHEVRON -> { line(9f, 5f, 16f, 12f); line(16f, 12f, 9f, 19f) }
            Glyph.SETTINGS -> {
                line(4f, 7f, 20f, 7f); line(4f, 17f, 20f, 17f); line(4f, 12f, 20f, 12f)
                circle(9f, 7f, 2f, true); circle(16f, 12f, 2f, true); circle(11f, 17f, 2f, true)
            }
            Glyph.IMPORT -> {
                line(12f, 3.5f, 12f, 14f); line(8f, 10f, 12f, 14f); line(16f, 10f, 12f, 14f)
                line(4.5f, 15.5f, 4.5f, 20f); line(4.5f, 20f, 19.5f, 20f); line(19.5f, 20f, 19.5f, 15.5f)
            }
            Glyph.GRID -> { round(4f, 4f, 6.5f, 6.5f, 1.5f); round(13.5f, 4f, 6.5f, 6.5f, 1.5f); round(4f, 13.5f, 6.5f, 6.5f, 1.5f); round(13.5f, 13.5f, 6.5f, 6.5f, 1.5f) }
            Glyph.BOOK -> { round(5f, 3.5f, 14f, 17f, 2f); line(8.5f, 3.5f, 8.5f, 20.5f); line(11.5f, 8f, 16f, 8f); line(11.5f, 11.5f, 16f, 11.5f) }
            Glyph.DUAL -> { round(3f, 5.5f, 7.5f, 13f, 1.6f); round(13.5f, 5.5f, 7.5f, 13f, 1.6f) }
            Glyph.COMIC -> { round(3.5f, 4.5f, 17f, 15f, 2.5f); circle(8f, 9f, 1.3f, true); line(5.5f, 17f, 10.5f, 12.5f); line(10.5f, 12.5f, 13.5f, 15.5f); line(13.5f, 15.5f, 16.5f, 12.5f); line(16.5f, 12.5f, 19.5f, 15f) }
            Glyph.AUTO -> { drawArc(tint, -62f, 286f, false, p(5f, 5f), Size(14f * u, 14f * u), style = strokeStyle); line(15f, 3.5f, 19.4f, 6.3f); line(19.4f, 6.3f, 15.4f, 9.4f) }
            Glyph.PALETTE -> {
                val path = Path().apply { moveTo(12f * u, 3.5f * u); cubicTo(6f * u, 3.5f * u, 3.5f * u, 8f * u, 4f * u, 13f * u); cubicTo(4.5f * u, 19f * u, 10f * u, 21f * u, 14f * u, 19.2f * u); cubicTo(17f * u, 17.8f * u, 15.5f * u, 15f * u, 17.3f * u, 14.3f * u); cubicTo(20.5f * u, 13.2f * u, 21f * u, 3.5f * u, 12f * u, 3.5f * u); close() }
                drawPath(path, tint, style = strokeStyle); circle(8f, 9f, 1.3f, true); circle(12.5f, 7.3f, 1.3f, true); circle(16.2f, 10f, 1.3f, true); circle(9f, 14.2f, 1.4f, true)
            }
            Glyph.SPLIT -> { round(6f, 2.5f, 12f, 19f, 2.5f); line(4f, 12f, 20f, 12f) }
            Glyph.GAUSSIAN -> {
                val path = Path().apply {
                    moveTo(12f * u, 2.6f * u); lineTo(14.5f * u, 9.5f * u); lineTo(21.4f * u, 12f * u); lineTo(14.5f * u, 14.5f * u)
                    lineTo(12f * u, 21.4f * u); lineTo(9.5f * u, 14.5f * u); lineTo(2.6f * u, 12f * u); lineTo(9.5f * u, 9.5f * u); close()
                }
                drawPath(path, tint, style = strokeStyle); circle(12f, 12f, 1.6f, true)
            }
            Glyph.SPARKLE -> {
                line(12f, 3f, 12f, 8f); line(12f, 16f, 12f, 21f); line(3f, 12f, 8f, 12f); line(16f, 12f, 21f, 12f)
                circle(5f, 5f, 1.2f, true); circle(19f, 5f, 1.2f, true); circle(5f, 19f, 1.2f, true); circle(19f, 19f, 1.2f, true)
            }
            Glyph.PLUS -> { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) }
            Glyph.CHECK -> { line(5f, 12.5f, 10f, 17.5f); line(10f, 17.5f, 19.5f, 7f) }
            Glyph.CLOSE -> { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
            Glyph.TRASH -> { line(4.5f, 7f, 19.5f, 7f); line(9f, 7f, 9.5f, 4f); line(9.5f, 4f, 14.5f, 4f); line(14.5f, 4f, 15f, 7f); round(6.5f, 7f, 11f, 13f, 2f); line(10f, 10.5f, 10f, 16.5f); line(14f, 10.5f, 14f, 16.5f) }
            Glyph.FOLDER -> { round(3f, 6f, 18f, 13f, 2.5f); line(4f, 7f, 9.5f, 7f); line(9.5f, 7f, 11.5f, 4.5f); line(11.5f, 4.5f, 19f, 4.5f); line(19f, 4.5f, 21f, 8f) }
            Glyph.PLAY -> { val path = Path().apply { moveTo(8.5f * u, 5.5f * u); lineTo(18f * u, 12f * u); lineTo(8.5f * u, 18.5f * u); close() }; drawPath(path, tint, style = strokeStyle) }
            Glyph.PAUSE -> { line(9f, 6f, 9f, 18f); line(15f, 6f, 15f, 18f) }
            Glyph.SEARCH -> { circle(10.5f, 10.5f, 6.2f); line(15.2f, 15.2f, 20.5f, 20.5f) }
            Glyph.ZOOM_IN -> { circle(10.5f, 10.5f, 6.2f); line(15.2f, 15.2f, 20.5f, 20.5f); line(10.5f, 7.5f, 10.5f, 13.5f); line(7.5f, 10.5f, 13.5f, 10.5f) }
            Glyph.ZOOM_OUT -> { circle(10.5f, 10.5f, 6.2f); line(15.2f, 15.2f, 20.5f, 20.5f); line(7.5f, 10.5f, 13.5f, 10.5f) }
            Glyph.SUN -> { circle(12f, 12f, 4f); for (i in 0 until 8) { val a = i * Math.PI / 4; line(12f + 6.8f * cos(a).toFloat(), 12f + 6.8f * sin(a).toFloat(), 12f + 8.8f * cos(a).toFloat(), 12f + 8.8f * sin(a).toFloat()) } }
            Glyph.PAGE -> { round(6f, 3f, 12f, 18f, 2f); line(9f, 8f, 15f, 8f); line(9f, 12f, 15f, 12f); line(9f, 16f, 13f, 16f) }
            Glyph.LINK -> { drawArc(tint, -45f, 180f, false, p(5f, 10f), Size(8f * u, 8f * u), style = strokeStyle); drawArc(tint, 135f, 180f, false, p(11f, 4f), Size(8f * u, 8f * u), style = strokeStyle); line(9f, 15f, 15f, 9f) }
            Glyph.LINK_OFF -> { drawArc(tint, -45f, 180f, false, p(5f, 10f), Size(8f * u, 8f * u), style = strokeStyle); drawArc(tint, 135f, 180f, false, p(11f, 4f), Size(8f * u, 8f * u), style = strokeStyle); line(4f, 4f, 20f, 20f) }
            Glyph.REFRESH -> { drawArc(tint, -50f, 290f, false, p(5f, 5f), Size(14f * u, 14f * u), style = strokeStyle); line(15f, 4f, 19.5f, 6f); line(19.5f, 6f, 15.5f, 9f) }
            Glyph.INFO -> { circle(12f, 12f, 8.5f); line(12f, 10.5f, 12f, 16.5f); circle(12f, 7.5f, 1f, true) }
            Glyph.LIST -> { for (y in listOf(7f, 12f, 17f)) { circle(5.5f, y, 1.15f, true); line(9f, y, 20f, y) } }
            Glyph.FIT -> { line(4f, 9f, 4f, 4f); line(4f, 4f, 9f, 4f); line(20f, 9f, 20f, 4f); line(20f, 4f, 15f, 4f); line(4f, 15f, 4f, 20f); line(4f, 20f, 9f, 20f); line(20f, 15f, 20f, 20f); line(20f, 20f, 15f, 20f) }
            Glyph.TYPE -> Unit
        }
    }
}

@Composable
fun CircleGlyphButton(
    glyph: Glyph, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 40.dp,
    tint: Color = Palette.Cream, background: Color = Color(0x1FFFFFFF),
    borderColor: Color = Color(0x1FFFFFFF), stroke: Float = 1.65f, contentDescription: String = "",
) {
    Box(modifier.size(size).clip(CircleShape).background(background).border(1.dp, borderColor, CircleShape)
        .clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        GlyphIcon(glyph, tint, Modifier.size(size * 0.48f), stroke)
    }
}

@Composable
fun PillButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    leading: Glyph? = null, primary: Boolean = false, enabled: Boolean = true,
    background: Color? = null, tint: Color? = null, height: Dp = 38.dp,
) {
    val bg = background ?: if (primary) Palette.Amber else Color(0x16FFFFFF)
    val fg = tint ?: if (primary) Color(0xFF2A1E13) else Palette.Cream
    val shape = RoundedCornerShape(50)
    Row(
        modifier.defaultMinSize(minHeight = height).clip(shape).background(if (enabled) bg else bg.copy(alpha = 0.35f))
            .then(if (!primary && background == null) Modifier.border(1.dp, Palette.Hairline, shape) else Modifier)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (leading != null) { GlyphIcon(leading, if (enabled) fg else fg.copy(alpha = 0.5f), Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)) }
        Txt(text, color = if (enabled) fg else fg.copy(alpha = 0.5f), size = 13.sp, weight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier, shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    color: Color = Color(0xD91C2029), borderColor: Color = Color(0x14FFFFFF),
    contentPadding: PaddingValues = PaddingValues(18.dp), content: @Composable () -> Unit,
) {
    Box(modifier.clip(shape).background(color).border(1.dp, borderColor, shape).padding(contentPadding)) {
        content()
    }
}

@Composable
fun SoftDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Color(0x12FFFFFF)))
}

@Composable
fun Tag(text: String, color: Color = Palette.Amber, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f)).padding(horizontal = 9.dp, vertical = 4.dp)) {
        Txt(text, color = color, size = 10.sp, weight = FontWeight.Medium, letterSpacing = 0.3.sp)
    }
}

@Composable
fun InkTextField(
    value: String, onValueChange: (String) -> Unit, placeholder: String,
    modifier: Modifier = Modifier, leading: Glyph? = null, singleLine: Boolean = true,
) {
    BasicTextField(
        value = value, onValueChange = onValueChange, singleLine = singleLine,
        textStyle = TextStyle(color = Palette.Cream, fontSize = 13.sp, fontWeight = FontWeight.Normal),
        cursorBrush = SolidColor(Palette.Amber),
        modifier = modifier,
        decorationBox = { inner ->
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Color(0x14FFFFFF))
                    .border(1.dp, Palette.Hairline, RoundedCornerShape(50)).padding(horizontal = 13.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leading != null) { GlyphIcon(leading, Palette.Muted, Modifier.size(16.dp)); Spacer(Modifier.width(7.dp)) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Txt(placeholder, color = Palette.Dim, size = 12.sp, maxLines = 1)
                    inner()
                }
            }
        },
    )
}

@Composable
fun ScreenBackdrop(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(
        Brush.linearGradient(listOf(Color(0xFF11141B), Color(0xFF191A22), Color(0xFF111318)))
    )) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Brush.radialGradient(listOf(Color(0x304C6388), Color.Transparent), center = Offset(size.width * 0.78f, size.height * 0.15f), radius = size.width * 0.52f),
                radius = size.width * 0.52f, center = Offset(size.width * 0.78f, size.height * 0.15f))
            drawCircle(Brush.radialGradient(listOf(Color(0x22B7845F), Color.Transparent), center = Offset(size.width * 0.16f, size.height * 0.86f), radius = size.width * 0.48f),
                radius = size.width * 0.48f, center = Offset(size.width * 0.16f, size.height * 0.86f))
        }
        content()
    }
}
