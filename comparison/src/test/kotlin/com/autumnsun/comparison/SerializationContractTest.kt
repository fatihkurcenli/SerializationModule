package com.autumnsun.comparison

import com.autumnsun.feature.todos.data.model.Todo
import com.autumnsun.feature.todos.data.model.TodosResponse
import com.autumnsun.serialization.AppJson
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.math.BigDecimal

class SerializationContractTest {
    private val serializer = WireExample.serializer()

    @Test
    fun `absent default uses Kotlin constructor semantics`() {
        val input = """{"display_name":"Deniz","note":null,"future":1}"""
        assertEquals(3, AppJson.decodeFromString(serializer, input).retries)
        assertEquals(0, defaultGson.fromJson(input, WireExample::class.java).retries)
        assertThrows(SerializationException::class.java) { Json.decodeFromString(serializer, input) }
    }

    @Test
    fun `missing and null required names are rejected by kotlinx`() {
        for (input in listOf("""{"note":null}""", """{"display_name":null,"note":null}""")) {
            assertThrows(SerializationException::class.java) { AppJson.decodeFromString(serializer, input) }
            assertNull(defaultGson.fromJson(input, WireExample::class.java).name)
        }
    }

    @Test
    fun `missing nullable name requires explicit null under AppJson`() {
        val input = """{"display_name":"Deniz"}"""
        assertThrows(SerializationException::class.java) { AppJson.decodeFromString(serializer, input) }
        assertNull(defaultGson.fromJson(input, WireExample::class.java).note)
        val implicitNulls = Json(AppJson) { explicitNulls = false }
        assertNull(implicitNulls.decodeFromString(serializer, input).note)
    }

    @Test
    fun `output defaults and wire names are observable`() {
        val model = WireExample("Deniz", note = null)
        assertEquals("""{"display_name":"Deniz","note":null}""", Json.encodeToString(serializer, model))
        assertEquals("""{"display_name":"Deniz","note":null,"retries":3}""", AppJson.encodeToString(serializer, model))
        assertEquals("""{"display_name":"Deniz","retries":3}""", defaultGson.toJson(model))
    }

    @Test
    fun `both codecs preserve Todo wire shape and typed lists`() {
        val input = """{"todos":[{"id":1,"todo":"Demo","completed":false,"userId":5}],"total":1,"skip":0,"limit":1}"""
        val expected = TodosResponse(listOf(Todo(1, "Demo", false, 5)), total = 1, skip = 0, limit = 1)
        val gsonModel = comparisonGson.fromJson(input, TodosResponse::class.java)
        assertEquals(expected, gsonModel)
        assertEquals(expected, AppJson.decodeFromString(TodosResponse.serializer(), input))
        assertEquals(
            AppJson.parseToJsonElement(input),
            AppJson.parseToJsonElement(comparisonGson.toJson(gsonModel, TodosResponse::class.java)),
        )
    }

    @Test
    fun `both codecs preserve BigDecimal precision and scale`() {
        val input = """{"amount":12345678901234567890.1234567890}"""
        val expected = BigDecimal("12345678901234567890.1234567890")
        val kotlinxPrice = AppJson.decodeFromString(PriceExample.serializer(), input)
        val gsonPrice = defaultGson.fromJson(input, PriceExample::class.java)
        assertEquals(expected, kotlinxPrice.amount)
        assertEquals(expected, gsonPrice.amount)
        assertEquals(input, AppJson.encodeToString(PriceExample.serializer(), kotlinxPrice))
        assertEquals(input, defaultGson.toJson(gsonPrice))
    }
}
