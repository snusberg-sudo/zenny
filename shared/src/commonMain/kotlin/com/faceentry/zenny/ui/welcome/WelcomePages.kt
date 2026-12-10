package com.faceentry.zenny.ui.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.ui.components.MainButton
import com.faceentry.zenny.ui.components.Swap
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.figure.FigureDrive
import com.faceentry.zenny.ui.figure.FigureKind
import com.faceentry.zenny.ui.figure.HairlineFigure
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.transaction.TextAction
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.login_action_btn
import zenny.shared.generated.resources.welcome_bills_body
import zenny.shared.generated.resources.welcome_bills_title
import zenny.shared.generated.resources.welcome_blocks_body
import zenny.shared.generated.resources.welcome_blocks_title
import zenny.shared.generated.resources.welcome_left_body
import zenny.shared.generated.resources.welcome_left_title
import zenny.shared.generated.resources.welcome_page
import zenny.shared.generated.resources.welcome_scan_body
import zenny.shared.generated.resources.welcome_scan_title
import kotlin.math.abs

private data class WelcomePage(val kind: FigureKind, val title: StringResource, val body: StringResource)

private val Pages = listOf(
    WelcomePage(FigureKind.Blocks, Res.string.welcome_blocks_title, Res.string.welcome_blocks_body),
    WelcomePage(FigureKind.Scanner, Res.string.welcome_scan_title, Res.string.welcome_scan_body),
    WelcomePage(FigureKind.Pegs, Res.string.welcome_bills_title, Res.string.welcome_bills_body),
    WelcomePage(FigureKind.Gates, Res.string.welcome_left_title, Res.string.welcome_left_body),
)

/** Four pages introducing Zenny before the first sign-in. Swiping drives each incoming figure. */
@Composable
fun WelcomePages(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ZennyTheme.graphite
    val reduced = ZennyTheme.reducedMotion
    val pager = rememberPagerState { Pages.size }

    Column(
        modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
            val item = Pages[page]
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                Column(
                    Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HairlineFigure(
                        item.kind,
                        Modifier.fillMaxWidth().widthIn(max = 360.dp),
                        FigureDrive.Unseen {
                            val arriving = (1f - abs(pager.currentPage + pager.currentPageOffsetFraction - page)).coerceIn(0f, 1f)
                            welcomePointer(item.kind.tour, arriving, reduced)
                        }
                    )
                    Spacer(Modifier.height(24.dp))
                    Text(
                        stringResource(item.title),
                        Modifier.semantics { heading() },
                        colors.ink,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(item.body).withJapaneseLineBreaks(),
                        color = colors.soft,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Column(
            Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val pageAnnouncement = stringResource(Res.string.welcome_page, pager.currentPage + 1, Pages.size)
            Row(
                Modifier.clearAndSetSemantics { contentDescription = pageAnnouncement },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Pages.indices.forEach { index ->
                    Box(Modifier.size(7.dp).clip(CircleShape).background(if (index == pager.currentPage) colors.ink else colors.rest))
                }
            }
            val signIn = stringResource(Res.string.login_action_btn)
            Swap(pager.currentPage == Pages.lastIndex, Modifier.fillMaxWidth().height(54.dp), Alignment.CenterEnd) { last ->
                Box(Modifier.fillMaxSize(), if (last) Alignment.Center else Alignment.CenterEnd) {
                    if (last) MainButton(signIn, onDone) else TextAction(signIn, onDone)
                }
            }
        }
    }
}
