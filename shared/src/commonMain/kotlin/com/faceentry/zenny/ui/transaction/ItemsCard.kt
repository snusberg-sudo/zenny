package com.faceentry.zenny.ui.transaction

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.ui.components.QuantityInput
import com.faceentry.zenny.ui.components.YenInput
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.ic_add
import zenny.shared.generated.resources.ic_close
import zenny.shared.generated.resources.ic_info
import zenny.shared.generated.resources.ic_list_alt
import zenny.shared.generated.resources.items_add
import zenny.shared.generated.resources.items_add_description
import zenny.shared.generated.resources.items_name_label
import zenny.shared.generated.resources.items_name_placeholder
import zenny.shared.generated.resources.items_note
import zenny.shared.generated.resources.items_price_label
import zenny.shared.generated.resources.items_price_placeholder
import zenny.shared.generated.resources.items_quantity_label
import zenny.shared.generated.resources.items_quantity_placeholder
import zenny.shared.generated.resources.items_remove
import zenny.shared.generated.resources.items_subtotal
import zenny.shared.generated.resources.items_title
import zenny.shared.generated.resources.items_unitemized

private val ItemName = InputTransformation.maxLength(60)

/**
 * The receipt's lines, under the form's text fields. Each row is two lines (name, then price × quantity =
 * total) so the name keeps its width on a narrow phone. [fieldModifier] goes on every text field; the form
 * uses it to close the keypad when one takes focus.
 */
@Composable
fun ItemsCard(
    items: List<ItemFields>,
    amountYen: Long,
    onAdd: () -> Unit,
    onRemove: (Long) -> Unit,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors
    // Rows that can't be totalled yet (no price) count as nothing until they can.
    val subtotal = items.sumOf { it.lineTotalYen() ?: 0L }
    val unitemized = amountYen - subtotal

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(ZennyTheme.elevation.card, ZennyTheme.shapes.Card)
            .background(colors.surface, ZennyTheme.shapes.Card)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painterResource(Res.drawable.ic_list_alt), null, tint = colors.primary, modifier = Modifier.size(20.dp))
            Text(
                text = stringResource(Res.string.items_title),
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            AddButton(onAdd)
        }

        items.forEachIndexed { index, row ->
            if (index > 0) Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(1.dp).background(colors.outline))
            ItemRow(index + 1, row, { onRemove(row.key) }, fieldModifier, Modifier.padding(top = 12.dp))
        }

        if (items.isNotEmpty()) {
            Box(Modifier.padding(top = 14.dp, bottom = 12.dp).fillMaxWidth().height(1.dp).background(colors.outline))
            TotalLine(stringResource(Res.string.items_subtotal), "¥" + subtotal.groupedDigits(), colors.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            TotalLine(
                stringResource(Res.string.items_unitemized),
                "¥" + unitemized.groupedDigits(),
                // Over the amount: saving is refused, and this is where it shows.
                if (unitemized < 0) colors.error else colors.onSurfaceMuted
            )
        }

        Row(
            modifier = Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .background(colors.primarySoft, ZennyTheme.shapes.Small)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(painterResource(Res.drawable.ic_info), null, tint = colors.primary, modifier = Modifier.size(17.dp))
            Text(
                text = stringResource(Res.string.items_note).withJapaneseLineBreaks(),
                style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp),
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AddButton(onAdd: () -> Unit) {
    val colors = ZennyTheme.colors
    val description = stringResource(Res.string.items_add_description)

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(colors.primarySoft)
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onAdd)
            .padding(start = 7.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(painterResource(Res.drawable.ic_add), null, tint = colors.primary, modifier = Modifier.size(16.dp))
        Text(
            text = stringResource(Res.string.items_add),
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold),
            color = colors.primary
        )
    }
}

@Composable
private fun ItemRow(number: Int, row: ItemFields, onRemove: () -> Unit, fieldModifier: Modifier, modifier: Modifier) {
    val colors = ZennyTheme.colors
    val total = row.lineTotalYen()

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ItemBox(
                state = row.name,
                placeholder = stringResource(Res.string.items_name_placeholder),
                label = stringResource(Res.string.items_name_label, number),
                input = ItemName,
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = fieldModifier.weight(1f)
            )
            val removeLabel = stringResource(Res.string.items_remove, number)
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .semantics { contentDescription = removeLabel }
                    .clickable(role = Role.Button, onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(Res.drawable.ic_close), null, tint = colors.onSurfaceMuted, modifier = Modifier.size(18.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            ItemBox(
                state = row.unitPrice,
                placeholder = stringResource(Res.string.items_price_placeholder),
                label = stringResource(Res.string.items_price_label, number),
                input = YenInput,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Number),
                prefix = "¥",
                align = TextAlign.End,
                modifier = fieldModifier.width(104.dp)
            )
            Text(
                text = "×",
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                color = colors.onSurfaceMuted,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            ItemBox(
                state = row.quantity,
                placeholder = stringResource(Res.string.items_quantity_placeholder),
                label = stringResource(Res.string.items_quantity_label, number),
                input = QuantityInput,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                align = TextAlign.Center,
                modifier = fieldModifier.width(56.dp)
            )
            Text(
                text = total?.let { "¥" + it.groupedDigits() } ?: "—",
                style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** A compact filled field, as in the prototype's item rows. */
@Composable
private fun ItemBox(
    state: TextFieldState,
    placeholder: String,
    label: String,
    input: InputTransformation,
    keyboard: KeyboardOptions,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    align: TextAlign = TextAlign.Start
) {
    val colors = ZennyTheme.colors
    val textStyle = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.onSurface, textAlign = align)

    BasicTextField(
        state = state,
        inputTransformation = input,
        keyboardOptions = keyboard,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = textStyle,
        cursorBrush = SolidColor(colors.primary),
        modifier = modifier
            .height(40.dp)
            .background(colors.surfaceVariant, RoundedCornerShape(10.dp))
            .semantics { contentDescription = label },
        decorator = { field ->
            Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (prefix != null) {
                    Text(prefix, style = textStyle.copy(color = colors.onSurfaceMuted, textAlign = TextAlign.Start))
                    Spacer(Modifier.width(2.dp))
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (state.text.isEmpty()) {
                        Text(
                            placeholder,
                            style = textStyle.copy(color = colors.onSurfaceMuted, fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    field()
                }
            }
        }
    )
}

@Composable
private fun TotalLine(label: String, value: String, color: Color) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Bold), color = color, modifier = Modifier.weight(1f))
        Text(value, style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = color)
    }
}
