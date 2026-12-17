package com.autumnsun.feature.todos.data.model

import com.autumnsun.serialization.fromJson
import com.autumnsun.serialization.toJson
import org.junit.Assert.assertEquals
import org.junit.Test

class TodoSerializationTest {

    @Test
    fun `dummyjson todos yaniti TodosResponse modeline parse edilir`() {
        // https://dummyjson.com/todos?limit=2&skip=10 yanıtından alındı.
        val json = """
            {"todos":[
              {"id":11,"todo":"Invite some friends over for a game night","completed":false,"userId":104},
              {"id":13,"todo":"Text a friend you haven't talked to in a long time","completed":true,"userId":2}
            ],"total":254,"skip":10,"limit":2}
        """.trimIndent()

        val expected = TodosResponse(
            todos = listOf(
                Todo(id = 11, title = "Invite some friends over for a game night", completed = false, userId = 104),
                Todo(id = 13, title = "Text a friend you haven't talked to in a long time", completed = true, userId = 2),
            ),
            total = 254,
            skip = 10,
            limit = 2,
        )
        assertEquals(expected, json.fromJson<TodosResponse>())
    }

    @Test
    fun `title alani JSONa todo anahtariyla yazilir`() {
        val json = Todo(id = 1, title = "Kitap oku", completed = true, userId = 5).toJson()

        assertEquals("""{"id":1,"todo":"Kitap oku","completed":true,"userId":5}""", json)
    }

    @Test
    fun `APIye sonradan eklenen bilinmeyen alanlar parse etmeyi bozmaz`() {
        val json = """{"id":1,"todo":"Kitap oku","completed":false,"userId":5,"priority":"high"}"""

        assertEquals(Todo(id = 1, title = "Kitap oku", completed = false, userId = 5), json.fromJson<Todo>())
    }
}
