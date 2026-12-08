package com.faceentry.zenny.ui.main

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.data.domain.PaydayBudget
import com.faceentry.zenny.ui.components.FactRow
import com.faceentry.zenny.ui.components.OverlayPage
import com.faceentry.zenny.ui.components.RollingYen
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.dayMonth
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.main_bills_before
import zenny.shared.generated.resources.main_left_until
import zenny.shared.generated.resources.main_other_income
import zenny.shared.generated.resources.main_salary_on
import zenny.shared.generated.resources.main_short_until
import zenny.shared.generated.resources.main_spent_since
import kotlin.math.abs

/** How the amount left until payday adds up. */
@Composable
fun LeftScreen(budget: PaydayBudget, onClose: () -> Unit) = OverlayPage(onClose) {
    if (budget !is PaydayBudget.Left) return@OverlayPage
    val style = dateStyle()
    RollingYen(abs(budget.leftYen), Modifier.padding(top = 8.dp))
    Text(
        stringResource(if (budget.leftYen < 0) Res.string.main_short_until else Res.string.main_left_until, budget.payday.dayMonth(style)),
        Modifier.padding(top = 4.dp, bottom = 18.dp),
        ZennyTheme.graphite.soft,
        style = MaterialTheme.typography.bodyLarge
    )
    FactRow(stringResource(Res.string.main_salary_on, budget.salaryOn.dayMonth(style)), "+¥" + budget.salaryYen.groupedDigits())
    if (budget.otherIncomeYen > 0) FactRow(stringResource(Res.string.main_other_income), "+¥" + budget.otherIncomeYen.groupedDigits())
    if (budget.spentYen > 0) FactRow(stringResource(Res.string.main_spent_since), "−¥" + budget.spentYen.groupedDigits())
    if (budget.billsYen > 0) FactRow(stringResource(Res.string.main_bills_before), "−¥" + budget.billsYen.groupedDigits())
}
