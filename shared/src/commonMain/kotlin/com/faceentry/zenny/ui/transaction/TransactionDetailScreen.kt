package com.faceentry.zenny.ui.transaction

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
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
import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.data.domain.TransactionItem
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.ui.category.categoryIcon
import com.faceentry.zenny.ui.category.composeColor
import com.faceentry.zenny.ui.category.ink
import com.faceentry.zenny.ui.category.tint
import com.faceentry.zenny.ui.components.LoadError
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.fullDate
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.payment.icon
import com.faceentry.zenny.ui.theme.ZennyTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_back
import zenny.shared.generated.resources.action_cancel
import zenny.shared.generated.resources.action_delete
import zenny.shared.generated.resources.action_edit
import zenny.shared.generated.resources.expense_delete_body
import zenny.shared.generated.resources.expense_delete_title
import zenny.shared.generated.resources.expense_deleting
import zenny.shared.generated.resources.transaction_detail_date
import zenny.shared.generated.resources.transaction_detail_memo
import zenny.shared.generated.resources.transaction_detail_merchant
import zenny.shared.generated.resources.transaction_detail_none
import zenny.shared.generated.resources.transaction_detail_payment
import zenny.shared.generated.resources.transaction_detail_unknown
import zenny.shared.generated.resources.transactions_untitled
import zenny.shared.generated.resources.ic_arrow_back
import zenny.shared.generated.resources.ic_delete
import zenny.shared.generated.resources.ic_edit
import zenny.shared.generated.resources.ic_event
import zenny.shared.generated.resources.ic_notes
import zenny.shared.generated.resources.ic_payments
import zenny.shared.generated.resources.ic_receipt_long
import zenny.shared.generated.resources.ic_storefront
import zenny.shared.generated.resources.ic_list_alt
import zenny.shared.generated.resources.items_detail_covered
import zenny.shared.generated.resources.items_detail_title
import zenny.shared.generated.resources.items_subtotal
import zenny.shared.generated.resources.items_unit_times
import zenny.shared.generated.resources.items_unitemized
import zenny.shared.generated.resources.ic_account_balance
import zenny.shared.generated.resources.income_delete_title
import zenny.shared.generated.resources.transaction_detail_from
import zenny.shared.generated.resources.transaction_detail_received_in
import zenny.shared.generated.resources.transactions_untitled_income

@Composable
fun TransactionDetailScreen(
    state: TransactionDetailUiState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors
    val transaction = state.transaction

    Column(modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        Header(showActions = transaction != null && !state.deleting, onBack, onEdit, onDelete)

        when {
            transaction != null -> Content(transaction, state, onEdit, onDelete)

            state.error != null -> LoadError(state.error, onRetry)

            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary, strokeWidth = 2.5.dp)
            }
        }
    }

    if (state.confirmingDelete) {
        AlertDialog(
            onDismissRequest = onDismissDelete,
            containerColor = colors.surface,
            title = {
                Text(
                    text = stringResource(
                        if (state.transaction?.isIncome == true) Res.string.income_delete_title else Res.string.expense_delete_title
                    ),
                    style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
                    color = colors.onSurface
                )
            },
            text = {
                Text(
                    text = stringResource(Res.string.expense_delete_body).withJapaneseLineBreaks(),
                    style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp),
                    color = colors.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmDelete) {
                    Text(stringResource(Res.string.action_delete), color = colors.error, fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDelete) {
                    Text(stringResource(Res.string.action_cancel), color = colors.onSurfaceVariant, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun Header(showActions: Boolean, onBack: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val colors = ZennyTheme.colors

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        HeaderButton(Res.drawable.ic_arrow_back, Res.string.action_back, colors.onSurface, 24, onBack)
        Spacer(Modifier.weight(1f))
        if (showActions) {
            HeaderButton(Res.drawable.ic_edit, Res.string.action_edit, colors.onSurfaceVariant, 22, onEdit)
            HeaderButton(Res.drawable.ic_delete, Res.string.action_delete, colors.onSurfaceVariant, 22, onDelete)
        }
    }
}

@Composable
private fun HeaderButton(icon: DrawableResource, description: StringResource, tint: Color, iconSize: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = stringResource(description),
            tint = tint,
            modifier = Modifier.size(iconSize.dp)
        )
    }
}

@Composable
private fun Content(transaction: Transaction, state: TransactionDetailUiState, onEdit: () -> Unit, onDelete: () -> Unit) {
    val colors = ZennyTheme.colors
    val category = state.category

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = 24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(category?.tint(colors.isDark) ?: colors.surfaceVariant, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(category?.let { categoryIcon(it.iconName) } ?: Res.drawable.ic_receipt_long),
                    contentDescription = null,
                    tint = category?.composeColor ?: colors.onSurfaceMuted,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = transaction.counterparty ?: transaction.memo ?: category?.name ?: stringResource(
                    if (transaction.isIncome) Res.string.transactions_untitled_income else Res.string.transactions_untitled
                ),
                style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(14.dp))
            // One node for screen readers: "¥3,480", or "+¥18,000" for income.
            Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.Bottom) {
                Text(
                    text = if (transaction.isIncome) "+¥" else "¥",
                    style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold),
                    color = if (transaction.isIncome) colors.income else colors.onSurfaceVariant,
                    modifier = Modifier.padding(end = 2.dp, bottom = 4.dp)
                )
                Text(
                    text = transaction.amountYen.groupedDigits(),
                    style = TextStyle(
                        fontSize = 46.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-2).sp,
                        lineHeight = 46.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (transaction.isIncome) colors.income else colors.onSurface
                )
            }
            if (category != null) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .background(category.tint(colors.isDark), RoundedCornerShape(9.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(Modifier.size(7.dp).background(category.composeColor, RoundedCornerShape(4.dp)))
                    Text(
                        text = category.name,
                        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold),
                        color = category.ink(colors.isDark)
                    )
                }
            }
        }

        DetailRows(transaction, state.paymentMethod)

        if (transaction.items.isNotEmpty()) LineItems(transaction)

        Actions(deleting = state.deleting, onEdit = onEdit, onDelete = onDelete)

        if (state.deleteError != null) {
            Text(
                text = stringResource(state.deleteError).withJapaneseLineBreaks(),
                style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                color = colors.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp)
            )
        }
    }
}

@Composable
private fun LineItems(transaction: Transaction) {
    val colors = ZennyTheme.colors
    val rowStyle = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
    val captionStyle = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")

    Column(
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 14.dp)
            .fillMaxWidth()
            .shadow(ZennyTheme.elevation.card, ZennyTheme.shapes.Card)
            .background(colors.surface, ZennyTheme.shapes.Card)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painterResource(Res.drawable.ic_list_alt), null, tint = colors.primary, modifier = Modifier.size(19.dp))
            Text(
                text = stringResource(Res.string.items_detail_title),
                style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(
                    Res.string.items_detail_covered,
                    transaction.itemsTotalYen.groupedDigits(),
                    transaction.amountYen.groupedDigits()
                ),
                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = colors.onSurfaceMuted
            )
        }
        Spacer(Modifier.height(6.dp))
        transaction.items.forEachIndexed { index, item ->
            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outline))
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = item.name,
                    style = rowStyle,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                // 8% is Japan's reduced rate; receipts mark those lines, so the detail does too.
                item.taxRate?.takeIf { it == 8 }?.let { rate ->
                    Text(
                        text = "$rate%",
                        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier
                            .background(colors.surfaceVariant, RoundedCornerShape(6.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
                if (item.quantity != 1.0) {
                    Text(
                        text = stringResource(Res.string.items_unit_times, item.unitPriceYen.groupedDigits(), item.quantity.quantityText()),
                        style = captionStyle,
                        color = colors.onSurfaceMuted
                    )
                }
                Text(
                    text = "¥" + item.lineTotalYen.groupedDigits(),
                    style = rowStyle.copy(fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum"),
                    color = colors.onSurface
                )
            }
        }
        Box(Modifier.padding(top = 4.dp, bottom = 10.dp).fillMaxWidth().height(1.dp).background(colors.outline))
        ItemsTotalLine(stringResource(Res.string.items_subtotal), transaction.itemsTotalYen, colors.onSurfaceVariant)
        if (transaction.unitemizedYen != 0L) {
            Spacer(Modifier.height(6.dp))
            ItemsTotalLine(stringResource(Res.string.items_unitemized), transaction.unitemizedYen, colors.onSurfaceMuted)
        }
    }
}

@Composable
private fun ItemsTotalLine(label: String, yen: Long, color: Color) {
    val style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text(label, style = style, color = color, modifier = Modifier.weight(1f))
        Text("¥" + yen.groupedDigits(), style = style, color = color)
    }
}

@Composable
private fun DetailRows(transaction: Transaction, paymentMethod: PaymentMethod?) {
    val colors = ZennyTheme.colors
    val none = stringResource(Res.string.transaction_detail_none)
    val rows = listOf(
        Triple(
            paymentMethod?.type?.icon ?: Res.drawable.ic_payments,
            if (transaction.isIncome) Res.string.transaction_detail_received_in else Res.string.transaction_detail_payment,
            paymentMethod?.name ?: stringResource(Res.string.transaction_detail_unknown)
        ),
        Triple(Res.drawable.ic_event, Res.string.transaction_detail_date, transaction.occurredOn.fullDate(dateStyle())),
        if (transaction.isIncome) {
            Triple(Res.drawable.ic_account_balance, Res.string.transaction_detail_from, transaction.counterparty ?: none)
        } else {
            Triple(Res.drawable.ic_storefront, Res.string.transaction_detail_merchant, transaction.counterparty ?: none)
        },
        Triple(Res.drawable.ic_notes, Res.string.transaction_detail_memo, transaction.memo ?: none)
    )

    Column(
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 22.dp)
            .fillMaxWidth()
            .shadow(ZennyTheme.elevation.card, ZennyTheme.shapes.Card)
            .background(colors.surface, ZennyTheme.shapes.Card)
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        rows.forEachIndexed { index, (icon, label, value) ->
            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outline))
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = colors.onSurfaceMuted,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(label),
                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                    color = colors.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun Actions(deleting: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    val colors = ZennyTheme.colors

    Row(
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 20.dp)
            .fillMaxWidth()
            .alpha(if (deleting) 0.6f else 1f),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .clip(ZennyTheme.shapes.Pill)
                .background(colors.primary)
                .clickable(enabled = !deleting, role = Role.Button, onClick = onEdit),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_edit),
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(if (deleting) Res.string.expense_deleting else Res.string.action_edit),
                style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                color = colors.onPrimary
            )
        }
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(ZennyTheme.shapes.Pill)
                .background(colors.surfaceVariant)
                .clickable(enabled = !deleting, role = Role.Button, onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_delete),
                contentDescription = stringResource(Res.string.action_delete),
                tint = colors.error,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

private val previewCategory = Category("2", TransactionType.Expense, "Groceries", 0xFF2F9E5B, "shopping_basket", isDefault = true, sortOrder = 1)

private val previewState = TransactionDetailUiState(
    transaction = Transaction(
        "4", TransactionType.Expense, 3_480, "2", "1", LocalDate(2026, 9, 7), "業務スーパー", "Weekly shop",
        items = listOf(
            TransactionItem("牛乳", 218, 2.0, taxRate = 8),
            TransactionItem("卵 10個", 298, taxRate = 8),
            TransactionItem("ベーコン", 348, 2.0, taxRate = 8),
            TransactionItem("鶏むね肉", 580, 2.0, taxRate = 8)
        )
    ),
    category = previewCategory,
    paymentMethod = PaymentMethod("1", "JCB card", PaymentType.CreditCard, note = null, isDefault = true)
)

@Preview
@Composable
private fun TransactionDetailScreenPreview() = ZennyTheme {
    TransactionDetailScreen(previewState, {}, {}, {}, {}, {}, {})
}

@Preview
@Composable
private fun TransactionDetailScreenNoMemoPreview() = ZennyTheme(darkTheme = true) {
    TransactionDetailScreen(
        previewState.copy(transaction = previewState.transaction?.copy(memo = null), paymentMethod = null),
        {}, {}, {}, {}, {}, {}
    )
}

@Preview
@Composable
private fun TransactionDetailScreenIncomePreview() = ZennyTheme {
    TransactionDetailScreen(
        TransactionDetailUiState(
            transaction = Transaction("9", TransactionType.Income, 280_000, "7", "2", LocalDate(2026, 9, 25), "株式会社ミライ", null),
            category = Category("7", TransactionType.Income, "Salary", 0xFF1F8A5B, "work", isDefault = true, sortOrder = 0),
            paymentMethod = PaymentMethod("2", "Mizuho", PaymentType.Bank, note = "···· 2210", isDefault = false)
        ),
        {}, {}, {}, {}, {}, {}
    )
}
