package com.faceentry.zenny.ui.category

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.ui.theme.ZennyTheme
import zenny.shared.generated.resources.Res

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

    Column(modifier.fillMaxSize().background(colors.background)) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            HeaderIconButton(Res.drawable.ic_arrow_back, colors.onSurface, onBack)

            Text(
                text = stringResource(Res.string.categories_title),
                style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )

            HeaderIconButton(Res.drawable.ic_add, colors.onSurfaceVariant, onAdd)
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
                    text = stringResource(state.error.toMessage()),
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
                        .clickable(onClick = onRetry)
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
                item {
                    Text(
                        text = stringResource(Res.string.categories_hint),
                        style = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
                        color = colors.onSurfaceMuted,
                        modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 12.dp)
                    )
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(ZennyTheme.elevation.card, ZennyTheme.shapes.Card)
                            .background(colors.surface, ZennyTheme.shapes.Card)
                            .clip(ZennyTheme.shapes.Card)
                    ) {
                        state.categories.forEachIndexed { index, category ->
                            if (index > 0) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(colors.outline)
                                )
                            }
                            CategoryRow(
                                category = category,
                                usageLabel = state.usageLabels[category.id].orEmpty(),
                                onClick = { onEdit(category) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderIconButton(
    icon: DrawableResource,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun CategoryRow(
    category: Category,
    usageLabel: String,
    onClick: () -> Unit
) {
    val colors = ZennyTheme.colors
    val color = category.composeColor

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_drag_indicator),
            contentDescription = null,
            tint = colors.onSurfaceMuted,
            modifier = Modifier.size(20.dp)
        )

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
                text = usageLabel,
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