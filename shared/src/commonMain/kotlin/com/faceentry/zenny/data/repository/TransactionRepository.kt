package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.data.domain.TransactionItem
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.mapper.toDomain
import com.faceentry.zenny.data.mapper.toSendDto
import com.faceentry.zenny.data.mapper.toUpdateDto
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

class TransactionRepository(private val api: ZennyApi) {
    private val cache = MutableStateFlow<List<Transaction>>(emptyList())

    /** Newest first: by date, then by id, so the one just added tops its day. */
    val transactions: StateFlow<List<Transaction>> = cache.asStateFlow()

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
        type: TransactionType,
        amountYen: Long,
        categoryId: String,
        paymentMethodId: String,
        occurredOn: LocalDate,
        counterparty: String?,
        memo: String?,
        items: List<TransactionItem> = emptyList(),
        recurringId: String? = null
    ): ApiResult<Transaction> =
        api.createExpense(
            CreateExpenseDto(
                type = type.wire,
                amount = amountYen,
                categoryId = categoryId,
                paymentMethodId = paymentMethodId,
                spentOn = occurredOn,
                merchantName = counterparty,
                memo = memo,
                items = items.takeIf { it.isNotEmpty() }?.toSendDto(),
                recurringTransactionId = recurringId
            )
        ).map { dto ->
            dto.toDomain().also { created -> cache.update { (it + created).sortedWith(NewestFirst) } }
        }

    /** Sends only what changed; nothing at all if nothing did. The type can't change. */
    suspend fun update(
        id: String,
        amountYen: Long,
        categoryId: String,
        paymentMethodId: String,
        occurredOn: LocalDate,
        counterparty: String?,
        memo: String?,
        /** The whole list; no default, so a caller can't drop the items by leaving it out. */
        items: List<TransactionItem>
    ): ApiResult<Unit> {
        val before = cache.value.firstOrNull { it.id == id }
            ?: return ApiResult.Success(Unit)
        val after = before.copy(
            amountYen = amountYen,
            categoryId = categoryId,
            paymentMethodId = paymentMethodId,
            occurredOn = occurredOn,
            counterparty = counterparty,
            memo = memo,
            items = items
        )
        if (after == before) return ApiResult.Success(Unit)

        return api.updateExpense(id, after.toUpdateDto(before)).map { dto ->
            val updated = dto.toDomain()
            cache.update { list -> list.map { if (it.id == id) updated else it }.sortedWith(NewestFirst) }
        }
    }

    suspend fun delete(id: String): ApiResult<Unit> =
        api.deleteExpense(id).map {
            cache.update { list -> list.filterNot { it.id == id } }
        }

    private companion object {
        // Laravel ids are integers sent as strings, so "10" must sort above "9".
        val NewestFirst: Comparator<Transaction> =
            compareByDescending<Transaction> { it.occurredOn }
                .thenByDescending { it.id.toLongOrNull() }
                .thenByDescending { it.id }
    }
}
