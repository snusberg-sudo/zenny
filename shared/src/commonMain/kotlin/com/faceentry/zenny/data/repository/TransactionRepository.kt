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
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

class TransactionRepository(private val api: ZennyApi) {
    private val list = ServerList(Transaction::id, NewestFirst) { api.expenses().map { dtos -> dtos.map { it.toDomain() } } }

    /** Newest first: by date, then by id, so the one just added tops its day. Hidden entries are left out. */
    val transactions: StateFlow<List<Transaction>> = list.items

    /** Entries that were sent but never answered, with the ids there were before. The server may have saved them. */
    private val unanswered = MutableStateFlow<Map<CreateExpenseDto, Set<String>>>(emptyMap())

    suspend fun refresh(force: Boolean = false): ApiResult<Unit> {
        val settled = unanswered.value.keys
        return list.refresh(force).also { result ->
            // The new list shows whether they were saved, so the same entry again is meant as another one.
            if (force && result is ApiResult.Success) unanswered.update { it - settled }
        }
    }

    fun clear() {
        unanswered.value = emptyMap()
        list.clear()
    }

    /** After a try that got no answer, the same entry again looks for that one first. */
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
    ): ApiResult<Transaction> {
        val entry = CreateExpenseDto(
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
        unanswered.value[entry]?.let { knownBefore ->
            val checked = refresh(force = true)
            if (checked is ApiResult.Failure) return checked
            transactions.value.firstOrNull { it.id !in knownBefore && it.isSavedFrom(entry) }?.let { return ApiResult.Success(it) }
        }

        val known = list.all.mapTo(mutableSetOf()) { it.id }
        val result = api.createExpense(entry).map { dto -> dto.toDomain().also(list::add) }
        if (result is ApiResult.Failure && result.error.mayHaveArrived) unanswered.update { it + (entry to known) }
        return result
    }

    /** Items are left out: the server may write their numbers differently. */
    private fun Transaction.isSavedFrom(entry: CreateExpenseDto) =
        type.wire == entry.type && amountYen == entry.amount && categoryId == entry.categoryId &&
            paymentMethodId == entry.paymentMethodId && occurredOn == entry.spentOn && recurringId == entry.recurringTransactionId &&
            counterparty.orEmpty() == entry.merchantName.orEmpty() && memo.orEmpty() == entry.memo.orEmpty()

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
        val before = list.all.firstOrNull { it.id == id }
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

        return api.updateExpense(id, after.toUpdateDto(before)).map { dto -> list.replace(dto.toDomain()) }
    }

    suspend fun delete(id: String): ApiResult<Unit> =
        api.deleteExpense(id).map { list.remove(id) }

    /** Takes it off every screen while the user can still undo; [commitDelete] then tells the server. */
    fun hide(id: String) = list.hide(id)

    fun unhide(id: String) = list.unhide(id)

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

/** No answer, or none that says it was refused: the server may have done what was asked. */
internal val ZennyError.mayHaveArrived: Boolean
    get() = when (this) {
        is ZennyError.Http -> status >= 500
        ZennyError.Unauthorized -> false
        else -> true
    }

/** Deleting something that no longer exists did what was asked. */
internal fun ApiResult<Unit>.goneIsFine(): ApiResult<Unit> =
    if ((errorOrNull() as? ZennyError.Http)?.status == 404) ApiResult.Success(Unit) else this
