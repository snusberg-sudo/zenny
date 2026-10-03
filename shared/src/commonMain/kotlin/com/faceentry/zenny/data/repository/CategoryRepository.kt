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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class CategoryRepository(private val api: ZennyApi) {
    private val cache = MutableStateFlow<List<Category>>(emptyList())
    val categories: StateFlow<List<Category>> = cache.asStateFlow()

    private val refreshLock = Mutex()
    private var loaded = false

    suspend fun refresh(force: Boolean = false): ApiResult<Unit> = refreshLock.withLock {
        if (loaded && !force) return@withLock ApiResult.Success(Unit)

        api.categories().map { dtos ->
            cache.value = dtos.toDomain()
            loaded = true
        }
    }

    suspend fun clear() = refreshLock.withLock {
        cache.value = emptyList()
        loaded = false
    }

    /** Goes last among its [type]'s categories. */
    suspend fun create(type: TransactionType, name: String, colorArgb: Long, iconName: String): ApiResult<Category> =
        api.createCategory(
            CreateCategoryDto(
                type = type.wire,
                name = name,
                color = colorArgb.argbToHex(),
                icon = iconName,
                sortOrder = (cache.value.filter { it.type == type }.maxOfOrNull { it.sortOrder } ?: -1) + 1
            )
        ).map { dto ->
            dto.toDomain().also { created -> cache.update { it + created } }
        }

    suspend fun update(id: String, name: String, colorArgb: Long, iconName: String): ApiResult<Unit> {
        val before = cache.value.firstOrNull { it.id == id }
            ?: return ApiResult.Success(Unit)
        val after = before.copy(name = name, colorArgb = colorArgb, iconName = iconName)
        if (after == before) return ApiResult.Success(Unit)

        return api.updateCategory(id, after.toUpdateDto(before)).map { dto ->
            val updated = dto.toDomain()
            cache.update { list -> list.map { if (it.id == id) updated else it } }
        }
    }
}
