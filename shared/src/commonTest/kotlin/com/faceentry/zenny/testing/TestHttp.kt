package com.faceentry.zenny.testing

import com.faceentry.zenny.data.remote.InMemoryTokenStore
import com.faceentry.zenny.data.remote.TokenStore
import com.faceentry.zenny.data.remote.ZennyApi
import com.faceentry.zenny.data.remote.ZennyHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.client.request.HttpResponseData
import io.ktor.http.content.TextContent

/** Records every request that reached the (mock) network, in order. */
class RecordedRequests {
    val all = mutableListOf<HttpRequestData>()
    val count get() = all.size
    val last get() = all.last()
}

/** The production client (plugins, retry rules, 401 hook) wired to a mock engine. */
fun testHttpClient(
    tokenStore: TokenStore = InMemoryTokenStore(),
    onUnauthorized: suspend () -> Unit = {},
    recorded: RecordedRequests = RecordedRequests(),
    handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
): HttpClient = ZennyHttpClient.create(
    baseUrl = "http://test.local/",
    tokenStore = tokenStore,
    onUnauthorized = onUnauthorized,
    enableLogging = false,
    engine = MockEngine { request ->
        recorded.all += request
        handler(request)
    }
)

fun testApi(
    tokenStore: TokenStore = InMemoryTokenStore(),
    recorded: RecordedRequests = RecordedRequests(),
    handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
): ZennyApi = ZennyApi(testHttpClient(tokenStore = tokenStore, recorded = recorded, handler = handler))

fun MockRequestHandleScope.json(
    body: String,
    status: HttpStatusCode = HttpStatusCode.OK
): HttpResponseData = respond(
    content = body,
    status = status,
    headers = headersOf(HttpHeaders.ContentType, "application/json")
)

/** A category as the Laravel backend returns it: integer id, no `is_default`; no `type` unless given. */
fun categoryJson(
    id: Int,
    name: String,
    color: String = "#E4572E",
    icon: String = "restaurant",
    sortOrder: Int = id,
    type: String? = null
) = """{"id":$id,""" + (if (type != null) """"type":"$type",""" else "") +
    """"name":"$name","color":"$color","icon":"$icon","sort_order":$sortOrder}"""

fun listJson(vararg categories: String) = """{"data":[${categories.joinToString(",")}]}"""

/** The JSON body a request was sent with (ContentNegotiation produces TextContent). */
fun HttpRequestData.bodyText(): String = (body as TextContent).text

/** A payment method with the table's columns (`name`, `type`, `is_active`) plus the assumed `note`/`is_default`. */
fun paymentMethodJson(
    id: Int,
    name: String,
    type: String = "cash",
    note: String? = null,
    isDefault: Boolean = false,
    isActive: Boolean = true
) = """{"id":$id,"name":"$name","type":"$type",""" +
    (if (note != null) """"note":"$note",""" else "") +
    """"is_default":$isDefault,"is_active":$isActive}"""

/**
 * A transaction as Laravel would send it from `api/expenses`: integer ids, `decimal(12,2)` amount as a
 * string, and no `type` unless given (a backend that only knows expenses).
 */
fun expenseJson(
    id: Int,
    amount: String = "\"1320.00\"",
    categoryId: Int = 1,
    paymentMethodId: Int = 1,
    occurredOn: String = "2026-09-30",
    counterparty: String? = null,
    memo: String? = null,
    type: String? = null,
    /** Raw JSON for the nested `items` array, e.g. `[{"name":"Milk","unit_price":"218.00","quantity":"2.000"}]`. */
    items: String? = null
) = """{"id":$id,""" + (if (type != null) """"type":"$type",""" else "") + """"amount":$amount,"category_id":$categoryId,"payment_method_id":$paymentMethodId,""" +
    """"spent_on":"$occurredOn"""" +
    (if (counterparty != null) ""","merchant_name":"$counterparty"""" else "") +
    (if (memo != null) ""","memo":"$memo"""" else "") +
    (if (items != null) ""","items":$items""" else "") + "}"

/** A recurring transaction with the ERD's `recurring_transactions` columns; integer ids, decimal amount. */
fun recurringJson(
    id: Int,
    name: String = "Netflix",
    amount: String = "\"1590.00\"",
    categoryId: Int = 1,
    paymentMethodId: Int? = 1,
    frequency: String = "monthly",
    startDate: String = "2026-01-02",
    nextDueOn: String = "2026-10-02",
    endDate: String? = null,
    isActive: Boolean = true,
    type: String? = null
) = """{"id":$id,""" + (if (type != null) """"type":"$type",""" else "") +
    """"name":"$name","amount":$amount,"category_id":$categoryId,""" +
    (if (paymentMethodId != null) """"payment_method_id":$paymentMethodId,""" else "") +
    """"frequency":"$frequency","interval_count":1,"start_date":"$startDate",""" +
    (if (endDate != null) """"end_date":"$endDate",""" else "") +
    """"next_due_on":"$nextDueOn","remind_days_before":null,"is_active":$isActive}"""
