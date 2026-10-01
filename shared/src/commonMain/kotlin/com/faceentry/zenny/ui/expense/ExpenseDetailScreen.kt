package com.faceentry.zenny.ui.expense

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
import com.faceentry.zenny.data.domain.Expense
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.ui.category.categoryIcon
import com.faceentry.zenny.ui.category.composeColor
import com.faceentry.zenny.ui.category.ink
import com.faceentry.zenny.ui.category.tint
import com.faceentry.zenny.ui.components.LoadError
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.payment.icon
import com.faceentry.zenny.ui.theme.ZennyTheme
import kotlinx.datetime.LocalDate
import kotlinx.datetime.format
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
import zenny.shared.generated.resources.expense_detail_date
import zenny.shared.generated.resources.expense_detail_memo
import zenny.shared.generated.resources.expense_detail_merchant
import zenny.shared.generated.resources.expense_detail_none
import zenny.shared.generated.resources.expense_detail_payment
import zenny.shared.generated.resources.expense_detail_unknown
import zenny.shared.generated.resources.expenses_untitled
import zenny.shared.generated.resources.ic_arrow_back
import zenny.shared.generated.resources.ic_delete
import zenny.shared.generated.resources.ic_edit
import zenny.shared.generated.resources.ic_event
import zenny.shared.generated.resources.ic_notes
import zenny.shared.generated.resources.ic_payments
import zenny.shared.generated.resources.ic_receipt_long
import zenny.shared.generated.resources.ic_storefront

@Composable
fun ExpenseDetailScreen(
    state: ExpenseDetailUiState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors
    val expense = state.expense

    Column(modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        Header(showActions = expense != null && !state.deleting, onBack, onEdit, onDelete)

        when {
            expense != null -> Content(expense, state, onEdit, onDelete)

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
                    text = stringResource(Res.string.expense_delete_title),
                    style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
                    color = colors.onSurface
                )
            },
            text = {
                Text(
                    text = stringResource(Res.string.expense_delete_body),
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
private fun Content(expense: Expense, state: ExpenseDetailUiState, onEdit: () -> Unit, onDelete: () -> Unit) {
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
                text = expense.merchant ?: expense.memo ?: category?.name ?: stringResource(Res.string.expenses_untitled),
                style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(14.dp))
            // One node for screen readers: "¥3,480".
            Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "¥",
                    style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(end = 2.dp, bottom = 4.dp)
                )
                Text(
                    text = expense.amountYen.groupedDigits(),
                    style = TextStyle(
                        fontSize = 46.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-2).sp,
                        lineHeight = 46.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.onSurface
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

        DetailRows(expense, state.paymentMethod)

        Actions(deleting = state.deleting, onEdit = onEdit, onDelete = onDelete)

        if (state.deleteError != null) {
            Text(
                text = stringResource(state.deleteError),
                style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                color = colors.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp)
            )
        }
    }
}

@Composable
private fun DetailRows(expense: Expense, paymentMethod: PaymentMethod?) {
    val colors = ZennyTheme.colors
    val none = stringResource(Res.string.expense_detail_none)
    val rows = listOf(
        Triple(
            paymentMethod?.type?.icon ?: Res.drawable.ic_payments,
            Res.string.expense_detail_payment,
            paymentMethod?.name ?: stringResource(Res.string.expense_detail_unknown)
        ),
        Triple(Res.drawable.ic_event, Res.string.expense_detail_date, expense.spentOn.format(SpentOnFormat)),
        Triple(Res.drawable.ic_storefront, Res.string.expense_detail_merchant, expense.merchant ?: none),
        Triple(Res.drawable.ic_notes, Res.string.expense_detail_memo, expense.memo ?: none)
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

private val previewCategory = Category("2", "Groceries", 0xFF2F9E5B, "shopping_basket", isDefault = true, sortOrder = 1)

private val previewState = ExpenseDetailUiState(
    expense = Expense("4", 3_480, "2", "1", LocalDate(2026, 9, 7), "業務スーパー", "Weekly shop"),
    category = previewCategory,
    paymentMethod = PaymentMethod("1", "JCB card", PaymentType.CreditCard, note = null, isDefault = true)
)

@Preview
@Composable
private fun ExpenseDetailScreenPreview() = ZennyTheme {
    ExpenseDetailScreen(previewState, {}, {}, {}, {}, {}, {})
}

@Preview
@Composable
private fun ExpenseDetailScreenNoMemoPreview() = ZennyTheme(darkTheme = true) {
    ExpenseDetailScreen(
        previewState.copy(expense = previewState.expense?.copy(memo = null), paymentMethod = null),
        {}, {}, {}, {}, {}, {}
    )
}
