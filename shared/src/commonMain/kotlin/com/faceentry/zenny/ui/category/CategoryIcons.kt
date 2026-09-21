package com.faceentry.zenny.ui.category

import org.jetbrains.compose.resources.DrawableResource
import zenny.shared.generated.resources.Res

private val iconsByName: Map<String, DrawableResource> = mapOf(
    "shopping_basket" to Res.drawable.ic_cat_shopping_basket,
    "restaurant" to Res.drawable.ic_cat_restaurant,
    "local_cafe" to Res.drawable.ic_cat_local_cafe,
    "train" to Res.drawable.ic_cat_train,
    "storefront" to Res.drawable.ic_cat_storefront,
    "shopping_bag" to Res.drawable.ic_cat_shopping_bag,
    "bolt" to Res.drawable.ic_cat_bolt,
    "pets" to Res.drawable.ic_cat_pets
)

/** Unknown names fall back rather than crash — a newer app version may have added one. */
fun categoryIcon(name: String): DrawableResource =
    iconsByName[name] ?: Res.drawable.ic_cat_shopping_basket

/** The eight icons offered in the category editor, in display order. */
val CategoryIconOptions: List<String> = iconsByName.keys.toList()