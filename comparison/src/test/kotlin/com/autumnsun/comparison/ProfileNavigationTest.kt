package com.autumnsun.comparison

import com.autumnsun.navigator.model.Address
import com.autumnsun.navigator.model.UserProfile
import com.autumnsun.serialization.AppJson
import com.autumnsun.serialization.fromJsonOrNull
import com.autumnsun.serialization.toJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileNavigationTest {
    @Test
    fun profileRoundTripsFiveMillionTimes() {
        val samples = listOf(
            UserProfile(
                fullName = "Deniz Kaya",
                age = 32,
                email = "deniz@example.test",
                address = Address("İzmir", "TR"),
                interests = listOf("Kotlin", "Android"),
                isPremium = true,
                createdAt = 0L,
            ),
            UserProfile(
                fullName = "Çağla \"Örnek\"",
                age = 18,
                email = "",
                address = Address("", ""),
                createdAt = 0L,
            ),
        )
        val iterations = 5_000_000
        val startedAt = System.nanoTime()
        repeat(iterations) { index ->
            val profile = samples[index % samples.size].copy(createdAt = index.toLong())
            val argument = profile.toJson(UserProfile.serializer())
            val restored = argument.fromJsonOrNull(UserProfile.serializer())
            check(restored == profile) { "Profile mismatch on round-trip ${index + 1}: $argument" }
        }
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000
        println("$iterations profile round-trips passed in $elapsedMs ms")
    }

    @Test
    fun profileArgumentKeepsItsWireKeys() {
        val profile = UserProfile("Deniz", 30, "d@example.com", Address("İzmir", "TR"), listOf("Kotlin"), true, 42L)
        val argument = profile.toJson(UserProfile.serializer())
        val wire = """{"fullName":"Deniz","age":30,"email":"d@example.com","address":{"city":"İzmir","country":"TR"},"interests":["Kotlin"],"isPremium":true,"createdAt":42}"""
        assertEquals(AppJson.parseToJsonElement(wire), AppJson.parseToJsonElement(argument))
        assertEquals(profile, wire.fromJsonOrNull(UserProfile.serializer()))
        assertEquals(profile, argument.fromJsonOrNull(UserProfile.serializer()))
        assertNull("{}".fromJsonOrNull(UserProfile.serializer()))
    }
}
