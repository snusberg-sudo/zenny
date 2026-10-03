package com.faceentry.zenny.ui.transaction

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.ui.components.Segment
import com.faceentry.zenny.ui.components.SegmentedControl
import zenny.shared.generated.resources.transaction_kind_income
import zenny.shared.generated.resources.transactions_day_mixed
import zenny.shared.generated.resources.transactions_footer_income_many
import zenny.shared.generated.resources.transactions_footer_income_one
import zenny.shared.generated.resources.transactions_footer_mixed
import zenny.shared.generated.resources.transactions_kind_all
import zenny.shared.generated.resources.transactions_kind_expenses
import zenny.shared.generated.resources.transactions_untitled_income
import kotlinx.datetime.format
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import zenny.shared.generated.resources.transactions_filters
import zenny.shared.generated.resources.transactions_filters_active
import zenny.shared.generated.resources.transactions_no_filter_matches
import zenny.shared.generated.resources.filter_amount_between
import zenny.shared.generated.resources.filter_amount_max
import zenny.shared.generated.resources.filter_amount_min
import zenny.shared.generated.resources.filter_range_3months_long
import zenny.shared.generated.resources.filter_range_month
import zenny.shared.generated.resources.filter_remove
import zenny.shared.generated.resources.filter_reset
import zenny.shared.generated.resources.ic_close
import zenny.shared.generated.resources.ic_tune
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.ui.category.categoryIcon
import com.faceentry.zenny.ui.category.composeColor
import com.faceentry.zenny.ui.category.ink
import com.faceentry.zenny.ui.category.tint
import com.faceentry.zenny.ui.components.BoxSkeleton
import com.faceentry.zenny.ui.components.LoadError
import com.faceentry.zenny.ui.components.TextSkeleton
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.payment.icon
import com.faceentry.zenny.ui.payment.label
import com.faceentry.zenny.ui.theme.ZennyTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.transactions_empty_add
import zenny.shared.generated.resources.transactions_empty_body
import zenny.shared.generated.resources.transactions_empty_title
import zenny.shared.generated.resources.transactions_footer_many
import zenny.shared.generated.resources.transactions_footer_one
import zenny.shared.generated.resources.transactions_no_matches
import zenny.shared.generated.resources.transactions_search
import zenny.shared.generated.resources.transactions_title
import zenny.shared.generated.resources.transactions_untitled
import zenny.shared.generated.resources.ic_add
import zenny.shared.generated.resources.ic_receipt_long
import zenny.shared.generated.resources.ic_search

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionListScreen(
    state: TransactionListUiState,
    search: TextFieldState,
    today: LocalDate,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    onSelectType: (TransactionType?) -> Unit,
    onOpenFilters: () -> Unit,
    onToggleCategory: (String) -> Unit,
    onTogglePaymentMethod: (String) -> Unit,
    onClearDateRange: () -> Unit,
    onClearAmounts: () -> Unit,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors

    Column(modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        Text(
            text = stringResource(Res.string.transactions_title),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onSurface,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 10.dp)
        )
        Row(
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            SearchField(search, Modifier.weight(1f))
            FilterButton(state.filter.activeCount, onOpenFilters)
        }
        if (state.hasTransactions) {
            SegmentedControl(
                segments = TypeSegments,
                selected = state.filter.type,
                onSelect = onSelectType,
                height = 36.dp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            )
        }
        if (state.hasTransactions && state.filter.isActive) {
            ActiveFilters(
                filter = state.filter,
                categories = state.categories,
                paymentMethods = state.paymentMethods,
                onToggleCategory = onToggleCategory,
                onTogglePaymentMethod = onTogglePaymentMethod,
                onClearDateRange = onClearDateRange,
                onClearAmounts = onClearAmounts
            )
        }

        when {
            state.loading -> TransactionListSkeleton()

            !state.hasTransactions && state.error != null -> LoadError(state.error, onRetry)

            !state.hasTransactions -> EmptyState(onAdd)

            else -> PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = ZennyTheme.spacing.contentBottomInset
                    )
                ) {
                    if (state.groups.isEmpty()) {
                        item(key = "no-matches") {
                            NoMatches(search.text.toString().trim(), state.filter.isActive, onResetFilters)
                        }
                    }
                    // One card per day holding its rows: days are short, so per-row items buy nothing.
                    items(state.groups, key = { it.date.toString() }) { group ->
                        DayGroup(group, today, onOpen)
                    }
                    if (state.shownCount > 0) {
                        item(key = "footer") { Footer(state.shownCount, state.shownIncomeYen, state.shownExpenseYen) }
                    }
                }
            }
        }
    }
}

/** All / Expenses / Income; income keeps its colour when picked, as on the add form. */
private val TypeSegments: List<Segment<TransactionType?>>
    @Composable get() = listOf(
        Segment(null, Res.string.transactions_kind_all),
        Segment(TransactionType.Expense, Res.string.transactions_kind_expenses),
        Segment(TransactionType.Income, Res.string.transaction_kind_income, selectedColor = ZennyTheme.colors.income)
    )

@Composable
private fun SearchField(state: TextFieldState, modifier: Modifier = Modifier) {
    val colors = ZennyTheme.colors
    val textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
    val placeholder = stringResource(Res.string.transactions_search)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(colors.surfaceVariant, ZennyTheme.shapes.Pill)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_search),
            contentDescription = null,
            tint = colors.onSurfaceMuted,
            modifier = Modifier.size(21.dp)
        )
        BasicTextField(
            state = state,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = textStyle,
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.weight(1f),
            decorator = { field ->
                if (state.text.isEmpty()) {
                    Text(placeholder, style = textStyle.copy(color = colors.onSurfaceMuted), maxLines = 1)
                }
                field()
            }
        )
    }
}

@Composable
private fun DayGroup(group: TransactionDayGroup, today: LocalDate, onOpen: (String) -> Unit) {
    val colors = ZennyTheme.colors
    val captionStyle = TextStyle(fontSize = 12.5.sp, letterSpacing = 0.2.sp)

    Column(Modifier.padding(bottom = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 8.dp)) {
            Text(
                text = transactionDayLabel(group.date, today),
                style = captionStyle.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = dayTotal(group.incomeYen, group.expenseYen),
                style = captionStyle.copy(fontWeight = FontWeight.Bold),
                color = colors.onSurfaceMuted
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(ZennyTheme.elevation.card, ZennyTheme.shapes.Card)
                .background(colors.surface, ZennyTheme.shapes.Card)
                .clip(ZennyTheme.shapes.Card)
        ) {
            group.rows.forEachIndexed { index, row ->
                if (index > 0) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outline))
                }
                TransactionRowItem(row, onClick = { onOpen(row.id) })
            }
        }
    }
}

@Composable
private fun TransactionRowItem(row: TransactionRow, onClick: () -> Unit) {
    val colors = ZennyTheme.colors
    val category = row.category

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(category?.tint(colors.isDark) ?: colors.surfaceVariant, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(category?.let { categoryIcon(it.iconName) } ?: Res.drawable.ic_receipt_long),
                contentDescription = null,
                tint = category?.composeColor ?: colors.onSurfaceMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(Modifier.weight(1f)) {
            Text(
                text = row.title ?: category?.name ?: stringResource(
                    if (row.isIncome) Res.string.transactions_untitled_income else Res.string.transactions_untitled
                ),
                style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                if (category != null) CategoryChip(category)
                row.paymentType?.let { type ->
                    Icon(
                        painter = painterResource(type.icon),
                        contentDescription = stringResource(type.label),
                        tint = colors.onSurfaceMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        Text(
            text = (if (row.isIncome) "+¥" else "¥") + row.amountYen.groupedDigits(),
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
            color = if (row.isIncome) colors.income else colors.onSurface
        )
    }
}

@Composable
private fun CategoryChip(category: Category) {
    val colors = ZennyTheme.colors

    Row(
        modifier = Modifier
            .background(category.tint(colors.isDark), RoundedCornerShape(7.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(Modifier.size(6.dp).background(category.composeColor, RoundedCornerShape(3.dp)))
        Text(
            text = category.name,
            style = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
            color = category.ink(colors.isDark),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** "+¥18,000 · ¥2,690" for a day with both; just the side there is otherwise. */
@Composable
private fun dayTotal(incomeYen: Long, expenseYen: Long): String = when {
    incomeYen > 0 && expenseYen > 0 ->
        stringResource(Res.string.transactions_day_mixed, incomeYen.groupedDigits(), expenseYen.groupedDigits())
    incomeYen > 0 -> "+¥" + incomeYen.groupedDigits()
    else -> "¥" + expenseYen.groupedDigits()
}

@Composable
private fun Footer(count: Int, incomeYen: Long, expenseYen: Long) {
    val income = incomeYen.groupedDigits()
    val spent = expenseYen.groupedDigits()
    Text(
        text = when {
            incomeYen > 0 && expenseYen > 0 -> stringResource(Res.string.transactions_footer_mixed, count, income, spent)
            incomeYen > 0 -> if (count == 1) stringResource(Res.string.transactions_footer_income_one, income)
                else stringResource(Res.string.transactions_footer_income_many, count, income)
            else -> if (count == 1) stringResource(Res.string.transactions_footer_one, spent)
                else stringResource(Res.string.transactions_footer_many, count, spent)
        },
        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
        color = ZennyTheme.colors.onSurfaceMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp)
    )
}

@Composable
private fun NoMatches(query: String, filtersActive: Boolean, onResetFilters: () -> Unit) {
    val colors = ZennyTheme.colors

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (query.isNotEmpty()) stringResource(Res.string.transactions_no_matches, query)
            else stringResource(Res.string.transactions_no_filter_matches),
            style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (filtersActive) {
            Text(
                text = stringResource(Res.string.filter_reset),
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.primary,
                modifier = Modifier
                    .padding(top = 10.dp)
                    .clip(ZennyTheme.shapes.Small)
                    .clickable(role = Role.Button, onClick = onResetFilters)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

/** The filter sheet's button; filled and dotted while any filter is on. */
@Composable
private fun FilterButton(activeCount: Int, onClick: () -> Unit) {
    val colors = ZennyTheme.colors
    val active = activeCount > 0
    val description = if (active) stringResource(Res.string.transactions_filters_active, activeCount)
    else stringResource(Res.string.transactions_filters)

    Box(
        modifier = Modifier
            .size(50.dp)
            .clip(ZennyTheme.shapes.Medium)
            .background(if (active) colors.primaryContainer else colors.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_tune),
            contentDescription = null,
            tint = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        if (active) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 9.dp, end = 9.dp)
                    .size(8.dp)
                    .background(colors.primary, RoundedCornerShape(4.dp))
            )
        }
    }
}

/** "Sep 1", in a custom date range chip. */
private val RangeDayFormat = LocalDate.Format {
    monthName(MonthNames.ENGLISH_ABBREVIATED)
    char(' ')
    day(padding = Padding.NONE)
}

/** One removable chip per active filter, under the search field. */
@Composable
private fun ActiveFilters(
    filter: TransactionFilter,
    categories: List<Category>,
    paymentMethods: List<PaymentMethod>,
    onToggleCategory: (String) -> Unit,
    onTogglePaymentMethod: (String) -> Unit,
    onClearDateRange: () -> Unit,
    onClearAmounts: () -> Unit
) {
    val rangeLabel = when (filter.range) {
        DateRange.AllTime -> null
        DateRange.ThisMonth -> stringResource(Res.string.filter_range_month)
        DateRange.LastThreeMonths -> stringResource(Res.string.filter_range_3months_long)
        DateRange.Custom -> {
            val start = filter.customStart
            val end = filter.customEnd
            when {
                start == null || end == null -> null
                start == end -> start.format(RangeDayFormat)
                else -> "${start.format(RangeDayFormat)} – ${end.format(RangeDayFormat)}"
            }
        }
    }
    val min = filter.minYen
    val max = filter.maxYen
    val amountLabel = when {
        min != null && max != null -> stringResource(Res.string.filter_amount_between, min.groupedDigits(), max.groupedDigits())
        min != null -> stringResource(Res.string.filter_amount_min, min.groupedDigits())
        max != null -> stringResource(Res.string.filter_amount_max, max.groupedDigits())
        else -> null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rangeLabel?.let { RemovableChip(it, onClearDateRange) }
        amountLabel?.let { RemovableChip(it, onClearAmounts) }
        categories.filter { it.id in filter.categoryIds }.forEach { category ->
            RemovableChip(category.name) { onToggleCategory(category.id) }
        }
        paymentMethods.filter { it.id in filter.paymentMethodIds }.forEach { method ->
            RemovableChip(method.name) { onTogglePaymentMethod(method.id) }
        }
    }
}

@Composable
private fun RemovableChip(label: String, onRemove: () -> Unit) {
    val colors = ZennyTheme.colors
    val description = stringResource(Res.string.filter_remove, label)

    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.primaryContainer)
            .clickable(role = Role.Button, onClick = onRemove)
            .clearAndSetSemantics { contentDescription = description; role = Role.Button }
            .padding(start = 13.dp, end = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
            color = colors.onPrimaryContainer,
            maxLines = 1
        )
        Icon(
            painter = painterResource(Res.drawable.ic_close),
            contentDescription = null,
            tint = colors.onPrimaryContainer,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun EmptyState(onAdd: () -> Unit) {
    val colors = ZennyTheme.colors

    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 34.dp, end = 34.dp, top = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(96.dp).background(colors.surfaceVariant, RoundedCornerShape(32.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_receipt_long),
                contentDescription = null,
                tint = colors.onSurfaceMuted,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = stringResource(Res.string.transactions_empty_title),
            style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
            color = colors.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(Res.string.transactions_empty_body),
            style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Medium, lineHeight = 21.sp),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        Row(
            modifier = Modifier
                .height(48.dp)
                .clip(ZennyTheme.shapes.Pill)
                .background(colors.primaryContainer)
                .clickable(role = Role.Button, onClick = onAdd)
                .padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_add),
                contentDescription = null,
                tint = colors.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(Res.string.transactions_empty_add),
                style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                color = colors.onPrimaryContainer
            )
        }
    }
}

/** Two days' worth of placeholder rows, laid out like the real list. */
@Composable
private fun TransactionListSkeleton() {
    Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 6.dp)) {
        listOf(3, 2).forEach { rows ->
            TextSkeleton(
                style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold),
                widthHint = "Wed, Sep 30",
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
            )
            BoxSkeleton(
                modifier = Modifier.fillMaxWidth().height((62 * rows).dp),
                shape = ZennyTheme.shapes.Card
            )
            Spacer(Modifier.height(18.dp))
        }
    }
}

private val previewFood = Category("1", TransactionType.Expense, "Food & Dining", 0xFFE4572E, "restaurant", isDefault = true, sortOrder = 0)
private val previewSideJob = Category("3", TransactionType.Income, "Side job", 0xFF2A7FBF, "laptop_mac", isDefault = false, sortOrder = 0)
private val previewGroceries = Category("2", TransactionType.Expense, "Groceries", 0xFF2F9E5B, "shopping_basket", isDefault = true, sortOrder = 1)

private val previewState = TransactionListUiState(
    groups = listOf(
        TransactionDayGroup(
            date = LocalDate(2026, 9, 30),
            incomeYen = 18_000,
            expenseYen = 2_458,
            rows = listOf(
                TransactionRow("4", true, 18_000, "ココナラ", previewSideJob, PaymentType.Bank),
                TransactionRow("3", false, 1_320, "業務スーパー", previewGroceries, PaymentType.CreditCard),
                TransactionRow("2", false, 1_138, "Lawson", previewFood, PaymentType.IcCard)
            )
        ),
        TransactionDayGroup(
            date = LocalDate(2026, 9, 28),
            incomeYen = 0,
            expenseYen = 860,
            rows = listOf(TransactionRow("1", false, 860, null, previewFood, PaymentType.Cash))
        )
    ),
    shownCount = 4,
    shownIncomeYen = 18_000,
    shownExpenseYen = 3_318,
    hasTransactions = true
)

@Preview
@Composable
private fun TransactionListScreenPreview() = ZennyTheme {
    TransactionListScreen(previewState, TextFieldState(), LocalDate(2026, 9, 30), {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
}

@Preview
@Composable
private fun TransactionListScreenEmptyPreview() = ZennyTheme {
    TransactionListScreen(TransactionListUiState(), TextFieldState(), LocalDate(2026, 9, 30), {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
}

@Preview
@Composable
private fun TransactionListScreenLoadingPreview() = ZennyTheme {
    TransactionListScreen(TransactionListUiState(loading = true), TextFieldState(), LocalDate(2026, 9, 30), {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
}
