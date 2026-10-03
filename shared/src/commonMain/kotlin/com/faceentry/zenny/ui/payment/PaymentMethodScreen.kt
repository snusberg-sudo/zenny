package com.faceentry.zenny.ui.payment

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.ui.components.DetailHeader
import com.faceentry.zenny.ui.components.LoadError
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.ic_chevron_right
import zenny.shared.generated.resources.ic_info
import zenny.shared.generated.resources.payment_method_add
import zenny.shared.generated.resources.payment_methods_default
import zenny.shared.generated.resources.payment_methods_empty
import zenny.shared.generated.resources.payment_methods_info
import zenny.shared.generated.resources.payment_methods_title

@Composable
fun PaymentMethodScreen(
    state: PaymentMethodsUiState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (PaymentMethod) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors

    Column(modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        DetailHeader(
            title = stringResource(Res.string.payment_methods_title),
            addDescription = stringResource(Res.string.payment_method_add),
            onBack = onBack,
            onAdd = onAdd
        )

        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary, strokeWidth = 2.5.dp)
            }

            state.paymentMethods.isEmpty() && state.error != null -> LoadError(state.error, onRetry)

            // A handful of rows at most, so one card holding them all is fine; no per-row items.
            else -> LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 2.dp,
                    bottom = ZennyTheme.spacing.contentBottomInset
                )
            ) {
                item {
                    if (state.paymentMethods.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.payment_methods_empty).withJapaneseLineBreaks(),
                            style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 40.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(ZennyTheme.elevation.card, ZennyTheme.shapes.Card)
                                .background(colors.surface, ZennyTheme.shapes.Card)
                                .clip(ZennyTheme.shapes.Card)
                        ) {
                            state.paymentMethods.forEachIndexed { index, method ->
                                if (index > 0) {
                                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outline))
                                }
                                PaymentMethodRow(method, onClick = { onEdit(method) })
                            }
                        }
                    }
                }

                item { InfoNote(stringResource(Res.string.payment_methods_info).withJapaneseLineBreaks()) }
            }
        }
    }
}

@Composable
private fun PaymentMethodRow(
    method: PaymentMethod,
    onClick: () -> Unit
) {
    val colors = ZennyTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(colors.surfaceVariant, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(method.type.icon),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(Modifier.weight(1f)) {
            Text(
                text = method.name,
                style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (method.note != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = method.note,
                    style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.onSurfaceMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (method.isDefault) {
            Text(
                text = stringResource(Res.string.payment_methods_default),
                style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.onPrimaryContainer,
                modifier = Modifier
                    .background(colors.primaryContainer, RoundedCornerShape(7.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        Icon(
            painter = painterResource(Res.drawable.ic_chevron_right),
            contentDescription = null,
            tint = colors.onSurfaceMuted,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun InfoNote(text: String) {
    val colors = ZennyTheme.colors

    Row(
        modifier = Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()
            .background(colors.surfaceVariant, ZennyTheme.shapes.Field)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_info),
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.padding(top = 1.dp).size(19.dp)
        )
        Text(
            text = text,
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp),
            color = colors.onSurfaceVariant
        )
    }
}
