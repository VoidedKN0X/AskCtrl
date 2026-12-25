package com.vknxworks.askctrl.data.store

import com.vknxworks.askctrl.data.core.Usage
import com.vknxworks.askctrl.data.crypto.LastGood
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.YearMonth

@Serializable
data class Counter(val usage: Usage = Usage(), val requests: Long = 0)

/** month ("2026-12") → provider → model → counter. Same file format as AskCtrl for Linux's usage.json. */
@Serializable
data class Counters(
    val months: Map<String, Map<String, Map<String, Counter>>> = emptyMap(),
    /** When the counter was last reset (unix seconds), 0 = never. */
    val since: Long = 0,
)

/**
 * The usage counter: tokens, web searches and the estimated cost per provider and model, from the usage fields of
 * every answer, by month. Only counts, no text: a plain JSON file in the app's private folder.
 */
class UsageCounter(file: File, copy: File) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Kept twice; what can't be read is set aside, never written over. */
    private val saved = LastGood(file, copy) { decode(it) != null }

    private fun decode(b: ByteArray) = runCatching { json.decodeFromString(Counters.serializer(), String(b)) }.getOrNull()
    private val _counters = MutableStateFlow(Counters())
    val counters: StateFlow<Counters> = _counters

    @Synchronized
    fun load() {
        _counters.value = saved.read().bytes?.let(::decode) ?: Counters()
    }

    private fun write(c: Counters, startOver: Boolean = false) {
        _counters.value = c
        saved.write(json.encodeToString(Counters.serializer(), c).toByteArray(), another = startOver)
    }

    @Synchronized
    fun add(provider: String, model: String, u: Usage) {
        val c = _counters.value
        val month = thisMonth()
        val provs = c.months[month].orEmpty().toMutableMap()
        val models = provs[provider].orEmpty().toMutableMap()
        val cur = models[model] ?: Counter()
        models[model] = Counter(cur.usage + u, cur.requests + 1)
        provs[provider] = models
        write(c.copy(months = c.months + (month to provs)))
    }

    @Synchronized
    fun reset() = write(Counters(since = System.currentTimeMillis() / 1000), startOver = true)

    companion object {
        fun thisMonth(): String = YearMonth.now().toString()

        /** provider → model → counter, for one month or (null) all time. */
        fun totals(c: Counters, month: String?): Map<String, Map<String, Counter>> {
            val out = sortedMapOf<String, MutableMap<String, Counter>>()
            for ((m, provs) in c.months) {
                if (month != null && month != m) continue
                for ((p, models) in provs) for ((model, ctr) in models) {
                    val e = out.getOrPut(p) { sortedMapOf() }
                    val cur = e[model] ?: Counter()
                    e[model] = Counter(cur.usage + ctr.usage, cur.requests + ctr.requests)
                }
            }
            return out
        }
    }
}
