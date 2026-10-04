package com.faceentry.zenny.ui.recurring

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.data.domain.Frequency
import com.faceentry.zenny.data.domain.RecurringTransaction
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.ui.category.categoryIcon
import com.faceentry.zenny.ui.category.composeColor
import com.faceentry.zenny.ui.category.tint
import com.faceentry.zenny.ui.components.DetailHeader
import com.faceentry.zenny.ui.components.LoadError
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.components.monthDay
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.theme.ZennyTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.ic_add
import zenny.shared.generated.resources.ic_autorenew
import zenny.shared.generated.resources.ic_event_upcoming
import zenny.shared.generated.resources.recurring_active_many
import zenny.shared.generated.resources.recurring_active_one
import zenny.shared.generated.resources.recurring_add
import zenny.shared.generated.resources.recurring_commitment
import zenny.shared.generated.resources.recurring_due
import zenny.shared.generated.resources.recurring_due_more
import zenny.shared.generated.resources.recurring_due_on
import zenny.shared.generated.resources.recurring_empty
import zenny.shared.generated.resources.recurring_freq_daily
import zenny.shared.generated.resources.recurring_freq_monthly
import zenny.shared.generated.resources.recurring_freq_weekly
import zenny.shared.generated.resources.recurring_freq_yearly
import zenny.shared.generated.resources.recurring_log
import zenny.shared.generated.resources.recurring_log_desc
import zenny.shared.generated.resources.recurring_next
import zenny.shared.generated.resources.recurring_next_in_many
import zenny.shared.generated.resources.recurring_next_in_one
import zenny.shared.generated.resources.recurring_next_today
import zenny.shared.generated.resources.recurring_section_bills
import zenny.shared.generated.resources.recurring_section_income
import zenny.shared.generated.resources.recurring_section_paused
import zenny.shared.generated.resources.recurring_title

@Composable
fun RecurringScreen(
    state: RecurringUiState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    onLog: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors

    Column(modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        DetailHeader(
            title = stringResource(Res.string.recurring_title),
            addDescription = stringResource(Res.string.recurring_add),
            onBack = onBack,
            onAdd = onAdd
        )

        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary, strokeWidth = 2.5.dp)
            }

            state.isEmpty && state.error != null -> LoadError(state.error, onRetry)

            else -> LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = ZennyTheme.spacing.contentBottomInset
                )
            ) {
                if (state.isEmpty) {
                    item(key = "empty") {
                        Text(
                            text = stringResource(Res.string.recurring_empty).withJapaneseLineBreaks(),
                            style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 40.dp)
                        )
                    }
                } else {
                    item(key = "commitment") { CommitmentCard(state) }
                }

                if (state.due.isNotEmpty()) {
                    item(key = "due") {
                        Section(stringResource(Res.string.recurring_due)) {
                            state.due.forEachIndexed { index, due ->
                                if (index > 0) RowDivider()
                                DueRowItem(due, state.loggingId, onOpen, onLog)
                            }
                        }
                        state.logError?.let { LogError(it) }
                    }
                }
                if (state.income.isNotEmpty()) {
                    item(key = "income") { RuleSection(Res.string.recurring_section_income, state.income, onOpen) }
                }
                if (state.bills.isNotEmpty()) {
                    item(key = "bills") { RuleSection(Res.string.recurring_section_bills, state.bills, onOpen) }
                }
                if (state.paused.isNotEmpty()) {
                    item(key = "paused") { RuleSection(Res.string.recurring_section_paused, state.paused, onOpen, paused = true) }
                }

                item(key = "add") { AddButton(onAdd) }
            }
        }
    }
}

@Composable
private fun CommitmentCard(state: RecurringUiState) {
    val colors = ZennyTheme.colors
    val shape = RoundedCornerShape(26.dp)

    Column(
        Modifier
            .fillMaxWidth()
            .shadow(ZennyTheme.elevation.card, shape)
            .background(colors.surface, shape)
            .padding(22.dp)
    ) {
        Text(
            text = stringResource(Res.string.recurring_commitment),
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp),
            color = colors.onSurfaceMuted
        )
        Row(
            modifier = Modifier.padding(top = 8.dp).semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = "¥",
                style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(end = 2.dp, bottom = 4.dp)
            )
            Text(
                text = state.monthlyYen.groupedDigits(),
                style = TextStyle(
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-2).sp,
                    lineHeight = 44.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = colors.onSurface
            )
        }
        Text(
            text = if (state.activeBills == 1) stringResource(Res.string.recurring_active_one)
            else stringResource(Res.string.recurring_active_many, state.activeBills),
            style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
        state.nextUp?.let { next ->
            Row(
                modifier = Modifier
                    .padding(top = 14.dp)
                    .fillMaxWidth()
                    .background(colors.primarySoft, ZennyTheme.shapes.Small)
                    .padding(horizontal = 13.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Icon(
                    painter = painterResource(Res.drawable.ic_event_upcoming),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(19.dp)
                )
                val amount = next.amountYen.groupedDigits()
                Text(
                    text = when (next.inDays) {
                        0 -> stringResource(Res.string.recurring_next_today, next.name, amount)
                        1 -> stringResource(Res.string.recurring_next_in_one, next.name, amount)
                        else -> stringResource(Res.string.recurring_next_in_many, next.name, amount, next.inDays)
                    },
                    style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    val colors = ZennyTheme.colors

    Text(
        text = title,
        style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold),
        color = colors.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 20.dp, bottom = 9.dp)
    )
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(ZennyTheme.elevation.card, ZennyTheme.shapes.Card)
            .background(colors.surface, ZennyTheme.shapes.Card)
            .clip(ZennyTheme.shapes.Card)
    ) {
        content()
    }
}

@Composable
private fun RuleSection(title: StringResource, rows: List<RecurringRow>, onOpen: (String) -> Unit, paused: Boolean = false) {
    Section(stringResource(title)) {
        rows.forEachIndexed { index, row ->
            if (index > 0) RowDivider()
            RuleRow(row, paused, onOpen)
        }
    }
}

@Composable
private fun RowDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(ZennyTheme.colors.outline))
}

@Composable
private fun RuleRow(row: RecurringRow, paused: Boolean, onOpen: (String) -> Unit) {
    val colors = ZennyTheme.colors
    val rule = row.rule

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = { onOpen(rule.id) })
            .padding(horizontal = 15.dp, vertical = 14.dp)
            .alpha(if (paused) 0.6f else 1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        CategoryBadge(row)
        Column(Modifier.weight(1f)) {
            RuleName(rule.name)
            Row(
                modifier = Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                FrequencyChip(rule.frequency)
                if (!paused) {
                    Text(
                        text = stringResource(Res.string.recurring_next, rule.nextDueOn.monthDay(dateStyle())),
                        style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                        color = colors.onSurfaceMuted,
                        maxLines = 1
                    )
                }
            }
        }
        Amount(rule)
    }
}

@Composable
private fun DueRowItem(due: DueRow, loggingId: String?, onOpen: (String) -> Unit, onLog: (String) -> Unit) {
    val colors = ZennyTheme.colors
    val rule = due.row.rule
    val date = due.dueOn.monthDay(dateStyle())

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = { onOpen(rule.id) })
            .padding(start = 15.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        CategoryBadge(due.row)
        Column(Modifier.weight(1f)) {
            RuleName(rule.name)
            Text(
                text = if (due.more == 0) stringResource(Res.string.recurring_due_on, date)
                else stringResource(Res.string.recurring_due_more, date, due.more),
                style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurfaceMuted,
                maxLines = 1,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
        Amount(rule)
        LogButton(
            description = stringResource(Res.string.recurring_log_desc, rule.name, date),
            busy = loggingId == rule.id,
            enabled = loggingId == null,
            onClick = { onLog(rule.id) }
        )
    }
}

@Composable
private fun LogButton(description: String, busy: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = ZennyTheme.colors

    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(ZennyTheme.shapes.Pill)
            .background(colors.primary)
            .alpha(if (enabled || busy) 1f else 0.6f)
            .semantics { contentDescription = description }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        if (busy) {
            CircularProgressIndicator(color = colors.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        } else {
            Text(
                text = stringResource(Res.string.recurring_log),
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.onPrimary
            )
        }
    }
}

@Composable
private fun LogError(message: StringResource) {
    Text(
        text = stringResource(message).withJapaneseLineBreaks(),
        style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
        color = ZennyTheme.colors.error,
        modifier = Modifier
            .padding(start = 6.dp, end = 6.dp, top = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
    )
}

@Composable
private fun CategoryBadge(row: RecurringRow) {
    val colors = ZennyTheme.colors
    val category = row.category

    Box(
        modifier = Modifier
            .size(40.dp)
            .background(category?.tint(colors.isDark) ?: colors.surfaceVariant, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(if (category != null) categoryIcon(category.iconName) else Res.drawable.ic_autorenew),
            contentDescription = null,
            tint = category?.composeColor ?: colors.onSurfaceVariant,
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun RuleName(name: String) {
    Text(
        text = name,
        style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
        color = ZennyTheme.colors.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun Amount(rule: RecurringTransaction) {
    val colors = ZennyTheme.colors
    Text(
        text = (if (rule.isIncome) "+¥" else "¥") + rule.amountYen.groupedDigits(),
        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
        color = if (rule.isIncome) colors.income else colors.onSurface
    )
}

@Composable
private fun FrequencyChip(frequency: Frequency) {
    val colors = ZennyTheme.colors
    Text(
        text = stringResource(frequency.label),
        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
        color = colors.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier
            .background(colors.surfaceVariant, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    )
}

@Composable
private fun AddButton(onAdd: () -> Unit) {
    val colors = ZennyTheme.colors

    Row(
        modifier = Modifier
            .padding(top = 20.dp)
            .fillMaxWidth()
            .height(52.dp)
            .clip(ZennyTheme.shapes.Pill)
            .background(colors.primarySoft)
            .clickable(role = Role.Button, onClick = onAdd),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_add),
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = stringResource(Res.string.recurring_add),
            style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
            color = colors.primary
        )
    }
}

internal val Frequency.label: StringResource
    get() = when (this) {
        Frequency.Daily -> Res.string.recurring_freq_daily
        Frequency.Weekly -> Res.string.recurring_freq_weekly
        Frequency.Monthly -> Res.string.recurring_freq_monthly
        Frequency.Yearly -> Res.string.recurring_freq_yearly
    }

private fun previewRule(id: String, name: String, amount: Long, next: LocalDate, type: TransactionType = TransactionType.Expense) =
    RecurringTransaction(
        id = id, type = type, name = name, amountYen = amount, categoryId = "1", paymentMethodId = "1",
        frequency = Frequency.Monthly, intervalCount = 1, startDate = next, endDate = null, nextDueOn = next,
        remindDaysBefore = null, isActive = true
    )

@Preview
@Composable
private fun RecurringScreenPreview() = ZennyTheme {
    RecurringScreen(
        state = recurringOverview(
            listOf(
                previewRule("1", "Netflix", 1590, LocalDate(2026, 10, 2)),
                previewRule("2", "ジム · Gym", 7800, LocalDate(2026, 10, 15)),
                previewRule("3", "Salary", 280000, LocalDate(2026, 10, 25), TransactionType.Income)
            ),
            categories = emptyList(),
            today = LocalDate(2026, 10, 4)
        ),
        onBack = {}, onAdd = {}, onOpen = {}, onLog = {}, onRetry = {}
    )
}
