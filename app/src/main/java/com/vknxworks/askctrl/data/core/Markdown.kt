package com.vknxworks.askctrl.data.core

/** Column alignment in a Markdown table. */
enum class Align { LEFT, CENTER, RIGHT }

/** A list item: [task] is Some(done) for a task list item. */
data class MdItem(val task: Boolean?, val blocks: List<Block>)

/** A Markdown block, as the models write them. */
sealed class Block {
    data class Heading(val level: Int, val text: String) : Block()
    data class Para(val text: String) : Block()
    data class Code(val lang: String, val text: String, val closed: Boolean) : Block()
    data class ListBlock(val ordered: Boolean, val start: Long, val items: List<MdItem>) : Block()
    data class Quote(val blocks: List<Block>) : Block()
    data class Table(val head: List<String>, val align: List<Align>, val rows: List<List<String>>) : Block()
    data object Rule : Block()
    /** Display maths: the TeX source. */
    data class Math(val tex: String) : Block()
}

/** Inline pieces of a block's text. */
sealed class Inline {
    data class Text(val text: String) : Inline()
    data class Bold(val children: List<Inline>) : Inline()
    data class Italic(val children: List<Inline>) : Inline()
    data class Strike(val children: List<Inline>) : Inline()
    data class Code(val code: String) : Inline()
    data class Link(val url: String, val children: List<Inline>) : Inline()
    /** Inline maths, already shown simply ([Latex.render]). */
    data class Math(val text: String) : Inline()
}

/**
 * Markdown as the models write it: headings, paragraphs, bullet, numbered and task lists (nested), quotes, fenced
 * code, tables, rules and TeX maths. [parse] gives the blocks; [inline] the pieces of a block's text (bold,
 * italic, strike, code, links, inline maths). Partial input (while an answer streams in) always parses: an open
 * code fence runs to the end. Port of AskCtrl for Linux's md.rs.
 */
object Markdown {
    // ------------------------------------------------------------ blocks

    private fun indentOf(l: String): Int {
        var n = 0
        for (c in l) {
            when (c) {
                ' ' -> n += 1
                '\t' -> n += 4
                else -> break
            }
        }
        return n
    }

    private fun skipChars(s: String, n: Int): String = if (n >= s.length) "" else s.substring(n)

    private data class Fence(val c: Char, val n: Int, val info: String)

    private fun fence(l: String): Fence? {
        val t = l.trimStart()
        if (indentOf(l) > 3) return null
        val c = t.firstOrNull() ?: return null
        if (c != '`' && c != '~') return null
        val n = t.takeWhile { it == c }.length
        if (n < 3) return null
        val info = t.substring(n).trim()
        if (c == '`' && info.contains('`')) return null
        return Fence(c, n, Txt.words(info).firstOrNull().orEmpty())
    }

    private fun heading(l: String): Pair<Int, String>? {
        if (indentOf(l) > 3) return null
        val t = l.trimStart()
        val n = t.takeWhile { it == '#' }.length
        if (n !in 1..6) return null
        val rest = t.substring(n)
        if (rest.isNotEmpty() && !rest.startsWith(' ') && !rest.startsWith('\t')) return null
        return n to rest.trim().trimEnd('#').trimEnd()
    }

    private fun isRule(l: String): Boolean {
        val t = l.filter { !Txt.isWs(it) }
        return indentOf(l) <= 3 && t.length >= 3 && (t.all { it == '-' } || t.all { it == '*' } || t.all { it == '_' })
    }

    private data class Marker(val ordered: Boolean, val number: Long, val content: Int)

    /** A list marker: ordered, its number, and the indent of the content. */
    private fun listMarker(l: String): Marker? {
        val ind = indentOf(l)
        val t = l.trimStart()
        val c = t.firstOrNull() ?: return null
        if (c == '-' || c == '*' || c == '+') {
            val rest = t.substring(1)
            if (rest.isEmpty()) return Marker(false, 0, ind + 2)
            if (rest.startsWith(' ') || rest.startsWith('\t')) {
                val sp = rest.takeWhile { it == ' ' }.length.coerceIn(1, 4)
                return Marker(false, 0, ind + 1 + sp)
            }
            return null
        }
        val digits = t.takeWhile { it in '0'..'9' }.length
        if (digits in 1..9) {
            val after = t.substring(digits)
            if (after.startsWith('.') || after.startsWith(')')) {
                val rest = after.substring(1)
                if (rest.isEmpty() || rest.startsWith(' ')) {
                    val sp = rest.takeWhile { it == ' ' }.length.coerceIn(1, 4)
                    return Marker(true, t.substring(0, digits).toLongOrNull() ?: 1, ind + digits + 1 + sp)
                }
            }
        }
        return null
    }

    private fun tableCells(l: String): List<String> {
        var t = l.trim()
        t = t.removePrefix("|")
        t = t.removeSuffix("|")
        val cells = mutableListOf<String>()
        val cur = StringBuilder()
        var code = false
        var i = 0
        while (i < t.length) {
            val c = t[i]
            when {
                c == '\\' && t.getOrNull(i + 1) == '|' -> {
                    cur.append('|')
                    i++
                }
                c == '`' -> {
                    code = !code
                    cur.append(c)
                }
                c == '|' && !code -> {
                    cells += cur.toString().trim()
                    cur.clear()
                }
                else -> cur.append(c)
            }
            i++
        }
        cells += cur.toString().trim()
        return cells
    }

    private fun tableSep(l: String): List<Align>? {
        if (!l.contains('-')) return null
        val out = mutableListOf<Align>()
        for (cell in tableCells(l)) {
            val c = cell.trim()
            if (c.isEmpty() || !c.all { it == '-' || it == ':' || it == ' ' } || !c.contains('-')) return null
            out += when {
                c.startsWith(':') && c.endsWith(':') -> Align.CENTER
                c.endsWith(':') -> Align.RIGHT
                else -> Align.LEFT
            }
        }
        return out
    }

    private fun mathOpen(l: String): String? {
        val t = l.trim()
        return when {
            t.startsWith("$$") -> "$$"
            t.startsWith("\\[") -> "\\]"
            else -> null
        }
    }

    /** Starts a new block (ends a paragraph). */
    private fun interrupts(l: String): Boolean =
        heading(l) != null || fence(l) != null || isRule(l) || l.trimStart().startsWith('>') || mathOpen(l) != null ||
            (listMarker(l) != null && !l.trim().all { it == '-' || it == '*' || it == '+' })

    fun parse(src: String): List<Block> = parseLines(src.lines().let { if (src.endsWith("\n")) it.dropLast(1) else it })

    private fun parseLines(lines: List<String>): List<Block> {
        val out = mutableListOf<Block>()
        var i = 0
        while (i < lines.size) {
            val l = lines[i]
            if (l.isBlank()) {
                i++
                continue
            }
            // Fenced code.
            val f = fence(l)
            if (f != null) {
                val ind = indentOf(l)
                val text = mutableListOf<String>()
                var closed = false
                i++
                while (i < lines.size) {
                    val f2 = fence(lines[i])
                    if (f2 != null && f2.c == f.c && f2.n >= f.n && f2.info.isEmpty() && lines[i].trimStart().substring(f2.n).isBlank()) {
                        closed = true
                        i++
                        break
                    }
                    val raw = lines[i]
                    text += skipChars(raw, minOf(indentOf(raw), ind))
                    i++
                }
                out += Block.Code(f.info, text.joinToString("\n"), closed)
                continue
            }
            // Display maths.
            val close = mathOpen(l)
            if (close != null) {
                val first = l.trim().substring(2)
                val end = first.indexOf(close)
                if (end >= 0) {
                    out += Block.Math(first.substring(0, end).trim())
                    i++
                    continue
                }
                val body = mutableListOf(first)
                i++
                while (i < lines.size) {
                    val e = lines[i].indexOf(close)
                    if (e >= 0) {
                        body += lines[i].substring(0, e)
                        i++
                        break
                    }
                    body += lines[i]
                    i++
                }
                out += Block.Math(body.joinToString("\n").trim())
                continue
            }
            val h = heading(l)
            if (h != null) {
                out += Block.Heading(h.first, h.second)
                i++
                continue
            }
            if (isRule(l)) {
                out += Block.Rule
                i++
                continue
            }
            if (l.trimStart().startsWith('>')) {
                val inner = mutableListOf<String>()
                while (i < lines.size && lines[i].isNotBlank()) {
                    val t = lines[i].trimStart()
                    if (t.startsWith('>')) {
                        inner += t.substring(1).removePrefix(" ")
                    } else if (interrupts(lines[i])) {
                        break
                    } else {
                        inner += t
                    }
                    i++
                }
                out += Block.Quote(parseLines(inner))
                continue
            }
            // Tables: a header row, then the separator.
            if (l.contains('|') && i + 1 < lines.size) {
                val align = tableSep(lines[i + 1])
                if (align != null) {
                    val head = tableCells(l)
                    if (head.size == align.size || (head.size > 1 && align.size > 1)) {
                        val rows = mutableListOf<List<String>>()
                        i += 2
                        while (i < lines.size && lines[i].contains('|') && lines[i].isNotBlank()) {
                            val r = tableCells(lines[i]).toMutableList()
                            while (r.size < head.size) r += ""
                            rows += r.take(head.size)
                            i++
                        }
                        val al = align.toMutableList()
                        while (al.size < head.size) al += Align.LEFT
                        out += Block.Table(head, al.take(head.size), rows)
                        continue
                    }
                }
            }
            val m = listMarker(l)
            if (m != null) {
                val base = indentOf(l)
                val items = mutableListOf<MdItem>()
                while (i < lines.size) {
                    val m2 = listMarker(lines[i]) ?: break
                    if (m2.ordered != m.ordered || indentOf(lines[i]) != base) break
                    val content = m2.content
                    // The item's first line, then its continuation lines.
                    val body = mutableListOf(skipChars(lines[i], content))
                    i++
                    while (i < lines.size) {
                        val x = lines[i]
                        if (x.isBlank()) {
                            // A blank line continues the item only when indented content follows.
                            val next = lines.subList(i + 1, lines.size).firstOrNull { it.isNotBlank() }
                            if (next != null && indentOf(next) >= content) {
                                body += ""
                                i++
                                continue
                            }
                            break
                        }
                        val ind = indentOf(x)
                        if (ind >= content) {
                            body += skipChars(x, content)
                        } else if (listMarker(x) != null || interrupts(x)) {
                            break
                        } else if (ind > base || body.lastOrNull()?.isEmpty() != true) {
                            // A lazy continuation of the paragraph.
                            body += x.trimStart()
                        } else {
                            break
                        }
                        i++
                    }
                    var task: Boolean? = null
                    for ((mark, done) in listOf("[ ] " to false, "[x] " to true, "[X] " to true)) {
                        if (body[0].startsWith(mark)) {
                            task = done
                            body[0] = body[0].substring(mark.length)
                        }
                    }
                    items += MdItem(task, parseLines(body))
                    // Blank lines between items of the same list.
                    var j = i
                    while (j < lines.size && lines[j].isBlank()) j++
                    if (j < lines.size && j > i && listMarker(lines[j])?.ordered == m.ordered && indentOf(lines[j]) == base) i = j
                }
                out += Block.ListBlock(m.ordered, m.number, items)
                continue
            }
            // A paragraph.
            val text = mutableListOf(l.trimStart())
            i++
            while (i < lines.size && lines[i].isNotBlank() && !interrupts(lines[i])) {
                if (lines[i].contains('|') && i + 1 < lines.size && tableSep(lines[i + 1]) != null) break
                text += lines[i].trimStart()
                i++
            }
            // "Title\n===" (setext headings).
            if (text.size >= 2) {
                val last = text.last().trim()
                if (last.isNotEmpty() && last.all { it == '=' }) {
                    out += Block.Heading(1, text.dropLast(1).joinToString(" "))
                    continue
                }
            }
            out += Block.Para(text.joinToString("\n"))
        }
        return out
    }

    // ------------------------------------------------------------ inline

    private fun findSeq(c: CharArray, from: Int, pat: CharArray): Int? {
        if (pat.isEmpty() || c.size < pat.size) return null
        for (i in from..(c.size - pat.size)) {
            var ok = true
            for (k in pat.indices) if (c[i + k] != pat[k]) {
                ok = false
                break
            }
            if (ok) return i
        }
        return null
    }

    private fun matchesAt(c: CharArray, i: Int, pat: CharArray): Boolean {
        if (i + pat.size > c.size) return false
        for (k in pat.indices) if (c[i + k] != pat[k]) return false
        return true
    }

    /** The closing delimiter of an emphasis run, skipping code spans. */
    private fun findClose(c: CharArray, from: Int, pat: CharArray): Int? {
        var i = from
        while (i + pat.size <= c.size) {
            if (c[i] == '\\') {
                i += 2
                continue
            }
            if (c[i] == '`') {
                var n = 0
                while (i + n < c.size && c[i + n] == '`') n++
                val e = findSeq(c, i + n, CharArray(n) { '`' }) ?: return null
                i = e + n
                continue
            }
            if (matchesAt(c, i, pat) && i > from && !Txt.isWs(c[i - 1])) {
                // "**" must not be part of a longer run for single "*".
                if (pat.size == 1 && c.getOrNull(i + 1) == pat[0]) {
                    i += 2
                    continue
                }
                return i
            }
            i++
        }
        return null
    }

    private fun isUrlChar(c: Char) = !Txt.isWs(c) && c != '<' && c != '>' && c != '"' && c != '`'

    private fun isAsciiPunct(c: Char) = c in "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~"

    private fun isLinkUrl(u: String) = u.startsWith("http://") || u.startsWith("https://") || u.startsWith("mailto:")

    /** The inline pieces of one block's text. */
    fun inline(s: String): List<Inline> {
        val out = mutableListOf<Inline>()
        inl(s.toCharArray(), out)
        return out
    }

    private fun inl(c: CharArray, out: MutableList<Inline>) {
        var i = 0
        val text = StringBuilder()
        fun flush() {
            if (text.isNotEmpty()) {
                val last = out.lastOrNull()
                if (last is Inline.Text) out[out.size - 1] = Inline.Text(last.text + text) else out += Inline.Text(text.toString())
                text.clear()
            }
        }
        fun sub(from: Int, to: Int): CharArray = c.copyOfRange(from, to)
        while (i < c.size) {
            val ch = c[i]
            // Escapes.
            if (ch == '\\' && i + 1 < c.size && isAsciiPunct(c[i + 1])) {
                // \( … \) inline maths.
                if (c[i + 1] == '(') {
                    val e = findSeq(c, i + 2, charArrayOf('\\', ')'))
                    if (e != null) {
                        flush()
                        out += Inline.Math(Latex.render(String(sub(i + 2, e))))
                        i = e + 2
                        continue
                    }
                }
                text.append(c[i + 1])
                i += 2
                continue
            }
            // Code spans.
            if (ch == '`') {
                var n = 0
                while (i + n < c.size && c[i + n] == '`') n++
                val e = findSeq(c, i + n, CharArray(n) { '`' })
                if (e != null) {
                    flush()
                    var code = String(sub(i + n, e))
                    if (code.startsWith(' ') && code.endsWith(' ') && code.trim().isNotEmpty()) code = code.substring(1, code.length - 1)
                    out += Inline.Code(code)
                    i = e + n
                    continue
                }
                repeat(n) { text.append('`') }
                i += n
                continue
            }
            // Inline maths: $x$.
            if (ch == '$') {
                val m = dollarMath(c, i)
                if (m != null) {
                    flush()
                    out += Inline.Math(Latex.render(m.first))
                    i = m.second
                    continue
                }
            }
            // Links and images: [text](url), ![alt](url).
            if (ch == '[' || (ch == '!' && c.getOrNull(i + 1) == '[')) {
                val start = if (ch == '!') i + 1 else i
                var depth = 0
                var close: Int? = null
                for (k in start until c.size) {
                    if (c[k] == '[') depth++
                    if (c[k] == ']') {
                        depth--
                        if (depth == 0) {
                            close = k
                            break
                        }
                    }
                }
                if (close != null && c.getOrNull(close + 1) == '(') {
                    var pe = -1
                    for (k in close + 2 until c.size) if (c[k] == ')') {
                        pe = k
                        break
                    }
                    if (pe >= 0) {
                        val url = Txt.words(String(sub(close + 2, pe))).firstOrNull().orEmpty().trim('<', '>')
                        flush()
                        val inner = mutableListOf<Inline>()
                        inl(sub(start + 1, close), inner)
                        if (isLinkUrl(url)) {
                            out += Inline.Link(url, inner.ifEmpty { listOf(Inline.Text(url)) })
                        } else {
                            out += inner
                        }
                        i = pe + 1
                        continue
                    }
                }
            }
            // Autolinks <https://…>, <br>.
            if (ch == '<') {
                var e = -1
                for (k in i until c.size) if (c[k] == '>') {
                    e = k
                    break
                }
                if (e >= 0) {
                    val inner = String(sub(i + 1, e))
                    if (inner.startsWith("http://") || inner.startsWith("https://")) {
                        flush()
                        out += Inline.Link(inner, listOf(Inline.Text(inner)))
                        i = e + 1
                        continue
                    }
                    if (inner == "br" || inner == "br/" || inner == "br /") {
                        text.append('\n')
                        i = e + 1
                        continue
                    }
                }
            }
            // Bare URLs.
            if (ch == 'h' && (i == 0 || !Txt.isAlnum(c[i - 1]))) {
                val rest = String(sub(i, minOf(c.size, i + 8)))
                if (rest.startsWith("https://") || rest.startsWith("http://")) {
                    var e = i
                    while (e < c.size && isUrlChar(c[e])) e++
                    while (e > i && c[e - 1] in ".,);:!?'") e--
                    val url = String(sub(i, e))
                    flush()
                    out += Inline.Link(url, listOf(Inline.Text(url)))
                    i = e
                    continue
                }
            }
            // Emphasis: **bold**, __bold__, *italic*, _italic_, ~~strike~~.
            if (ch == '*' || ch == '_' || ch == '~') {
                var run = 0
                while (i + run < c.size && c[i + run] == ch) run++
                val next = c.getOrNull(i + run)
                val prev = c.getOrNull(i - 1)
                val opens = next != null && !Txt.isWs(next) && !(ch == '_' && prev != null && Txt.isAlnum(prev))
                if (opens) {
                    val tries: List<Pair<Int, (List<Inline>) -> Inline>> = when {
                        ch == '~' && run >= 2 -> listOf(2 to { l -> Inline.Strike(l) })
                        ch == '~' -> emptyList()
                        run >= 3 -> listOf(3 to { l -> Inline.Bold(listOf(Inline.Italic(l))) }, 2 to { l -> Inline.Bold(l) }, 1 to { l -> Inline.Italic(l) })
                        run == 2 -> listOf(2 to { l -> Inline.Bold(l) }, 1 to { l -> Inline.Italic(l) })
                        else -> listOf(1 to { l -> Inline.Italic(l) })
                    }
                    var done = false
                    for ((n, make) in tries) {
                        val e = findClose(c, i + n, CharArray(n) { ch }) ?: continue
                        if (ch == '_' && c.getOrNull(e + n)?.let { Txt.isAlnum(it) } == true) continue
                        flush()
                        val inner = mutableListOf<Inline>()
                        inl(sub(i + n, e), inner)
                        out += make(inner)
                        i = e + n
                        done = true
                        break
                    }
                    if (done) continue
                }
                repeat(run) { text.append(ch) }
                i += run
                continue
            }
            text.append(ch)
            i++
        }
        flush()
    }

    /**
     * Inline maths starting at the `$` at [i]: its TeX source and where the text goes on. Not "$5 and $6": no
     * space inside the ends, no digit right after, and not only a number.
     */
    private fun dollarMath(c: CharArray, i: Int): Pair<String, Int>? {
        if (c.getOrNull(i + 1)?.let { it != '$' && !Txt.isWs(it) } != true) return null
        var j = i + 1
        while (j < c.size) {
            if (c[j] == '\\') {
                j += 2
                continue
            }
            if (c[j] == '$') {
                if (Txt.isWs(c[j - 1]) || c.getOrNull(j + 1)?.let { it in '0'..'9' } == true) return null
                val src = String(c.copyOfRange(i + 1, j))
                return if (src.all { it in '0'..'9' || it == '.' || it == ',' }) null else src to j + 1
            }
            j++
        }
        return null
    }

    /**
     * [s] with its maths written out the way the chat shows it ($x^2$ → x²) and everything else left as it is:
     * for one-line titles, which are no Markdown. Code spans stay as written.
     */
    fun mathsPlain(s: String): String {
        val c = s.toCharArray()
        val out = StringBuilder()
        var i = 0
        while (i < c.size) {
            val ch = c[i]
            if (ch == '`') {
                var n = 0
                while (i + n < c.size && c[i + n] == '`') n++
                val end = findSeq(c, i + n, CharArray(n) { '`' })?.let { it + n } ?: (i + n)
                out.append(c, i, end - i)
                i = end
                continue
            }
            val delimited: Triple<Int, Int, Int>? = when {
                ch == '$' && c.getOrNull(i + 1) == '$' -> findSeq(c, i + 2, charArrayOf('$', '$'))?.let { Triple(i + 2, it, it + 2) }
                ch == '\\' && (c.getOrNull(i + 1) == '(' || c.getOrNull(i + 1) == '[') ->
                    findSeq(c, i + 2, charArrayOf('\\', if (c[i + 1] == '(') ')' else ']'))?.let { Triple(i + 2, it, it + 2) }
                else -> null
            }
            if (delimited != null) {
                out.append(Latex.render(String(c.copyOfRange(delimited.first, delimited.second)).trim()).trim())
                i = delimited.third
                continue
            }
            if (ch == '$') {
                val m = dollarMath(c, i)
                if (m != null) {
                    out.append(Latex.render(m.first))
                    i = m.second
                    continue
                }
            }
            out.append(ch)
            i++
        }
        return out.toString()
    }

    /** What [blocks] say, as plain text pieces in reading order: no Markdown marks, maths written out as in the chat, code as written. */
    private fun plainBlocks(blocks: List<Block>, out: MutableList<String>) {
        for (b in blocks) when (b) {
            is Block.Heading -> out += plain(b.text.replace('\n', ' '))
            is Block.Para -> out += plain(b.text.replace('\n', ' '))
            is Block.Code -> out += b.text
            is Block.ListBlock -> b.items.forEach { plainBlocks(it.blocks, out) }
            is Block.Quote -> plainBlocks(b.blocks, out)
            is Block.Table -> (b.head + b.rows.flatten()).forEach { out += plain(it) }
            Block.Rule -> {}
            is Block.Math -> out += Latex.render(b.tex.trim()).trim()
        }
    }

    /**
     * A message in one line of plain text, read with the same rules as the chat shows it (the chat list's second
     * line): at most [max] characters.
     */
    fun oneLine(src: String, max: Int): String {
        val parts = mutableListOf<String>()
        plainBlocks(parse(src), parts)
        return Conversation.takeChars(Txt.words(parts.joinToString(" ")).joinToString(" "), max)
    }

    /** The text without markup (for copying). */
    fun plain(s: String): String = plainOf(inline(s))

    fun plainOf(list: List<Inline>): String {
        val sb = StringBuilder()
        fun walk(l: List<Inline>) {
            for (x in l) when (x) {
                is Inline.Text -> sb.append(x.text)
                is Inline.Code -> sb.append(x.code)
                is Inline.Math -> sb.append(x.text)
                is Inline.Bold -> walk(x.children)
                is Inline.Italic -> walk(x.children)
                is Inline.Strike -> walk(x.children)
                is Inline.Link -> walk(x.children)
            }
        }
        walk(list)
        return sb.toString()
    }

    /** Pango-style markup of the pieces, as AskCtrl for Linux writes it (used by the tests to compare). */
    fun markup(list: List<Inline>): String {
        val sb = StringBuilder()
        fun walk(l: List<Inline>) {
            for (x in l) when (x) {
                is Inline.Text -> sb.append(escape(x.text))
                is Inline.Code -> sb.append("<span font_family=\"monospace\"> ").append(escape(x.code)).append(" </span>")
                is Inline.Math -> sb.append("<i>").append(escape(x.text)).append("</i>")
                is Inline.Bold -> { sb.append("<b>"); walk(x.children); sb.append("</b>") }
                is Inline.Italic -> { sb.append("<i>"); walk(x.children); sb.append("</i>") }
                is Inline.Strike -> { sb.append("<s>"); walk(x.children); sb.append("</s>") }
                is Inline.Link -> { sb.append("<a href=\"").append(escape(x.url)).append("\">"); walk(x.children); sb.append("</a>") }
            }
        }
        walk(list)
        return sb.toString()
    }

    fun escape(s: String): String {
        val o = StringBuilder(s.length)
        for (c in s) when (c) {
            '&' -> o.append("&amp;")
            '<' -> o.append("&lt;")
            '>' -> o.append("&gt;")
            '"' -> o.append("&quot;")
            '\'' -> o.append("&#39;")
            else -> o.append(c)
        }
        return o.toString()
    }
}
