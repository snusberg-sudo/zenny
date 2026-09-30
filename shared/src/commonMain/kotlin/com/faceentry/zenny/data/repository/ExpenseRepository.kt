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
import kotlinx.datetime.LocalDate

/** Only creating is wired so far; listing arrives with the expense list screen. */
class ExpenseRepository(private val api: ZennyApi) {
    private val cache = MutableStateFlow<List<Expense>>(emptyList())
    val expenses: StateFlow<List<Expense>> = cache.asStateFlow()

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
            dto.toDomain().also { created -> cache.update { it + created } }
        }

    fun clear() {
        cache.value = emptyList()
    }
}
