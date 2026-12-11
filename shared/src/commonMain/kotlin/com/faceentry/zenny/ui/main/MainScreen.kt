package com.faceentry.zenny.ui.main

import com.faceentry.zenny.ui.theme.inkTween
import com.faceentry.zenny.ui.theme.focusIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.data.domain.PaydayBudget
import com.faceentry.zenny.data.domain.AppLanguage
import com.faceentry.zenny.data.domain.ZennyThemeMode
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.ui.components.BottomBar
import com.faceentry.zenny.ui.components.ChipRow
import com.faceentry.zenny.ui.components.MainTab
import com.faceentry.zenny.ui.components.QuietButton
import com.faceentry.zenny.ui.components.RollingYen
import com.faceentry.zenny.ui.components.Segments
import com.faceentry.zenny.ui.components.Swap
import com.faceentry.zenny.ui.components.SwapText
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.DateStyle
import com.faceentry.zenny.ui.components.dayMonth
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.components.monthName
import com.faceentry.zenny.ui.components.monthYear
import com.faceentry.zenny.ui.components.quietClick
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.stage.BlockKey
import com.faceentry.zenny.ui.stage.BlockStage
import com.faceentry.zenny.ui.stage.STAGE_EDGE
import com.faceentry.zenny.ui.stage.StageState
import com.faceentry.zenny.ui.stats.monthStart
import com.faceentry.zenny.ui.stats.nextMonth
import com.faceentry.zenny.ui.stats.previousMonth
import com.faceentry.zenny.ui.theme.ZennyTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.main_join
import zenny.shared.generated.resources.main_edit_home
import zenny.shared.generated.resources.main_edit_home_sub
import zenny.shared.generated.resources.settings_auto
import zenny.shared.generated.resources.settings_bills
import zenny.shared.generated.resources.settings_categories
import zenny.shared.generated.resources.settings_csv
import zenny.shared.generated.resources.settings_animations
import zenny.shared.generated.resources.settings_animations_sub
import zenny.shared.generated.resources.settings_csv_sub
import zenny.shared.generated.resources.settings_off
import zenny.shared.generated.resources.settings_on
import zenny.shared.generated.resources.settings_dark
import zenny.shared.generated.resources.settings_language
import zenny.shared.generated.resources.settings_light
import zenny.shared.generated.resources.settings_payments
import zenny.shared.generated.resources.settings_per_month
import zenny.shared.generated.resources.settings_sign_out
import zenny.shared.generated.resources.settings_theme
import zenny.shared.generated.resources.tab_settings
import zenny.shared.generated.resources.action_clear_search
import zenny.shared.generated.resources.action_retry
import zenny.shared.generated.resources.ic_line_back
import zenny.shared.generated.resources.ic_line_close
import zenny.shared.generated.resources.ic_line_forward
import zenny.shared.generated.resources.ic_line_search
import zenny.shared.generated.resources.main_ask_salary
import zenny.shared.generated.resources.main_bills
import zenny.shared.generated.resources.main_choose_month
import zenny.shared.generated.resources.main_everyday
import zenny.shared.generated.resources.main_filter_all
import zenny.shared.generated.resources.main_filter_income
import zenny.shared.generated.resources.main_first_purchase
import zenny.shared.generated.resources.main_kept
import zenny.shared.generated.resources.main_left
import zenny.shared.generated.resources.main_less_last
import zenny.shared.generated.resources.main_less_than
import zenny.shared.generated.resources.main_mode_category
import zenny.shared.generated.resources.main_mode_day
import zenny.shared.generated.resources.main_mode_paid
import zenny.shared.generated.resources.main_more_last
import zenny.shared.generated.resources.main_more_than
import zenny.shared.generated.resources.main_next_month
import zenny.shared.generated.resources.main_no_salary
import zenny.shared.generated.resources.main_other
import zenny.shared.generated.resources.main_overspent
import zenny.shared.generated.resources.main_previous_month
import zenny.shared.generated.resources.main_same
import zenny.shared.generated.resources.main_search
import zenny.shared.generated.resources.main_short
import zenny.shared.generated.resources.main_starts_payday
import kotlin.math.abs

/** Heights here are fixed so the blocks never shift; text grows with the phone's setting only this far. */
private const val MAX_FONT_SCALE = 1.3f
private const val HEAD = 136f

/** The part of [HEAD] that is text and grows with it. */
private const val HEAD_TEXT = 60f

class MainActions(
    val onTab: (MainTab) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onBlock: (BlockKey) -> Unit = {},
    val onMonth: (LocalDate) -> Unit = {},
    val onMode: (StatsMode) -> Unit = {},
    val onFilter: (ActivityFilter) -> Unit = {},
    /** The line about what's left until payday. */
    val onLeft: () -> Unit = {},
    /** Where that line is, for the screen that opens out of it. */
    val onLeftPlaced: (LayoutCoordinates) -> Unit = {},
    val onLanguage: (AppLanguage) -> Unit = {},
    val onTheme: (ZennyThemeMode?) -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onRetry: () -> Unit = {}
)

@Composable
fun MainScreen(
    state: MainUiState,
    search: TextFieldState,
    stage: StageState,
    actions: MainActions,
    adding: Boolean = false
) {
    val phone = LocalDensity.current
    val density = remember(phone) { Density(phone.density, phone.fontScale.coerceAtMost(MAX_FONT_SCALE)) }
    // Everything around the blocks comes and goes with them at sign-in and sign-out.
    val around by animateFloatAsState(if (stage.closed) 0f else 1f, inkTween(300, FastOutSlowInEasing))
    var pickingMonth by remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalDensity provides density) {
        Column(
            Modifier
                .fillMaxSize()
                .background(ZennyTheme.graphite.paper)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
        ) {
            Box(Modifier.focusIn { around }) { MonthBar(state, actions) { pickingMonth = true } }
            Swap(state.tab, Modifier.focusIn { around }.fillMaxWidth().height((HEAD + HEAD_TEXT * (density.fontScale - 1f).coerceAtLeast(0f)).dp), Alignment.TopStart, 8f) { tab ->
                when (tab) {
                    MainTab.Home -> HomeHead(state, actions)
                    MainTab.Activity -> ActivityHead(state, search, actions)
                    MainTab.Stats -> StatsHead(state, actions)
                    MainTab.Settings -> SettingsHead(state, actions)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    // Settings must work without the server: signing out is there.
                    state.tab == MainTab.Settings -> Stage(state, stage, actions)
                    state.loading -> Unit
                    state.error != null && !state.hasEntries -> Problem(stringResource(state.error), actions.onRetry)
                    else -> Stage(state, stage, actions)
                }
            }
            Box(Modifier.focusIn { around }) { BottomBar(state.tab, adding, actions.onTab, actions.onAdd) }
        }
        if (pickingMonth && state.tab != MainTab.Settings) {
            MonthPickerDialog(
                selected = state.ledger.month,
                firstMonth = state.firstMonth,
                currentMonth = state.ledger.today.monthStart(),
                onPick = { picked ->
                    pickingMonth = false
                    actions.onMonth(picked)
                },
                onDismiss = { pickingMonth = false }
            )
        }
    }
}

@Composable
private fun MonthBar(state: MainUiState, actions: MainActions, onPickMonth: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp).height(44.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    val month = state.ledger.month
    val style = dateStyle()
    // A bare "December" could be any year's once you are out of this one.
    val name = when {
        state.tab == MainTab.Settings -> stringResource(Res.string.tab_settings)
        month.year == state.ledger.today.year -> month.monthName(style)
        else -> month.monthYear(style)
    }
    val canPick = state.tab != MainTab.Settings && (state.canGoBack || state.canGoForward)
    val chooseLabel = stringResource(Res.string.main_choose_month)
    Box(Modifier.weight(1f), Alignment.CenterStart) {
        Row(
            Modifier
                .height(44.dp)
                .then(if (canPick) Modifier.quietClick(label = chooseLabel, onClick = onPickMonth) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SwapText(name, Modifier.semantics { heading() }, MaterialTheme.typography.titleLarge, ZennyTheme.graphite.ink)
            if (canPick) {
                Icon(
                    painterResource(Res.drawable.ic_line_forward),
                    null,
                    Modifier.size(16.dp).rotate(90f),
                    ZennyTheme.graphite.soft
                )
            }
        }
    }
    if (state.tab == MainTab.Settings) return@Row
    Arrow(Res.drawable.ic_line_back, stringResource(Res.string.main_previous_month), state.canGoBack) { actions.onMonth(previousMonth(month)) }
    Arrow(Res.drawable.ic_line_forward, stringResource(Res.string.main_next_month), state.canGoForward) { actions.onMonth(nextMonth(month)) }
}

@Composable
private fun Arrow(icon: DrawableResource, label: String, enabled: Boolean, onClick: () -> Unit) = Box(
    Modifier.size(44.dp).quietClick(enabled = enabled, onClick = onClick),
    Alignment.Center
) {
    Icon(painterResource(icon), label, Modifier.size(20.dp).alpha(if (enabled) 1f else .25f), ZennyTheme.graphite.ink)
}

@Composable
private fun HomeHead(state: MainUiState, actions: MainActions) = Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
    RollingYen(state.ledger.spentYen, Modifier.padding(top = 2.dp))
    if (state.loading || state.error != null && !state.hasEntries) return@Column
    val compare = if (state.hasEntries) compareLine(state.ledger) else stringResource(Res.string.main_first_purchase)
    val left = if (state.home.showLeft) leftLine(state) else null
    // With nothing to compare, the line below moves up.
    if (compare != null) {
        SwapText(
            compare,
            Modifier.padding(top = 4.dp).then(if (state.hasEntries) Modifier else Modifier.quietClick(onClick = actions.onAdd)),
            fit = true
        )
    }
    if (left != null) {
        val opens = state.ledger.isCurrent && state.budget !is PaydayBudget.StartsOn
        Box(Modifier.onGloballyPositioned(actions.onLeftPlaced).height(32.dp).quietClick(enabled = opens, onClick = actions.onLeft), Alignment.CenterStart) {
            SwapText(left, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight(650)), color = ZennyTheme.graphite.ink, fit = true)
        }
    }
}

private fun yen(amount: Long) = "¥" + abs(amount).groupedDigits()

@Composable
private fun compareLine(ledger: MonthLedger): String? {
    val compare = ledger.compare ?: return null
    val amount = yen(compare.diffYen)
    val month = compare.month.monthName(dateStyle())
    return when {
        compare.diffYen == 0L -> stringResource(Res.string.main_same)
        compare.samePeriod -> stringResource(if (compare.diffYen > 0) Res.string.main_more_last else Res.string.main_less_last, amount)
        else -> stringResource(if (compare.diffYen > 0) Res.string.main_more_than else Res.string.main_less_than, amount, month)
    }
}

/** This month: what's left until payday. A past one: what was kept of that month's income. */
@Composable
private fun leftLine(state: MainUiState): String? {
    val ledger = state.ledger
    if (!ledger.isCurrent) {
        val kept = ledger.incomeYen - ledger.spentYen
        return if (kept == 0L) null else stringResource(if (kept < 0) Res.string.main_overspent else Res.string.main_kept, yen(kept))
    }
    val style = dateStyle()
    return when (val budget = state.budget) {
        PaydayBudget.NoSalary -> stringResource(Res.string.main_no_salary)
        is PaydayBudget.AskReceived -> stringResource(Res.string.main_ask_salary)
        is PaydayBudget.StartsOn -> stringResource(Res.string.main_starts_payday, budget.payday.dayMonth(style))
        is PaydayBudget.Left -> stringResource(
            if (budget.leftYen < 0) Res.string.main_short else Res.string.main_left, yen(budget.leftYen), budget.payday.dayMonth(style)
        )
    }
}

@Composable
private fun ActivityHead(state: MainUiState, search: TextFieldState, actions: MainActions) = Column {
    SearchField(search, Modifier.padding(horizontal = 20.dp))
    ChipRow(filters(state), state.filter, actions.onFilter, Modifier.padding(top = 8.dp))
}

@Composable
private fun filters(state: MainUiState): List<Pair<ActivityFilter, String>> {
    val other = stringResource(Res.string.main_other)
    val all = stringResource(Res.string.main_filter_all)
    val bills = stringResource(Res.string.main_bills)
    val income = stringResource(Res.string.main_filter_income)
    return remember(state.filter, state.categories, state.payments, all) {
        buildList {
            add(ActivityFilter.All to all)
            // Only there when Stats sent you: a payment method, or entries whose category is gone.
            val filter = state.filter
            if (filter is ActivityFilter.OfPayment) add(filter to (state.payments.firstOrNull { it.id == filter.id }?.name ?: other))
            state.categories.filter { it.type == TransactionType.Expense }.forEach { add(ActivityFilter.OfCategory(it.id) to it.name) }
            if (filter == ActivityFilter.OfCategory(OTHER_ID)) add(filter to other)
            add(ActivityFilter.Bills to bills)
            add(ActivityFilter.Income to income)
        }
    }
}

@Composable
private fun SearchField(state: TextFieldState, modifier: Modifier) {
    val colors = ZennyTheme.graphite
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    val label = stringResource(Res.string.main_search)
    val style = MaterialTheme.typography.bodyLarge.copy(color = colors.ink, fontSize = 16.sp)
    BasicTextField(
        state = state,
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(colors.tile, shape)
            .then(if (focused) Modifier.border(1.5.dp, colors.ink, shape) else Modifier)
            .semantics { contentDescription = label },
        textStyle = style,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = source,
        cursorBrush = SolidColor(colors.ink),
        decorator = { inner ->
            Row(Modifier.fillMaxSize().padding(start = 14.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Icon(painterResource(Res.drawable.ic_line_search), null, Modifier.size(18.dp), colors.soft)
                Box(Modifier.weight(1f), Alignment.CenterStart) {
                    if (state.text.isEmpty()) Text(label, color = colors.soft, style = style, maxLines = 1)
                    inner()
                }
                if (state.text.isNotEmpty()) {
                    Box(Modifier.size(44.dp).quietClick { state.clearText() }, Alignment.Center) {
                        Icon(painterResource(Res.drawable.ic_line_close), stringResource(Res.string.action_clear_search), Modifier.size(16.dp), colors.soft)
                    }
                }
            }
        }
    )
}

@Composable
private fun StatsHead(state: MainUiState, actions: MainActions) = Column(Modifier.padding(horizontal = 20.dp)) {
    val modes = listOf(
        StatsMode.Category to stringResource(Res.string.main_mode_category),
        StatsMode.Day to stringResource(Res.string.main_mode_day),
        StatsMode.Paid to stringResource(Res.string.main_mode_paid)
    )
    Segments(modes, state.statsMode, actions.onMode, Modifier.fillMaxWidth())
    Row(Modifier.fillMaxWidth().padding(top = 20.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        val bold = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        Text(stringResource(Res.string.main_everyday), color = ZennyTheme.graphite.ink, style = bold)
        RollingYen(state.ledger.everydayYen, style = bold)
    }
}

@Composable
private fun SettingsHead(state: MainUiState, actions: MainActions) = Column(Modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(8.dp)) {
    val languages = listOf(AppLanguage.English to "English", AppLanguage.Japanese to "日本語")
    val language = if (dateStyle() == DateStyle.Japanese) AppLanguage.Japanese else AppLanguage.English
    Option(stringResource(Res.string.settings_language)) { Segments(languages, language, actions.onLanguage, it) }
    val themes = listOf(
        null to stringResource(Res.string.settings_auto),
        ZennyThemeMode.Light to stringResource(Res.string.settings_light),
        ZennyThemeMode.Dark to stringResource(Res.string.settings_dark)
    )
    Option(stringResource(Res.string.settings_theme)) { Segments(themes, state.theme, actions.onTheme, it) }
}

@Composable
private fun Option(name: String, choice: @Composable (Modifier) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    SwapText(name, Modifier.width(104.dp), MaterialTheme.typography.titleMedium, ZennyTheme.graphite.ink)
    choice(Modifier.weight(1f).semantics { contentDescription = name })
}

@Composable
private fun settingsRows(state: MainUiState): List<SettingsRow> {
    val joined = stringResource(Res.string.main_join)
    fun List<String>.together() = reduceOrNull { a, b -> joined.replace("%1\$s", a).replace("%2\$s", b) }.orEmpty()
    return listOf(
        SettingsRow("cats", "cats", stringResource(Res.string.settings_categories), state.categories.map { it.name }.together()),
        SettingsRow("pays", "pays", stringResource(Res.string.settings_payments), state.payments.map { it.name }.together()),
        SettingsRow("bills", BILLS_ICON, stringResource(Res.string.settings_bills), stringResource(Res.string.settings_per_month, yen(state.billsPerMonth))),
        SettingsRow("home", "tune", stringResource(Res.string.main_edit_home), stringResource(Res.string.main_edit_home_sub)),
        SettingsRow(
            "motion", "motion", stringResource(Res.string.settings_animations), stringResource(Res.string.settings_animations_sub),
            stringResource(if (state.animations) Res.string.settings_on else Res.string.settings_off)
        ),
        SettingsRow("csv", "csv", stringResource(Res.string.settings_csv), stringResource(Res.string.settings_csv_sub)),
        SettingsRow("out", "out", stringResource(Res.string.settings_sign_out), state.email.orEmpty())
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Stage(state: MainUiState, stage: StageState, actions: MainActions) {
    val colors = ZennyTheme.graphite
    val words = rememberSceneWords(state.categories, state.payments, state.ledger.today)
    val focus = LocalFocusManager.current
    val pull = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = actions.onRefresh,
        state = pull,
        // Touching the list puts the search keyboard away.
        modifier = Modifier.fillMaxSize().pointerInput(focus) {
            awaitPointerEventScope { while (true) if (awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed && !it.previousPressed }) focus.clearFocus() }
        },
        indicator = {
            PullToRefreshDefaults.Indicator(pull, state.refreshing, Modifier.align(Alignment.TopCenter), colors.tile, colors.ink)
        }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val width = maxWidth.value - STAGE_EDGE * 2
            val ledger = state.ledger
            val settings = if (state.tab == MainTab.Settings) settingsRows(state) else emptyList()
            val layout = remember(settings, state.tab, ledger, state.home, state.days, state.soon, state.trend, state.filter, state.searching, state.statsMode, state.statsDay, words, width) {
                when (state.tab) {
                    MainTab.Home -> homeScene(ledger, state.home, words, width)
                    MainTab.Activity -> activityScene(
                        state.days, state.soon, ledger.month, words, width,
                        narrowed = state.searching || state.filter != ActivityFilter.All,
                        limit = if (state.searching) SEARCH_ROWS else Int.MAX_VALUE
                    )
                    MainTab.Settings -> settingsScene(settings, ledger, words, width)
                    MainTab.Stats -> statsScene(ledger, state.trend, state.statsMode, state.statsDay, words, width)
                }
            }
            val scene = when (state.tab) {
                MainTab.Activity -> Triple(state.tab, ledger.month, state.filter)
                MainTab.Stats -> Triple(state.tab, ledger.month, state.statsMode)
                else -> Triple(state.tab, ledger.month, null)
            }
            BlockStage(layout, scene, stage, actions.onBlock)
        }
    }
}

@Composable
private fun Problem(text: String, onRetry: () -> Unit) = Column(
    Modifier.fillMaxSize().padding(horizontal = 40.dp).offset(y = (-40).dp),
    Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    Alignment.CenterHorizontally
) {
    Text(text.withJapaneseLineBreaks(), color = ZennyTheme.graphite.ink, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    QuietButton(stringResource(Res.string.action_retry), onRetry)
}
