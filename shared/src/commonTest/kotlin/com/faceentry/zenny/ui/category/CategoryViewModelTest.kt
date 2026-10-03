package com.faceentry.zenny.ui.category

import com.faceentry.zenny.testing.bodyText
import com.faceentry.zenny.data.domain.TransactionType
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.category_err_name
import zenny.shared.generated.resources.err_generic
import zenny.shared.generated.resources.err_server
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CategoryViewModelTest : MainDispatcherTest() {
    private val list = listJson(
        categoryJson(1, "Food", "#E4572E", "restaurant", 0),
        categoryJson(2, "Rent", "#2F9E5B", "train", 1)
    )

    private fun viewModel(
        recorded: RecordedRequests = RecordedRequests(),
        handler: suspend io.ktor.client.engine.mock.MockRequestHandleScope.(io.ktor.client.request.HttpRequestData) -> io.ktor.client.request.HttpResponseData
    ) = CategoryViewModel(CategoryRepository(testApi(recorded = recorded, handler = handler)))

    @Test
    fun `categories load on start`() = runTest {
        val vm = viewModel { json(list) }

        val state = vm.state.awaitState { it.categories.isNotEmpty() && !it.loading }

        assertEquals(listOf("Food", "Rent"), state.categories.map { it.name })
        assertNull(state.error)
    }

    @Test
    fun `a failed load shows an error and retry recovers`() = runTest {
        var healthy = false
        val vm = viewModel { if (healthy) json(list) else json("{}", HttpStatusCode.Forbidden) }

        val failed = vm.state.awaitState { it.error != null }
        assertEquals(Res.string.err_generic, failed.error)
        assertTrue(failed.categories.isEmpty())

        healthy = true
        vm.retry()
        val recovered = vm.state.awaitState { it.categories.isNotEmpty() }

        assertNull(recovered.error)
        assertEquals(2, recovered.categories.size)
    }

    @Test
    fun `starting a new category opens a draft with the default swatch and icon`() = runTest {
        val vm = viewModel { json(list) }
        vm.state.awaitState { it.categories.isNotEmpty() }

        vm.startNew()

        val draft = assertNotNull(vm.state.value.draft)
        assertNull(draft.id)
        assertTrue(draft.isNew)
        assertEquals(0xFFE4572EL, draft.colorArgb)
        assertEquals(categoryIconOptions(TransactionType.Expense).first(), draft.iconName)
        assertEquals("", vm.draftName.text.toString())
    }

    @Test
    fun `editing prefills the draft and the name field`() = runTest {
        val vm = viewModel { json(list) }
        val food = vm.state.awaitState { it.categories.isNotEmpty() }.categories.first()

        vm.startEdit(food)

        val draft = assertNotNull(vm.state.value.draft)
        assertEquals("1", draft.id)
        assertEquals(0xFFE4572EL, draft.colorArgb)
        assertEquals("restaurant", draft.iconName)
        assertEquals("Food", vm.draftName.text.toString())
    }

    @Test
    fun `colour and icon changes only touch the draft`() = runTest {
        val vm = viewModel { json(list) }
        vm.state.awaitState { it.categories.isNotEmpty() }
        vm.startNew()

        vm.setDraftColor(0xFF3C7DD9L)
        vm.setDraftIcon("pets")

        assertEquals(0xFF3C7DD9L, vm.state.value.draft?.colorArgb)
        assertEquals("pets", vm.state.value.draft?.iconName)
        assertEquals(2, vm.state.value.categories.size)
    }

    @Test
    fun `a blank name is rejected without a request`() = runTest {
        val recorded = RecordedRequests()
        val vm = viewModel(recorded) { json(list) }
        vm.state.awaitState { it.categories.isNotEmpty() }
        vm.startNew()
        vm.draftName.setTextAndPlaceCursorAtEnd("   ")

        vm.save()

        assertEquals(Res.string.category_err_name, vm.state.value.saveError)
        assertNotNull(vm.state.value.draft, "the sheet stays open")
        assertEquals(1, recorded.count, "only the initial list call")
    }

    @Test
    fun `saving a new category adds it and closes the sheet`() = runTest {
        val vm = viewModel { request ->
            if (request.method == HttpMethod.Post) {
                json("""{"data":${categoryJson(3, "Coffee", "#E4572E", "shopping_basket", 2)}}""", HttpStatusCode.Created)
            } else json(list)
        }
        vm.state.awaitState { it.categories.isNotEmpty() }
        vm.startNew()
        vm.draftName.setTextAndPlaceCursorAtEnd("  Coffee ")

        vm.save()
        // the list reaches the ViewModel through its own collector, so wait for both to settle
        val state = vm.state.awaitState { it.draft == null && !it.saving && it.categories.size == 3 }

        assertEquals(listOf("Food", "Rent", "Coffee"), state.categories.map { it.name })
        assertNull(state.saveError)
    }

    @Test
    fun `saving an edit updates the row`() = runTest {
        val vm = viewModel { request ->
            if (request.method == HttpMethod.Patch) {
                json("""{"data":${categoryJson(1, "Dining", "#E4572E", "restaurant", 0)}}""")
            } else json(list)
        }
        val food = vm.state.awaitState { it.categories.isNotEmpty() }.categories.first()
        vm.startEdit(food)
        vm.draftName.setTextAndPlaceCursorAtEnd("Dining")

        vm.save()
        val state = vm.state.awaitState { it.draft == null && !it.saving && it.categories.any { c -> c.name == "Dining" } }

        assertEquals("Dining", state.categories.first { it.id == "1" }.name)
    }

    @Test
    fun `a failed save keeps the sheet open with the error`() = runTest {
        val vm = viewModel { request ->
            if (request.method == HttpMethod.Post) json("{}", HttpStatusCode.InternalServerError) else json(list)
        }
        vm.state.awaitState { it.categories.isNotEmpty() }
        vm.startNew()
        vm.draftName.setTextAndPlaceCursorAtEnd("Coffee")

        vm.save()
        val state = vm.state.awaitState { it.saveError != null }

        assertEquals(Res.string.err_server, state.saveError)
        assertNotNull(state.draft)
        assertTrue(!state.saving)
        assertEquals(2, state.categories.size)
    }

    @Test
    fun `dismissing discards the draft`() = runTest {
        val vm = viewModel { json(list) }
        vm.state.awaitState { it.categories.isNotEmpty() }
        vm.startNew()

        vm.dismissDraft()

        assertNull(vm.state.value.draft)
    }

    @Test
    fun `typing after an error clears it`() = runTest {
        val vm = viewModel { json(list) }
        vm.state.awaitState { it.categories.isNotEmpty() }
        vm.startNew()
        vm.save()
        assertNotNull(vm.state.value.saveError)

        vm.onNameEdited()

        assertNull(vm.state.value.saveError)
    }

    @Test
    fun `the income tab lists income categories and new ones are income`() = runTest {
        val recorded = RecordedRequests()
        val vm = viewModel(recorded) { request ->
            if (request.method == HttpMethod.Post) json("""{"data":${categoryJson(9, "Bonus", type = "income")}}""", HttpStatusCode.Created)
            else json(listJson(categoryJson(1, "Food"), categoryJson(2, "Salary", icon = "work", type = "income")))
        }
        vm.state.awaitState { it.categories.isNotEmpty() && !it.loading }

        vm.selectType(TransactionType.Income)
        assertEquals(listOf("Salary"), vm.state.value.categories.map { it.name })

        vm.startNew()
        val draft = assertNotNull(vm.state.value.draft)
        assertEquals(TransactionType.Income, draft.type)
        assertEquals(categoryIconOptions(TransactionType.Income).first(), draft.iconName)

        vm.draftName.setTextAndPlaceCursorAtEnd("Bonus")
        vm.save()
        vm.state.awaitState { it.draft == null }
        assertTrue(""""type":"income"""" in recorded.last.bodyText(), recorded.last.bodyText())
        assertEquals(listOf("Salary", "Bonus"), vm.state.value.categories.map { it.name })
    }
}
