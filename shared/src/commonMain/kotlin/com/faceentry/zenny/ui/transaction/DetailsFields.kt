package com.faceentry.zenny.ui.transaction

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.ui.components.ChipRow
import com.faceentry.zenny.ui.components.InkField
import com.faceentry.zenny.ui.components.QuantityInput
import com.faceentry.zenny.ui.components.YenInput
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.fullDate
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.components.quietClick
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.theme.ZennyTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_retry
import zenny.shared.generated.resources.expense_date_pick
import zenny.shared.generated.resources.expense_memo_placeholder
import zenny.shared.generated.resources.expense_merchant_placeholder
import zenny.shared.generated.resources.expense_no_categories
import zenny.shared.generated.resources.expense_no_payment_methods
import zenny.shared.generated.resources.ic_line_close
import zenny.shared.generated.resources.income_from_placeholder
import zenny.shared.generated.resources.income_no_categories
import zenny.shared.generated.resources.items_name_label
import zenny.shared.generated.resources.items_name_placeholder
import zenny.shared.generated.resources.items_price_label
import zenny.shared.generated.resources.items_price_placeholder
import zenny.shared.generated.resources.items_quantity_label
import zenny.shared.generated.resources.items_quantity_placeholder
import zenny.shared.generated.resources.items_remove
import zenny.shared.generated.resources.items_unitemized
import zenny.shared.generated.resources.main_add_item
import zenny.shared.generated.resources.main_category
import zenny.shared.generated.resources.main_date
import zenny.shared.generated.resources.main_from
import zenny.shared.generated.resources.main_note
import zenny.shared.generated.resources.main_paid_into
import zenny.shared.generated.resources.main_paid_with
import zenny.shared.generated.resources.main_shop

/** Category and payment method, each a row that scrolls sideways across the whole screen. */
@Composable
fun PickRows(state: AddTransactionUiState, onCategory: (String) -> Unit, onPayment: (String) -> Unit, onRetry: () -> Unit) = Column {
    val paidLabel = stringResource(if (state.isIncome) Res.string.main_paid_into else Res.string.main_paid_with)
    val categoryLabel = stringResource(Res.string.main_category)
    if (state.categories.isNotEmpty()) {
        ChipRow(
            state.categories.map { it.id to it.name }, state.categoryId, onCategory,
            Modifier.padding(vertical = 4.dp).semantics { contentDescription = categoryLabel }
        )
    } else {
        EmptyRow(if (state.categoriesLoading || state.loadError != null) "" else stringResource(if (state.isIncome) Res.string.income_no_categories else Res.string.expense_no_categories))
    }
    if (state.paymentMethods.isNotEmpty()) {
        ChipRow(
            state.paymentMethods.map { it.id to it.name }, state.paymentMethodId, onPayment,
            Modifier.padding(vertical = 4.dp).semantics { contentDescription = paidLabel }
        )
    } else {
        EmptyRow(if (state.paymentMethodsLoading || state.loadError != null) "" else stringResource(Res.string.expense_no_payment_methods))
    }
    if (state.loadError != null) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Text(stringResource(state.loadError).withJapaneseLineBreaks(), Modifier.weight(1f), ZennyTheme.graphite.ink, style = MaterialTheme.typography.bodySmall)
            TextAction(stringResource(Res.string.action_retry), onRetry)
        }
    }
}

@Composable
private fun EmptyRow(text: String) = Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 20.dp), Alignment.CenterStart) {
    Text(text.withJapaneseLineBreaks(), color = ZennyTheme.graphite.soft, style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    Box(modifier.heightIn(min = 44.dp).quietClick(onClick = onClick).padding(horizontal = 12.dp), Alignment.CenterStart) {
        Text(text, color = ZennyTheme.graphite.ink, style = MaterialTheme.typography.labelMedium)
    }

/** Shop (or who paid), date and note, and what was bought. */
@Composable
fun DetailsFields(
    state: AddTransactionUiState,
    counterparty: TextFieldState,
    memo: TextFieldState,
    items: List<ItemFields>,
    onDate: () -> Unit,
    onAddItem: () -> Unit,
    onRemoveItem: (Long) -> Unit,
    modifier: Modifier = Modifier
) = Column(modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(14.dp)) {
    val words = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next)
    InkField(
        counterparty,
        stringResource(if (state.isIncome) Res.string.main_from else Res.string.main_shop),
        placeholder = stringResource(if (state.isIncome) Res.string.income_from_placeholder else Res.string.expense_merchant_placeholder),
        keyboard = words
    )
    DateField(stringResource(Res.string.main_date), state.occurredOn, onDate)
    InkField(
        memo, stringResource(Res.string.main_note),
        placeholder = stringResource(Res.string.expense_memo_placeholder),
        keyboard = words.copy(imeAction = ImeAction.Done)
    )
    // Receipt lines are an expense thing; income has nothing to itemise.
    if (!state.isIncome) ItemRows(items, state.amountYen, onAddItem, onRemoveItem)
}

/** Looks like a text field and opens the date picker. */
@Composable
fun DateField(label: String, date: LocalDate, onClick: () -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
    val colors = ZennyTheme.graphite
    Text(label, color = colors.ink, style = MaterialTheme.typography.labelMedium)
    Box(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(colors.tile, RoundedCornerShape(14.dp))
            .quietClick(stringResource(Res.string.expense_date_pick), onClick = onClick)
            .padding(horizontal = 16.dp),
        Alignment.CenterStart
    ) { Text(date.fullDate(dateStyle()), color = colors.ink, style = MaterialTheme.typography.bodyLarge) }
}

/** Each item is two lines, so its name keeps its width on a narrow phone. */
@Composable
fun ItemRows(items: List<ItemFields>, amountYen: Long, onAdd: () -> Unit, onRemove: (Long) -> Unit, modifier: Modifier = Modifier) = Column(modifier) {
    val colors = ZennyTheme.graphite
    items.forEachIndexed { index, row -> key(row.key) { ItemRow(index + 1, row) { onRemove(row.key) } } }
    // Rows without a price yet count as nothing. Over the amount, the line goes negative and saving says why.
    val rest = amountYen - items.sumOf { it.lineTotalYen() ?: 0L }
    if (items.isNotEmpty() && rest != 0L) {
        Row(Modifier.fillMaxWidth().height(44.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            val color = if (rest < 0) colors.ink else colors.soft
            Text(stringResource(Res.string.items_unitemized), color = color, style = MaterialTheme.typography.bodyLarge)
            Text((if (rest < 0) "−¥" else "¥") + kotlin.math.abs(rest).groupedDigits(), color = color, style = MaterialTheme.typography.bodyLarge)
        }
    }
    TextAction(stringResource(Res.string.main_add_item), onAdd, Modifier.offset(x = (-12).dp))
}

private val ItemName = InputTransformation.maxLength(60)

@Composable
private fun ItemRow(number: Int, row: ItemFields, onRemove: () -> Unit) {
    val colors = ZennyTheme.graphite
    Column(Modifier.padding(bottom = 14.dp), Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SmallField(
                row.name, stringResource(Res.string.items_name_label, number), stringResource(Res.string.items_name_placeholder), ItemName,
                KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next), Modifier.weight(1f)
            )
            Box(Modifier.offset(x = 12.dp).size(44.dp).quietClick(onClick = onRemove), Alignment.Center) {
                Icon(painterResource(Res.drawable.ic_line_close), stringResource(Res.string.items_remove, number), Modifier.size(18.dp), colors.soft)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            SmallField(
                row.unitPrice, stringResource(Res.string.items_price_label, number), stringResource(Res.string.items_price_placeholder), YenInput,
                KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next), Modifier.width(116.dp), prefix = "¥"
            )
            Text("×", Modifier.padding(horizontal = 10.dp), colors.soft, style = MaterialTheme.typography.bodyLarge)
            SmallField(
                row.quantity, stringResource(Res.string.items_quantity_label, number), stringResource(Res.string.items_quantity_placeholder), QuantityInput,
                KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next), Modifier.width(64.dp)
            )
            Spacer(Modifier.weight(1f))
            Text(row.lineTotalYen()?.let { "¥" + it.groupedDigits() }.orEmpty(), color = colors.ink, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
        }
    }
}

@Composable
private fun SmallField(
    state: TextFieldState,
    label: String,
    placeholder: String,
    input: InputTransformation,
    keyboard: KeyboardOptions,
    modifier: Modifier,
    prefix: String? = null
) {
    val colors = ZennyTheme.graphite
    val style = MaterialTheme.typography.bodyLarge.copy(color = colors.ink)
    BasicTextField(
        state,
        modifier.height(44.dp).background(colors.tile, RoundedCornerShape(12.dp)).semantics { contentDescription = label },
        inputTransformation = input,
        textStyle = style,
        keyboardOptions = keyboard,
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(colors.ink),
        decorator = { inner ->
            Row(Modifier.padding(horizontal = 12.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
                if (prefix != null) Text(prefix, color = colors.soft, style = style)
                Box(Modifier.weight(1f), Alignment.CenterStart) {
                    if (state.text.isEmpty()) Text(placeholder, color = colors.soft, style = style, maxLines = 1)
                    inner()
                }
            }
        }
    )
}
