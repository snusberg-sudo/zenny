package com.faceentry.zenny.ui.category

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.faceentry.zenny.data.remote.dto.Category

@Immutable
data class CategoryDraft(
    val id: String?,
    val colorArgb: Long,
    val iconName: String
)

@Immutable
data class CategoriesUiState(
    val categories: List<Category> = emptyList(),
    val usageLabel: Map<String, String> = emptyMap(),
    val draft: CategoryDraft? = null
)



class CategoryViewModel: ViewModel() {

}