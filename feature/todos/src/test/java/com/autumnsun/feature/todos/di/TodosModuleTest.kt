package com.autumnsun.feature.todos.di

import com.autumnsun.feature.todos.data.TodoRepository
import com.autumnsun.feature.todos.data.model.Todo
import com.autumnsun.feature.todos.data.model.TodosResponse
import com.autumnsun.network.networkModule
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication
import retrofit2.HttpException

/**
 * Uygulamadaki Koin graph'ını (networkModule + todosModule) gerçek Retrofit + kotlinx.serialization ile kurar,
 * ama istekler dummyjson yerine yerel bir [MockWebServer]'a gider.
 */
class TodosModuleTest {

    private val server = MockWebServer()
    private lateinit var koinApp: KoinApplication

    @Before
    fun setUp() {
        server.start()
        // startKoin yerine izole bir Koin instance'ı: global state yok, testler birbirini etkilemez.
        koinApp = koinApplication {
            modules(networkModule(baseUrl = server.url("/").toString(), enableLogging = false), todosModule)
        }
    }

    @After
    fun tearDown() {
        koinApp.close()
        server.close()
    }

    @Test
    fun `repository Koinden alinir, limit ve skip query olarak gider, yanit modele parse edilir`() = runTest {
        server.enqueue(
            jsonResponse("""{"todos":[{"id":11,"todo":"Kitap oku","completed":true,"userId":104}],"total":254,"skip":10,"limit":1}""")
        )

        val repository = koinApp.koin.get<TodoRepository>()
        val response = repository.getTodos(limit = 1, skip = 10)

        val expected = TodosResponse(
            todos = listOf(Todo(id = 11, title = "Kitap oku", completed = true, userId = 104)),
            total = 254,
            skip = 10,
            limit = 1,
        )
        assertEquals(expected, response)
        val request = server.takeRequest()
        assertEquals("/todos", request.url.encodedPath)
        assertEquals("1", request.url.queryParameter("limit"))
        assertEquals("10", request.url.queryParameter("skip"))
    }

    @Test(expected = HttpException::class)
    fun `2xx disi yanit HttpException olarak gelir`() = runTest {
        server.enqueue(MockResponse.Builder().code(404).body("""{"message":"Todo not found"}""").build())

        koinApp.koin.get<TodoRepository>().getTodos(limit = 1, skip = 0)
    }

    @Test(expected = SerializationException::class)
    fun `modele uymayan JSON SerializationException olarak gelir`() = runTest {
        // Zorunlu "total" alanı yok.
        server.enqueue(jsonResponse("""{"todos":[],"skip":0,"limit":0}"""))

        koinApp.koin.get<TodoRepository>().getTodos(limit = 1, skip = 0)
    }

    private fun jsonResponse(body: String): MockResponse =
        MockResponse.Builder()
            .addHeader("Content-Type", "application/json")
            .body(body)
            .build()
}
