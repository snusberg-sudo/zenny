package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.mapper.argbToHex
import com.faceentry.zenny.data.mapper.toDomain
import com.faceentry.zenny.data.mapper.toUpdateDto
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.ZennyApi
import com.faceentry.zenny.data.remote.dto.CreateCategoryDto
import com.faceentry.zenny.data.remote.map
import kotlinx.coroutines.flow.StateFlow

class CategoryRepository(private val api: ZennyApi) {
    private val list = ServerList(Category::id) { api.categories().map { it.toDomain() } }
    val categories: StateFlow<List<Category>> = list.items

    suspend fun refresh(force: Boolean = false): ApiResult<Unit> = list.refresh(force)

    fun clear() = list.clear()

    /** Goes last among its [type]'s categories. */
    suspend fun create(type: TransactionType, name: String, colorArgb: Long, iconName: String): ApiResult<Category> =
        api.createCategory(
            CreateCategoryDto(
                type = type.wire,
                name = name,
                color = colorArgb.argbToHex(),
                icon = iconName,
                sortOrder = (list.all.filter { it.type == type }.maxOfOrNull { it.sortOrder } ?: -1) + 1
            )
        ).map { dto -> dto.toDomain().also(list::add) }

    suspend fun update(id: String, name: String, colorArgb: Long, iconName: String): ApiResult<Unit> {
        val before = list.all.firstOrNull { it.id == id }
            ?: return ApiResult.Success(Unit)
        val after = before.copy(name = name, colorArgb = colorArgb, iconName = iconName)
        if (after == before) return ApiResult.Success(Unit)

        return api.updateCategory(id, after.toUpdateDto(before)).map { dto -> list.replace(dto.toDomain()) }
    }
}
