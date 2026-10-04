package com.faceentry.zenny.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.data.domain.ZennyThemeMode
import com.faceentry.zenny.ui.components.TextSkeleton
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.resolve
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.ic_account_circle
import zenny.shared.generated.resources.ic_autorenew
import zenny.shared.generated.resources.ic_calendar_month
import zenny.shared.generated.resources.ic_category
import zenny.shared.generated.resources.ic_chevron_right
import zenny.shared.generated.resources.ic_currency_yen
import zenny.shared.generated.resources.ic_dark_mode
import zenny.shared.generated.resources.ic_ios_share
import zenny.shared.generated.resources.ic_light_mode
import zenny.shared.generated.resources.ic_logout
import zenny.shared.generated.resources.ic_wallet
import zenny.shared.generated.resources.settings_account
import zenny.shared.generated.resources.settings_appearance
import zenny.shared.generated.resources.settings_categories
import zenny.shared.generated.resources.settings_categories_summary_many
import zenny.shared.generated.resources.settings_categories_summary_one
import zenny.shared.generated.resources.settings_currency
import zenny.shared.generated.resources.settings_currency_value
import zenny.shared.generated.resources.settings_export
import zenny.shared.generated.resources.settings_export_desc
import zenny.shared.generated.resources.settings_footer
import zenny.shared.generated.resources.settings_money
import zenny.shared.generated.resources.settings_month_start
import zenny.shared.generated.resources.settings_month_start_desc
import zenny.shared.generated.resources.settings_payment_methods
import zenny.shared.generated.resources.settings_payment_methods_summary_none
import zenny.shared.generated.resources.settings_recurring
import zenny.shared.generated.resources.settings_recurring_summary
import zenny.shared.generated.resources.settings_recurring_summary_none
import zenny.shared.generated.resources.settings_sign_out
import zenny.shared.generated.resources.settings_signed_in
import zenny.shared.generated.resources.settings_theme
import zenny.shared.generated.resources.settings_theme_dark
import zenny.shared.generated.resources.settings_theme_light
import zenny.shared.generated.resources.settings_title
import zenny.shared.generated.resources.settings_your_data

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onThemeChange: (ZennyThemeMode) -> Unit,
    onManageCategories: () -> Unit,
    onManagePaymentMethods: () -> Unit,
    onRecurring: () -> Unit,
    onExportCsv: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors

    Column(modifier = modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(colors.background)
                .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 12.dp)
        ) {
            Text(
                text = stringResource(Res.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                bottom = ZennyTheme.spacing.contentBottomInset
            )
        ) {
            item { SectionCaption(stringResource(Res.string.settings_your_data), top = 8.dp) }
            item {
                SettingsCard {
                    SettingsRow(
                        icon = Res.drawable.ic_category,
                        iconTint = colors.primary,
                        title = stringResource(Res.string.settings_categories),
                        subtitle = state.categoryCount?.let { count ->
                            if (count == 1) stringResource(Res.string.settings_categories_summary_one)
                            else stringResource(Res.string.settings_categories_summary_many, count)
                        },
                        subtitleLoading = state.categoriesLoading,
                        onClick = onManageCategories
                    )
                    RowDivider()
                    SettingsRow(
                        icon = Res.drawable.ic_wallet,
                        iconTint = colors.primary,
                        title = stringResource(Res.string.settings_payment_methods),
                        subtitle = state.paymentMethodNames?.let { names ->
                            if (names.isEmpty()) stringResource(Res.string.settings_payment_methods_summary_none)
                            else names.joinToString(", ")
                        },
                        subtitleLoading = state.paymentMethodsLoading,
                        onClick = onManagePaymentMethods
                    )
                    RowDivider()
                    SettingsRow(
                        icon = Res.drawable.ic_autorenew,
                        iconTint = colors.primary,
                        title = stringResource(Res.string.settings_recurring),
                        subtitle = when {
                            state.recurringNone -> stringResource(Res.string.settings_recurring_summary_none)
                            else -> state.recurringCount?.let { count ->
                                stringResource(Res.string.settings_recurring_summary, count, state.recurringMonthlyYen.groupedDigits())
                            }
                        },
                        subtitleLoading = state.recurringLoading,
                        onClick = onRecurring
                    )
                }
            }

            item { SectionCaption(stringResource(Res.string.settings_appearance)) }
            item {
                SettingsCard(contentPadding = 16.dp) {
                    Text(
                        text = stringResource(Res.string.settings_theme),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface
                    )
                    Spacer(Modifier.height(11.dp))
                    ThemeSegmentedControl(state.themeMode.resolve(), onThemeChange)
                }
            }

            item { SectionCaption(stringResource(Res.string.settings_money)) }
            item {
                SettingsCard {
                    SettingsRow(
                        icon = Res.drawable.ic_currency_yen,
                        iconTint = colors.onSurfaceMuted,
                        title = stringResource(Res.string.settings_currency),
                        subtitle = stringResource(Res.string.settings_currency_value),
                        trailingValue = state.currencyCode
                    )
                    RowDivider()
                    SettingsRow(
                        icon = Res.drawable.ic_calendar_month,
                        iconTint = colors.onSurfaceMuted,
                        title = stringResource(Res.string.settings_month_start),
                        subtitle = stringResource(Res.string.settings_month_start_desc),
                        trailingValue = state.monthStartLabel
                    )
                    RowDivider()
                    SettingsRow(
                        icon = Res.drawable.ic_ios_share,
                        iconTint = colors.onSurfaceMuted,
                        title = stringResource(Res.string.settings_export),
                        subtitle = stringResource(Res.string.settings_export_desc),
                        onClick = onExportCsv
                    )
                }
            }
            item { SectionCaption(stringResource(Res.string.settings_account)) }
            item {
                SettingsCard {
                    SettingsRow(
                        icon = Res.drawable.ic_account_circle,
                        iconTint = colors.onSurfaceMuted,
                        title = stringResource(Res.string.settings_signed_in),
                        subtitle = state.email
                    )
                    RowDivider()
                    SettingsRow(
                        icon = Res.drawable.ic_logout,
                        iconTint = colors.error,
                        title = stringResource(Res.string.settings_sign_out),
                        titleColor = colors.error,
                        onClick = onSignOut
                    )
                }
            }

            item {
                Text(
                    text = stringResource(Res.string.settings_footer, state.appVersion).withJapaneseLineBreaks(),
                    style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.onSurfaceMuted,
                    modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SectionCaption(text: String, top: Dp = 20.dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = ZennyTheme.colors.onSurfaceMuted,
        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = top, bottom = 9.dp)
    )
}

@Composable
private fun SettingsCard(contentPadding: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(ZennyTheme.elevation.card, ZennyTheme.shapes.Card)
            .background(ZennyTheme.colors.surface, ZennyTheme.shapes.Card)
            .clip(ZennyTheme.shapes.Card)
            .padding(contentPadding),
        content = content
    )
}

@Composable
private fun RowDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(ZennyTheme.colors.outline)
    )
}

@Composable
private fun SettingsRow(
    icon: DrawableResource,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    /** Shows a placeholder line where [subtitle] will appear. */
    subtitleLoading: Boolean = false,
    trailingValue: String? = null,
    titleColor: Color = ZennyTheme.colors.onSurface,
    onClick: (() -> Unit)? = null
) {
    val colors = ZennyTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )

        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
                color = titleColor
            )
            val subtitleStyle = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            if (subtitleLoading) {
                Spacer(Modifier.height(2.dp))
                TextSkeleton(style = subtitleStyle)
            } else if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = subtitleStyle,
                    color = colors.onSurfaceMuted,
                    // The payment-method names can run long.
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        when {
            trailingValue != null -> Text(
                text = trailingValue,
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.onSurfaceVariant
            )
            onClick != null -> Icon(
                painter = painterResource(Res.drawable.ic_chevron_right),
                contentDescription = null,
                tint = colors.onSurfaceMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ThemeSegmentedControl(
    selected: ZennyThemeMode,
    onSelect: (ZennyThemeMode) -> Unit
) {
    val colors = ZennyTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceVariant, ZennyTheme.shapes.Pill)
            .padding(4.dp)
    ) {
        listOf(
            Triple(ZennyThemeMode.Light, Res.drawable.ic_light_mode, Res.string.settings_theme_light),
            Triple(ZennyThemeMode.Dark, Res.drawable.ic_dark_mode, Res.string.settings_theme_dark)
        ).forEach { (mode, icon, label) ->
            val on = selected == mode
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(ZennyTheme.shapes.Pill)
                    .background(if (on) colors.surface else Color.Transparent, ZennyTheme.shapes.Pill)
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(mode) },
                horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = if (on) colors.onSurface else colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(label),
                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                    color = if (on) colors.onSurface else colors.onSurfaceVariant
                )
            }
        }
    }
}