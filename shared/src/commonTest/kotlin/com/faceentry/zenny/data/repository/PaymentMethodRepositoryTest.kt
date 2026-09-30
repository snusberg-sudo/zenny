package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.ZennyError
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.bodyText
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.paymentMethodJson
import com.faceentry.zenny.testing.testApi
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PaymentMethodRepositoryTest {

    private val twoMethods = listJson(
        paymentMethodJson(1, "Cash", "cash", note = "Physical yen"),
        paymentMethodJson(2, "Credit card", "credit_card", note = "JCB 4412", isDefault = true)
    )

    private fun repository(
        recorded: RecordedRequests = RecordedRequests(),
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
    ) = PaymentMethodRepository(testApi(recorded = recorded, handler = handler))

    @Test
    fun `refresh loads the list from the list endpoint`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(recorded) { json(twoMethods) }

        assertIs<ApiResult.Success<Unit>>(repo.refresh())

        assertEquals("/api/payment-methods", recorded.last.url.encodedPath)
        assertEquals(listOf("Cash", "Credit card"), repo.paymentMethods.value.map { it.name })
        assertEquals(PaymentType.CreditCard, repo.paymentMethods.value[1].type)
        assertTrue(repo.paymentMethods.value[1].isDefault)
    }

    @Test
    fun `refresh is cached until forced`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(recorded) { json(twoMethods) }

        repo.refresh()
        repo.refresh()
        assertEquals(1, recorded.count)

        repo.refresh(force = true)
        assertEquals(2, recorded.count)
    }

    @Test
    fun `create appends the new method`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(recorded) { request ->
            if (request.method == HttpMethod.Post) {
                json("""{"data":${paymentMethodJson(3, "PayPay", "qr")}}""", HttpStatusCode.Created)
            } else json(twoMethods)
        }
        repo.refresh()

        val result = repo.create("PayPay", PaymentType.QrCode, null, makeDefault = false)

        assertIs<ApiResult.Success<*>>(result)
        assertEquals("""{"name":"PayPay","type":"qr"}""", recorded.last.bodyText())
        assertEquals(listOf("Cash", "Credit card", "PayPay"), repo.paymentMethods.value.map { it.name })
        assertEquals("2", repo.paymentMethods.value.single { it.isDefault }.id)
    }

    @Test
    fun `creating a new default takes the flag from the old one`() = runTest {
        val repo = repository { request ->
            if (request.method == HttpMethod.Post) {
                json("""{"data":${paymentMethodJson(3, "Suica", "ic_card", isDefault = true)}}""", HttpStatusCode.Created)
            } else json(twoMethods)
        }
        repo.refresh()

        repo.create("Suica", PaymentType.IcCard, null, makeDefault = true)

        assertEquals("3", repo.paymentMethods.value.single { it.isDefault }.id)
    }

    @Test
    fun `update sends only what changed`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(recorded) { request ->
            if (request.method == HttpMethod.Patch) {
                json("""{"data":${paymentMethodJson(1, "Wallet cash", "cash", note = "Physical yen")}}""")
            } else json(twoMethods)
        }
        repo.refresh()

        repo.update("1", "Wallet cash", PaymentType.Cash, "Physical yen", makeDefault = false)

        assertEquals("/api/payment-methods/1", recorded.last.url.encodedPath)
        assertEquals("""{"name":"Wallet cash"}""", recorded.last.bodyText())
        assertEquals("Wallet cash", repo.paymentMethods.value.first { it.id == "1" }.name)
    }

    @Test
    fun `making another method the default clears the old one`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(recorded) { request ->
            if (request.method == HttpMethod.Patch) {
                json("""{"data":${paymentMethodJson(1, "Cash", "cash", note = "Physical yen", isDefault = true)}}""")
            } else json(twoMethods)
        }
        repo.refresh()

        repo.update("1", "Cash", PaymentType.Cash, "Physical yen", makeDefault = true)

        assertEquals("""{"is_default":true}""", recorded.last.bodyText())
        assertEquals("1", repo.paymentMethods.value.single { it.isDefault }.id)
    }

    @Test
    fun `update with no changes makes no request`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(recorded) { json(twoMethods) }
        repo.refresh()

        val result = repo.update("2", "Credit card", PaymentType.CreditCard, "JCB 4412", makeDefault = false)

        assertIs<ApiResult.Success<Unit>>(result)
        assertEquals(1, recorded.count, "only the initial list call")
    }

    @Test
    fun `a failed create leaves the list untouched`() = runTest {
        val repo = repository { request ->
            if (request.method == HttpMethod.Post) json("{}", HttpStatusCode.UnprocessableEntity) else json(twoMethods)
        }
        repo.refresh()

        val result = repo.create("Cash", PaymentType.Cash, null, makeDefault = false)

        assertEquals(422, ((result as ApiResult.Failure).error as ZennyError.Http).status)
        assertEquals(2, repo.paymentMethods.value.size)
    }

    @Test
    fun `clear empties the cache and forces a reload`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(recorded) { json(twoMethods) }
        repo.refresh()

        repo.clear()
        assertTrue(repo.paymentMethods.value.isEmpty())

        repo.refresh()
        assertEquals(2, recorded.count)
    }
}
