package com.faceentry.zenny.ui.transaction

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.ui.components.AmountBlock
import com.faceentry.zenny.ui.components.CategoryTile
import com.faceentry.zenny.ui.components.DateRow
import com.faceentry.zenny.ui.components.FormHeader
import com.faceentry.zenny.ui.components.HeaderAction
import com.faceentry.zenny.ui.components.InlineError
import com.faceentry.zenny.ui.components.PaymentTile
import com.faceentry.zenny.ui.components.SaveBar
import com.faceentry.zenny.ui.components.SectionLabel
import com.faceentry.zenny.ui.components.TileGrid
import com.faceentry.zenny.ui.components.SegmentedControl
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.fullDate
import com.faceentry.zenny.ui.components.SheetTextField
import com.faceentry.zenny.ui.components.transactionTypeSegments
import com.faceentry.zenny.ui.theme.ZennyTheme
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.expense_add_title
import zenny.shared.generated.resources.expense_category
import zenny.shared.generated.resources.expense_date_today
import zenny.shared.generated.resources.expense_err_amount
import zenny.shared.generated.resources.expense_memo
import zenny.shared.generated.resources.expense_memo_placeholder
import zenny.shared.generated.resources.expense_merchant
import zenny.shared.generated.resources.expense_merchant_placeholder
import zenny.shared.generated.resources.expense_no_categories
import zenny.shared.generated.resources.expense_no_payment_methods
import zenny.shared.generated.resources.expense_payment_method
import zenny.shared.generated.resources.expense_edit_title
import zenny.shared.generated.resources.expense_save
import zenny.shared.generated.resources.expense_save_changes
import zenny.shared.generated.resources.ic_close
import zenny.shared.generated.resources.ic_notes
import zenny.shared.generated.resources.ic_storefront
import zenny.shared.generated.resources.ic_document_scanner
import zenny.shared.generated.resources.ic_info
import zenny.shared.generated.resources.scan_action
import zenny.shared.generated.resources.scan_note_dismiss
import zenny.shared.generated.resources.scan_note_failed
import zenny.shared.generated.resources.scan_note_filled
import zenny.shared.generated.resources.scan_note_no_total
import zenny.shared.generated.resources.scan_note_nothing
import zenny.shared.generated.resources.scan_reading
import zenny.shared.generated.resources.ic_account_balance
import zenny.shared.generated.resources.income_add_title
import zenny.shared.generated.resources.income_edit_title
import zenny.shared.generated.resources.income_from
import zenny.shared.generated.resources.income_from_placeholder
import zenny.shared.generated.resources.income_no_categories
import zenny.shared.generated.resources.income_received_in
import zenny.shared.generated.resources.income_save

@Composable
fun AddTransactionScreen(
    state: AddTransactionUiState,
    today: LocalDate,
    counterparty: TextFieldState,
    memo: TextFieldState,
    items: List<ItemFields>,
    onClose: () -> Unit,
    onOpenKeypad: () -> Unit,
    onCloseKeypad: () -> Unit,
    onKey: (AmountKey) -> Unit,
    onSelectType: (TransactionType) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectPaymentMethod: (String) -> Unit,
    onOpenDatePicker: () -> Unit,
    onAddItem: () -> Unit,
    onRemoveItem: (Long) -> Unit,
    onScan: () -> Unit,
    onDismissScanNote: () -> Unit,
    onRetry: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors
    val focusManager = LocalFocusManager.current
    // Typing in a text field and the keypad share the bottom of the screen: one closes the other.
    val closeKeypadOnFocus = Modifier.onFocusChanged { if (it.hasFocus) onCloseKeypad() }

    Box(modifier.fillMaxSize().background(colors.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            FormHeader(
                title = when {
                    state.isIncome -> if (state.isEditing) Res.string.income_edit_title else Res.string.income_add_title
                    else -> if (state.isEditing) Res.string.expense_edit_title else Res.string.expense_add_title
                },
                onClose = onClose,
                // Receipts are expenses; income has nothing to scan.
                action = HeaderAction(Res.drawable.ic_document_scanner, Res.string.scan_action, onScan).takeUnless { state.isIncome }
            )

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = if (state.keypadOpen) KEYPAD_HEIGHT else 24.dp)
            ) {
                state.scanNote?.let { ScanNoteBanner(it, onDismissScanNote) }

                // The type is fixed once saved: switching would leave the category of the other type.
                if (!state.isEditing) {
                    SegmentedControl(
                        segments = transactionTypeSegments(),
                        selected = state.type,
                        onSelect = onSelectType,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 16.dp)
                    )
                }

                AmountBlock(
                    amountYen = state.amountYen,
                    isIncome = state.isIncome,
                    keypadOpen = state.keypadOpen,
                    hasError = state.saveError == Res.string.expense_err_amount,
                    onClick = {
                        focusManager.clearFocus()
                        onOpenKeypad()
                    }
                )

                SectionLabel(stringResource(Res.string.expense_category))
                TileGrid(
                    items = state.categories,
                    loading = state.categoriesLoading,
                    emptyText = (if (state.isIncome) Res.string.income_no_categories else Res.string.expense_no_categories)
                        .takeIf { state.loadError == null }
                ) { category, rowModifier ->
                    CategoryTile(category, category.id == state.categoryId, { onSelectCategory(category.id) }, rowModifier)
                }

                SectionLabel(stringResource(if (state.isIncome) Res.string.income_received_in else Res.string.expense_payment_method))
                TileGrid(
                    items = state.paymentMethods,
                    loading = state.paymentMethodsLoading,
                    emptyText = Res.string.expense_no_payment_methods.takeIf { state.loadError == null }
                ) { method, rowModifier ->
                    PaymentTile(method, method.id == state.paymentMethodId, { onSelectPaymentMethod(method.id) }, rowModifier)
                }

                if (state.loadError != null) {
                    InlineError(state.loadError, onRetry)
                }

                Column(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DateRow(
                        label = formatDate(state.occurredOn, today),
                        onClick = {
                            focusManager.clearFocus()
                            onOpenDatePicker()
                        }
                    )
                    SheetTextField(
                        caption = stringResource(if (state.isIncome) Res.string.income_from else Res.string.expense_merchant),
                        state = counterparty,
                        placeholder = stringResource(
                            if (state.isIncome) Res.string.income_from_placeholder else Res.string.expense_merchant_placeholder
                        ),
                        leadingIcon = if (state.isIncome) Res.drawable.ic_account_balance else Res.drawable.ic_storefront,
                        modifier = closeKeypadOnFocus
                    )
                    SheetTextField(
                        caption = stringResource(Res.string.expense_memo),
                        state = memo,
                        placeholder = stringResource(Res.string.expense_memo_placeholder),
                        leadingIcon = Res.drawable.ic_notes,
                        modifier = closeKeypadOnFocus
                    )
                }

                // Receipt lines are an expense thing; income has nothing to itemise.
                if (!state.isIncome) {
                    ItemsCard(
                        items = items,
                        amountYen = state.amountYen,
                        onAdd = onAddItem,
                        onRemove = onRemoveItem,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp),
                        fieldModifier = closeKeypadOnFocus
                    )
                }
            }

            if (!state.keypadOpen) {
                SaveBar(
                    label = when {
                        state.isEditing -> Res.string.expense_save_changes
                        state.isIncome -> Res.string.income_save
                        else -> Res.string.expense_save
                    },
                    saving = state.saving,
                    error = state.saveError,
                    onSave = onSave
                )
            }
        }

        // Back closes the keypad first; only a second back leaves the screen (and the half-typed transaction).
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = state.keypadOpen,
            onBackCompleted = onCloseKeypad
        )

        AnimatedVisibility(
            visible = state.keypadOpen,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(220)) { it },
            exit = slideOutVertically(tween(180)) { it }
        ) {
            AmountKeypad(onKey = onKey, onDone = onCloseKeypad)
        }

        if (state.scanning) ReadingOverlay()
    }
}

/** Over the whole form while the page is read; it takes a second or two and nothing else should change meanwhile. */
@Composable
private fun ReadingOverlay() {
    val colors = ZennyTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.scrim)
            // Swallow taps so the form underneath can't be edited mid-read.
            .clickable(interactionSource = null, indication = null, onClick = {}),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier
                .background(colors.surface, ZennyTheme.shapes.Card)
                .padding(horizontal = 28.dp, vertical = 24.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(color = colors.primary, strokeWidth = 2.5.dp, modifier = Modifier.size(32.dp))
            Text(
                text = stringResource(Res.string.scan_reading),
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = colors.onSurface
            )
        }
    }
}

@Composable
private fun ScanNoteBanner(note: ScanNote, onDismiss: () -> Unit) {
    val colors = ZennyTheme.colors
    val problem = note != ScanNote.Filled

    Row(
        modifier = Modifier
            .padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
            .fillMaxWidth()
            .background(if (problem) colors.surfaceVariant else colors.primarySoft, ZennyTheme.shapes.Small)
            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 2.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            painter = painterResource(if (problem) Res.drawable.ic_info else Res.drawable.ic_document_scanner),
            contentDescription = null,
            tint = if (problem) colors.onSurfaceVariant else colors.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = stringResource(
                when (note) {
                    ScanNote.Filled -> Res.string.scan_note_filled
                    ScanNote.NoTotal -> Res.string.scan_note_no_total
                    ScanNote.NothingRead -> Res.string.scan_note_nothing
                    ScanNote.Failed -> Res.string.scan_note_failed
                }
            ).withJapaneseLineBreaks(),
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp),
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(vertical = 6.dp)
        )
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .clickable(role = Role.Button, onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_close),
                contentDescription = stringResource(Res.string.scan_note_dismiss),
                tint = colors.onSurfaceMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}


@Composable
private fun formatDate(date: LocalDate, today: LocalDate): String {
    val formatted = date.fullDate(dateStyle())
    return if (date == today) stringResource(Res.string.expense_date_today, formatted) else formatted
}
