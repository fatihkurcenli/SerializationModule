package com.autumnsun.navigator.model

import kotlinx.serialization.Serializable

/**
 * Form ve Detay feature'ları arasında JSON string olarak paslanan ortak kontrat modeli.
 *
 * Gönderen taraf `toJson(UserProfile.serializer())` ile string'e çevirir, alan taraf `fromJsonOrNull(UserProfile.serializer())` ile parse eder.
 */
@Serializable
data class UserProfile(
    val fullName: String,
    val age: Int,
    val email: String,
    val address: Address,
    val interests: List<String> = emptyList(),
    val isPremium: Boolean = false,
    val createdAt: Long,
)

@Serializable
data class Address(
    val city: String,
    val country: String,
)
