package com.autumnsun.comparison

import com.autumnsun.feature.todos.data.model.Todo
import com.autumnsun.serialization.AppJson
import com.autumnsun.serialization.JsonBigDecimal
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.annotations.SerializedName
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal val defaultGson = Gson()

// AppJson ile ortak JSON çıktısı için null'ları yaz ve HTML kaçışını kapat.
// Todos'taki @SerialName'i Gson okumaz. Sadece karşılaştırma modülünde eşliyoruz.
internal val comparisonGson: Gson = GsonBuilder()
    .serializeNulls()
    .disableHtmlEscaping()
    .setFieldNamingStrategy { field ->
        if (field.declaringClass == Todo::class.java && field.name == "title") "todo" else field.name
    }
    .create()

@Serializable
internal data class WireExample(
    @SerialName("display_name")
    @field:SerializedName("display_name")
    val name: String,
    val note: String?,
    val retries: Int = 3,
) {
    // Gson'un modelin Kotlin nullability kontratını ihlal edip etmediğini görünür kılar.
    fun describe() = "name=$name, note=$note, retries=$retries"
}

@Serializable
internal data class PriceExample(val amount: JsonBigDecimal)

internal fun main() {
    println("=== Aynı JSON, farklı model davranışı ===")
    val inputs = linkedMapOf(
        "Varsayılan alan eksik" to """{"display_name":"Deniz","note":null}""",
        "Zorunlu alan eksik" to """{"note":null}""",
        "Non-null alana null" to """{"display_name":null,"note":null}""",
        "Varsayılansız nullable alan eksik" to """{"display_name":"Deniz"}""",
        "Bilinmeyen alan" to """{"display_name":"Deniz","note":null,"server_v2":true}""",
    )

    for ((label, input) in inputs) {
        val kotlinxResult = try {
            AppJson.decodeFromString(WireExample.serializer(), input).describe()
        } catch (error: SerializationException) {
            error.javaClass.simpleName
        }
        val gsonResult = defaultGson.fromJson(input, WireExample::class.java).describe()
        println("$label  |  $input")
        println("  AppJson: $kotlinxResult")
        println("  Gson:    $gsonResult")
    }

    val model = WireExample("Deniz", note = null)
    println("\n=== Aynı model, farklı JSON varsayılanları ===")
    println("Json.Default: ${Json.encodeToString(WireExample.serializer(), model)}")
    println("AppJson:      ${AppJson.encodeToString(WireExample.serializer(), model)}")
    println("Gson:         ${defaultGson.toJson(model)}")

    val input = """{"amount":12345678901234567890.1234567890}"""
    val kotlinxPrice = AppJson.decodeFromString(PriceExample.serializer(), input)
    val gsonPrice = defaultGson.fromJson(input, PriceExample::class.java)
    println("\n=== BigDecimal hassasiyet ve ölçek ===")
    println("AppJson: ${AppJson.encodeToString(PriceExample.serializer(), kotlinxPrice)}")
    println("Gson:    ${defaultGson.toJson(gsonPrice)}")
}
