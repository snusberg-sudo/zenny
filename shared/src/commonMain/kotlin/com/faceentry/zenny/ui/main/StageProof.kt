package com.faceentry.zenny.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.faceentry.zenny.data.domain.HomeConfig
import com.faceentry.zenny.di.AppContainer
import com.faceentry.zenny.ui.stage.BlockKey
import com.faceentry.zenny.ui.stage.BlockStage
import com.faceentry.zenny.ui.stage.STAGE_EDGE
import com.faceentry.zenny.ui.stage.rememberStageState
import com.faceentry.zenny.ui.stats.monthStart
import com.faceentry.zenny.ui.stats.monthTotals
import com.faceentry.zenny.ui.stats.nextMonth
import com.faceentry.zenny.ui.stats.previousMonth
import com.faceentry.zenny.ui.theme.Graphite
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.main_mode_category
import zenny.shared.generated.resources.main_mode_day
import zenny.shared.generated.resources.main_mode_paid
import zenny.shared.generated.resources.tab_activity
import zenny.shared.generated.resources.tab_home
import zenny.shared.generated.resources.tab_stats
import kotlin.time.Clock

private enum class ProofTab { Home, Activity, Stats }

/** Temporary: the moving blocks with sample data and bare controls, to judge smoothness on a real phone. */
@Composable
fun StageProof(container: AppContainer) {
    LaunchedEffect(container) {
        launch { container.categoryRepository.refresh() }
        launch { container.paymentMethodRepository.refresh() }
        launch { container.recurringRepository.refresh() }
        launch { container.transactionRepository.refresh() }
    }
    val transactions by container.transactionRepository.transactions.collectAsStateWithLifecycle()
    val categories by container.categoryRepository.categories.collectAsStateWithLifecycle()
    val payments by container.paymentMethodRepository.paymentMethods.collectAsStateWithLifecycle()
    val rules by container.recurringRepository.recurring.collectAsStateWithLifecycle()

    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    var tab by remember { mutableStateOf(ProofTab.Home) }
    var month by remember { mutableStateOf(today.monthStart()) }
    var mode by remember { mutableStateOf(StatsMode.Category) }
    var day by remember { mutableStateOf<LocalDate?>(null) }
    var filter by remember { mutableStateOf<ActivityFilter>(ActivityFilter.All) }
    var dark by remember { mutableStateOf(false) }

    val colors = if (dark) Graphite.dark else Graphite.light
    val family = MaterialTheme.typography.bodyLarge.fontFamily
    val words = rememberSceneWords(categories, payments, today)
    val ledger = remember(transactions, categories, payments, rules, month) {
        monthLedger(transactions, categories, payments, rules, month, today)
    }
    val stage = rememberStageState()

    @Composable
    fun Press(text: String, chosen: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) = Text(
        text = text,
        color = if (chosen) colors.ink else colors.soft,
        style = TextStyle(fontFamily = family, fontSize = 15.sp, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium),
        modifier = modifier.clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp, vertical = 12.dp)
    )

    fun tap(key: BlockKey) {
        val id = (key as? BlockKey.Group)?.id ?: return
        val value = id.substringAfter(':')
        when (id.substringBefore(':')) {
            "cat" -> { filter = ActivityFilter.OfCategory(value); tab = ProofTab.Activity }
            "pay" -> { filter = ActivityFilter.OfPayment(value); tab = ProofTab.Activity }
            "bills" -> { filter = ActivityFilter.Bills; tab = ProofTab.Activity }
            "day" -> { day = LocalDate.parse(value); mode = StatsMode.Day; tab = ProofTab.Stats }
            "month" -> month = LocalDate.parse("$value-01")
        }
    }

    Column(Modifier.fillMaxSize().background(colors.paper).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(words.month(month), Modifier.weight(1f), colors.ink, style = TextStyle(fontFamily = family, fontSize = 17.sp, fontWeight = FontWeight.Bold))
            Press(if (dark) "Light" else "Dark", false) { dark = !dark }
            Press("<", false) { month = previousMonth(month) }
            Press(">", false) { if (month < today.monthStart()) month = nextMonth(month) }
        }
        Text(
            words.yen(ledger.spentYen), Modifier.padding(horizontal = 20.dp), colors.ink,
            style = TextStyle(fontFamily = family, fontSize = 46.sp, fontWeight = FontWeight.Bold, letterSpacing = (-2).sp, fontFeatureSettings = "tnum")
        )
        Row(Modifier.padding(horizontal = 10.dp).height(44.dp)) {
            if (tab == ProofTab.Stats) {
                val names = listOf(Res.string.main_mode_category, Res.string.main_mode_day, Res.string.main_mode_paid)
                StatsMode.entries.forEachIndexed { i, it -> Press(stringResource(names[i]), mode == it) { mode = it } }
            }
        }
        Spacer(Modifier.height(8.dp))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val width = maxWidth.value - STAGE_EDGE * 2
            val layout = remember(ledger, tab, mode, day, filter, words, width) {
                when (tab) {
                    ProofTab.Home -> homeScene(ledger, HomeConfig(), words, width)
                    ProofTab.Activity -> activityScene(
                        activityDays(transactions, categories, payments, month, filter, ""),
                        ledger.upcoming.takeIf { filter == ActivityFilter.All || filter == ActivityFilter.Bills }.orEmpty(),
                        month, words, width
                    )
                    ProofTab.Stats -> statsScene(ledger, monthTotals(transactions.filter { !it.isIncome }, today, 6), mode, day, words, width)
                }
            }
            if (transactions.isNotEmpty() && rules.isNotEmpty()) BlockStage(layout, Triple(tab, mode, month to filter), stage, colors, family, ::tap)
        }
        Row(Modifier.fillMaxWidth().height(60.dp), verticalAlignment = Alignment.CenterVertically) {
            val names = listOf(Res.string.tab_home, Res.string.tab_activity, Res.string.tab_stats)
            ProofTab.entries.forEachIndexed { i, it ->
                Press(stringResource(names[i]), tab == it, Modifier.weight(1f)) { filter = ActivityFilter.All; tab = it }
            }
        }
    }
}
