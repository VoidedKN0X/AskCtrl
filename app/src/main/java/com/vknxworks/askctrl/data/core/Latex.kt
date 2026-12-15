package com.vknxworks.askctrl.data.core

/**
 * TeX maths shown simply: Greek letters, operators, arrows and sets become their Unicode characters, ^ and _
 * become super- and subscripts where Unicode has them, \frac{a}{b} becomes a/b, \sqrt{x} √x. Anything unknown
 * stays as written, so nothing is lost. Port of AskCtrl for Linux's latex.rs.
 */
object Latex {
    private val SYMBOLS: Map<String, String> = linkedMapOf(
        "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ", "epsilon" to "ε", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
        "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ", "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ", "pi" to "π",
        "varpi" to "ϖ", "rho" to "ρ", "sigma" to "σ", "varsigma" to "ς", "tau" to "τ", "upsilon" to "υ", "phi" to "φ", "varphi" to "φ",
        "chi" to "χ", "psi" to "ψ", "omega" to "ω", "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ", "Xi" to "Ξ", "Pi" to "Π",
        "Sigma" to "Σ", "Upsilon" to "Υ", "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω",
        "times" to "×", "cdot" to "·", "cdots" to "⋯", "ldots" to "…", "dots" to "…", "div" to "÷", "pm" to "±", "mp" to "∓",
        "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥", "neq" to "≠", "ne" to "≠", "approx" to "≈", "equiv" to "≡", "sim" to "∼",
        "simeq" to "≃", "cong" to "≅", "propto" to "∝", "ll" to "≪", "gg" to "≫", "infty" to "∞", "partial" to "∂", "nabla" to "∇",
        "sum" to "∑", "prod" to "∏", "int" to "∫", "iint" to "∬", "oint" to "∮", "sqrt" to "√", "in" to "∈", "notin" to "∉", "ni" to "∋",
        "subset" to "⊂", "subseteq" to "⊆", "supset" to "⊃", "supseteq" to "⊇", "cup" to "∪", "cap" to "∩", "emptyset" to "∅",
        "varnothing" to "∅", "forall" to "∀", "exists" to "∃", "neg" to "¬", "lnot" to "¬", "land" to "∧", "wedge" to "∧", "lor" to "∨",
        "vee" to "∨", "oplus" to "⊕", "otimes" to "⊗", "circ" to "∘", "bullet" to "•", "star" to "⋆", "ast" to "∗",
        "to" to "→", "rightarrow" to "→", "leftarrow" to "←", "leftrightarrow" to "↔", "Rightarrow" to "⇒", "Leftarrow" to "⇐",
        "Leftrightarrow" to "⇔", "implies" to "⟹", "iff" to "⟺", "mapsto" to "↦", "uparrow" to "↑", "downarrow" to "↓",
        "langle" to "⟨", "rangle" to "⟩", "lfloor" to "⌊", "rfloor" to "⌋", "lceil" to "⌈", "rceil" to "⌉", "perp" to "⊥",
        "parallel" to "∥", "angle" to "∠", "degree" to "°", "hbar" to "ℏ", "ell" to "ℓ", "Re" to "ℜ", "Im" to "ℑ", "aleph" to "ℵ",
        "prime" to "′", "therefore" to "∴", "because" to "∵", "mid" to "∣", "vert" to "|", "Vert" to "‖", "lbrace" to "{", "rbrace" to "}",
        "{" to "{", "}" to "}", "%" to "%", "$" to "$", "&" to "&", "#" to "#", "_" to "_", "," to " ", ";" to " ", ":" to " ",
        "!" to "", " " to " ", "quad" to "  ", "qquad" to "    ", "left" to "", "right" to "", "big" to "", "Big" to "", "bigg" to "",
        "Bigg" to "", "displaystyle" to "", "textstyle" to "", "limits" to "", "nolimits" to "", "sin" to "sin", "cos" to "cos",
        "tan" to "tan", "log" to "log", "ln" to "ln", "exp" to "exp", "lim" to "lim", "max" to "max", "min" to "min", "det" to "det",
        "arcsin" to "arcsin", "arccos" to "arccos", "arctan" to "arctan", "sinh" to "sinh", "cosh" to "cosh", "tanh" to "tanh",
        "gcd" to "gcd", "mod" to "mod", "bmod" to "mod", "pmod" to "mod", "deg" to "deg", "sup" to "sup", "inf" to "inf",
        "N" to "ℕ", "R" to "ℝ", "Z" to "ℤ", "Q" to "ℚ", "C" to "ℂ",
    )

    private val BLACKBOARD = mapOf('N' to "ℕ", 'R' to "ℝ", 'Z' to "ℤ", 'Q' to "ℚ", 'C' to "ℂ", 'P' to "ℙ", 'E' to "𝔼")

    private val SUP = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴', '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '−' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾', 'n' to 'ⁿ', 'i' to 'ⁱ', 'a' to 'ᵃ', 'b' to 'ᵇ', 'c' to 'ᶜ',
        'd' to 'ᵈ', 'e' to 'ᵉ', 'f' to 'ᶠ', 'g' to 'ᵍ', 'h' to 'ʰ', 'j' to 'ʲ', 'k' to 'ᵏ', 'l' to 'ˡ', 'm' to 'ᵐ', 'o' to 'ᵒ', 'p' to 'ᵖ',
        'r' to 'ʳ', 's' to 'ˢ', 't' to 'ᵗ', 'u' to 'ᵘ', 'v' to 'ᵛ', 'w' to 'ʷ', 'x' to 'ˣ', 'y' to 'ʸ', 'z' to 'ᶻ', 'T' to 'ᵀ', '′' to '′',
        ' ' to ' ',
    )

    private val SUB = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄', '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋', '−' to '₋', '=' to '₌', '(' to '₍', ')' to '₎', 'a' to 'ₐ', 'e' to 'ₑ', 'h' to 'ₕ', 'i' to 'ᵢ', 'j' to 'ⱼ',
        'k' to 'ₖ', 'l' to 'ₗ', 'm' to 'ₘ', 'n' to 'ₙ', 'o' to 'ₒ', 'p' to 'ₚ', 'r' to 'ᵣ', 's' to 'ₛ', 't' to 'ₜ', 'u' to 'ᵤ', 'v' to 'ᵥ',
        'x' to 'ₓ', ' ' to ' ',
    )

    private val ACCENTS = setOf(
        "text", "textrm", "textbf", "textit", "mathrm", "mathbf", "mathit", "mathsf", "mathtt", "operatorname", "boldsymbol", "mbox",
        "hat", "bar", "vec", "tilde", "dot", "overline", "underline", "mathcal",
    )

    private class P(val c: String) {
        var i = 0
        fun peek(): Char? = c.getOrNull(i)

        fun skipWs() {
            while (peek() == ' ') i++
        }

        /** One argument: {…} or a single character / command. */
        fun arg(): String {
            skipWs()
            return when (val ch = peek()) {
                '{' -> {
                    i++
                    val start = i
                    var depth = 1
                    while (true) {
                        val x = peek() ?: break
                        if (x == '\\') {
                            i += 2
                            continue
                        }
                        if (x == '{') depth++ else if (x == '}') {
                            depth--
                            if (depth == 0) break
                        }
                        i++
                    }
                    val inner = c.substring(start, minOf(i, c.length))
                    i++
                    render(inner)
                }
                '\\' -> {
                    val start = i
                    i++
                    if (peek()?.isAsciiLetter() == true) {
                        while (peek()?.isAsciiLetter() == true) i++
                    } else {
                        i++
                    }
                    render(c.substring(start, minOf(i, c.length)))
                }
                null -> ""
                else -> {
                    i++
                    ch.toString()
                }
            }
        }

        /** An optional [..] argument (\sqrt[3]{x}). */
        fun opt(): String? {
            if (peek() != '[') return null
            val e = c.indexOf(']', i)
            if (e < 0) return null
            val s = c.substring(i + 1, e)
            i = e + 1
            return render(s)
        }
    }

    private fun Char.isAsciiLetter() = this in 'a'..'z' || this in 'A'..'Z'

    private fun script(s: String, map: Map<Char, Char>, mark: Char): String {
        val mapped = if (s.isEmpty()) null else s.map { map[it] ?: return@map null }.takeIf { l -> l.all { it != null } }
        return when {
            mapped != null -> mapped.joinToString("")
            s.codePointCount(0, s.length) == 1 -> "$mark$s"
            else -> "$mark($s)"
        }
    }

    private fun group(s: String): String =
        if (s.codePointCount(0, s.length) <= 1 || s.all { Txt.isAlnum(it) || it == '.' }) s else "($s)"

    fun render(src: String): String {
        val p = P(src)
        val out = StringBuilder()
        while (true) {
            val ch = p.peek() ?: break
            when (ch) {
                '\\' -> {
                    p.i++
                    val start = p.i
                    if (p.peek()?.isAsciiLetter() == true) {
                        while (p.peek()?.isAsciiLetter() == true) p.i++
                    } else if (p.peek() != null) {
                        p.i++
                    }
                    val name = src.substring(start, p.i)
                    when {
                        name == "frac" || name == "dfrac" || name == "tfrac" -> {
                            val a = p.arg()
                            val b = p.arg()
                            out.append("${group(a)}/${group(b)}")
                        }
                        name == "binom" -> {
                            val a = p.arg()
                            val b = p.arg()
                            out.append("C($a, $b)")
                        }
                        name == "sqrt" -> {
                            val n = p.opt()
                            val a = p.arg()
                            out.append(
                                when (n) {
                                    "3" -> "∛"
                                    "4" -> "∜"
                                    else -> "√"
                                },
                            )
                            out.append(group(a))
                        }
                        name in ACCENTS -> {
                            val a = p.arg()
                            val accent = when (name) {
                                "hat" -> "̂"
                                "bar", "overline" -> "̅"
                                "vec" -> "⃗"
                                "tilde" -> "̃"
                                "dot" -> "̇"
                                else -> ""
                            }
                            out.append(a)
                            if (a.codePointCount(0, a.length) == 1) out.append(accent)
                        }
                        name == "mathbb" -> {
                            for (x in p.arg()) out.append(BLACKBOARD[x] ?: x.toString())
                        }
                        name == "begin" || name == "end" -> {
                            p.arg()
                            if (name == "end") out.append('\n')
                        }
                        name == "\\" -> out.append('\n')
                        else -> {
                            val v = SYMBOLS[name]
                            if (v != null) out.append(v) else out.append('\\').append(name)
                        }
                    }
                }
                '^' -> {
                    p.i++
                    out.append(script(p.arg(), SUP, '^'))
                }
                '_' -> {
                    p.i++
                    out.append(script(p.arg(), SUB, '_'))
                }
                '{', '}' -> p.i++
                '&', '~' -> {
                    p.i++
                    out.append(' ')
                }
                '-' -> {
                    p.i++
                    out.append('−')
                }
                '\'' -> {
                    p.i++
                    out.append('′')
                }
                '*' -> {
                    p.i++
                    out.append('∗')
                }
                else -> {
                    p.i++
                    out.append(ch)
                }
            }
        }
        // Tidy the lines of aligned environments.
        return out.toString().lines()
            .map { l -> Txt.words(l).joinToString(" ") }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }
}
