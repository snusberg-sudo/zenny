package com.faceentry.zenny.ui.category

import org.jetbrains.compose.resources.DrawableResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.ic_cat_bolt
import zenny.shared.generated.resources.ic_cat_flight
import zenny.shared.generated.resources.ic_cat_local_cafe
import zenny.shared.generated.resources.ic_cat_pets
import zenny.shared.generated.resources.ic_cat_restaurant
import zenny.shared.generated.resources.ic_cat_shopping_bag
import zenny.shared.generated.resources.ic_cat_shopping_basket
import zenny.shared.generated.resources.ic_cat_storefront
import zenny.shared.generated.resources.ic_cat_train

private val iconsByName: Map<String, DrawableResource> = mapOf(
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

fun categoryIcon(name: String): DrawableResource =
    iconsByName[name] ?: Res.drawable.ic_cat_shopping_basket

val CategoryIconOptions: List<String> = iconsByName.keys.toList()