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
import kotlinx.coroutines.flow.StateFlow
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
    private val list = ServerList(RecurringTransaction::id, Order) { api.recurringTransactions().map { dtos -> dtos.map { it.toDomain() } } }

    /** Soonest first; cancelled ones after the active. Hidden ones are left out. */
    val recurring: StateFlow<List<RecurringTransaction>> = list.items

    /**
     * One change to a bill at a time, so a double tap can't record the same occurrence twice, and one marked as
     * paid right after its amount was changed is recorded with the new amount.
     */
    private val changing = Mutex()

    suspend fun refresh(force: Boolean = false): ApiResult<Unit> = list.refresh(force)

    fun clear() = list.clear()

    /** [rule]'s id is ignored; the server assigns one. */
    suspend fun create(rule: RecurringTransaction): ApiResult<RecurringTransaction> =
        api.createRecurring(rule.toCreateDto()).map { dto -> dto.toDomain().also(list::add) }

    /**
     * [edit] gets the rule as it is once earlier changes are through. Sends only what it changed; nothing at all
     * if that is nothing. The type can't change.
     */
    suspend fun update(id: String, edit: (RecurringTransaction) -> RecurringTransaction): ApiResult<Unit> = changing.withLock {
        val before = recurring.value.firstOrNull { it.id == id } ?: return@withLock ApiResult.Success(Unit)
        val after = edit(before).copy(type = before.type)
        if (after == before) return@withLock ApiResult.Success(Unit)

        api.updateRecurring(id, after.toUpdateDto(before)).map { dto -> list.replace(dto.toDomain()) }
    }

    suspend fun delete(id: String): ApiResult<Unit> =
        api.deleteRecurring(id).map { list.remove(id) }

    /** Takes it off every screen while the user can still undo; [commitDelete] then tells the server. */
    fun hide(id: String) = list.hide(id)

    fun unhide(id: String) = list.unhide(id)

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
     * dated on its due date, so the phone remembers it in [unfinished] until the PATCH is through. Before the
     * answer there is no id to remember, only the date it was sent with; then the list is fetched again to look.
     */
    suspend fun logDue(id: String, on: LocalDate, today: LocalDate): ApiResult<LoggedDue?> = changing.withLock {
        val rule = recurring.value.firstOrNull { it.id == id } ?: return@withLock ApiResult.Success(null)
        if (rule.nextDueOn != on) return@withLock ApiResult.Success(null)

        val remembered = unfinished(id, on)
        val sentOn = remembered?.takeIf { it.startsWith(SENT) }?.let { LocalDate.parse(it.removePrefix(SENT)) }
        // The duplicate check needs the list.
        val loadError = transactionRepository.refresh(force = sentOn != null)
        if (loadError is ApiResult.Failure) return@withLock loadError

        val logged = transactionRepository.transactions.value
            .firstOrNull { it.id == remembered || it.recurringId == id && (it.occurredOn == on || it.occurredOn == sentOn) }
        val transactionId = if (logged != null) logged.id else {
            val paymentMethodId = rule.paymentMethodId ?: defaultPaymentMethodId()
                ?: return@withLock ApiResult.Failure(ZennyError.Unexpected(IllegalStateException("No payment method")))
            val date = minOf(on, today)
            remember(id, on, SENT + date)
            val created = transactionRepository.create(
                type = rule.type,
                amountYen = rule.amountYen,
                categoryId = rule.categoryId,
                paymentMethodId = paymentMethodId,
                occurredOn = date,
                counterparty = rule.name,
                memo = null,
                recurringId = id
            )
            when (created) {
                is ApiResult.Failure -> return@withLock created.also { if (!it.error.mayHaveArrived) forget(id) }
                is ApiResult.Success -> created.value.id
            }
        }
        remember(id, on, transactionId)

        val next = rule.occurrenceAfter(on)
        val advanced = if (next == null) rule.copy(isActive = false) else rule.copy(nextDueOn = next)
        api.updateRecurring(id, advanced.toUpdateDto(rule)).map { dto ->
            list.replace(dto.toDomain())
            forget(id)
            LoggedDue(transactionId, before = rule)
        }
    }

    /** Puts the due date back, then deletes the entry. Failing in between leaves it due, and logging it again finds the entry. */
    suspend fun undoLog(logged: LoggedDue): ApiResult<Unit> = changing.withLock {
        val (transactionId, before) = logged
        remember(before.id, before.nextDueOn, transactionId)
        val now = recurring.value.firstOrNull { it.id == before.id }
        if (now != null) {
            val restored = now.copy(nextDueOn = before.nextDueOn, isActive = before.isActive)
            val patched = if (restored == now) null else api.updateRecurring(before.id, restored.toUpdateDto(now))
            when (patched) {
                is ApiResult.Failure -> return@withLock patched.also { forget(before.id) }
                is ApiResult.Success -> list.replace(patched.value.toDomain())
                null -> Unit
            }
        }
        transactionRepository.hide(transactionId)
        transactionRepository.commitDelete(transactionId).map { forget(before.id) }
    }

    /** One line per bill: `ruleId|dueDate|transactionId`, or `ruleId|dueDate|sent:date` before there is an id. */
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

    private companion object {
        const val KEY_UNFINISHED = "recurring_unfinished"
        const val SENT = "sent:"

        val Order: Comparator<RecurringTransaction> =
            compareByDescending<RecurringTransaction> { it.isActive }
                .thenBy { it.nextDueOn }
                .thenBy { it.name }
    }
}
