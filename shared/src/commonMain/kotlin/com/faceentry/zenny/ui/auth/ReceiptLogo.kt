package com.faceentry.zenny.ui.auth

import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.ui.stage.BlockRect
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.painterResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.zenny_mark

const val LOGO_WIDTH = 56f
const val LOGO_HEIGHT = 80f

/** The paper part of the logo when that stands in the middle of a window this big, in dp: what the blocks come out of. */
fun logoPaper(width: Float, height: Float) = BlockRect((width - 50) / 2, (height - LOGO_HEIGHT) / 2 + 3, 50f, 70f, 6f)

/** The paper comes out in four pulls, like a till's. */
val Printing = keyframes {
    durationMillis = 1000
    0f at 0
    .22f at 180
    .22f at 240
    .48f at 420
    .48f at 480
    .76f at 660
    .76f at 720
    1f at 1000
}

/** The receipt with the Z, [printed] so far out of its slot. [slot] is how visible the slot is. */
@Composable
fun ReceiptLogo(printed: () -> Float, slot: () -> Float, modifier: Modifier = Modifier) {
    val ink = ZennyTheme.graphite.ink
    Box(
        modifier
            .size(LOGO_WIDTH.dp, LOGO_HEIGHT.dp)
            .drawWithContent {
                drawContent()
                drawRect(ink, size = Size(size.width, 2.dp.toPx()), alpha = slot().coerceIn(0f, 1f))
            }
            .clipToBounds()
    ) {
        Icon(painterResource(Res.drawable.zenny_mark), null, Modifier.graphicsLayer { translationY = (printed() - 1) * size.height }.size(56.dp, 78.dp), ink)
    }
}
