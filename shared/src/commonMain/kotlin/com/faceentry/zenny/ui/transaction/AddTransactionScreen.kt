package com.faceentry.zenny.ui.transaction

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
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
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.ui.category.categoryIcon
import com.faceentry.zenny.ui.category.composeColor
import com.faceentry.zenny.ui.category.tint
import com.faceentry.zenny.ui.components.BoxSkeleton
import com.faceentry.zenny.ui.components.SegmentedControl
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.fullDate
import com.faceentry.zenny.ui.components.SheetTextField
import com.faceentry.zenny.ui.components.transactionTypeSegments
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.payment.icon
import com.faceentry.zenny.ui.theme.ZennyTheme
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_close
import zenny.shared.generated.resources.action_retry
import zenny.shared.generated.resources.expense_add_title
import zenny.shared.generated.resources.expense_amount
import zenny.shared.generated.resources.expense_amount_edit
import zenny.shared.generated.resources.expense_amount_spoken
import zenny.shared.generated.resources.expense_category
import zenny.shared.generated.resources.expense_date
import zenny.shared.generated.resources.expense_date_pick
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
import zenny.shared.generated.resources.expense_saving
import zenny.shared.generated.resources.ic_check
import zenny.shared.generated.resources.ic_close
import zenny.shared.generated.resources.ic_edit_calendar
import zenny.shared.generated.resources.ic_event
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
import zenny.shared.generated.resources.income_amount_spoken
import zenny.shared.generated.resources.income_edit_title
import zenny.shared.generated.resources.income_from
import zenny.shared.generated.resources.income_from_placeholder
import zenny.shared.generated.resources.income_no_categories
import zenny.shared.generated.resources.income_received_in
import zenny.shared.generated.resources.income_save

private const val GRID_COLUMNS = 4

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
            Header(
                title = when {
                    state.isIncome -> if (state.isEditing) Res.string.income_edit_title else Res.string.income_add_title
                    else -> if (state.isEditing) Res.string.expense_edit_title else Res.string.expense_add_title
                },
                onClose = onClose,
                // Receipts are expenses; income has nothing to scan.
                onScan = onScan.takeUnless { state.isIncome }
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
private fun Header(title: StringResource, onClose: () -> Unit, onScan: (() -> Unit)?) {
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
        if (onScan != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(role = Role.Button, onClick = onScan),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(Res.drawable.ic_document_scanner),
                    contentDescription = stringResource(Res.string.scan_action),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
    }
}

@Composable
private fun AmountBlock(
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
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.2.sp),
        color = ZennyTheme.colors.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 11.dp)
    )
}

/** Four tiles per row. While [loading], one row of skeleton tiles; when empty, [emptyText] if given. */
@Composable
private fun <T> TileGrid(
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
private fun CategoryTile(category: Category, selected: Boolean, onSelect: () -> Unit, modifier: Modifier) {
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
private fun PaymentTile(method: PaymentMethod, selected: Boolean, onSelect: () -> Unit, modifier: Modifier) {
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
private fun InlineError(message: StringResource, onRetry: () -> Unit) {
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

@Composable
private fun DateRow(label: String, onClick: () -> Unit) {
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
                text = stringResource(Res.string.expense_date),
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
private fun SaveBar(label: StringResource, saving: Boolean, error: StringResource?, onSave: () -> Unit) {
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

@Composable
private fun formatDate(date: LocalDate, today: LocalDate): String {
    val formatted = date.fullDate(dateStyle())
    return if (date == today) stringResource(Res.string.expense_date_today, formatted) else formatted
}
