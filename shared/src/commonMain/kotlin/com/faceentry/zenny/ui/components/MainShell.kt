package com.faceentry.zenny.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.faceentry.zenny.navigation.Categories
import com.faceentry.zenny.navigation.TransactionDetail
import com.faceentry.zenny.navigation.Transactions
import com.faceentry.zenny.navigation.Home
import com.faceentry.zenny.navigation.PaymentMethods
import com.faceentry.zenny.navigation.Recurring
import com.faceentry.zenny.navigation.Settings
import com.faceentry.zenny.navigation.Stats
import com.faceentry.zenny.navigation.ZennyMotion
import com.faceentry.zenny.navigation.ZennyNavConfig
import com.faceentry.zenny.ui.transaction.TransactionListRoute
import com.faceentry.zenny.ui.home.HomeRoute
import com.faceentry.zenny.ui.settings.SettingsRoute
import com.faceentry.zenny.ui.stats.StatsRoute
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_add_transaction
import zenny.shared.generated.resources.ic_add
import zenny.shared.generated.resources.ic_home
import zenny.shared.generated.resources.ic_home_filled
import zenny.shared.generated.resources.ic_pie_chart
import zenny.shared.generated.resources.ic_pie_chart_filled
import zenny.shared.generated.resources.ic_receipt_long
import zenny.shared.generated.resources.ic_receipt_long_filled
import zenny.shared.generated.resources.ic_settings
import zenny.shared.generated.resources.ic_settings_filled
import zenny.shared.generated.resources.tab_activity
import zenny.shared.generated.resources.tab_home
import zenny.shared.generated.resources.tab_settings
import zenny.shared.generated.resources.tab_stats

@Composable
fun MainShellPortal(
    rootBackStack: MutableList<NavKey>,
    onAddTransaction: () -> Unit
) {
    val tabs = rememberNavBackStack(ZennyNavConfig, Home)
    val current = tabs.lastOrNull() ?: Home
    val colors = ZennyTheme.colors

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            ZennyNavBar(
                current = current,
                onSelect = { tab -> if (tab != current) tabs.apply { clear(); add(tab) } },
                onAdd = onAddTransaction
            )
        }
    ) { padding ->
        NavDisplay(
            modifier = Modifier.fillMaxSize().padding(padding),
            backStack = tabs,
            onBack = { tabs.removeLastOrNull() },
            // Tabs are peers, not a hierarchy: fade through instead of sliding.
            transitionSpec = { ZennyMotion.fadeThrough() },
            popTransitionSpec = { ZennyMotion.fadeThrough() },
            entryProvider = entryProvider {
                entry<Home> {
                    HomeRoute(
                        onAdd = onAddTransaction,
                        onOpen = { id -> rootBackStack.add(TransactionDetail(id)) },
                        onSeeAllTransactions = { tabs.apply { clear(); add(Transactions) } },
                        onOpenRecurring = { rootBackStack.add(Recurring) }
                    )
                }
                entry<Transactions> {
                    TransactionListRoute(
                        onAdd = onAddTransaction,
                        // Detail covers the bottom bar, so it lives on the root stack.
                        onOpen = { id -> rootBackStack.add(TransactionDetail(id)) }
                    )
                }
                entry<Stats> { StatsRoute() }
                entry<Settings> { SettingsRoute(
                    // These cover the bottom bar, so they live on the root stack, not the tab stack.
                    onManageCategories = { rootBackStack.add(Categories) },
                    onManagePaymentMethods = { rootBackStack.add(PaymentMethods) },
                    onRecurring = { rootBackStack.add(Recurring) },
                    onExportCsv = {}
                ) }
            }
        )
    }
}

@Composable
fun ZennyNavBar(
    current: NavKey,
    onSelect: (NavKey) -> Unit,
    onAdd: () -> Unit
) {
    val colors = ZennyTheme.colors
    val shapes = ZennyTheme.shapes

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
    ) {
        Box(
            Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.outline)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(72.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavTab(Home, Res.drawable.ic_home, Res.drawable.ic_home_filled,
                stringResource(Res.string.tab_home), current, onSelect, Modifier.weight(1f))
            NavTab(Transactions, Res.drawable.ic_receipt_long, Res.drawable.ic_receipt_long_filled,
                stringResource(Res.string.tab_activity), current, onSelect, Modifier.weight(1f))

            Spacer(Modifier.width(66.dp))

            NavTab(Stats, Res.drawable.ic_pie_chart, Res.drawable.ic_pie_chart_filled,
                stringResource(Res.string.tab_stats), current, onSelect, Modifier.weight(1f))
            NavTab(Settings, Res.drawable.ic_settings, Res.drawable.ic_settings_filled,
                stringResource(Res.string.tab_settings), current, onSelect, Modifier.weight(1f))
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-30).dp)
                .size(62.dp)
                .shadow(6.dp, shapes.Card)
                .background(
                    color = colors.primary,
                    shape = shapes.Card
                )
                .clip(shapes.Card)
                .clickable(role = Role.Button, onClick = onAdd),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_add),
                contentDescription = stringResource(Res.string.action_add_transaction),
                tint = colors.background,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
fun NavTab(
    key: NavKey,
    icon: DrawableResource,
    iconFilled: DrawableResource,
    label: String,
    current: NavKey,
    onSelect: (NavKey) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors
    val selected = current == key

    Column(
        modifier = modifier
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = { onSelect(key) }
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 30.dp)
                .background(
                    color = if (selected) colors.primaryContainer else Color.Transparent,
                    shape = RoundedCornerShape(15.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(if (selected) iconFilled else icon),
                contentDescription = null,
                tint = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = label,
            style = TextStyle(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
            ),
            color = if (selected) colors.onSurface else colors.onSurfaceVariant
        )
    }
}
