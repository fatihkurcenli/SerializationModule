package com.autumnsun.serialization

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * Uygulama genelinde kullanılan tek [Json] konfigürasyonu.
 *
 * Hem [toJson]/[fromJson] extension'ları hem de `:core:network`'teki Retrofit converter'ı bu instance'ı
 * kullanır. Böylece ekranlar arası paslanan JSON ile sunucudan gelen JSON aynı kurallarla okunur.
 * (Network modülü doğrudan erişebilsin diye `internal` + `@PublishedApi` yerine public.)
 */
val AppJson: Json = Json {
    // Gönderen taraf modele yeni alan eklerse alıcı taraf çökmez, bilinmeyen alanı atlar.
    ignoreUnknownKeys = true
    // Varsayılan değerli alanlar da JSON'a yazılır; alıcıda farklı bir default olsa bile değer korunur.
    encodeDefaults = true
}

/**
 * Nesneyi JSON string'e çevirir.
 *
 * [T] `@Serializable` bir sınıf, bunların `List`/`Map` gibi koleksiyonları ya da primitive bir tip
 * olmalıdır. Bu derleme zamanında kısıtlanamaz: `@Serializable` olmayan bir tipte runtime'da
 * [kotlinx.serialization.SerializationException] atar.
 */
inline fun <reified T> T.toJson(): String = AppJson.encodeToString(this)

/**
 * JSON string'i [T] tipine parse eder.
 *
 * @throws kotlinx.serialization.SerializationException JSON bozuksa veya zorunlu bir alan eksikse.
 * @throws IllegalArgumentException Parse edilen değer [T] için geçerli değilse.
 */
inline fun <reified T> String.fromJson(): T = AppJson.decodeFromString(this)

/** [fromJson] ile aynı, ancak parse edilemezse exception atmak yerine `null` döner. */
inline fun <reified T> String.fromJsonOrNull(): T? =
    try {
        fromJson<T>()
    } catch (e: IllegalArgumentException) {
        // SerializationException da IllegalArgumentException'ın alt sınıfı.
        null
    }

/** Modelin serializer'ını çağıran taraf sağlar. */
fun <T> T.toJson(serializer: KSerializer<T>): String = AppJson.encodeToString(serializer, this)

fun <T> String.fromJson(serializer: KSerializer<T>): T = AppJson.decodeFromString(serializer, this)

fun <T> String.fromJsonOrNull(serializer: KSerializer<T>): T? =
    try {
        fromJson(serializer)
    } catch (e: IllegalArgumentException) {
        null
    }
