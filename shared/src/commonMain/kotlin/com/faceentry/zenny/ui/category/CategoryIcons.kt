package com.faceentry.zenny.ui.category

import com.faceentry.zenny.data.domain.TransactionType
import org.jetbrains.compose.resources.DrawableResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.ic_cat_bolt
import zenny.shared.generated.resources.ic_cat_featured_seasonal_and_gifts
import zenny.shared.generated.resources.ic_cat_flight
import zenny.shared.generated.resources.ic_cat_laptop_mac
import zenny.shared.generated.resources.ic_cat_local_cafe
import zenny.shared.generated.resources.ic_cat_payments
import zenny.shared.generated.resources.ic_cat_pets
import zenny.shared.generated.resources.ic_cat_real_estate_agent
import zenny.shared.generated.resources.ic_cat_redeem
import zenny.shared.generated.resources.ic_cat_restaurant
import zenny.shared.generated.resources.ic_cat_savings
import zenny.shared.generated.resources.ic_cat_sell
import zenny.shared.generated.resources.ic_cat_shopping_bag
import zenny.shared.generated.resources.ic_cat_shopping_basket
import zenny.shared.generated.resources.ic_cat_storefront
import zenny.shared.generated.resources.ic_cat_train
import zenny.shared.generated.resources.ic_cat_work

private val expenseIcons: Map<String, DrawableResource> = mapOf(
    "shopping_basket" to Res.drawable.ic_cat_shopping_basket,
    "restaurant" to Res.drawable.ic_cat_restaurant,
    "local_cafe" to Res.drawable.ic_cat_local_cafe,
    "train" to Res.drawable.ic_cat_train,
    "storefront" to Res.drawable.ic_cat_storefront,
    "shopping_bag" to Res.drawable.ic_cat_shopping_bag,
    "bolt" to Res.drawable.ic_cat_bolt,
    "pets" to Res.drawable.ic_cat_pets,
    "flight" to Res.drawable.ic_cat_flight,
)

private val incomeIcons: Map<String, DrawableResource> = mapOf(
    "work" to Res.drawable.ic_cat_work,
    "laptop_mac" to Res.drawable.ic_cat_laptop_mac,
    "redeem" to Res.drawable.ic_cat_redeem,
    "featured_seasonal_and_gifts" to Res.drawable.ic_cat_featured_seasonal_and_gifts,
    "savings" to Res.drawable.ic_cat_savings,
    "payments" to Res.drawable.ic_cat_payments,
    "sell" to Res.drawable.ic_cat_sell,
    "real_estate_agent" to Res.drawable.ic_cat_real_estate_agent,
)

private val iconsByName: Map<String, DrawableResource> = expenseIcons + incomeIcons

fun categoryIcon(name: String): DrawableResource =
    iconsByName[name] ?: Res.drawable.ic_cat_shopping_basket

/** The icons offered when editing a category of [type]; any stored name still renders. */
fun categoryIconOptions(type: TransactionType): List<String> = when (type) {
    TransactionType.Expense -> expenseIcons.keys.toList()
    TransactionType.Income -> incomeIcons.keys.toList()
}
