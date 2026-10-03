package com.faceentry.zenny.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.ic_north_east
import zenny.shared.generated.resources.ic_south_west
import zenny.shared.generated.resources.transaction_kind_expense
import zenny.shared.generated.resources.transaction_kind_income

/** One option of a [SegmentedControl]. [selectedColor] overrides the label colour while it is picked. */
@Immutable
data class Segment<T>(
    val value: T,
    val label: StringResource,
    val icon: DrawableResource? = null,
    val selectedColor: Color? = null
)

/** Options in a tinted track; the picked one sits raised on a surface tile. */
@Composable
fun <T> SegmentedControl(
    segments: List<Segment<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp
) {
    val colors = ZennyTheme.colors
    val track = RoundedCornerShape(14.dp)
    val tile = RoundedCornerShape(11.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceVariant, track)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        segments.forEach { segment ->
            val isSelected = segment.value == selected
            val foreground = when {
                !isSelected -> colors.onSurfaceVariant
                else -> segment.selectedColor ?: colors.onSurface
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(height)
                    .then(if (isSelected) Modifier.shadow(1.dp, tile) else Modifier)
                    .clip(tile)
                    .background(if (isSelected) colors.surface else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(segment.value) }),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                segment.icon?.let {
                    Icon(painterResource(it), contentDescription = null, tint = foreground, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = stringResource(segment.label),
                    style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold),
                    color = foreground,
                    maxLines = 1
                )
            }
        }
    }
}

/** Expense / Income, as on the add form and the category list. */
@Composable
fun transactionTypeSegments(): List<Segment<TransactionType>> = listOf(
    Segment(TransactionType.Expense, Res.string.transaction_kind_expense, Res.drawable.ic_north_east),
    Segment(TransactionType.Income, Res.string.transaction_kind_income, Res.drawable.ic_south_west, ZennyTheme.colors.income)
)
