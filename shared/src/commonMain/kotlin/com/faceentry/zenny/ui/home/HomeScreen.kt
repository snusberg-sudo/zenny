package com.faceentry.zenny.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.ui.category.categoryIcon
import com.faceentry.zenny.ui.category.composeColor
import com.faceentry.zenny.ui.category.tint
import com.faceentry.zenny.ui.components.BoxSkeleton
import com.faceentry.zenny.ui.components.LoadError
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.monthDay
import com.faceentry.zenny.ui.components.monthName
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.transaction.TransactionRow
import com.faceentry.zenny.ui.payment.icon
import com.faceentry.zenny.ui.payment.label
import com.faceentry.zenny.ui.theme.ZennyTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.transactions_untitled
import zenny.shared.generated.resources.transactions_untitled_income
import zenny.shared.generated.resources.home_see_all
import zenny.shared.generated.resources.home_change_down
import zenny.shared.generated.resources.home_change_up
import zenny.shared.generated.resources.home_change_vs
import zenny.shared.generated.resources.home_daily_avg
import zenny.shared.generated.resources.home_empty_add
import zenny.shared.generated.resources.home_empty_body
import zenny.shared.generated.resources.home_empty_title
import zenny.shared.generated.resources.home_entries
import zenny.shared.generated.resources.home_everything_else
import zenny.shared.generated.resources.home_recent
import zenny.shared.generated.resources.home_recurring
import zenny.shared.generated.resources.home_recurring_due_many
import zenny.shared.generated.resources.home_recurring_due_one
import zenny.shared.generated.resources.home_recurring_next
import zenny.shared.generated.resources.ic_autorenew
import zenny.shared.generated.resources.ic_chevron_right
import zenny.shared.generated.resources.home_this_month
import zenny.shared.generated.resources.home_title
import zenny.shared.generated.resources.home_top
import zenny.shared.generated.resources.home_where_it_went
import zenny.shared.generated.resources.ic_add
import zenny.shared.generated.resources.ic_calendar_month
import zenny.shared.generated.resources.ic_receipt_long
import zenny.shared.generated.resources.ic_savings_filled
import zenny.shared.generated.resources.ic_trending_down
import zenny.shared.generated.resources.ic_trending_up
import zenny.shared.generated.resources.zenny_mark



@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    onSeeAllTransactions: () -> Unit,
    onOpenRecurring: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors
    val month = state.month

    Column(modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        Header()

        when {
            state.loading -> HomeSkeleton()

            !state.hasTransactions && state.error != null -> LoadError(state.error, onRetry)

            !state.hasTransactions || month == null -> Welcome(state.today, onAdd)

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
                    item(key = "month") { MonthCard(month) }
                    state.recurring?.let { recurring ->
                        item(key = "recurring") { RecurringRow(recurring, onOpenRecurring) }
                    }
                    if (month.shares.isNotEmpty()) {
                        item(key = "shares") { WhereItWent(month.shares) }
                    }
                    item(key = "recent") { Recent(state.recent, onOpen, onSeeAllTransactions) }
                }
            }
        }
    }
}

@Composable
private fun Header() {
    val colors = ZennyTheme.colors

    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 6.dp).height(44.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The app mark, not an action: hidden from screen readers, which read the name beside it.
        Box(
            modifier = Modifier
                .clearAndSetSemantics { }
                .size(34.dp)
                .background(colors.primary, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(Res.drawable.zenny_mark),
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size(width = 14.dp, height = 20.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = stringResource(Res.string.home_title),
            style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
            color = colors.onSurface
        )
    }
}

@Composable
private fun MonthCard(month: MonthSummary) {
    val colors = ZennyTheme.colors
    val shape = RoundedCornerShape(28.dp)

    Column(
        Modifier
            .fillMaxWidth()
            .shadow(ZennyTheme.elevation.card, shape)
            .background(colors.surface, shape)
    ) {
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(
                    painter = painterResource(Res.drawable.ic_calendar_month),
                    contentDescription = null,
                    tint = colors.onSurfaceMuted,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(Res.string.home_this_month),
                    style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp),
                    color = colors.onSurfaceMuted
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "¥",
                    style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(end = 2.dp, bottom = 5.dp)
                )
                Text(
                    text = month.totalYen.groupedDigits(),
                    style = TextStyle(
                        fontSize = 50.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-2.4).sp,
                        lineHeight = 50.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.onSurface
                )
            }
            month.changePercent?.let { change ->
                Spacer(Modifier.height(16.dp))
                ChangeLine(change, month.previousSamePeriodYen)
            }
        }

        Box(Modifier.padding(top = 18.dp).fillMaxWidth().height(1.dp).background(colors.outline))

        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 20.dp)
        ) {
            Stat(stringResource(Res.string.home_daily_avg), "¥" + month.dailyAverageYen.groupedDigits(), Modifier.weight(1f))
            StatDivider()
            Stat(stringResource(Res.string.home_entries), month.entries.toString(), Modifier.weight(1f))
            StatDivider()
            Stat(stringResource(Res.string.home_top), month.topCategory?.name ?: "—", Modifier.weight(1f))
        }
    }
}

@Composable
private fun ChangeLine(changePercent: Int, previousYen: Long) {
    val colors = ZennyTheme.colors
    val down = changePercent < 0
    val percent = "${kotlin.math.abs(changePercent)}%"
    val spoken = stringResource(if (down) Res.string.home_change_down else Res.string.home_change_up, percent)

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(
            modifier = Modifier
                .clearAndSetSemantics { contentDescription = spoken }
                .background(colors.primaryContainer, RoundedCornerShape(9.dp))
                .padding(start = 8.dp, end = 11.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                painter = painterResource(if (down) Res.drawable.ic_trending_down else Res.drawable.ic_trending_up),
                contentDescription = null,
                tint = colors.onPrimaryContainer,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = percent,
                style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                color = colors.onPrimaryContainer
            )
        }
        Text(
            text = stringResource(Res.string.home_change_vs, previousYen.groupedDigits()).withJapaneseLineBreaks(),
            style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Medium, lineHeight = 17.sp),
            color = colors.onSurfaceMuted
        )
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    val colors = ZennyTheme.colors

    Column(modifier.padding(horizontal = 6.dp).semantics(mergeDescendants = true) {}) {
        Text(
            text = label,
            style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp),
            color = colors.onSurfaceMuted
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatDivider() {
    Box(Modifier.padding(end = 6.dp).width(1.dp).fillMaxHeight().background(ZennyTheme.colors.outline))
}

@Composable
private fun RecurringRow(recurring: HomeRecurring, onClick: () -> Unit) {
    val colors = ZennyTheme.colors
    val shape = RoundedCornerShape(22.dp)
    val due = recurring.dueCount > 0

    Row(
        modifier = Modifier
            .padding(top = 14.dp)
            .fillMaxWidth()
            .shadow(ZennyTheme.elevation.card, shape)
            .background(if (due) colors.primarySoft else colors.surface, shape)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_autorenew),
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(22.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.home_recurring),
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = colors.onSurface
            )
            val subtitle = when {
                recurring.dueCount == 1 -> stringResource(Res.string.home_recurring_due_one)
                due -> stringResource(Res.string.home_recurring_due_many, recurring.dueCount)
                recurring.nextName != null && recurring.nextOn != null ->
                    stringResource(Res.string.home_recurring_next, recurring.nextName, recurring.nextOn.monthDay(dateStyle()))
                else -> null
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    color = if (due) colors.primary else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        Icon(
            painter = painterResource(Res.drawable.ic_chevron_right),
            contentDescription = null,
            tint = colors.onSurfaceMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun WhereItWent(shares: List<CategoryShare>) {
    val colors = ZennyTheme.colors
    val shape = RoundedCornerShape(24.dp)

    Column(
        Modifier
            .padding(top = 14.dp)
            .fillMaxWidth()
            .shadow(ZennyTheme.elevation.card, shape)
            .background(colors.surface, shape)
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp)
    ) {
        Text(
            text = stringResource(Res.string.home_where_it_went),
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
            color = colors.onSurface
        )
        Spacer(Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            shares.forEach { ShareBar(it) }
        }
    }
}

@Composable
private fun ShareBar(share: CategoryShare) {
    val colors = ZennyTheme.colors
    val color = share.category?.composeColor ?: colors.onSurfaceMuted

    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(9.dp).background(color, RoundedCornerShape(3.dp)))
            Text(
                text = share.category?.name ?: stringResource(Res.string.home_everything_else),
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "¥" + share.amountYen.groupedDigits(),
                style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                color = colors.onSurface
            )
            Text(
                text = "${share.percent}%",
                style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurfaceMuted,
                textAlign = TextAlign.End,
                modifier = Modifier.width(34.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.surfaceVariant)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(share.barFraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(color, RoundedCornerShape(4.dp))
            )
        }
    }
}

@Composable
private fun Recent(recent: List<RecentTransaction>, onOpen: (String) -> Unit, onSeeAll: () -> Unit) {
    val colors = ZennyTheme.colors
    val shape = RoundedCornerShape(24.dp)

    Column(Modifier.padding(top = 20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(Res.string.home_recent),
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(Res.string.home_see_all),
                style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                color = colors.primary,
                modifier = Modifier
                    .clip(ZennyTheme.shapes.Small)
                    .clickable(role = Role.Button, onClick = onSeeAll)
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .shadow(ZennyTheme.elevation.card, shape)
                .background(colors.surface, shape)
                .clip(shape)
        ) {
            recent.forEachIndexed { index, item ->
                if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outline))
                RecentRow(item, onClick = { onOpen(item.row.id) })
            }
        }
    }
}

@Composable
private fun RecentRow(item: RecentTransaction, onClick: () -> Unit) {
    val colors = ZennyTheme.colors
    val row = item.row
    val category = row.category

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(category?.tint(colors.isDark) ?: colors.surfaceVariant, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(category?.let { categoryIcon(it.iconName) } ?: Res.drawable.ic_receipt_long),
                contentDescription = null,
                tint = category?.composeColor ?: colors.onSurfaceMuted,
                modifier = Modifier.size(21.dp)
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
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (category != null) {
                    Text(
                        text = category.name,
                        style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                row.paymentType?.let { type ->
                    Icon(
                        painter = painterResource(type.icon),
                        contentDescription = stringResource(type.label),
                        tint = colors.onSurfaceMuted,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = (if (row.isIncome) "+¥" else "¥") + row.amountYen.groupedDigits(),
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
                color = if (row.isIncome) colors.income else colors.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = item.occurredOn.monthDay(dateStyle()),
                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurfaceMuted
            )
        }
    }
}

@Composable
private fun Welcome(today: LocalDate, onAdd: () -> Unit) {
    val colors = ZennyTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 26.dp, end = 26.dp, top = 50.dp, bottom = ZennyTheme.spacing.contentBottomInset),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.clearAndSetSemantics { }) {
            Box(
                modifier = Modifier.size(118.dp).background(colors.primarySoft, RoundedCornerShape(38.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(Res.drawable.ic_savings_filled),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(52.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 6.dp, y = 6.dp)
                    .size(38.dp)
                    .shadow(ZennyTheme.elevation.raised, RoundedCornerShape(14.dp))
                    .background(colors.surface, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(Res.drawable.ic_add),
                    contentDescription = null,
                    tint = colors.onSurfaceMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(26.dp))
        Text(
            text = stringResource(Res.string.home_empty_title),
            style = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp),
            color = colors.onSurface
        )
        Spacer(Modifier.height(9.dp))
        Text(
            text = stringResource(Res.string.home_empty_body, today.monthName(dateStyle())).withJapaneseLineBreaks(),
            style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Medium, lineHeight = 21.sp),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(26.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(ZennyTheme.shapes.Pill)
                .background(colors.primary)
                .clickable(role = Role.Button, onClick = onAdd),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_add),
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size(21.dp)
            )
            Text(
                text = stringResource(Res.string.home_empty_add),
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                color = colors.onPrimary
            )
        }
    }
}

@Composable
private fun HomeSkeleton() {
    Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 6.dp)) {
        BoxSkeleton(Modifier.fillMaxWidth().height(232.dp), RoundedCornerShape(28.dp))
        Spacer(Modifier.height(14.dp))
        BoxSkeleton(Modifier.fillMaxWidth().height(210.dp), RoundedCornerShape(24.dp))
    }
}

private val previewGroceries = Category("2", TransactionType.Expense, "Groceries", 0xFF2F9E5B, "shopping_basket", isDefault = true, sortOrder = 1)
private val previewFood = Category("1", TransactionType.Expense, "Food & Dining", 0xFFE4572E, "restaurant", isDefault = true, sortOrder = 0)

private val previewState = HomeUiState(
    today = LocalDate(2026, 9, 8),
    month = MonthSummary(
        totalYen = 33_690,
        entries = 15,
        dailyAverageYen = 4_211,
        topCategory = previewGroceries,
        previousSamePeriodYen = 38_420,
        changePercent = -12,
        shares = listOf(
            CategoryShare(previewGroceries, 14_200, 42, 1f),
            CategoryShare(previewFood, 9_800, 29, 0.69f),
            CategoryShare(null, 9_690, 29, 0.68f)
        )
    ),
    recent = listOf(
        RecentTransaction(TransactionRow("2", false, 842, "セブン-イレブン", previewFood, PaymentType.IcCard), LocalDate(2026, 9, 8)),
        RecentTransaction(TransactionRow("1", false, 3_480, "業務スーパー", previewGroceries, PaymentType.CreditCard), LocalDate(2026, 9, 7))
    ),
    hasTransactions = true,
    recurring = HomeRecurring(dueCount = 1, nextName = "Netflix", nextOn = LocalDate(2026, 10, 2))
)

@Preview
@Composable
private fun HomeScreenPreview() = ZennyTheme {
    HomeScreen(previewState, {}, {}, {}, {}, {}, {})
}

@Preview
@Composable
private fun HomeScreenEmptyPreview() = ZennyTheme(darkTheme = true) {
    HomeScreen(HomeUiState(today = LocalDate(2026, 9, 8)), {}, {}, {}, {}, {}, {})
}
