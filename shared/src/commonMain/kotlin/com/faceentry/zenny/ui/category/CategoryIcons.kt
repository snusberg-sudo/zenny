package com.faceentry.zenny.ui.category

import com.faceentry.zenny.data.domain.TransactionType
import org.jetbrains.compose.resources.DrawableResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.ic_line_bolt
import zenny.shared.generated.resources.ic_line_motion
import zenny.shared.generated.resources.ic_line_pays
import zenny.shared.generated.resources.ic_line_out
import zenny.shared.generated.resources.ic_line_csv
import zenny.shared.generated.resources.ic_line_cats
import zenny.shared.generated.resources.ic_line_featured_seasonal_and_gifts
import zenny.shared.generated.resources.ic_line_flight
import zenny.shared.generated.resources.ic_line_home
import zenny.shared.generated.resources.ic_line_laptop_mac
import zenny.shared.generated.resources.ic_line_local_cafe
import zenny.shared.generated.resources.ic_line_payments
import zenny.shared.generated.resources.ic_line_pets
import zenny.shared.generated.resources.ic_line_real_estate_agent
import zenny.shared.generated.resources.ic_line_redeem
import zenny.shared.generated.resources.ic_line_restaurant
import zenny.shared.generated.resources.ic_line_savings
import zenny.shared.generated.resources.ic_line_sell
import zenny.shared.generated.resources.ic_line_shopping_bag
import zenny.shared.generated.resources.ic_line_shopping_basket
import zenny.shared.generated.resources.ic_line_storefront
import zenny.shared.generated.resources.ic_line_ticket
import zenny.shared.generated.resources.ic_line_train
import zenny.shared.generated.resources.ic_line_tune
import zenny.shared.generated.resources.ic_line_work

private val expenseIcons: Map<String, DrawableResource> = mapOf(
    "shopping_basket" to Res.drawable.ic_line_shopping_basket,
    "restaurant" to Res.drawable.ic_line_restaurant,
    "local_cafe" to Res.drawable.ic_line_local_cafe,
    "train" to Res.drawable.ic_line_train,
    "storefront" to Res.drawable.ic_line_storefront,
    "shopping_bag" to Res.drawable.ic_line_shopping_bag,
    "bolt" to Res.drawable.ic_line_bolt,
    "pets" to Res.drawable.ic_line_pets,
    "flight" to Res.drawable.ic_line_flight,
)

private val incomeIcons: Map<String, DrawableResource> = mapOf(
    "work" to Res.drawable.ic_line_work,
    "laptop_mac" to Res.drawable.ic_line_laptop_mac,
    "redeem" to Res.drawable.ic_line_redeem,
    "featured_seasonal_and_gifts" to Res.drawable.ic_line_featured_seasonal_and_gifts,
    "savings" to Res.drawable.ic_line_savings,
    "payments" to Res.drawable.ic_line_payments,
    "sell" to Res.drawable.ic_line_sell,
    "real_estate_agent" to Res.drawable.ic_line_real_estate_agent,
)

/** Drawn when stored or asked for by name, but not offered when editing a category. */
private val otherIcons: Map<String, DrawableResource> = mapOf(
    "ticket" to Res.drawable.ic_line_ticket,
    "home" to Res.drawable.ic_line_home,
    "tune" to Res.drawable.ic_line_tune,
    "motion" to Res.drawable.ic_line_motion,
    "cats" to Res.drawable.ic_line_cats,
    "pays" to Res.drawable.ic_line_pays,
    "csv" to Res.drawable.ic_line_csv,
    "out" to Res.drawable.ic_line_out,
)

private val iconsByName: Map<String, DrawableResource> = expenseIcons + incomeIcons + otherIcons

fun categoryIcon(name: String): DrawableResource =
    iconsByName[name] ?: Res.drawable.ic_line_sell

/** The icons offered when editing a category of [type]; any stored name still renders. */
fun categoryIconOptions(type: TransactionType): List<String> = when (type) {
    TransactionType.Expense -> expenseIcons.keys.toList()
    TransactionType.Income -> incomeIcons.keys.toList()
}
