package com.faceentry.zenny.ui.category

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.ui.components.EditLine
import com.faceentry.zenny.ui.components.EditPage
import com.faceentry.zenny.ui.components.OpenBelow
import com.faceentry.zenny.ui.components.Segments
import com.faceentry.zenny.ui.components.TypeNew
import com.faceentry.zenny.ui.components.TypeOver
import com.faceentry.zenny.ui.components.quietClick
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.inkTween
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.cats_add
import zenny.shared.generated.resources.cats_icon
import zenny.shared.generated.resources.cats_icon_option
import zenny.shared.generated.resources.cats_name
import zenny.shared.generated.resources.edit_name_hint
import zenny.shared.generated.resources.main_income
import zenny.shared.generated.resources.main_purchase
import zenny.shared.generated.resources.settings_categories

class CategoryActions(
    val onClose: () -> Unit = {},
    val onType: (TransactionType) -> Unit = {},
    val onRename: (String, String) -> Unit = { _, _ -> },
    val onIcon: (String, String) -> Unit = { _, _ -> },
    val onNew: () -> Unit = {},
    val onAdd: (String) -> Unit = {},
    val onRetry: () -> Unit = {}
)

@Composable
fun CategoryRoute(onClose: () -> Unit) {
    val container = LocalAppContainer.current
    val vm = viewModel { CategoryViewModel(container.categoryRepository, container.undoCenter) }
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = remember(vm, onClose) { CategoryActions(onClose, vm::selectType, vm::rename, vm::setIcon, vm::startNew, vm::add, vm::retry) }
    CategoryScreen(state, vm.newName, actions)
}

@Composable
fun CategoryScreen(state: CategoriesUiState, newName: TextFieldState, actions: CategoryActions) {
    val focus = LocalFocusManager.current
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    EditPage(
        title = stringResource(Res.string.settings_categories),
        hint = stringResource(Res.string.edit_name_hint),
        add = stringResource(Res.string.cats_add),
        onAdd = {
            // What is being typed is saved first.
            focus.clearFocus()
            actions.onNew()
        },
        onClose = actions.onClose,
        error = state.error.takeIf { state.categories.isEmpty() },
        onRetry = actions.onRetry
    ) {
        Segments(
            listOf(TransactionType.Expense to stringResource(Res.string.main_purchase), TransactionType.Income to stringResource(Res.string.main_income)),
            state.type,
            {
                focus.clearFocus()
                actions.onType(it)
            },
            Modifier.fillMaxWidth().padding(bottom = 6.dp)
        )
        state.categories.forEach { category ->
            key(category.id) {
                CategoryLine(category, openId == category.id, { openId = category.id.takeIf { it != openId } }, actions)
            }
        }
        if (state.adding) {
            val here = remember { FocusRequester() }
            LaunchedEffect(Unit) { here.requestFocus() }
            EditLine {
                IconSpot { Icon(painterResource(categoryIcon(categoryIconOptions(state.type).first())), null, Modifier.size(20.dp), ZennyTheme.graphite.soft) }
                TypeNew(newName, stringResource(Res.string.cats_name), actions.onAdd, Modifier.weight(1f).focusRequester(here))
            }
        }
    }
}

@Composable
private fun CategoryLine(category: Category, open: Boolean, onOpen: () -> Unit, actions: CategoryActions) = Column {
    EditLine {
        IconSpot(Modifier.quietClick(onClick = onOpen)) {
            Icon(painterResource(categoryIcon(category.iconName)), stringResource(Res.string.cats_icon, category.name), Modifier.size(20.dp), ZennyTheme.graphite.ink)
        }
        TypeOver(category.name, stringResource(Res.string.cats_name), { actions.onRename(category.id, it) }, Modifier.weight(1f))
    }
    OpenBelow(open) {
        FlowRow(Modifier.padding(vertical = 12.dp).selectableGroup(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            categoryIconOptions(category.type).forEachIndexed { index, icon ->
                IconOption(icon, stringResource(Res.string.cats_icon_option, (index + 1).toString()), icon == category.iconName) { actions.onIcon(category.id, icon) }
            }
        }
    }
}

/** 44 dp to tap, with the icon itself in line with the page. */
@Composable
internal fun IconSpot(modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Box(Modifier.offset(x = (-12).dp).then(modifier).size(44.dp), Alignment.Center) { content() }

@Composable
private fun IconOption(icon: String, label: String, chosen: Boolean, onClick: () -> Unit) {
    val colors = ZennyTheme.graphite
    val back by animateColorAsState(if (chosen) colors.ink else colors.tile, inkTween(200, LinearOutSlowInEasing))
    val front by animateColorAsState(if (chosen) colors.paper else colors.ink, inkTween(200, LinearOutSlowInEasing))
    Box(
        Modifier
            .size(44.dp)
            .background(back, RoundedCornerShape(12.dp))
            .selectable(chosen, remember { MutableInteractionSource() }, indication = null, role = Role.RadioButton, onClick = onClick),
        Alignment.Center
    ) { Icon(painterResource(categoryIcon(icon)), label, Modifier.size(20.dp), front) }
}
