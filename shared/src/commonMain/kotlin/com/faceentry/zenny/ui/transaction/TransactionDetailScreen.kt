package com.faceentry.zenny.ui.transaction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.ui.category.categoryIcon
import com.faceentry.zenny.ui.components.FactRow
import com.faceentry.zenny.ui.components.MarkTile
import com.faceentry.zenny.ui.components.OverlayPage
import com.faceentry.zenny.ui.components.QuietButton
import com.faceentry.zenny.ui.components.RollingYen
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.fullDate
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_delete
import zenny.shared.generated.resources.action_edit
import zenny.shared.generated.resources.action_retry
import zenny.shared.generated.resources.items_unitemized
import zenny.shared.generated.resources.main_category
import zenny.shared.generated.resources.main_date
import zenny.shared.generated.resources.main_note
import zenny.shared.generated.resources.main_other
import zenny.shared.generated.resources.main_paid_into
import zenny.shared.generated.resources.main_paid_with

/** One purchase or income. Its name is the shop's, so the shop has no line of its own. */
@Composable
fun TransactionDetailScreen(
    state: TransactionDetailUiState,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRetry: () -> Unit
) {
    val entry = state.transaction
    OverlayPage(
        onClose,
        bottom = {
            if (entry != null) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                    QuietButton(stringResource(Res.string.action_edit), onEdit, Modifier.weight(1f))
                    QuietButton(stringResource(Res.string.action_delete), onDelete, Modifier.weight(1f))
                }
            } else if (state.error != null) {
                QuietButton(stringResource(Res.string.action_retry), onRetry)
            }
        }
    ) {
        val colors = ZennyTheme.graphite
        if (entry == null) {
            if (state.error != null) {
                Text(stringResource(state.error).withJapaneseLineBreaks(), Modifier.padding(top = 40.dp), colors.ink, style = MaterialTheme.typography.titleLarge)
            }
            return@OverlayPage
        }
        val other = stringResource(Res.string.main_other)
        MarkTile(categoryIcon(state.category?.iconName.orEmpty()))
        Text(entry.counterparty ?: entry.memo ?: state.category?.name ?: other, color = colors.soft, style = MaterialTheme.typography.titleLarge)
        RollingYen(entry.amountYen, Modifier.padding(bottom = 22.dp), prefix = if (entry.isIncome) "+" else "")
        FactRow(stringResource(Res.string.main_category), state.category?.name ?: other)
        FactRow(stringResource(if (entry.isIncome) Res.string.main_paid_into else Res.string.main_paid_with), state.paymentMethod?.name ?: other)
        FactRow(stringResource(Res.string.main_date), entry.occurredOn.fullDate(dateStyle()))
        entry.memo?.takeIf { entry.counterparty != null }?.let { FactRow(stringResource(Res.string.main_note), it) }

        if (entry.items.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            entry.items.forEach { item ->
                ItemLine(if (item.quantity == 1.0) item.name else "${item.name} × ${item.quantity.quantityText()}", item.lineTotalYen)
            }
            if (entry.unitemizedYen > 0) ItemLine(stringResource(Res.string.items_unitemized), entry.unitemizedYen)
        }
    }
}

@Composable
private fun ItemLine(name: String, yen: Long) = Row(
    Modifier.fillMaxWidth().padding(vertical = 5.dp).semantics(mergeDescendants = true) { },
    Arrangement.spacedBy(16.dp)
) {
    val colors = ZennyTheme.graphite
    Text(name, Modifier.weight(1f), colors.soft, style = MaterialTheme.typography.bodyLarge)
    Text("¥" + yen.groupedDigits(), color = colors.soft, style = MaterialTheme.typography.bodyLarge)
}
