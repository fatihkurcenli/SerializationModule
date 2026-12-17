package com.autumnsun.serialization

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonExtensionsTest {

    @Serializable
    data class Owner(val name: String, val city: String)

    @Serializable
    data class Pet(
        val id: Int,
        val name: String,
        val owner: Owner,
        val tags: List<String> = emptyList(),
        val vaccinated: Boolean = false,
    )

    private val pet = Pet(
        id = 7,
        name = "Pamuk",
        owner = Owner(name = "Sena", city = "İstanbul"),
        tags = listOf("kedi", "tekir"),
        vaccinated = true,
    )

    @Test
    fun `toJson ile cevrilen nesne fromJson ile ayni nesneye doner`() {
        assertEquals(pet, pet.toJson().fromJson<Pet>())
    }

    @Test
    fun `liste round trip calisir`() {
        val pets = listOf(pet, pet.copy(id = 8, name = "Boncuk"))

        assertEquals(pets, pets.toJson().fromJson<List<Pet>>())
    }

    @Test
    fun `varsayilan degerli alanlar da JSONa yazilir`() {
        val json = Pet(id = 1, name = "Duman", owner = Owner("Ali", "Ankara")).toJson()

        assertTrue(json, json.contains("\"tags\":[]"))
        assertTrue(json, json.contains("\"vaccinated\":false"))
    }

    @Test
    fun `bilinmeyen alanlar yok sayilir`() {
        val json = """{"name":"Sena","city":"İzmir","phone":"555"}"""

        assertEquals(Owner("Sena", "İzmir"), json.fromJson<Owner>())
    }

    @Test
    fun `JSONda olmayan opsiyonel alanlar default degeri alir`() {
        val json = """{"id":3,"name":"Tarçın","owner":{"name":"Ece","city":"Bursa"}}"""

        assertEquals(Pet(3, "Tarçın", Owner("Ece", "Bursa")), json.fromJson<Pet>())
    }

    @Test(expected = SerializationException::class)
    fun `zorunlu alan eksikse fromJson exception atar`() {
        """{"name":"Sena"}""".fromJson<Owner>()
    }

    @Test
    fun `zorunlu alan eksikse fromJsonOrNull null doner`() {
        assertNull("""{"name":"Sena"}""".fromJsonOrNull<Owner>())
    }

    @Test
    fun `bozuk JSONda fromJsonOrNull null doner`() {
        assertNull("{bozuk json".fromJsonOrNull<Owner>())
    }
}
