package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.Expense
import com.faceentry.zenny.data.mapper.toDomain
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.ZennyApi
import com.faceentry.zenny.data.remote.dto.CreateExpenseDto
import com.faceentry.zenny.data.remote.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate

class ExpenseRepository(private val api: ZennyApi) {
    private val cache = MutableStateFlow<List<Expense>>(emptyList())

    /** Newest first: by date, then by id, so the one just added tops its day. */
    val expenses: StateFlow<List<Expense>> = cache.asStateFlow()

    private val refreshLock = Mutex()
    private var loaded = false

    suspend fun refresh(force: Boolean = false): ApiResult<Unit> = refreshLock.withLock {
        if (loaded && !force) return@withLock ApiResult.Success(Unit)

        api.expenses().map { dtos ->
            cache.value = dtos.map { it.toDomain() }.sortedWith(NewestFirst)
            loaded = true
        }
    }

    suspend fun clear() = refreshLock.withLock {
        cache.value = emptyList()
        loaded = false
    }

    suspend fun create(
        amountYen: Long,
        categoryId: String,
        paymentMethodId: String,
        spentOn: LocalDate,
        merchant: String?,
        memo: String?
    ): ApiResult<Expense> =
        api.createExpense(
            CreateExpenseDto(
                amount = amountYen,
                categoryId = categoryId,
                paymentMethodId = paymentMethodId,
                spentOn = spentOn,
                merchantName = merchant,
                memo = memo
            )
        ).map { dto ->
            dto.toDomain().also { created -> cache.update { (it + created).sortedWith(NewestFirst) } }
        }

    private companion object {
        // Laravel ids are integers sent as strings, so "10" must sort above "9".
        val NewestFirst: Comparator<Expense> =
            compareByDescending<Expense> { it.spentOn }
                .thenByDescending { it.id.toLongOrNull() }
                .thenByDescending { it.id }
    }
}
