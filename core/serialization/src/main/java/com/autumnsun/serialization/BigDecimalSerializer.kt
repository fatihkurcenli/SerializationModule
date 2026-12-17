package com.autumnsun.serialization

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonUnquotedLiteral
import java.math.BigDecimal

/**
 * [BigDecimal] için serializer. Değeri JSON'da **sayı** olarak, hiç `Double`'a çevirmeden birebir yazar ve okur;
 * hem hassasiyet (`0.123456789012345678`) hem ölçek (`19.90` ≠ `19.9`) korunur.
 *
 * Neden gerekli: `BigDecimal` JDK sınıfı olduğu için serialization plugin'i onun serializer'ını üretmez, kotlinx.serialization
 * da hazır bir tane getirmez. Düz bir `val price: BigDecimal` alanı "Serializer was not found for type 'BigDecimal'"
 * hatasıyla derlenmez. `Double` ya da string üzerinden giden serializer'ların neyi bozduğu `BigDecimalSerializationTest`'te.
 *
 * Kullanım (modelin bulunduğu modülde serialization plugin'i olmalı). En kısası [JsonBigDecimal] typealias'ı:
 * ```
 * @Serializable
 * data class Product(
 *     val name: String,
 *     val price: JsonBigDecimal,
 *     val discountPrice: JsonBigDecimal? = null,
 *     val installments: List<JsonBigDecimal> = emptyList(),
 * )
 * ```
 * Alanın açık hali de aynı işi yapar: `@Serializable(with = BigDecimalSerializer::class) val price: BigDecimal`.
 *
 * Serializer derleme zamanında alana bağlanır (üretilen `$serializer` doğrudan bu object'e referans verir); runtime'da
 * reflection ile aranmadığı için `consumer-rules.pro`'ya ek kural gerekmez. `@Contextual` ile kullanılacaksa
 * [AppJson]'un `serializersModule`'üne kaydedilmesi gerekir; şu an kayıtlı değil.
 *
 * - Yazarken: `BigDecimal("19.90")` → `"price":19.90` (tırnaksız).
 * - Okurken: `"price":9.99` da `"price":"9.99"` da kabul edilir. Nullable alanlarda `null`'ı plugin kendisi yönetir.
 * - Sayıya çevrilemeyen değerde (`"abc"`, non-null alana `null`, nesne, dizi) [SerializationException] atar.
 * - JSON dışı formatlarda string olarak yazar / okur.
 */
object BigDecimalSerializer : KSerializer<BigDecimal> {

    // JSON'da sayı olarak durduğu için DOUBLE; değer yine de hiçbir aşamada Double'a çevrilmez.
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("java.math.BigDecimal", PrimitiveKind.DOUBLE)

    override fun serialize(encoder: Encoder, value: BigDecimal) {
        // toString() değil: BigDecimal("0.00000001").toString() → "1E-8".
        val text = value.toPlainString()
        if (encoder is JsonEncoder) {
            // Tırnaksız ham metin: JSON'a 19.90 olarak aynen basılır.
            encoder.encodeJsonElement(JsonUnquotedLiteral(text))
        } else {
            encoder.encodeString(text)
        }
    }

    override fun deserialize(decoder: Decoder): BigDecimal {
        val text = if (decoder is JsonDecoder) {
            // decodeDouble() yerine JSON elemanı: sayının JSON'daki ham metni ("19.90") Double'dan geçmeden alınır.
            val element = decoder.decodeJsonElement()
            if (element !is JsonPrimitive || element is JsonNull) {
                throw SerializationException("BigDecimal için sayı bekleniyordu, $element geldi")
            }
            element.content
        } else {
            decoder.decodeString()
        }
        // NumberFormatException yerine SerializationException: çağıran taraf bozuk veriyi diğer parse hatalarıyla
        // aynı `catch (e: SerializationException)` bloğunda yakalar.
        return text.toBigDecimalOrNull() ?: throw SerializationException("'$text' BigDecimal'e çevrilemedi")
    }
}

/**
 * [BigDecimalSerializer]'ı tipe bağlayan kısayol: `val price: JsonBigDecimal` yazmak,
 * `@Serializable(with = BigDecimalSerializer::class) val price: BigDecimal` yazmakla aynıdır. Diğer modüllerde de
 * çalışır; modelin modülünde serialization plugin'i olması yeterli.
 *
 * Ayrı bir tip değildir, tip hâlâ [BigDecimal]: `price + tax`, `compareTo` gibi işlemler dönüşümsüz çalışır ve
 * normal bir `BigDecimal` doğrudan atanır. `JsonBigDecimal?` ve `List<JsonBigDecimal>` de aynı serializer'ı kullanır.
 *
 * Serializer yalnızca alanın tipi `JsonBigDecimal` yazıldığında devreye girer: aynı modelde düz `BigDecimal` yazılan
 * bir alan yine "Serializer was not found for type 'BigDecimal'" hatasıyla derlenmez.
 */
typealias JsonBigDecimal = @Serializable(with = BigDecimalSerializer::class) BigDecimal
