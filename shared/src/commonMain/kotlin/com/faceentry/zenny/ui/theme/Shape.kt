package com.faceentry.zenny.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object ZennyShapes {
    val Pill = RoundedCornerShape(100.dp)

    /** Large content cards, settings groups. */
    val Card = RoundedCornerShape(22.dp)

    /** Bottom sheets (top corners only). */
    val Sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 0.dp, bottomEnd = 0.dp)

    /** Inputs, list tiles, auth fields. */
    val Field = RoundedCornerShape(18.dp)

    val Medium = RoundedCornerShape(16.dp)
    val Small = RoundedCornerShape(12.dp)
    val Tile = RoundedCornerShape(14.dp)

    /** FAB / app mark. */
    val Fab = RoundedCornerShape(22.dp)

    val material: Shapes = Shapes(
        extraSmall = Small,
        small = Tile,
        medium = Medium,
        large = Field,
        extraLarge = Card
    )
}

object ZennySpacing {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp

    /** Standard screen side padding. */
    val screen: Dp = 20.dp

    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp

    /** Minimum touch target. */
    val touchTarget: Dp = 44.dp

    val buttonHeight: Dp = 56.dp
    val fieldHeight: Dp = 64.dp
    val fabSize: Dp = 62.dp
    val navBarHeight: Dp = 68.dp

    /** Bottom padding so content clears the nav bar + FAB. */
    val contentBottomInset: Dp = 132.dp
}

object ZennyElevation {
    /** Resting card shadow: 0 1px 2px rgba(0,0,0,.05), 0 5px 14px rgba(0,0,0,.035) */
    val card: Dp = 1.dp
    val raised: Dp = 6.dp
    val sheet: Dp = 12.dp
    val fab: Dp = 8.dp
}