package com.faceentry.zenny.ui.category

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_back
import zenny.shared.generated.resources.action_retry
import zenny.shared.generated.resources.category_add
import zenny.shared.generated.resources.categories_title
import zenny.shared.generated.resources.categories_usage_many
import zenny.shared.generated.resources.categories_usage_none
import zenny.shared.generated.resources.categories_usage_one
import zenny.shared.generated.resources.ic_add
import zenny.shared.generated.resources.ic_arrow_back
import zenny.shared.generated.resources.ic_chevron_right

@Composable
fun CategoryScreen(
    state: CategoriesUiState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Category) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors

    Column(modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            HeaderIconButton(Res.drawable.ic_arrow_back, stringResource(Res.string.action_back), colors.onSurface, onBack)

            Text(
                text = stringResource(Res.string.categories_title),
                style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )

            HeaderIconButton(Res.drawable.ic_add, stringResource(Res.string.category_add), colors.onSurfaceVariant, onAdd)
        }

        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary, strokeWidth = 2.5.dp)
            }

            state.categories.isEmpty() && state.error != null -> Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 34.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(state.error),
                    style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(ZennyTheme.shapes.Pill)
                        .background(colors.primarySoft)
                        .clickable(role = Role.Button, onClick = onRetry)
                        .padding(horizontal = 22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(Res.string.action_retry),
                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                        color = colors.primary
                    )
                }
            }

            else -> LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 2.dp,
                    bottom = ZennyTheme.spacing.contentBottomInset
                )
            ) {

                // One item per row so the list is really lazy; the group's rounded card is
                // rebuilt by rounding only the outer corners of the first and last rows.
                itemsIndexed(state.categories, key = { _, category -> category.id }) { index, category ->
                    val card = ZennyTheme.shapes.Card
                    val square = CornerSize(0.dp)
                    val first = index == 0
                    val last = index == state.categories.lastIndex
                    val shape = card.copy(
                        topStart = if (first) card.topStart else square,
                        topEnd = if (first) card.topEnd else square,
                        bottomStart = if (last) card.bottomStart else square,
                        bottomEnd = if (last) card.bottomEnd else square
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(ZennyTheme.elevation.card, shape)
                            .background(colors.surface, shape)
                            .clip(shape)
                    ) {
                        if (!first) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(colors.outline)
                            )
                        }
                        CategoryRow(
                            category = category,
                            usageCount = state.usageCounts[category.id] ?: 0,
                            onClick = { onEdit(category) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderIconButton(
    icon: DrawableResource,
    description: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun CategoryRow(
    category: Category,
    usageCount: Int,
    onClick: () -> Unit
) {
    val colors = ZennyTheme.colors
    val color = category.composeColor

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        // Icon tile, tinted with the category colour
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(color.categoryTint(colors.isDark), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(categoryIcon(category.iconName)),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(19.dp)
            )
        }

        Column(Modifier.weight(1f)) {
            Text(
                text = category.name,
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = when (usageCount) {
                    0 -> stringResource(Res.string.categories_usage_none)
                    1 -> stringResource(Res.string.categories_usage_one)
                    else -> stringResource(Res.string.categories_usage_many, usageCount)
                },
                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurfaceMuted
            )
        }

        // Colour dot
        Box(
            Modifier
                .size(16.dp)
                .background(color, RoundedCornerShape(5.dp))
        )

        Icon(
            painter = painterResource(Res.drawable.ic_chevron_right),
            contentDescription = null,
            tint = colors.onSurfaceMuted,
            modifier = Modifier.size(19.dp)
        )
    }
}