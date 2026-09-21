package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.ZennyApi

import com.faceentry.zenny.data.remote.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
            cache.value =
        }

    }
}