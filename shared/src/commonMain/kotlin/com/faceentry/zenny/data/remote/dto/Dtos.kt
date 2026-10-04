package com.faceentry.zenny.data.remote.dto

import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// -- Auth ----------------------------------------------------------------------------------------

@Serializable
data class SignInRequestDto(
    val email: String,
    val password: String
)

@Serializable
data class UserDto(
    val id: String,
    val name: String,
    val email: String,
    @SerialName("base_currency") val baseCurrency: String
)

@Serializable
data class SignInResponseDto(
    val user: UserDto,
    val token: String
)

// - Categories -----------------------------------------------------------------------------------

@Serializable
data class CategoryDto(
    val id: String,
    /** `"expense"` or `"income"`; absent from a backend that only knows expenses. */
    val type: String? = null,
    val name: String,
    val color: String,
    val icon: String? = null,
    @SerialName("is_default") val isDefault: Boolean = false,
    @SerialName("sort_order") val sortOrder: Int = 0
)

/** The backend wraps every payload as `{ "data": ... }`. */
@Serializable
data class DataEnvelope<T>(
    val data: T
)

@Serializable
data class CreateCategoryDto(
    val type: String,
    val name: String,
    val color: String? = null,
    val icon: String? = null,
    @SerialName("sort_order") val sortOrder: Int? = null
)

@Serializable
data class UpdateCategoryDto(
    val name: String? = null,
    val color: String? = null,
    val icon: String? = null
)

// - Payment methods ------------------------------------------------------------------------------

/**
 * The `payment_methods` table has `name`, `type` and `is_active`; `note` and `is_default` are
 * assumed additions (the prototype shows both) and default to empty when the backend omits them.
 */
@Serializable
data class PaymentMethodDto(
    val id: String,
    val name: String,
    val type: String,
    val note: String? = null,
    @SerialName("is_default") val isDefault: Boolean = false,
    @SerialName("is_active") val isActive: Boolean = true
)

@Serializable
data class CreatePaymentMethodDto(
    val name: String,
    val type: String,
    val note: String? = null,
    @SerialName("is_default") val isDefault: Boolean? = null
)

/** Only changed fields are sent. An empty [note] clears it; `null` leaves it alone. */
@Serializable
data class UpdatePaymentMethodDto(
    val name: String? = null,
    val type: String? = null,
    val note: String? = null,
    @SerialName("is_default") val isDefault: Boolean? = null
)

// - Expenses -------------------------------------------------------------------------------------

/**
 * `amount` is a `decimal(12,2)` column, which Laravel may send as `"1320.00"` or `1320`; the lenient
 * JSON config reads either into this string, and the mapper turns it into whole yen.
 */
@Serializable
data class ExpenseDto(
    val id: String,
    /** `"expense"` or `"income"`; absent from a backend that only knows expenses. */
    val type: String? = null,
    val amount: String,
    @SerialName("category_id") val categoryId: String,
    @SerialName("payment_method_id") val paymentMethodId: String,
    @Serializable(with = LenientLocalDateSerializer::class)
    @SerialName("spent_on") val spentOn: LocalDate,
    @SerialName("merchant_name") val merchantName: String? = null,
    val memo: String? = null,
    /** Assumed nested in the expense (`transaction_items` rows); absent means none. */
    val items: List<ExpenseItemDto>? = null,
    @SerialName("recurring_transaction_id") val recurringTransactionId: String? = null
)

/** Prices may come back as `decimal` strings like the amount; quantity is a `decimal` too. */
@Serializable
data class ExpenseItemDto(
    val name: String,
    @SerialName("unit_price") val unitPrice: String,
    val quantity: String = "1",
    @SerialName("tax_rate") val taxRate: Int? = null,
    @SerialName("sort_order") val sortOrder: Int = 0
)

/** Sent whole: the server replaces an expense's items with this list. */
@Serializable
data class SendExpenseItemDto(
    val name: String,
    /** Whole yen. */
    @SerialName("unit_price") val unitPrice: Long,
    val quantity: Double,
    /** `unit_price * quantity`, rounded; the ERD stores it. */
    @SerialName("line_total") val lineTotal: Long,
    @SerialName("tax_rate") val taxRate: Int? = null,
    @SerialName("sort_order") val sortOrder: Int
)

@Serializable
data class CreateExpenseDto(
    val type: String,
    /** Whole yen; JPY has no minor unit. */
    val amount: Long,
    @SerialName("category_id") val categoryId: String,
    @SerialName("payment_method_id") val paymentMethodId: String,
    @Serializable(with = LenientLocalDateSerializer::class)
    @SerialName("spent_on") val spentOn: LocalDate,
    @SerialName("merchant_name") val merchantName: String? = null,
    val memo: String? = null,
    /** Left out when there are none. */
    val items: List<SendExpenseItemDto>? = null,
    /** Set when it was logged from a recurring transaction. */
    @SerialName("recurring_transaction_id") val recurringTransactionId: String? = null
    // No currency: the column defaults to JPY, the only currency the app supports.
)

/**
 * Only changed fields are sent. An empty [merchantName] or [memo] clears it; `null` leaves it alone.
 * No `type`: it is fixed once saved.
 */
@Serializable
data class UpdateExpenseDto(
    val amount: Long? = null,
    @SerialName("category_id") val categoryId: String? = null,
    @SerialName("payment_method_id") val paymentMethodId: String? = null,
    /** Sent only, so the default ISO serializer will do. */
    @SerialName("spent_on") val spentOn: LocalDate? = null,
    @SerialName("merchant_name") val merchantName: String? = null,
    val memo: String? = null,
    /** The whole list when it changed (`[]` removes them all); `null` leaves them alone. */
    val items: List<SendExpenseItemDto>? = null
)

// - Recurring transactions -----------------------------------------------------------------------

/** The ERD's `recurring_transactions` row. `amount` may be a decimal string, like [ExpenseDto.amount]. */
@Serializable
data class RecurringTransactionDto(
    val id: String,
    /** `"expense"` or `"income"`; absent means expense. */
    val type: String? = null,
    val name: String,
    val amount: String,
    @SerialName("category_id") val categoryId: String,
    @SerialName("payment_method_id") val paymentMethodId: String? = null,
    val frequency: String? = null,
    @SerialName("interval_count") val intervalCount: Int = 1,
    @Serializable(with = LenientLocalDateSerializer::class)
    @SerialName("start_date") val startDate: LocalDate,
    @Serializable(with = LenientLocalDateSerializer::class)
    @SerialName("end_date") val endDate: LocalDate? = null,
    @Serializable(with = LenientLocalDateSerializer::class)
    @SerialName("next_due_on") val nextDueOn: LocalDate,
    @SerialName("remind_days_before") val remindDaysBefore: Int? = null,
    @SerialName("is_active") val isActive: Boolean = true
)

@Serializable
data class CreateRecurringDto(
    val type: String,
    val name: String,
    /** Whole yen. */
    val amount: Long,
    @SerialName("category_id") val categoryId: String,
    @SerialName("payment_method_id") val paymentMethodId: String? = null,
    val frequency: String,
    @SerialName("interval_count") val intervalCount: Int,
    @SerialName("start_date") val startDate: LocalDate,
    @SerialName("end_date") val endDate: LocalDate? = null,
    @SerialName("next_due_on") val nextDueOn: LocalDate,
    @SerialName("remind_days_before") val remindDaysBefore: Int? = null,
    @SerialName("is_active") val isActive: Boolean = true
)

/**
 * Only changed fields are sent; `null` leaves a field alone. Turning the reminder off is sent as
 * `remind_days_before: 0` because a `null` would be dropped from the JSON. No `type`: it is fixed once saved.
 */
@Serializable
data class UpdateRecurringDto(
    val name: String? = null,
    val amount: Long? = null,
    @SerialName("category_id") val categoryId: String? = null,
    @SerialName("payment_method_id") val paymentMethodId: String? = null,
    val frequency: String? = null,
    @SerialName("interval_count") val intervalCount: Int? = null,
    @SerialName("start_date") val startDate: LocalDate? = null,
    @SerialName("next_due_on") val nextDueOn: LocalDate? = null,
    @SerialName("remind_days_before") val remindDaysBefore: Int? = null,
    @SerialName("is_active") val isActive: Boolean? = null
)
