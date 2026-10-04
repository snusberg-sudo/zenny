package com.faceentry.zenny.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.ui.category.categoryIcon
import com.faceentry.zenny.ui.category.composeColor
import com.faceentry.zenny.ui.category.tint
import com.faceentry.zenny.ui.payment.icon
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_close
import zenny.shared.generated.resources.action_retry
import zenny.shared.generated.resources.expense_amount
import zenny.shared.generated.resources.expense_amount_edit
import zenny.shared.generated.resources.expense_amount_spoken
import zenny.shared.generated.resources.expense_date
import zenny.shared.generated.resources.expense_date_pick
import zenny.shared.generated.resources.expense_saving
import zenny.shared.generated.resources.ic_check
import zenny.shared.generated.resources.ic_close
import zenny.shared.generated.resources.ic_edit_calendar
import zenny.shared.generated.resources.ic_event
import zenny.shared.generated.resources.income_amount_spoken

// The pieces of a full-screen form, shared by Add transaction and New recurring.

private const val GRID_COLUMNS = 4

/** A trailing icon button in a [FormHeader]. */
@Immutable
data class HeaderAction(val icon: DrawableResource, val description: StringResource, val onClick: () -> Unit)

/** Close, title and an optional [action]: the top of a full-screen form. */
@Composable
fun FormHeader(title: StringResource, onClose: () -> Unit, action: HeaderAction? = null) {
    val colors = ZennyTheme.colors

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .clickable(role = Role.Button, onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_close),
                contentDescription = stringResource(Res.string.action_close),
                tint = colors.onSurface,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = stringResource(title),
            style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.2).sp),
            color = colors.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (action != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(role = Role.Button, onClick = action.onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(action.icon),
                    contentDescription = stringResource(action.description),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
    }
}

@Composable
fun AmountBlock(
    amountYen: Long,
    isIncome: Boolean,
    keypadOpen: Boolean,
    hasError: Boolean,
    onClick: () -> Unit
) {
    val colors = ZennyTheme.colors
    val editLabel = stringResource(Res.string.expense_amount_edit)
    val spokenAmount = stringResource(
        if (isIncome) Res.string.income_amount_spoken else Res.string.expense_amount_spoken,
        amountYen.groupedDigits()
    )

    Column(
        Modifier
            .fillMaxWidth()
            // One node for screen readers: "Amount ¥1,320", announced again as each key changes it.
            .clearAndSetSemantics {
                contentDescription = spokenAmount
                liveRegion = LiveRegionMode.Polite
                role = Role.Button
                onClick(label = editLabel) { onClick(); true }
            }
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 20.dp, top = 6.dp)
    ) {
        Text(
            text = stringResource(Res.string.expense_amount),
            style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp),
            color = colors.onSurfaceMuted
        )
        Row(
            modifier = Modifier.padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isIncome) "+¥" else "¥",
                style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold),
                color = if (isIncome) colors.income else colors.onSurfaceVariant,
                modifier = Modifier.alignByBaseline()
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = amountYen.groupedDigits(),
                style = TextStyle(fontSize = 46.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-2).sp),
                color = if (amountYen == 0L) colors.onSurfaceMuted else colors.onSurface,
                modifier = Modifier.alignByBaseline()
            )
            if (keypadOpen) {
                Box(
                    Modifier
                        .padding(start = 3.dp)
                        .size(width = 2.5.dp, height = 38.dp)
                        .background(colors.primary, RoundedCornerShape(2.dp))
                )
            }
        }
        Box(
            Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .height(2.dp)
                .alpha(0.85f)
                .background(if (hasError) colors.error else colors.primary, RoundedCornerShape(2.dp))
        )
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text = text,
        style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.2.sp),
        color = ZennyTheme.colors.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 11.dp)
    )
}

/** Four tiles per row. While [loading], one row of skeleton tiles; when empty, [emptyText] if given. */
@Composable
fun <T> TileGrid(
    items: List<T>,
    loading: Boolean,
    emptyText: StringResource?,
    tile: @Composable (item: T, modifier: Modifier) -> Unit
) {
    val rowModifier = Modifier.padding(horizontal = 20.dp)
    when {
        loading && items.isEmpty() -> Row(rowModifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(GRID_COLUMNS) { BoxSkeleton(Modifier.weight(1f).height(84.dp)) }
        }

        items.isEmpty() -> if (emptyText != null) {
            Text(
                text = stringResource(emptyText).withJapaneseLineBreaks(),
                style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                color = ZennyTheme.colors.onSurfaceMuted,
                modifier = rowModifier
            )
        }

        else -> Column(rowModifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.chunked(GRID_COLUMNS).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { tile(it, Modifier.weight(1f)) }
                    // Keep a short last row on the same grid as the rows above it.
                    repeat(GRID_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
fun CategoryTile(category: Category, selected: Boolean, onSelect: () -> Unit, modifier: Modifier) {
    val colors = ZennyTheme.colors
    val color = category.composeColor
    val shape = ZennyTheme.shapes.Field

    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) color.copy(alpha = if (colors.isDark) 0.12f else 0.07f) else Color.Transparent, shape)
            .border(1.5.dp, if (selected) color else colors.outline, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(start = 3.dp, end = 3.dp, top = 11.dp, bottom = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier.size(38.dp).background(category.tint(colors.isDark), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(categoryIcon(category.iconName)),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(21.dp)
            )
        }
        TileLabel(category.name, if (selected) colors.onSurface else colors.onSurfaceVariant)
    }
}

@Composable
fun PaymentTile(method: PaymentMethod, selected: Boolean, onSelect: () -> Unit, modifier: Modifier) {
    val colors = ZennyTheme.colors
    val shape = ZennyTheme.shapes.Field
    val foreground = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant

    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.primaryContainer else Color.Transparent, shape)
            .border(1.5.dp, if (selected) Color.Transparent else colors.outline, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(start = 3.dp, end = 3.dp, top = 12.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            painter = painterResource(method.type.icon),
            contentDescription = null,
            tint = foreground,
            modifier = Modifier.size(22.dp)
        )
        TileLabel(method.name, foreground)
    }
}

@Composable
private fun TileLabel(text: String, color: Color) {
    Text(
        text = text,
        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, lineHeight = 11.5.sp),
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun InlineError(message: StringResource, onRetry: () -> Unit) {
    val colors = ZennyTheme.colors

    Row(
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(message).withJapaneseLineBreaks(),
            style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = stringResource(Res.string.action_retry),
            style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold),
            color = colors.primary,
            modifier = Modifier
                .clip(ZennyTheme.shapes.Pill)
                .background(colors.primarySoft)
                .clickable(role = Role.Button, onClick = onRetry)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

/** [caption] defaults to "Date". */
@Composable
fun DateRow(label: String, onClick: () -> Unit, caption: String = stringResource(Res.string.expense_date)) {
    val colors = ZennyTheme.colors
    val pickLabel = stringResource(Res.string.expense_date_pick)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(ZennyTheme.shapes.Medium)
            .background(colors.surfaceVariant)
            .semantics { contentDescription = pickLabel }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_event),
            contentDescription = null,
            tint = colors.onSurfaceMuted,
            modifier = Modifier.size(21.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = caption,
                style = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                color = colors.onSurfaceMuted
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = label,
                style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                color = colors.onSurface
            )
        }
        Icon(
            painter = painterResource(Res.drawable.ic_edit_calendar),
            contentDescription = null,
            tint = colors.onSurfaceMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun SaveBar(label: StringResource, saving: Boolean, error: StringResource?, onSave: () -> Unit) {
    val colors = ZennyTheme.colors

    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.background)
            .navigationBarsPadding()
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outline))
        if (error != null) {
            Text(
                text = stringResource(error).withJapaneseLineBreaks(),
                style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                color = colors.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp)
            )
        }
        Row(
            modifier = Modifier
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 14.dp)
                .fillMaxWidth()
                .height(54.dp)
                .alpha(if (saving) 0.6f else 1f)
                .clip(ZennyTheme.shapes.Pill)
                .background(colors.primary)
                .clickable(enabled = !saving, role = Role.Button, onClick = onSave),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_check),
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size(21.dp)
            )
            Text(
                text = stringResource(if (saving) Res.string.expense_saving else label),
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.onPrimary
            )
        }
    }
}
