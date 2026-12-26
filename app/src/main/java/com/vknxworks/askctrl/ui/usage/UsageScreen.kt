package com.vknxworks.askctrl.ui.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.askctrl.R
import com.vknxworks.askctrl.container
import com.vknxworks.askctrl.data.core.Kind
import com.vknxworks.askctrl.data.core.Models
import com.vknxworks.askctrl.data.core.Usage
import com.vknxworks.askctrl.data.store.Providers
import com.vknxworks.askctrl.data.store.UsageCounter
import com.vknxworks.askctrl.ui.components.ConfirmDialog
import com.vknxworks.askctrl.ui.components.CtrlSecondaryButton
import com.vknxworks.askctrl.ui.components.Group
import com.vknxworks.askctrl.ui.components.GroupRow
import com.vknxworks.askctrl.ui.components.LocalBottomClearance
import com.vknxworks.askctrl.ui.components.MessageView
import com.vknxworks.askctrl.ui.components.SectionLabel
import com.vknxworks.askctrl.ui.components.TabTitle
import com.vknxworks.askctrl.ui.components.plural
import com.vknxworks.askctrl.ui.components.providerName
import com.vknxworks.askctrl.ui.components.toast
import com.vknxworks.askctrl.ui.nav.UsageRoute
import com.vknxworks.askctrl.ui.nav.rememberTabScrollState
import com.vknxworks.askctrl.ui.theme.CtrlColors
import com.vknxworks.askctrl.ui.theme.CtrlType
import com.vknxworks.askctrl.ui.theme.Gutter
import com.vknxworks.askctrl.ui.theme.PulseColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = CtrlColors.Text)
        Text(label, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
    }
}

/**
 * The Usage tab: what your API keys were used for, from the usage the providers report with every answer: tokens in
 * and out (and from the cache), web searches and the estimated cost at list prices, this month or all time.
 */
@Composable
fun UsageScreen() {
    val ctx = LocalContext.current
    val c = ctx.container
    val counters by c.usage.counters.collectAsStateWithLifecycle()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    var monthOnly by rememberSaveable { mutableStateOf(true) }
    var resetting by rememberSaveable { mutableStateOf(false) }
    val totals = UsageCounter.totals(counters, if (monthOnly) UsageCounter.thisMonth() else null)
    var all = Usage()
    var requests = 0L
    for (m in totals.values) for (ctr in m.values) {
        all += ctr.usage
        requests += ctr.requests
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberTabScrollState(UsageRoute)).padding(bottom = LocalBottomClearance.current + 24.dp)) {
        TabTitle(stringResource(R.string.tab_usage), Modifier.statusBarsPadding())
        Row(Modifier.padding(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((v, label) in listOf(true to R.string.this_month, false to R.string.all_time)) {
                val sel = monthOnly == v
                val shape = RoundedCornerShape(percent = 50)
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (sel) PulseColors.TabInk else CtrlColors.Text,
                    modifier = Modifier.clip(shape).background(if (sel) PulseColors.TabFill else CtrlColors.Surface)
                        .border(1.dp, if (sel) PulseColors.TabFill else CtrlColors.ControlOutline, shape)
                        .clickable { monthOnly = v }.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
        // The hero: the total.
        Column(Modifier.fillMaxWidth().padding(horizontal = Gutter + 4.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionLabel(stringResource(if (monthOnly) R.string.this_month_est else R.string.all_time_est))
            Text(Models.money(all.cost), style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 44.sp), color = CtrlColors.Text)
            Text(
                "${plural(R.string.n_answer_one, R.string.n_answer_other, requests)} · ${Models.tokens(all.totalIn)} ${stringResource(R.string.tokens_in)} · ${Models.tokens(all.output)} ${stringResource(R.string.tokens_out)}",
                style = CtrlType.Data, color = CtrlColors.Muted,
            )
        }
        if (totals.isEmpty()) {
            // This page already scrolls and keeps clear of the bottom bar: the message takes the height it needs.
            CompositionLocalProvider(LocalBottomClearance provides 0.dp) {
                MessageView(Icons.Outlined.Insights, stringResource(R.string.nothing_used), stringResource(R.string.nothing_used_body), Modifier.heightIn(min = 280.dp))
            }
        }
        for ((prov, models) in totals) {
            var sum = Usage()
            var req = 0L
            for (ctr in models.values) {
                sum += ctr.usage
                req += ctr.requests
            }
            val footer = when (Providers.kind(s, prov)) {
                Kind.ANTHROPIC -> stringResource(R.string.usage_footer_anthropic)
                Kind.OPENAI -> stringResource(R.string.usage_footer_openai)
                Kind.COMPATIBLE -> stringResource(R.string.usage_footer_other)
            }
            Group(providerName(s, prov), footer = footer) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row {
                        Stat(Models.money(sum.cost), stringResource(R.string.cost), Modifier.weight(1f))
                        Stat(req.toString(), stringResource(R.string.answers_label), Modifier.weight(1f))
                        Stat(sum.searches.toString(), stringResource(R.string.searches), Modifier.weight(1f))
                    }
                    Row {
                        Stat(Models.tokens(sum.input + sum.cacheWrite), stringResource(R.string.input), Modifier.weight(1f))
                        Stat(Models.tokens(sum.cacheRead), stringResource(R.string.from_cache), Modifier.weight(1f))
                        Stat(Models.tokens(sum.output), stringResource(R.string.output), Modifier.weight(1f))
                    }
                }
                for ((model, ctr) in models) {
                    val sub = "${plural(R.string.n_answer_one, R.string.n_answer_other, ctr.requests)} · ${Models.tokens(ctr.usage.totalIn)} ${stringResource(R.string.tokens_in)} · ${Models.tokens(ctr.usage.output)} ${stringResource(R.string.tokens_out)}"
                    GroupRow(Models.displayName(model), sub, value = Models.money(ctr.usage.cost))
                }
            }
        }
        if (counters.since > 0) {
            val d = Instant.ofEpochSecond(counters.since).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))
            Text(stringResource(R.string.counting_since, d), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
        }
        CtrlSecondaryButton(onClick = { resetting = true }, modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 16.dp)) {
            Icon(Icons.Outlined.ClearAll, null, Modifier.padding(end = 8.dp))
            Text(stringResource(R.string.reset_counter))
        }
        Spacer(Modifier.height(8.dp))
    }
    if (resetting) {
        ConfirmDialog(stringResource(R.string.reset_counter_title), stringResource(R.string.reset_counter_body), stringResource(R.string.reset), onDismiss = { resetting = false }) {
            resetting = false
            c.usage.reset()
            ctx.toast(R.string.reset_done)
        }
    }
}
