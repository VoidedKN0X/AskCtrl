package com.vknxworks.askctrl.data.core

import java.util.Locale

/** What kind of API a provider speaks. */
enum class Kind {
    ANTHROPIC,
    OPENAI,
    /** Any server speaking OpenAI's Chat Completions (Ollama, OpenRouter, llama.cpp, vLLM, LM Studio…). */
    COMPATIBLE,
}

/**
 * A model AskCtrl knows by name, with its list prices in US dollars per million tokens: input, output, cache read,
 * cache write (5 minutes).
 */
data class Known(val id: String, val name: String, val kind: Kind, val input: Double, val output: Double, val cacheRead: Double, val cacheWrite: Double)

/**
 * The models AskCtrl knows by name, their list prices (for the cost counter) and what they accept. The model
 * pickers also list what the provider's own /v1/models returns, and you can type any model id; unknown models are
 * priced at 0 unless you set a price in Settings. Port of AskCtrl for Linux's models.rs.
 */
object Models {
    const val ANTHROPIC_DEFAULT = "claude-opus-5-5"
    const val OPENAI_DEFAULT = "gpt-6.2-sol"

    val KNOWN = listOf(
        Known("claude-opus-5-5", "Claude Opus 5.5", Kind.ANTHROPIC, 4.0, 20.0, 0.20, 5.0),
        Known("claude-sonnet-5-5", "Claude Sonnet 5.5", Kind.ANTHROPIC, 2.0, 10.0, 0.10, 2.5),
        Known("claude-haiku-5-5", "Claude Haiku 5.5", Kind.ANTHROPIC, 0.10, 0.50, 0.01, 0.125),
        Known("claude-fable-5-2", "Claude Fable 5.2", Kind.ANTHROPIC, 8.0, 40.0, 0.20, 10.0),
        Known("claude-fable-5-1", "Claude Fable 5.1", Kind.ANTHROPIC, 10.0, 50.0, 0.25, 12.5),
        Known("claude-opus-5", "Claude Opus 5", Kind.ANTHROPIC, 5.0, 25.0, 0.50, 6.25),
        Known("claude-sonnet-5", "Claude Sonnet 5", Kind.ANTHROPIC, 2.0, 10.0, 0.20, 2.5),
        Known("claude-opus-4-8", "Claude Opus 4.8", Kind.ANTHROPIC, 5.0, 25.0, 0.50, 6.25),
        Known("claude-sonnet-4-6", "Claude Sonnet 4.6", Kind.ANTHROPIC, 3.0, 15.0, 0.30, 3.75),
        Known("claude-haiku-4-5", "Claude Haiku 4.5", Kind.ANTHROPIC, 1.0, 5.0, 0.10, 1.25),
        Known("gpt-6.3-astra", "GPT-6.3 Astra", Kind.OPENAI, 8.0, 40.0, 8.0, 8.0),
        Known("gpt-6.2-sol", "GPT-6.2 Sol", Kind.OPENAI, 2.0, 10.0, 2.0, 2.0),
        Known("gpt-6.1-terra", "GPT-6.1 Terra", Kind.OPENAI, 1.0, 5.0, 1.0, 1.0),
        Known("gpt-6-luna", "GPT-6 Luna", Kind.OPENAI, 0.10, 0.50, 0.10, 0.10),
    )

    /** Claude's web search: US$10 per 1000 searches. */
    const val ANTHROPIC_SEARCH_PRICE = 0.01

    fun known(id: String): Known? = KNOWN.firstOrNull { it.id == id }

    /** A friendly name: the known one, or the id. */
    fun displayName(id: String): String = known(id)?.name ?: id

    /** A short name for a chat's model ("Opus 5.5", "llama3.2"). */
    fun shortName(id: String): String = displayName(id).removePrefix("Claude ")

    fun suggestions(kind: Kind): List<String> = KNOWN.filter { it.kind == kind }.map { it.id }

    /** Claude models that take adaptive thinking with an effort level (4.6 and later); older ones take a budget. */
    fun claudeAdaptive(model: String): Boolean {
        val m = model.lowercase(Locale.ROOT)
        if (m.contains("fable") || m.contains("mythos")) return true
        for (fam in listOf("opus-", "sonnet-", "haiku-")) {
            val i = m.indexOf(fam)
            if (i >= 0) {
                val ver = mutableListOf<Int>()
                for (p in m.substring(i + fam.length).split('-').take(2)) {
                    ver += p.toIntOrNull() ?: break
                }
                return when {
                    ver.isNotEmpty() && ver[0] >= 5 && ver[0] < 100 -> true
                    ver.size == 2 && ver[0] == 4 -> ver[1] in 6..99
                    else -> false
                }
            }
        }
        return false
    }

    /** Claude models that can retry a declined request on another model by themselves (server-side fallbacks). */
    fun claudeFallbacks(model: String): Boolean =
        model in setOf("claude-fable-5-2", "claude-fable-5-1", "claude-opus-5-5", "claude-opus-5", "claude-sonnet-5-5")

    /** Effort levels a Claude model accepts ("xhigh" arrived with Opus 4.7). */
    fun claudeEfforts(model: String): List<String> =
        if (model.contains("4-6")) listOf("low", "medium", "high", "max") else listOf("low", "medium", "high", "xhigh", "max")

    /** The cost of [u] for [model] in US dollars. [custom] is your own price (input, output per million). */
    fun cost(model: String, kind: Kind, u: Usage, custom: Pair<Double, Double>?): Double {
        val k = known(model)
        val (i, o, r, w) = when {
            custom != null && k != null -> listOf(custom.first, custom.second, k.cacheRead * custom.first / maxOf(k.input, 1e-9), k.cacheWrite * custom.first / maxOf(k.input, 1e-9))
            custom != null -> listOf(custom.first, custom.second, custom.first, custom.first)
            k != null -> listOf(k.input, k.output, k.cacheRead, k.cacheWrite)
            else -> listOf(0.0, 0.0, 0.0, 0.0)
        }
        val tokens = (u.input * i + u.output * o + u.cacheRead * r + u.cacheWrite * w) / 1_000_000.0
        val search = if (kind == Kind.ANTHROPIC) u.searches * ANTHROPIC_SEARCH_PRICE else 0.0
        return tokens + search
    }

    /** "$0.0123" with sensible precision. */
    fun money(usd: Double): String = when {
        usd == 0.0 -> "$0"
        usd < 0.01 -> "$" + String.format(Locale.ROOT, "%.4f", usd)
        usd < 10.0 -> "$" + String.format(Locale.ROOT, "%.3f", usd)
        else -> "$" + String.format(Locale.ROOT, "%.2f", usd)
    }

    /** A list price: "$4", "$0.10", "$2.50". */
    fun price(usd: Double): String =
        if (usd % 1.0 == 0.0) "$" + String.format(Locale.ROOT, "%.0f", usd) else "$" + String.format(Locale.ROOT, "%.2f", usd)

    /** "12.3k" tokens. */
    fun tokens(n: Long): String = when {
        n < 1000 -> n.toString()
        n < 1_000_000 -> String.format(Locale.ROOT, "%.1fk", n / 1000.0)
        else -> String.format(Locale.ROOT, "%.2fM", n / 1_000_000.0)
    }
}
