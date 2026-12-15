package com.vknxworks.askctrl.data.core

/** What a piece of code is, for its colour. */
enum class Tok { PLAIN, KEYWORD, STR, COMMENT, NUMBER, TYPE, FUNC, TAG }

/**
 * Syntax colours for code blocks: a small tokenizer per language family (keywords, strings, comments, numbers,
 * types, function names). Good enough to read code on a phone, without a grammar engine. Port of AskCtrl for
 * Linux's highlight.rs, with the same palette.
 */
object Highlight {
    private class Lang(
        val lineComments: List<String>,
        val blockComment: Pair<String, String>?,
        val keywords: Set<String>,
        /** Strings in ' too (not Rust lifetimes or C chars, which are short anyway). */
        val singleQuotes: Boolean,
        val backticks: Boolean = false,
        val tripleQuotes: Boolean = false,
        val caseInsensitive: Boolean = false,
    )

    private val C_LIKE = setOf(
        "if", "else", "for", "while", "do", "return", "break", "continue", "switch", "case", "default", "struct", "enum", "union", "typedef",
        "const", "static", "void", "int", "char", "float", "double", "long", "short", "unsigned", "signed", "bool", "true", "false", "null",
        "nullptr", "class", "public", "private", "protected", "new", "delete", "this", "virtual", "override", "template", "typename",
        "namespace", "using", "include", "define", "auto", "extern", "inline", "sizeof", "goto", "try", "catch", "throw", "import", "package",
        "interface", "extends", "implements", "final", "abstract", "synchronized", "volatile", "instanceof", "super", "var", "let", "function",
        "async", "await", "yield", "of", "in", "typeof", "export", "from", "as", "undefined", "type", "readonly", "declare", "keyof",
        "func", "go", "chan", "defer", "select", "map", "range", "fallthrough", "val", "fun", "when", "object", "is", "companion", "data",
        "sealed", "open", "lateinit", "guard", "protocol", "extension", "self", "Self", "init", "deinit", "where", "throws",
        "fn", "mut", "pub", "crate", "mod", "use", "impl", "trait", "match", "loop", "move", "ref", "unsafe", "dyn", "None", "Some", "Ok", "Err",
        "string", "foreach", "lock", "base", "out", "params", "get", "set", "echo", "require", "endif", "elif",
    )
    private val PYTHON = setOf(
        "def", "class", "if", "elif", "else", "for", "while", "return", "import", "from", "as", "with", "try", "except", "finally", "raise",
        "pass", "break", "continue", "lambda", "yield", "global", "nonlocal", "in", "is", "not", "and", "or", "None", "True", "False", "async",
        "await", "assert", "del", "match", "case", "self", "print",
    )
    private val RUBY = setOf("def", "end", "class", "module", "if", "elsif", "else", "unless", "while", "until", "for", "in", "do", "return", "yield", "begin", "rescue", "ensure", "raise", "nil", "true", "false", "self", "require", "attr_accessor", "puts", "then", "case", "when", "and", "or", "not")
    private val SHELL = setOf(
        "if", "then", "else", "elif", "fi", "for", "while", "until", "do", "done", "case", "esac", "in", "function", "return", "exit", "export",
        "local", "readonly", "echo", "printf", "cd", "set", "unset", "source", "alias", "sudo", "apk", "apt", "git", "cargo", "grep", "sed",
        "awk", "cat", "ls", "rm", "mkdir", "cp", "mv", "chmod", "true", "false", "shift", "test",
    )
    private val SQL = setOf(
        "select", "from", "where", "and", "or", "not", "insert", "into", "values", "update", "set", "delete", "create", "table", "drop", "alter",
        "index", "join", "left", "right", "inner", "outer", "on", "group", "by", "order", "having", "limit", "offset", "as", "distinct", "union",
        "all", "null", "is", "in", "like", "between", "primary", "key", "foreign", "references", "default", "unique", "count", "sum", "avg",
        "case", "when", "then", "else", "end", "with", "returning", "integer", "text", "varchar", "boolean", "begin", "commit", "exists",
    )
    private val DATA = setOf("true", "false", "null", "yes", "no", "on", "off")
    private val CSS = setOf("important", "inherit", "initial", "none", "auto", "solid", "flex", "grid", "block", "inline", "absolute", "relative", "px", "em", "rem")
    private val LUA = setOf("local", "function", "end", "if", "then", "else", "elseif", "for", "while", "do", "return", "nil", "true", "false", "and", "or", "not", "in", "repeat", "until")

    private fun cLike(kw: Set<String> = C_LIKE, single: Boolean = true, backticks: Boolean = false) =
        Lang(listOf("//"), "/*" to "*/", kw, single, backticks)

    /** The language's rules, and whether it's markup (tags). */
    private fun lang(name: String): Pair<Lang, Boolean> = when (name.lowercase()) {
        "py", "python", "python3" -> Lang(listOf("#"), null, PYTHON, true, tripleQuotes = true) to false
        "rb", "ruby" -> Lang(listOf("#"), null, RUBY, true) to false
        "sh", "bash", "shell", "zsh", "console", "fish", "ash", "dockerfile", "makefile", "make" -> Lang(listOf("#"), null, SHELL, true) to false
        "sql", "sqlite", "postgres", "postgresql", "mysql" -> Lang(listOf("--"), "/*" to "*/", SQL, true, caseInsensitive = true) to false
        "json", "jsonc", "json5" -> Lang(listOf("//"), null, DATA, false) to false
        "yaml", "yml", "toml", "ini", "conf", "properties", "env" -> Lang(listOf("#", ";"), null, DATA, true) to false
        "css", "scss", "less" -> Lang(listOf("//"), "/*" to "*/", CSS, true) to false
        "html", "xml", "svg", "vue", "xhtml", "plist" -> Lang(emptyList(), "<!--" to "-->", emptySet(), true) to true
        "lua" -> Lang(listOf("--"), null, LUA, true) to false
        "js", "javascript", "ts", "typescript", "jsx", "tsx", "mjs" -> cLike(backticks = true) to false
        "rust", "rs" -> cLike(single = false) to false
        "", "text", "txt", "plain", "plaintext", "markdown", "md", "output", "log" -> Lang(emptyList(), null, emptySet(), false) to false
        else -> cLike() to false
    }

    private fun starts(c: String, i: Int, s: String) = c.startsWith(s, i)

    /** The code as (kind, text) pieces; joined together they give the code back exactly. */
    fun tokens(code: String, language: String): List<Pair<Tok, String>> {
        val (l, markup) = lang(language)
        val c = code
        val out = mutableListOf<Pair<Tok, String>>()
        fun push(t: Tok, s: String) {
            val last = out.lastOrNull()
            if (last != null && last.first == t) out[out.size - 1] = t to (last.second + s) else out += t to s
        }
        var i = 0
        while (i < c.length) {
            val ch = c[i]
            // Comments.
            val bc = l.blockComment
            if (bc != null && starts(c, i, bc.first)) {
                val k = c.indexOf(bc.second, i + bc.first.length)
                val end = if (k < 0) c.length else k + bc.second.length
                push(Tok.COMMENT, c.substring(i, end))
                i = end
                continue
            }
            val lc = l.lineComments.firstOrNull { starts(c, i, it) }
            if (lc != null) {
                // "#" in shell only at a word start ("a#b" isn't a comment); "//" after ":" is a URL.
                val ok = !(lc == "#" && i > 0 && !Txt.isWs(c[i - 1])) && !(lc == "//" && i > 0 && c[i - 1] == ':')
                if (ok) {
                    val k = c.indexOf('\n', i)
                    val end = if (k < 0) c.length else k
                    push(Tok.COMMENT, c.substring(i, end))
                    i = end
                    continue
                }
            }
            // Markup tags.
            if (markup && ch == '<') {
                val k = c.indexOf('>', i)
                val end = if (k < 0) c.length else k + 1
                push(Tok.TAG, c.substring(i, end))
                i = end
                continue
            }
            // Strings.
            if (l.tripleQuotes && (starts(c, i, "\"\"\"") || starts(c, i, "'''"))) {
                val q = c.substring(i, i + 3)
                val k = c.indexOf(q, i + 3)
                val end = if (k < 0) c.length else k + 3
                push(Tok.STR, c.substring(i, end))
                i = end
                continue
            }
            if (ch == '"' || (ch == '\'' && l.singleQuotes) || (ch == '`' && l.backticks)) {
                var k = i + 1
                while (k < c.length && c[k] != ch) {
                    if (c[k] == '\\') k++
                    if (c[minOf(k, c.length - 1)] == '\n' && ch != '`') break
                    k++
                }
                val end = minOf(k + 1, c.length)
                push(Tok.STR, c.substring(i, end))
                i = end
                continue
            }
            // Numbers.
            if (ch in '0'..'9' && (i == 0 || !(Txt.isAlnum(c[i - 1]) || c[i - 1] == '_'))) {
                var k = i
                while (k < c.length && (c[k].isAsciiLetterOrDigit() || c[k] == '.' || c[k] == '_')) k++
                push(Tok.NUMBER, c.substring(i, k))
                i = k
                continue
            }
            // Words.
            if (ch.isLetter() || ch == '_' || ch == '$' || ch == '@') {
                var k = i + 1
                while (k < c.length && (Txt.isAlnum(c[k]) || c[k] == '_' || (c[k] == '-' && markup))) k++
                val w = c.substring(i, k)
                val isKw = if (l.caseInsensitive) w.lowercase() in l.keywords else w in l.keywords
                val next = c.substring(k).firstOrNull { it != ' ' }
                val t = when {
                    isKw -> Tok.KEYWORD
                    next == '(' || (next == '!' && language.startsWith("r")) -> Tok.FUNC
                    w[0].isUpperCase() && w.any { it.isLowerCase() } -> Tok.TYPE
                    else -> Tok.PLAIN
                }
                push(t, w)
                i = k
                continue
            }
            push(Tok.PLAIN, ch.toString())
            i++
        }
        return out
    }

    private fun Char.isAsciiLetterOrDigit() = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

    /** The palette for code (dark or light), as 0xRRGGBB; null for plain text. */
    fun colour(t: Tok, dark: Boolean): Long? = when (t) {
        Tok.PLAIN -> null
        Tok.KEYWORD -> if (dark) 0xC4A7E7 else 0x7C3AED
        Tok.STR -> if (dark) 0xA6D189 else 0x2F7D32
        Tok.COMMENT -> if (dark) 0x8C8A86 else 0x7A7671
        Tok.NUMBER -> if (dark) 0xF5A97F else 0xB4530B
        Tok.TYPE -> if (dark) 0x8BD5CA else 0x0E7490
        Tok.FUNC -> if (dark) 0x8AADF4 else 0x1D4ED8
        Tok.TAG -> if (dark) 0xEE99A0 else 0xB91C1C
    }
}
