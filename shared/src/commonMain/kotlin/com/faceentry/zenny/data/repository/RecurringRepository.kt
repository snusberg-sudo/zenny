package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.RecurringTransaction
import com.faceentry.zenny.data.local.InMemoryPreferencesStore
import com.faceentry.zenny.data.local.PreferencesStore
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

/** An occurrence that was recorded, with the rule as it was [before], so it can be undone. */
data class LoggedDue(val transactionId: String, val before: RecurringTransaction)

/**
 * Bills, subscriptions and salary. Nothing here creates a transaction by itself: what falls due is shown,
 * and [logDue] records one occurrence when the user asks. A server-side scheduler can take that over later;
 * then nothing is ever overdue and the app has nothing to log.
 */
class RecurringRepository(
    private val api: ZennyApi,
    private val transactionRepository: TransactionRepository,
    private val paymentMethodRepository: PaymentMethodRepository,
    private val preferences: PreferencesStore = InMemoryPreferencesStore()
) {
    /** [hidden] ones are deleted as far as the user is concerned, whether or not the server has been told. */
    private data class Book(val all: List<RecurringTransaction> = emptyList(), val hidden: Set<String> = emptySet())

    private val book = MutableStateFlow(Book())
    private val visible = MutableStateFlow<List<RecurringTransaction>>(emptyList())

    /** Soonest first; cancelled ones after the active. Hidden ones are left out. */
    val recurring: StateFlow<List<RecurringTransaction>> = visible.asStateFlow()

    private fun change(edit: (Book) -> Book) {
        book.update(edit)
        // Reads the book again, so whichever change comes last shows the latest.
        visible.update { book.value.let { (all, hidden) -> all.filter { it.id !in hidden } } }
    }

    private fun changeAll(edit: (List<RecurringTransaction>) -> List<RecurringTransaction>) =
        change { it.copy(all = edit(it.all).sortedWith(Order)) }

    private val refreshLock = Mutex()
    private var loaded = false

    /** One log at a time, so a double tap can't record the same occurrence twice. */
    private val logLock = Mutex()

    suspend fun refresh(force: Boolean = false): ApiResult<Unit> = refreshLock.withLock {
        if (loaded && !force) return@withLock ApiResult.Success(Unit)

        api.recurringTransactions().map { dtos ->
            changeAll { dtos.map { it.toDomain() } }
            loaded = true
        }
    }

    suspend fun clear() = refreshLock.withLock {
        change { Book() }
        loaded = false
    }

    /** [rule]'s id is ignored; the server assigns one. */
    suspend fun create(rule: RecurringTransaction): ApiResult<RecurringTransaction> =
        api.createRecurring(rule.toCreateDto()).map { dto ->
            dto.toDomain().also { created -> changeAll { it + created } }
        }

    /** Sends only what changed; nothing at all if nothing did. The type can't change. */
    suspend fun update(after: RecurringTransaction): ApiResult<Unit> {
        val before = visible.value.firstOrNull { it.id == after.id }
            ?: return ApiResult.Success(Unit)
        val changed = after.copy(type = before.type)
        if (changed == before) return ApiResult.Success(Unit)

        return api.updateRecurring(after.id, changed.toUpdateDto(before)).map { dto -> replace(dto.toDomain()) }
    }

    suspend fun setActive(id: String, active: Boolean): ApiResult<Unit> {
        val before = visible.value.firstOrNull { it.id == id } ?: return ApiResult.Success(Unit)
        return update(before.copy(isActive = active))
    }

    suspend fun delete(id: String): ApiResult<Unit> =
        api.deleteRecurring(id).map {
            changeAll { list -> list.filterNot { it.id == id } }
        }

    /** Takes it off every screen while the user can still undo; [commitDelete] then tells the server. */
    fun hide(id: String) = change { it.copy(hidden = it.hidden + id) }

    fun unhide(id: String) = change { it.copy(hidden = it.hidden - id) }

    /** If it fails, it is back. Entries already logged from it stay. */
    suspend fun commitDelete(id: String): ApiResult<Unit> {
        val result = delete(id).goneIsFine()
        if (result is ApiResult.Failure) unhide(id)
        return result
    }

    /**
     * Records the occurrence due [on] as a transaction, then moves `next_due_on` past it. Paid before it is due,
     * it is recorded [today]; otherwise on the due date. `null` when there was nothing to do.
     *
     * The two calls aren't atomic. If the transaction was saved but the PATCH failed, the occurrence is
     * still due; logging it again finds that transaction and only retries the PATCH. An early payment isn't
     * dated on its due date, so the phone remembers it in [unfinished] until the PATCH is through.
     */
    suspend fun logDue(id: String, on: LocalDate, today: LocalDate): ApiResult<LoggedDue?> = logLock.withLock {
        val rule = visible.value.firstOrNull { it.id == id } ?: return@withLock ApiResult.Success(null)
        if (rule.nextDueOn != on) return@withLock ApiResult.Success(null)

        // The duplicate check needs the list.
        val loadError = transactionRepository.refresh()
        if (loadError is ApiResult.Failure) return@withLock loadError

        val remembered = unfinished(id, on)
        val logged = transactionRepository.transactions.value
            .firstOrNull { it.id == remembered || it.recurringId == id && it.occurredOn == on }
        val transactionId = if (logged != null) logged.id else {
            val paymentMethodId = rule.paymentMethodId ?: defaultPaymentMethodId()
                ?: return@withLock ApiResult.Failure(ZennyError.Unexpected(IllegalStateException("No payment method")))
            val created = transactionRepository.create(
                type = rule.type,
                amountYen = rule.amountYen,
                categoryId = rule.categoryId,
                paymentMethodId = paymentMethodId,
                occurredOn = minOf(on, today),
                counterparty = rule.name,
                memo = null,
                recurringId = id
            )
            when (created) {
                is ApiResult.Failure -> return@withLock created
                is ApiResult.Success -> created.value.id
            }
        }
        remember(id, on, transactionId)

        val next = rule.occurrenceAfter(on)
        val advanced = if (next == null) rule.copy(isActive = false) else rule.copy(nextDueOn = next)
        api.updateRecurring(id, advanced.toUpdateDto(rule)).map { dto ->
            replace(dto.toDomain())
            forget(id)
            LoggedDue(transactionId, before = rule)
        }
    }

    /** Puts the due date back, then deletes the entry. Failing in between leaves it due, and logging it again finds the entry. */
    suspend fun undoLog(logged: LoggedDue): ApiResult<Unit> = logLock.withLock {
        val (transactionId, before) = logged
        remember(before.id, before.nextDueOn, transactionId)
        val now = visible.value.firstOrNull { it.id == before.id }
        if (now != null) {
            val restored = now.copy(nextDueOn = before.nextDueOn, isActive = before.isActive)
            val patched = if (restored == now) null else api.updateRecurring(before.id, restored.toUpdateDto(now))
            when (patched) {
                is ApiResult.Failure -> return@withLock patched.also { forget(before.id) }
                is ApiResult.Success -> replace(patched.value.toDomain())
                null -> Unit
            }
        }
        transactionRepository.hide(transactionId)
        transactionRepository.commitDelete(transactionId).map { forget(before.id) }
    }

    /** One line per bill: `ruleId|dueDate|transactionId`. */
    private fun records(): List<String> = preferences.getString(KEY_UNFINISHED).orEmpty().lines().filter { it.isNotEmpty() }

    private fun unfinished(ruleId: String, on: LocalDate): String? =
        records().firstOrNull { it.startsWith("$ruleId|$on|") }?.substringAfterLast('|')

    private fun remember(ruleId: String, on: LocalDate, transactionId: String) =
        preferences.putString(KEY_UNFINISHED, (others(ruleId) + "$ruleId|$on|$transactionId").joinToString("\n"))

    private fun forget(ruleId: String) = preferences.putString(KEY_UNFINISHED, others(ruleId).joinToString("\n"))

    private fun others(ruleId: String) = records().filterNot { it.startsWith("$ruleId|") }

    private suspend fun defaultPaymentMethodId(): String? {
        paymentMethodRepository.refresh()
        val methods = paymentMethodRepository.paymentMethods.value
        return (methods.firstOrNull { it.isDefault } ?: methods.firstOrNull())?.id
    }

    private fun replace(updated: RecurringTransaction) =
        changeAll { list -> list.map { if (it.id == updated.id) updated else it } }

    private companion object {
        const val KEY_UNFINISHED = "recurring_unfinished"

        val Order: Comparator<RecurringTransaction> =
            compareByDescending<RecurringTransaction> { it.isActive }
                .thenBy { it.nextDueOn }
                .thenBy { it.name }
    }
}
