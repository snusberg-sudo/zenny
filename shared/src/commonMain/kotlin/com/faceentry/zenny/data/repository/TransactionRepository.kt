package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.data.domain.TransactionItem
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.mapper.toDomain
import com.faceentry.zenny.data.mapper.toSendDto
import com.faceentry.zenny.data.mapper.toUpdateDto
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.ZennyApi
import com.faceentry.zenny.data.remote.ZennyError
import com.faceentry.zenny.data.remote.dto.CreateExpenseDto
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate

class TransactionRepository(private val api: ZennyApi) {
    /** [hidden] ones are deleted as far as the user is concerned, whether or not the server has been told. */
    private data class Book(val all: List<Transaction> = emptyList(), val hidden: Set<String> = emptySet())

    private val book = MutableStateFlow(Book())
    private val visible = MutableStateFlow<List<Transaction>>(emptyList())

    /** Newest first: by date, then by id, so the one just added tops its day. Hidden entries are left out. */
    val transactions: StateFlow<List<Transaction>> = visible.asStateFlow()

    private fun change(edit: (Book) -> Book) {
        book.update(edit)
        // Reads the book again, so whichever change comes last shows the latest.
        visible.update { book.value.let { (all, hidden) -> all.filter { it.id !in hidden } } }
    }

    private fun changeAll(edit: (List<Transaction>) -> List<Transaction>) = change { it.copy(all = edit(it.all).sortedWith(NewestFirst)) }

    private val refreshLock = Mutex()
    private var loaded = false

    suspend fun refresh(force: Boolean = false): ApiResult<Unit> = refreshLock.withLock {
        if (loaded && !force) return@withLock ApiResult.Success(Unit)

        api.expenses().map { dtos ->
            changeAll { dtos.map { it.toDomain() } }
            loaded = true
        }
    }

    suspend fun clear() = refreshLock.withLock {
        change { Book() }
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
            dto.toDomain().also { created -> changeAll { it + created } }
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
        val before = book.value.all.firstOrNull { it.id == id }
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
            changeAll { list -> list.map { if (it.id == id) updated else it } }
        }
    }

    suspend fun delete(id: String): ApiResult<Unit> =
        api.deleteExpense(id).map {
            changeAll { list -> list.filterNot { it.id == id } }
        }

    /** Takes it off every screen while the user can still undo; [commitDelete] then tells the server. */
    fun hide(id: String) = change { it.copy(hidden = it.hidden + id) }

    fun unhide(id: String) = change { it.copy(hidden = it.hidden - id) }

    /** If it fails, the entry is back. On success it stays hidden, in case a list fetched earlier still has it. */
    suspend fun commitDelete(id: String): ApiResult<Unit> {
        val result = delete(id).goneIsFine()
        if (result is ApiResult.Failure) unhide(id)
        return result
    }

    private companion object {
        // Laravel ids are integers sent as strings, so "10" must sort above "9".
        val NewestFirst: Comparator<Transaction> =
            compareByDescending<Transaction> { it.occurredOn }
                .thenByDescending { it.id.toLongOrNull() }
                .thenByDescending { it.id }
    }
}

/** Deleting something that no longer exists did what was asked. */
internal fun ApiResult<Unit>.goneIsFine(): ApiResult<Unit> =
    if ((errorOrNull() as? ZennyError.Http)?.status == 404) ApiResult.Success(Unit) else this
