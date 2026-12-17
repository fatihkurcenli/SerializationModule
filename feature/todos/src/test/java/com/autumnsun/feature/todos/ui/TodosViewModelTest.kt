package com.autumnsun.feature.todos.ui

import com.autumnsun.feature.todos.data.TodoRepository
import com.autumnsun.feature.todos.data.model.Todo
import com.autumnsun.feature.todos.data.model.TodosResponse
import com.autumnsun.feature.todos.ui.TodosViewModel.Companion.PAGE_SIZE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class TodosViewModelTest {

    private val repository = FakeTodoRepository(totalCount = 45)

    @Before
    fun setUp() {
        // viewModelScope Dispatchers.Main kullanır; JVM testinde Main yok, yerine işi anında çalıştıran dispatcher.
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `acilista ilk sayfa yuklenir`() {
        val viewModel = TodosViewModel(repository)

        val state = viewModel.state.value
        assertEquals((1..PAGE_SIZE).toList(), state.todos.map { it.id })
        assertEquals(45, state.total)
        assertFalse(state.isLoading)
        assertEquals(listOf(Request(limit = PAGE_SIZE, skip = 0)), repository.requests)
    }

    @Test
    fun `sonraki sayfalar listenin sonuna eklenir ve son sayfadan sonra istek atilmaz`() {
        val viewModel = TodosViewModel(repository)

        viewModel.loadNextPage() // 40 kayıt
        viewModel.loadNextPage() // 45 kayıt, son sayfa
        viewModel.loadNextPage() // hepsi geldi, istek atılmamalı

        val state = viewModel.state.value
        assertEquals((1..45).toList(), state.todos.map { it.id })
        assertTrue(state.endReached)
        assertEquals(listOf(0, 20, 40), repository.requests.map { it.skip })
    }

    @Test
    fun `hata sonrasi tekrar denemede ayni sayfa istenir`() {
        repository.failNextRequest = true
        val viewModel = TodosViewModel(repository)

        assertTrue(viewModel.state.value.error is IOException)
        assertTrue(viewModel.state.value.todos.isEmpty())

        viewModel.loadNextPage()

        assertNull(viewModel.state.value.error)
        assertEquals(PAGE_SIZE, viewModel.state.value.todos.size)
        assertEquals(listOf(0, 0), repository.requests.map { it.skip })
    }

    private data class Request(val limit: Int, val skip: Int)

    /**
     * Ağa çıkmadan [totalCount] todo'yu sayfa sayfa döner. ViewModel [TodoRepository] arayüzüne bağımlı
     * olduğu için Koin'deki gerçek implementasyon yerine bu verilebiliyor.
     */
    private class FakeTodoRepository(totalCount: Int) : TodoRepository {

        private val all = (1..totalCount).map { Todo(id = it, title = "Todo $it", completed = it % 2 == 0, userId = 1) }
        val requests = mutableListOf<Request>()
        var failNextRequest = false

        override suspend fun getTodos(limit: Int, skip: Int): TodosResponse {
            requests += Request(limit, skip)
            if (failNextRequest) {
                failNextRequest = false
                throw IOException("Ağ yok")
            }
            val page = all.drop(skip).take(limit)
            return TodosResponse(todos = page, total = all.size, skip = skip, limit = page.size)
        }
    }
}
