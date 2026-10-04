package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.RecurringTransaction
import com.faceentry.zenny.data.mapper.toCreateDto
import com.faceentry.zenny.data.mapper.toDomain
import com.faceentry.zenny.data.mapper.toUpdateDto
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.ZennyApi
import com.faceentry.zenny.data.remote.ZennyError
import com.faceentry.zenny.data.remote.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate

/**
 * Bills, subscriptions and salary. Nothing here creates a transaction by itself: what falls due is shown,
 * and [logDue] records one occurrence when the user asks. A server-side scheduler can take that over later;
 * then nothing is ever overdue and the app has nothing to log.
 */
class RecurringRepository(
    private val api: ZennyApi,
    private val transactionRepository: TransactionRepository,
    private val paymentMethodRepository: PaymentMethodRepository
) {
    private val cache = MutableStateFlow<List<RecurringTransaction>>(emptyList())

    /** Soonest first; cancelled ones after the active. */
    val recurring: StateFlow<List<RecurringTransaction>> = cache.asStateFlow()

    private val refreshLock = Mutex()
    private var loaded = false

    /** One log at a time, so a double tap can't record the same occurrence twice. */
    private val logLock = Mutex()

    suspend fun refresh(force: Boolean = false): ApiResult<Unit> = refreshLock.withLock {
        if (loaded && !force) return@withLock ApiResult.Success(Unit)

        api.recurringTransactions().map { dtos ->
            cache.value = dtos.map { it.toDomain() }.sortedWith(Order)
            loaded = true
        }
    }

    suspend fun clear() = refreshLock.withLock {
        cache.value = emptyList()
        loaded = false
    }

    /** [rule]'s id is ignored; the server assigns one. */
    suspend fun create(rule: RecurringTransaction): ApiResult<RecurringTransaction> =
        api.createRecurring(rule.toCreateDto()).map { dto ->
            dto.toDomain().also { created -> cache.update { (it + created).sortedWith(Order) } }
        }

    /** Sends only what changed; nothing at all if nothing did. The type can't change. */
    suspend fun update(after: RecurringTransaction): ApiResult<Unit> {
        val before = cache.value.firstOrNull { it.id == after.id }
            ?: return ApiResult.Success(Unit)
        val changed = after.copy(type = before.type)
        if (changed == before) return ApiResult.Success(Unit)

        return api.updateRecurring(after.id, changed.toUpdateDto(before)).map { dto -> replace(dto.toDomain()) }
    }

    suspend fun setActive(id: String, active: Boolean): ApiResult<Unit> {
        val before = cache.value.firstOrNull { it.id == id } ?: return ApiResult.Success(Unit)
        return update(before.copy(isActive = active))
    }

    suspend fun delete(id: String): ApiResult<Unit> =
        api.deleteRecurring(id).map {
            cache.update { list -> list.filterNot { it.id == id } }
        }

    /**
     * Records the occurrence due [on] as a transaction, then moves `next_due_on` past it.
     *
     * The two calls aren't atomic. If the transaction was saved but the PATCH failed, the occurrence is
     * still due; logging it again finds that transaction and only retries the PATCH.
     */
    suspend fun logDue(id: String, on: LocalDate): ApiResult<Unit> = logLock.withLock {
        val rule = cache.value.firstOrNull { it.id == id } ?: return@withLock ApiResult.Success(Unit)
        if (rule.nextDueOn != on) return@withLock ApiResult.Success(Unit)

        // The duplicate check needs the list.
        val loadError = transactionRepository.refresh()
        if (loadError is ApiResult.Failure) return@withLock loadError

        val alreadyLogged = transactionRepository.transactions.value.any { it.recurringId == id && it.occurredOn == on }
        if (!alreadyLogged) {
            val paymentMethodId = rule.paymentMethodId ?: defaultPaymentMethodId()
                ?: return@withLock ApiResult.Failure(ZennyError.Unexpected(IllegalStateException("No payment method")))
            val created = transactionRepository.create(
                type = rule.type,
                amountYen = rule.amountYen,
                categoryId = rule.categoryId,
                paymentMethodId = paymentMethodId,
                occurredOn = on,
                counterparty = rule.name,
                memo = null,
                recurringId = id
            )
            if (created is ApiResult.Failure) return@withLock created
        }

        val next = rule.occurrenceAfter(on)
        val advanced = if (next == null) rule.copy(isActive = false) else rule.copy(nextDueOn = next)
        api.updateRecurring(id, advanced.toUpdateDto(rule)).map { dto -> replace(dto.toDomain()) }
    }

    private suspend fun defaultPaymentMethodId(): String? {
        paymentMethodRepository.refresh()
        val methods = paymentMethodRepository.paymentMethods.value
        return (methods.firstOrNull { it.isDefault } ?: methods.firstOrNull())?.id
    }

    private fun replace(updated: RecurringTransaction) =
        cache.update { list -> list.map { if (it.id == updated.id) updated else it }.sortedWith(Order) }

    private companion object {
        val Order: Comparator<RecurringTransaction> =
            compareByDescending<RecurringTransaction> { it.isActive }
                .thenBy { it.nextDueOn }
                .thenBy { it.name }
    }
}
