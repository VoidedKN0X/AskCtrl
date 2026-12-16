package com.vknxworks.askctrl.data.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ports of AskCtrl for Linux's unit tests (sse.rs, chat.rs, models.rs, latex.rs, highlight.rs, md.rs). */
class CoreTest {
    @Test
    fun sseSplitAnywhere() {
        val bytes = "event: a\r\ndata: {\"x\":\"é\"}\r\n\r\n: ping\n\ndata: one\ndata: two\n\nevent: b\ndata: last".toByteArray()
        for (cut in 1 until bytes.size) {
            val p = SseParser()
            val ev = p.feed(bytes.copyOfRange(0, cut)) + p.feed(bytes.copyOfRange(cut, bytes.size)) + p.finish()
            assertEquals("cut at $cut", 3, ev.size)
            assertEquals(SseEvent("a", "{\"x\":\"é\"}"), ev[0])
            assertEquals("one\ntwo", ev[1].data)
            assertEquals(SseEvent("b", "last"), ev[2])
        }
    }

    private fun msg(role: Role, t: String) = Node(role = role, text = t)

    @Test
    fun branches() {
        var c = Conversation()
        val (c1, u1) = c.push(msg(Role.USER, "hi"), null)
        val (c2, a1) = c1.push(msg(Role.ASSISTANT, "hello"), u1)
        val (c3, u2) = c2.push(msg(Role.USER, "tell a joke"), a1)
        val (c4, _) = c3.push(msg(Role.ASSISTANT, "joke 1"), u2)
        // Edit the second question: a new branch.
        val (c5, u2b) = c4.push(msg(Role.USER, "tell a story"), a1)
        c = c5.push(msg(Role.ASSISTANT, "story"), u2b).first
        assertEquals(listOf("hi", "hello", "tell a story", "story"), c.path().map { it.text })
        assertEquals(2 to 2, c.siblingPos(u2b))
        val back = c.switchSibling(u2b, -1)!!
        assertEquals("joke 1", back.path().last().text)
        assertNull(back.switchSibling(u2, -1))
        assertEquals("hi", c.guessTitle())
        assertTrue(back.toMarkdown("You", "AI").contains("## You\n\ntell a joke"))
        assertTrue(c.matches("STORY"))
    }

    /** The chat list shows maths the way the chat does: no raw `$…$` or TeX in the title or in the last message's line. */
    @Test
    fun listLinesRenderMaths() {
        fun ask(q: String, a: String): Conversation {
            val (c1, u) = Conversation().push(msg(Role.USER, q), null)
            return c1.push(msg(Role.ASSISTANT, a), u).first
        }
        var c = ask("Solve \$x^2 = 4\$ for me", "Sure: \$x = \\pm 2\$, since \$x^2 = 4\$.")
        assertEquals("Solve x² = 4 for me", c.guessTitle())
        assertEquals("Solve x² = 4 for me", c.shownTitle())
        assertEquals("Sure: x = ± 2, since x² = 4.", c.snippet())
        // A title stored before this (raw) shows its maths written out too.
        assertEquals("About x² and more", c.copy(title = "About \$x^2\$ and more").shownTitle())
        // Display maths: on one line, over several lines, and with \[ \].
        c = ask("Area?", "The area is\n\n\$\$A = \\pi r^2\$\$\n\nwhere \$r\$ is the radius.")
        assertEquals("The area is A = π r² where r is the radius.", c.snippet())
        c = ask("Roots?", "Use\n\n\$\$\nx = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}\n\$\$\n\nDone.")
        assertTrue(c.snippet(), !c.snippet().contains('$') && !c.snippet().contains('\\'))
        assertTrue(c.snippet(), c.snippet().startsWith("Use x = ") && c.snippet().endsWith("Done."))
        c = ask("What is \\(e^{i\\pi}\\)?", "It is\n\\[\ne^{i\\pi} = -1\n\\]\nexactly.")
        assertTrue(c.guessTitle(), !c.guessTitle().contains('\\') && c.guessTitle().startsWith("What is e"))
        assertEquals("It is e^(iπ) = −1 exactly.", c.snippet())
        // Maths over two lines of one paragraph.
        c = ask("Sum?", "We get \$a +\nb\$ here.")
        assertEquals("We get a + b here.", c.snippet())
        // Money is no maths, code stays as written.
        c = ask("It costs \$5 and \$6", "Run:\n```sh\necho \$HOME \$PATH\n```\nand `\$x\$` stays.")
        assertEquals("It costs \$5 and \$6", c.guessTitle())
        assertEquals("Run: echo \$HOME \$PATH and \$x\$ stays.", c.snippet())
    }

    @Test
    fun snippetAndTitle() {
        val (c, _) = Conversation().push(msg(Role.USER, "# Head\n\n```py\nx = 1\n```\n| a | b |\n|---|---|\n**bold** text"), null)
        assertEquals("Head x = 1 a b bold text", c.snippet())
        val long = Conversation().push(msg(Role.USER, "word ".repeat(30)), null).first
        assertTrue(long.guessTitle().endsWith("…"))
    }

    @Test
    fun adaptive() {
        assertTrue(Models.claudeAdaptive("claude-opus-5-5"))
        assertTrue(Models.claudeAdaptive("claude-sonnet-4-6"))
        assertTrue(Models.claudeAdaptive("claude-fable-5-2"))
        assertFalse(Models.claudeAdaptive("claude-haiku-4-5"))
        assertFalse(Models.claudeAdaptive("claude-3-7-sonnet-20250219"))
        assertFalse(Models.claudeAdaptive("claude-sonnet-4-5-20250929"))
    }

    @Test
    fun costs() {
        val u = Usage(input = 1_000_000, output = 100_000, cacheRead = 1_000_000, searches = 2)
        assertEquals(4.0 + 2.0 + 0.2 + 0.02, Models.cost("claude-opus-5-5", Kind.ANTHROPIC, u, null), 1e-9)
        assertEquals(0.0, Models.cost("llama3", Kind.COMPATIBLE, u, null), 0.0)
        assertEquals(1.0 + 0.2 + 1.0, Models.cost("llama3", Kind.COMPATIBLE, u, 1.0 to 2.0), 1e-9)
        assertEquals("$0.0012", Models.money(0.00123))
        assertEquals("12.3k", Models.tokens(12345))
        assertEquals("$4", Models.price(4.0))
        assertEquals("$0.10", Models.price(0.1))
    }

    @Test
    fun maths() {
        assertEquals("α² + βᵢ", Latex.render("\\alpha^2 + \\beta_{i}"))
        assertEquals("(a+b)/2", Latex.render("\\frac{a+b}{2}"))
        assertEquals("√x· y", Latex.render("\\sqrt{x}\\cdot y"))
        assertEquals("e^(iπ) = −1", Latex.render("e^{i\\pi} = -1"))
        assertEquals("∑ₙ₌₁^∞ 1/n² = π²/6", Latex.render("\\sum_{n=1}^{\\infty} \\frac{1}{n^2} = \\frac{\\pi^2}{6}"))
        assertEquals("x ∈ ℝ", Latex.render("x \\in \\mathbb{R}"))
        assertEquals("if x ≤ 0", Latex.render("\\text{if } x \\leq 0"))
        assertEquals("\\unknownx", Latex.render("\\unknown{x}"))
        assertEquals("a = b\nc = d", Latex.render("\\begin{aligned} a &= b \\\\ c &= d \\end{aligned}"))
    }

    @Test
    fun rustTokens() {
        val code = "fn main() { let x = \"hi\"; // note\n println!(\"{}\", 42); }"
        val t = Highlight.tokens(code, "rust")
        assertTrue(Tok.KEYWORD to "fn" in t)
        assertTrue(Tok.FUNC to "main" in t)
        assertTrue(Tok.STR to "\"hi\"" in t)
        assertTrue(Tok.COMMENT to "// note" in t)
        assertTrue(Tok.NUMBER to "42" in t)
        // Every character is kept.
        assertEquals(code, t.joinToString("") { it.second })
    }

    @Test
    fun pythonAndSql() {
        val t = Highlight.tokens("def f(a):\n    return 'x'  # done\n", "python")
        assertTrue(Tok.KEYWORD to "def" in t)
        assertTrue(Tok.COMMENT to "# done" in t)
        val m = Highlight.tokens("<a href=\"x\">&</a>", "html")
        assertEquals(Tok.TAG, m[0].first)
        val s = Highlight.tokens("SELECT id FROM t -- all", "sql")
        assertTrue(Tok.KEYWORD to "SELECT" in s)
        assertTrue(Tok.COMMENT to "-- all" in s)
    }

    @Test
    fun blocks() {
        val src = "# Title\n\nSome *text*\nnext line\n\n- one\n- two\n  - nested\n- [x] done\n\n1. a\n2. b\n\n```rust\nfn main() {}\n```\n\n> quoted\n> more\n\n| A | B |\n|:--|--:|\n| 1 | 2 |\n\n---\n\n$$\nx^2\n$$\n"
        val b = Markdown.parse(src)
        assertEquals(Block.Heading(1, "Title"), b[0])
        assertEquals(Block.Para("Some *text*\nnext line"), b[1])
        val l = b[2] as Block.ListBlock
        assertFalse(l.ordered)
        assertEquals(3, l.items.size)
        assertEquals(Block.Para("two"), l.items[1].blocks[0])
        assertEquals(1, (l.items[1].blocks[1] as Block.ListBlock).items.size)
        assertEquals(true, l.items[2].task)
        val o = b[3] as Block.ListBlock
        assertTrue(o.ordered && o.start == 1L && o.items.size == 2)
        assertEquals(Block.Code("rust", "fn main() {}", true), b[4])
        assertEquals(Block.Quote(listOf(Block.Para("quoted\nmore"))), b[5])
        assertEquals(Block.Table(listOf("A", "B"), listOf(Align.LEFT, Align.RIGHT), listOf(listOf("1", "2"))), b[6])
        assertEquals(Block.Rule, b[7])
        assertEquals(Block.Math("x^2"), b[8])
    }

    @Test
    fun streamingFence() {
        val b = Markdown.parse("Code:\n\n```py\nprint(1)\n")
        assertEquals(Block.Code("py", "print(1)", false), b[1])
    }

    @Test
    fun looseList() {
        val b = Markdown.parse("1. first\n\n2. second\n\n   more text\n\nAfter")
        val l = b[0] as Block.ListBlock
        assertEquals(2, l.items.size)
        assertEquals(2, l.items[1].blocks.size)
        assertEquals(Block.Para("After"), b[1])
    }

    private fun mk(s: String) = Markdown.markup(Markdown.inline(s))

    @Test
    fun inlines() {
        assertEquals("a <b>b</b> <i>c</i> <s>d</s> &lt;e&gt;", mk("a **b** *c* ~~d~~ <e>"))
        assertTrue(mk("`x<y`").contains("x&lt;y"))
        assertEquals("<a href=\"https://a.b/c?d=1&amp;e=2\">site</a>", mk("[site](https://a.b/c?d=1&e=2)"))
        assertEquals("see <a href=\"https://x.org/a\">https://x.org/a</a>.", mk("see https://x.org/a."))
        assertEquals("snake_case_name", mk("snake_case_name"))
        assertEquals("costs $5 and $6", mk("costs $5 and $6"))
        assertEquals("<i>α²</i>", mk("$\\alpha^2$"))
        assertEquals("2 * 3 * 4", mk("2 * 3 * 4"))
        assertEquals("<b><i>both</i></b>", mk("***both***"))
        assertTrue(mk("**`code` bold**").startsWith("<b><span"))
        assertEquals("a & b", Markdown.plain("**a** & `b`"))
    }
}
