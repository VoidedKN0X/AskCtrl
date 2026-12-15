package com.vknxworks.askctrl.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.data.core.Align
import com.vknxworks.askctrl.data.core.Block
import com.vknxworks.askctrl.data.core.Highlight
import com.vknxworks.askctrl.data.core.Inline
import com.vknxworks.askctrl.data.core.Latex
import com.vknxworks.askctrl.data.core.Markdown
import com.vknxworks.askctrl.ui.components.copyText
import com.vknxworks.askctrl.ui.components.openUrl
import com.vknxworks.askctrl.ui.theme.CtrlColors
import com.vknxworks.askctrl.ui.theme.LocalCtrlColors

/** Colours of the inline pieces. */
private class MdStyle(val codeBg: Color, val codeFg: Color, val link: Color, val dark: Boolean)

@Composable
private fun mdStyle(): MdStyle {
    val dark = LocalCtrlColors.current.isDark
    return if (dark) MdStyle(Color(0xFF2B2928), Color(0xFFEDEBE9), CtrlColors.AccentText, true)
    else MdStyle(Color(0xFFE9E6E3), Color(0xFF1C1A19), CtrlColors.AccentText, false)
}

/**
 * Markdown on screen: each block of [Markdown.parse] becomes text with styles (bold, italic, strike, code, links,
 * maths shown simply), code cards with colours and a copy button, tables that scroll sideways, lists and quotes.
 * Blocks are parsed again only when the text changes (an answer streaming in).
 */
@Composable
fun MdView(text: String, modifier: Modifier = Modifier) {
    val blocks = remember(text) { Markdown.parse(text) }
    val st = mdStyle()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (b in blocks) MdBlock(b, st)
    }
}

@Composable
private fun MdBlock(b: Block, st: MdStyle) {
    when (b) {
        is Block.Heading -> {
            val style = when (b.level) {
                1 -> MaterialTheme.typography.titleLarge
                2 -> MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp)
                else -> MaterialTheme.typography.titleSmall.copy(fontSize = 16.sp)
            }
            Text(inlineText(Markdown.inline(b.text), st), style = style.copy(fontWeight = FontWeight.SemiBold), color = CtrlColors.Text)
        }
        is Block.Para -> Text(inlineText(Markdown.inline(b.text), st), style = MaterialTheme.typography.bodyLarge, color = CtrlColors.Text)
        is Block.Code -> CodeCard(b.lang, b.text, st)
        is Block.Math -> MathBlock(b.tex)
        is Block.Rule -> HorizontalDivider(color = CtrlColors.Outline)
        is Block.Quote -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(CtrlColors.ControlOutline))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (x in b.blocks) MdBlock(x, st)
            }
        }
        is Block.Table -> MdTable(b, st)
        is Block.ListBlock -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            b.items.forEachIndexed { i, item ->
                Row {
                    val marker = when {
                        item.task == true -> "☑"
                        item.task == false -> "☐"
                        b.ordered -> "${b.start + i}."
                        else -> "•"
                    }
                    Text(
                        marker,
                        style = MaterialTheme.typography.bodyLarge,
                        color = CtrlColors.Muted,
                        textAlign = TextAlign.End,
                        modifier = Modifier.widthIn(min = if (b.ordered) 22.dp else 12.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (x in item.blocks) MdBlock(x, st)
                    }
                }
            }
        }
    }
}

/** The pieces as styled text; links open in the browser. */
@Composable
private fun inlineText(list: List<Inline>, st: MdStyle): AnnotatedString {
    val context = LocalContext.current
    return remember(list, st.dark) {
        buildAnnotatedString {
            fun walk(l: List<Inline>) {
                for (x in l) when (x) {
                    is Inline.Text -> append(x.text)
                    is Inline.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { walk(x.children) }
                    is Inline.Italic -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { walk(x.children) }
                    is Inline.Strike -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { walk(x.children) }
                    is Inline.Code -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = st.codeBg, color = st.codeFg, fontSize = 0.92.em())) {
                        append(" ${x.code} ")
                    }
                    is Inline.Math -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(x.text) }
                    is Inline.Link -> withLink(
                        LinkAnnotation.Url(
                            x.url,
                            TextLinkStyles(SpanStyle(color = st.link, textDecoration = TextDecoration.Underline)),
                        ) { context.openUrl(x.url) },
                    ) { walk(x.children) }
                }
            }
            walk(list)
        }
    }
}

private fun Double.em() = androidx.compose.ui.unit.TextUnit(this.toFloat(), androidx.compose.ui.unit.TextUnitType.Em)

@Composable
private fun CodeCard(lang: String, code: String, st: MdStyle) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(16.dp)
    val text = remember(code, lang, st.dark) {
        buildAnnotatedString {
            for ((t, s) in Highlight.tokens(code, lang)) {
                val c = Highlight.colour(t, st.dark)
                if (c == null) append(s)
                else withStyle(SpanStyle(color = Color(0xFF000000 or c), fontStyle = if (t == com.vknxworks.askctrl.data.core.Tok.COMMENT) FontStyle.Italic else null)) { append(s) }
            }
        }
    }
    Column(Modifier.fillMaxWidth().clip(shape).background(st.codeBg).border(1.dp, CtrlColors.Outline, shape)) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(lang.ifEmpty { "code" }, style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted, modifier = Modifier.weight(1f))
            val desc = stringResource(R.string.copy_code)
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).clickable { context.copyText(code) }.semantics { contentDescription = desc },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.ContentCopy, null, Modifier.size(18.dp), tint = CtrlColors.Muted) }
        }
        Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 19.sp), color = st.codeFg, softWrap = false)
        }
    }
}

/** Display maths shown simply; tap to see the TeX and back. */
@Composable
private fun MathBlock(tex: String) {
    var showTex by rememberSaveable(tex) { mutableStateOf(false) }
    val rendered = remember(tex) { Latex.render(tex) }
    val desc = stringResource(R.string.tap_tex)
    Text(
        if (showTex) tex else rendered,
        style = MaterialTheme.typography.bodyLarge.copy(
            fontFamily = if (showTex) FontFamily.Monospace else FontFamily.Serif,
            fontSize = if (showTex) 14.sp else 18.sp,
        ),
        color = CtrlColors.Text,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { showTex = !showTex }.padding(vertical = 6.dp).semantics { contentDescription = desc },
    )
}

/** A table: columns as wide as their widest cell (up to 240dp), scrolling sideways when it doesn't fit. */
@Composable
private fun MdTable(t: Block.Table, st: MdStyle) {
    val shape = RoundedCornerShape(14.dp)
    val cols = t.head.size
    val cells = mutableListOf<@Composable () -> Unit>()
    val align = { c: Int -> when (t.align.getOrElse(c) { Align.LEFT }) { Align.LEFT -> TextAlign.Start; Align.CENTER -> TextAlign.Center; Align.RIGHT -> TextAlign.End } }
    t.head.forEachIndexed { c, h ->
        cells += { Text(inlineText(Markdown.inline(h), st), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = CtrlColors.Text, textAlign = align(c), modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) }
    }
    t.rows.forEach { row ->
        row.forEachIndexed { c, cell ->
            cells += { Text(inlineText(Markdown.inline(cell), st), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Text, textAlign = align(c), modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) }
        }
    }
    val rowsN = t.rows.size + 1
    val stripe = CtrlColors.Surface
    val headBg = CtrlColors.Raised
    Box(Modifier.fillMaxWidth().clip(shape).border(1.dp, CtrlColors.Outline, shape).horizontalScroll(rememberScrollState())) {
        Layout(
            content = {
                for (r in 0 until rowsN) Box(Modifier.background(if (r == 0) headBg else if (r % 2 == 0) stripe else Color.Transparent))
                cells.forEach { it() }
            },
        ) { measurables, _ ->
            val backs = measurables.take(rowsN)
            val cellMs = measurables.drop(rowsN)
            val cap = 240.dp.roundToPx()
            val widths = IntArray(cols)
            for ((i, m) in cellMs.withIndex()) widths[i % cols] = maxOf(widths[i % cols], minOf(m.maxIntrinsicWidth(Constraints.Infinity), cap))
            val placeables = cellMs.mapIndexed { i, m -> m.measure(Constraints.fixedWidth(widths[i % cols])) }
            val heights = IntArray(rowsN) { r -> (0 until cols).maxOf { c -> placeables.getOrNull(r * cols + c)?.height ?: 0 } }
            val total = widths.sum()
            val backPs = backs.mapIndexed { r, m -> m.measure(Constraints.fixed(total, heights[r])) }
            layout(total, heights.sum()) {
                var y = 0
                for (r in 0 until rowsN) {
                    backPs[r].place(0, y)
                    var x = 0
                    for (c in 0 until cols) {
                        placeables.getOrNull(r * cols + c)?.place(x, y)
                        x += widths[c]
                    }
                    y += heights[r]
                }
            }
        }
    }
}
