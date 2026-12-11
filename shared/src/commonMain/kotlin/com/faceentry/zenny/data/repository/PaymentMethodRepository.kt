package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.data.mapper.toDomain
import com.faceentry.zenny.data.mapper.toUpdateDto
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.ZennyApi
import com.faceentry.zenny.data.remote.dto.CreatePaymentMethodDto
import com.faceentry.zenny.data.remote.map
import kotlinx.coroutines.flow.StateFlow

class PaymentMethodRepository(private val api: ZennyApi) {
    private val list = ServerList(PaymentMethod::id) { api.paymentMethods().map { it.toDomain() } }
    val paymentMethods: StateFlow<List<PaymentMethod>> = list.items

    suspend fun refresh(force: Boolean = false): ApiResult<Unit> = list.refresh(force)

    fun clear() = list.clear()

    suspend fun create(name: String, type: PaymentType, note: String?, makeDefault: Boolean): ApiResult<PaymentMethod> =
        api.createPaymentMethod(
            CreatePaymentMethodDto(
                name = name,
                type = type.wire,
                note = note,
                isDefault = true.takeIf { makeDefault }
            )
        ).map { dto ->
            dto.toDomain().also { created ->
                list.add(created)
                list.write { it.withSingleDefault(created) }
            }
        }

    suspend fun update(id: String, name: String, type: PaymentType, note: String?, makeDefault: Boolean): ApiResult<Unit> {
        val before = list.all.firstOrNull { it.id == id }
            ?: return ApiResult.Success(Unit)
        val after = before.copy(name = name, type = type, note = note, isDefault = before.isDefault || makeDefault)
        if (after == before) return ApiResult.Success(Unit)

        return api.updatePaymentMethod(id, after.toUpdateDto(before)).map { dto ->
            val updated = dto.toDomain()
            list.write { all -> all.map { if (it.id == id) updated else it }.withSingleDefault(updated) }
        }
    }

    /** The server moves the default on its side; mirror that here rather than reloading the list. */
    private fun List<PaymentMethod>.withSingleDefault(changed: PaymentMethod): List<PaymentMethod> =
        if (!changed.isDefault) this
        else map { if (it.id != changed.id && it.isDefault) it.copy(isDefault = false) else it }
}
