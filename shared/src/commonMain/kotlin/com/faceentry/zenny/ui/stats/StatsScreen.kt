package com.faceentry.zenny.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.faceentry.zenny.ui.category.categoryIcon
import com.faceentry.zenny.ui.category.composeColor
import com.faceentry.zenny.ui.category.tint
import com.faceentry.zenny.ui.components.BoxSkeleton
import com.faceentry.zenny.ui.components.LoadError
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.home.CategoryShare
import com.faceentry.zenny.ui.theme.ZennyTheme
import kotlinx.datetime.LocalDate
import kotlinx.datetime.format
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.char
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.ic_chevron_left
import zenny.shared.generated.resources.ic_chevron_right
import zenny.shared.generated.resources.ic_receipt_long
import zenny.shared.generated.resources.ic_trending_down
import zenny.shared.generated.resources.ic_trending_up
import zenny.shared.generated.resources.stats_average
import zenny.shared.generated.resources.stats_biggest
import zenny.shared.generated.resources.stats_by_category
import zenny.shared.generated.resources.stats_deleted_categories
import zenny.shared.generated.resources.stats_empty_month
import zenny.shared.generated.resources.stats_entries_many
import zenny.shared.generated.resources.stats_entries_one
import zenny.shared.generated.resources.stats_less
import zenny.shared.generated.resources.stats_more
import zenny.shared.generated.resources.stats_next_month
import zenny.shared.generated.resources.stats_previous_month
import zenny.shared.generated.resources.stats_spent
import zenny.shared.generated.resources.stats_title
import zenny.shared.generated.resources.stats_trend
import zenny.shared.generated.resources.stats_trend_bar
import zenny.shared.generated.resources.stats_vs_previous
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToLong

/** "September 2026". */
private val MonthYearFormat = LocalDate.Format {
    monthName(MonthNames.ENGLISH_FULL)
    char(' ')
    year()
}

/** "Sep", under a trend bar. */
private val ShortMonthFormat = LocalDate.Format { monthName(MonthNames.ENGLISH_ABBREVIATED) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    state: StatsUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onPickMonth: (LocalDate) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors
    val stats = state.stats

    Column(modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        Text(
            text = stringResource(Res.string.stats_title),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onSurface,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 12.dp)
        )
        MonthSwitcher(
            label = state.month.format(MonthYearFormat),
            canGoBack = state.canGoBack,
            canGoForward = state.canGoForward,
            onPrevious = onPreviousMonth,
            onNext = onNextMonth,
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp)
        )

        when {
            state.loading || stats == null -> StatsSkeleton()

            !state.hasTransactions && state.error != null -> LoadError(state.error, onRetry)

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
                        bottom = ZennyTheme.spacing.contentBottomInset
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (stats.totalYen == 0L) {
                        item(key = "empty") { EmptyMonth(state.month.format(MonthYearFormat)) }
                    } else {
                        item(key = "summary") { SummaryCard(stats) }
                        item(key = "categories") { ByCategory(stats.shares) }
                    }
                    if (state.trend.any { it.totalYen > 0 }) {
                        item(key = "trend") { TrendCard(state.trend, state.month, onPickMonth) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthSwitcher(
    label: String,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceVariant, ZennyTheme.shapes.Pill)
            .padding(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StepButton(Res.drawable.ic_chevron_left, stringResource(Res.string.stats_previous_month), canGoBack, onPrevious)
        Text(
            text = label,
            style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold),
            color = colors.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        StepButton(Res.drawable.ic_chevron_right, stringResource(Res.string.stats_next_month), canGoForward, onNext)
    }
}

@Composable
private fun StepButton(
    icon: DrawableResource,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = ZennyTheme.colors

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(ZennyTheme.shapes.Pill)
            .background(if (enabled) colors.surface else colors.surfaceVariant)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = if (enabled) colors.onSurfaceVariant else colors.onSurfaceMuted.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SummaryCard(stats: MonthStats) {
    val colors = ZennyTheme.colors
    val shape = RoundedCornerShape(26.dp)
    val top = stats.shares.firstOrNull()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(ZennyTheme.elevation.card, shape)
            .background(colors.surface, shape)
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Box(Modifier.size(142.dp), contentAlignment = Alignment.Center) {
            Donut(stats.shares, stats.totalYen, Modifier.fillMaxSize())
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(Res.string.stats_spent),
                    style = TextStyle(fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp),
                    color = colors.onSurfaceMuted
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "¥" + stats.totalYen.groupedDigits(),
                    style = TextStyle(
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.8).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.onSurface,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (stats.entries == 1) stringResource(Res.string.stats_entries_one)
                    else stringResource(Res.string.stats_entries_many, stats.entries),
                    style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = colors.onSurfaceMuted
                )
            }
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                SummaryLabel(stringResource(Res.string.stats_vs_previous))
                Spacer(Modifier.height(4.dp))
                val change = stats.changePercent
                if (change == null) {
                    Text("—", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold), color = colors.onSurfaceMuted)
                } else {
                    // Spending less is the good direction, so it takes the accent; more takes the error colour.
                    val less = change <= 0
                    val tint = if (less) colors.primary else colors.error
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(
                            painter = painterResource(if (less) Res.drawable.ic_trending_down else Res.drawable.ic_trending_up),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = stringResource(if (less) Res.string.stats_less else Res.string.stats_more, "${abs(change)}%"),
                            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold),
                            color = tint
                        )
                    }
                }
            }
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                SummaryLabel(stringResource(Res.string.stats_biggest))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = top?.let { shareName(it) } ?: "—",
                    style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (top != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "¥${top.amountYen.groupedDigits()} · ${top.percent}%",
                        style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                        color = colors.onSurfaceMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryLabel(text: String) {
    Text(
        text = text,
        style = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.4.sp),
        color = ZennyTheme.colors.onSurfaceMuted
    )
}

/** A ring of the month's categories, largest first from twelve o'clock. Decorative: the list below has the numbers. */
@Composable
private fun Donut(shares: List<CategoryShare>, totalYen: Long, modifier: Modifier) {
    val colors = ZennyTheme.colors
    val track = colors.surfaceVariant
    val sliceColors = shares.map { it.category?.composeColor ?: colors.onSurfaceMuted }

    Canvas(modifier.clearAndSetSemantics { }) {
        val strokeWidth = 17.dp.toPx()
        // The ring's centre line sits 58 of 71 units out, as in the prototype's SVG.
        val inset = size.minDimension * (13f / 142f)
        val arcSize = Size(size.width - 2 * inset, size.height - 2 * inset)
        val topLeft = Offset(inset, inset)
        val stroke = Stroke(width = strokeWidth)
        val circumference = PI.toFloat() * arcSize.width
        // A small gap between slices, and never less than a sliver for a tiny one.
        val gapDegrees = if (shares.size > 1) 3.5.dp.toPx() / circumference * 360f else 0f
        val minDegrees = 2.dp.toPx() / circumference * 360f

        drawArc(track, 0f, 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
        if (totalYen <= 0L) return@Canvas

        var start = -90f
        shares.forEachIndexed { index, share ->
            val sweep = 360f * share.amountYen / totalYen
            drawArc(
                color = sliceColors[index],
                startAngle = start,
                sweepAngle = (sweep - gapDegrees).coerceAtLeast(minDegrees),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = stroke
            )
            start += sweep
        }
    }
}

@Composable
private fun shareName(share: CategoryShare): String =
    share.category?.name ?: stringResource(Res.string.stats_deleted_categories)

@Composable
private fun ByCategory(shares: List<CategoryShare>) {
    val colors = ZennyTheme.colors
    val shape = RoundedCornerShape(24.dp)

    Column(
        Modifier
            .fillMaxWidth()
            .shadow(ZennyTheme.elevation.card, shape)
            .background(colors.surface, shape)
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp)
    ) {
        Text(
            text = stringResource(Res.string.stats_by_category),
            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
            color = colors.onSurface,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        shares.forEachIndexed { index, share ->
            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outline))
            CategoryLine(share)
        }
    }
}

@Composable
private fun CategoryLine(share: CategoryShare) {
    val colors = ZennyTheme.colors
    val category: Category? = share.category
    val color = category?.composeColor ?: colors.onSurfaceMuted

    Column(Modifier.padding(vertical = 11.dp).semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(category?.tint(colors.isDark) ?: colors.surfaceVariant, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(category?.let { categoryIcon(it.iconName) } ?: Res.drawable.ic_receipt_long),
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = shareName(share),
                style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "¥" + share.amountYen.groupedDigits(),
                style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
                color = colors.onSurface
            )
            Text(
                text = "${share.percent}%",
                style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                color = colors.onSurfaceMuted,
                textAlign = TextAlign.End,
                modifier = Modifier.width(34.dp)
            )
        }
        Box(
            Modifier
                .padding(start = 36.dp, top = 8.dp)
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(colors.surfaceVariant)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(share.barFraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(color, RoundedCornerShape(3.dp))
            )
        }
    }
}

@Composable
private fun TrendCard(trend: List<MonthTotal>, selected: LocalDate, onPick: (LocalDate) -> Unit) {
    val colors = ZennyTheme.colors
    val shape = RoundedCornerShape(24.dp)
    val highest = trend.maxOf { it.totalYen }.coerceAtLeast(1L)
    val withSpending = trend.filter { it.totalYen > 0 }
    val average = if (withSpending.isEmpty()) 0L else withSpending.sumOf { it.totalYen } / withSpending.size

    Column(
        Modifier
            .fillMaxWidth()
            .shadow(ZennyTheme.elevation.card, shape)
            .background(colors.surface, shape)
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = stringResource(Res.string.stats_trend),
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(Res.string.stats_average, average.groupedDigits()),
                style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                color = colors.onSurfaceMuted
            )
        }
        Row(
            modifier = Modifier.padding(top = 18.dp).fillMaxWidth().height(118.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            trend.forEach { month ->
                val isSelected = month.month == selected
                val spoken = stringResource(
                    Res.string.stats_trend_bar,
                    month.month.format(MonthYearFormat),
                    month.totalYen.groupedDigits()
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .selectable(selected = isSelected, role = Role.Tab, onClick = { onPick(month.month) })
                        .clearAndSetSemantics { contentDescription = spoken },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val labelColor = if (isSelected) colors.onSurface else colors.onSurfaceMuted
                    Text(
                        text = compactYen(month.totalYen),
                        style = TextStyle(fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
                        color = labelColor
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height((76f * month.totalYen / highest).dp.coerceAtLeast(4.dp))
                            .background(
                                if (isSelected) colors.primary else colors.surfaceContainer,
                                RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                            )
                    )
                    Text(
                        text = month.month.format(ShortMonthFormat),
                        style = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold),
                        color = labelColor
                    )
                }
            }
        }
    }
}

/** 38,420 → "38k"; under a thousand as is. */
internal fun compactYen(yen: Long): String =
    if (yen < 1000) yen.toString() else "${(yen / 1000.0).roundToLong()}k"

@Composable
private fun EmptyMonth(monthLabel: String) {
    val colors = ZennyTheme.colors
    val shape = RoundedCornerShape(24.dp)

    Text(
        text = stringResource(Res.string.stats_empty_month, monthLabel),
        style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
        color = colors.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface, shape)
            .padding(horizontal = 20.dp, vertical = 40.dp)
    )
}

@Composable
private fun StatsSkeleton() {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BoxSkeleton(Modifier.fillMaxWidth().height(186.dp), RoundedCornerShape(26.dp))
        BoxSkeleton(Modifier.fillMaxWidth().height(260.dp), RoundedCornerShape(24.dp))
    }
}

private val previewGroceries = Category("2", TransactionType.Expense, "Groceries", 0xFF2F9E5B, "shopping_basket", isDefault = true, sortOrder = 1)
private val previewFood = Category("1", TransactionType.Expense, "Food & Dining", 0xFFE4572E, "restaurant", isDefault = true, sortOrder = 0)
private val previewTransport = Category("3", TransactionType.Expense, "Transport", 0xFF3C7DD9, "train", isDefault = true, sortOrder = 2)

private val previewState = StatsUiState(
    month = LocalDate(2026, 9, 1),
    stats = MonthStats(
        month = LocalDate(2026, 9, 1),
        totalYen = 33_690,
        entries = 15,
        shares = listOf(
            CategoryShare(previewGroceries, 14_200, 42, 1f),
            CategoryShare(previewFood, 11_490, 34, 0.81f),
            CategoryShare(previewTransport, 8_000, 24, 0.56f)
        ),
        previousYen = 38_420,
        changePercent = -12
    ),
    trend = listOf(41_200L, 36_800L, 44_150L, 39_600L, 38_420L, 33_690L).mapIndexed { i, total ->
        MonthTotal(LocalDate(2026, 4 + i, 1), total)
    },
    canGoBack = true,
    hasTransactions = true
)

@Preview
@Composable
private fun StatsScreenPreview() = ZennyTheme {
    StatsScreen(previewState, {}, {}, {}, {}, {})
}

@Preview
@Composable
private fun StatsScreenEmptyMonthPreview() = ZennyTheme(darkTheme = true) {
    StatsScreen(previewState.copy(stats = previewState.stats?.copy(totalYen = 0, entries = 0, shares = emptyList())), {}, {}, {}, {}, {})
}
