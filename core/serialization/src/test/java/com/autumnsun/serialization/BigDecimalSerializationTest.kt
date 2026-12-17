package com.autumnsun.serialization

import kotlinx.serialization.Contextual
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.contextual
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

/**
 * `BigDecimal` + kotlinx.serialization: sorun neden çıkıyor, yaygın "çözümler" neyi bozuyor, doğrusu ne?
 *
 * ## Kök neden
 * `@Serializable` tek başına bir işaret değildir: serialization compiler plugin'i derleme sırasında her
 * `@Serializable` sınıfın yanına bir `$serializer` üretir. `java.math.BigDecimal` ise JDK'nın sınıfı; plugin onu
 * derlemediği için serializer'ı yoktur. kotlinx.serialization da multiplatform olduğundan JVM'e özel bu tip için
 * hazır bir serializer getirmez (`String`, `Int`, `Long`, `Double`, `List`... için getirir).
 *
 * BigDecimal'in `java.io.Serializable` olması da kurtarmaz: o arayüz Java'nın ikili serileştirmesi
 * (`ObjectOutputStream`, `Bundle.putSerializable`) içindir; kotlinx.serialization ona hiç bakmaz.
 *
 * Bu yüzden düz bir alan derlenmez. Bu projede (Kotlin 2.4.21, serialization 1.13.0) alınan birebir hata:
 * ```
 * @Serializable
 * data class Product(val name: String, val price: BigDecimal)
 *
 * e: Serializer was not found for type 'BigDecimal'. To use a context serializer as the fallback,
 *    explicitly annotate type or property with '@Contextual'.          (SERIALIZER_NOT_FOUND)
 * ```
 *
 * Aşağıdaki testler bu hatanın runtime'daki karşılıklarını, hatayı "susturan" ama veriyi bozan yaygın çözümleri
 * ve doğru serializer'ı (main koddaki [BigDecimalSerializer]) gösterir. Hepsi geçer: her test, anlatılan
 * davranışın gerçekten olduğunu doğrular.
 */
class BigDecimalSerializationTest {

    // ---------------------------------------------------------------------------------------------------------------
    // NEDEN 1: BigDecimal için hazır serializer yok
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    fun `NEDEN 1 - BigDecimal icin hazir serializer olmadigindan toJson runtimeda patlar`() {
        // toJson() reified olduğu için her T ile derlenir; serializer runtime'da aranır ve bulunamaz.
        val error = assertThrows(SerializationException::class.java) {
            listOf(BigDecimal("19.99"), BigDecimal("5.50")).toJson()
        }

        assertTrue(error.message, error.message!!.startsWith("Serializer for class 'BigDecimal' is not found."))
    }

    // ---------------------------------------------------------------------------------------------------------------
    // NEDEN 2: @Contextual derleme hatasını susturur, ama serializer Json'a kaydedilmezse runtime'da patlar
    // ---------------------------------------------------------------------------------------------------------------

    /** Derleyicinin önerdiği `@Contextual`: "Bu alanın serializer'ını runtime'da Json'un modülünden bul" demektir. */
    @Serializable
    data class ContextualProduct(val name: String, @Contextual val price: BigDecimal)

    @Test
    fun `NEDEN 2 - Contextual alan AppJsona kayitli serializer yoksa runtimeda patlar`() {
        // AppJson'da serializersModule tanımlı değil; BigDecimal için contextual serializer bulunamaz.
        // Mesajdaki "@Serializable ile işaretle" önerisi burada yanıltıcı: JDK sınıfı işaretlenemez, eksik olan kayıt.
        val error = assertThrows(SerializationException::class.java) {
            ContextualProduct(name = "Kalem", price = BigDecimal("19.90")).toJson()
        }

        assertTrue(error.message, error.message!!.startsWith("Serializer for class 'BigDecimal' is not found."))
    }

    // ---------------------------------------------------------------------------------------------------------------
    // NEDEN 3: Double'a çeviren serializer derlenir ve çalışıyor gibi görünür, ama değeri sessizce bozar
    // ---------------------------------------------------------------------------------------------------------------

    /**
     * YANLIŞ: Sık görülen kısayol. `Double` 64 bitlik ikili kesirdir: ~15-17 anlamlı hane taşır, `0.1` / `19.9` gibi
     * ondalıkları tam tutamaz ve sondaki sıfırları (ölçek / scale) bilmez.
     */
    object BigDecimalAsDoubleSerializer : KSerializer<BigDecimal> {
        override val descriptor: SerialDescriptor =
            PrimitiveSerialDescriptor("BigDecimalAsDouble", PrimitiveKind.DOUBLE)

        override fun serialize(encoder: Encoder, value: BigDecimal) = encoder.encodeDouble(value.toDouble())

        override fun deserialize(decoder: Decoder): BigDecimal = BigDecimal(decoder.decodeDouble())
    }

    @Serializable
    data class DoubleProduct(
        val name: String,
        @Serializable(with = BigDecimalAsDoubleSerializer::class) val price: BigDecimal,
    )

    @Test
    fun `NEDEN 3 - Doublea cevrilen deger JSONa eksik haneyle ve olceksiz yazilir`() {
        // 18 ondalık haneli kripto bakiyesi: Double'a sığmayan son haneler yuvarlanır.
        assertEquals(
            """{"name":"ETH","price":0.12345678901234568}""",
            DoubleProduct(name = "ETH", price = BigDecimal("0.123456789012345678")).toJson(),
        )
        // Sondaki sıfır (ölçek) kaybolur: 19.90 → 19.9
        assertEquals(
            """{"name":"Kalem","price":19.9}""",
            DoubleProduct(name = "Kalem", price = BigDecimal("19.90")).toJson(),
        )
    }

    @Test
    fun `NEDEN 3 - BigDecimal Double constructoru ikili kesir hatasini fiyata tasir`() {
        val original = DoubleProduct(name = "Kalem", price = BigDecimal("19.90"))

        val roundTripped = original.toJson().fromJson<DoubleProduct>()

        // JSON'daki 19.9 önce Double'a okunur; BigDecimal(Double) o Double'ın ikili açılımını birebir kopyalar.
        // BigDecimal.valueOf(Double) bunu "19.9" gösterir ama ölçek (19.90) ve kaybolan haneler yine geri gelmez.
        assertEquals("19.89999999999999857891452847979962825775146484375", roundTripped.price.toPlainString())
        assertNotEquals(original, roundTripped)
    }

    // ---------------------------------------------------------------------------------------------------------------
    // NEDEN 4: String serializer değeri korur, ama JSON'daki tip (sayı / string) sunucuyla uyuşmayabilir
    // ---------------------------------------------------------------------------------------------------------------

    /** YARIM ÇÖZÜM: Değer korunur ama JSON'a sayı yerine `"19.90"` (string) yazılır ve yalnızca string okunur. */
    object BigDecimalAsStringSerializer : KSerializer<BigDecimal> {
        override val descriptor: SerialDescriptor =
            PrimitiveSerialDescriptor("BigDecimalAsString", PrimitiveKind.STRING)

        override fun serialize(encoder: Encoder, value: BigDecimal) = encoder.encodeString(value.toPlainString())

        override fun deserialize(decoder: Decoder): BigDecimal = BigDecimal(decoder.decodeString())
    }

    @Serializable
    data class StringProduct(
        val name: String,
        @Serializable(with = BigDecimalAsStringSerializer::class) val price: BigDecimal,
    )

    @Test
    fun `NEDEN 4 - String serializer fiyati tirnakli string olarak yazar`() {
        assertEquals(
            """{"name":"Kalem","price":"19.90"}""",
            StringProduct(name = "Kalem", price = BigDecimal("19.90")).toJson(),
        )
    }

    @Test
    fun `NEDEN 4 - String serializer sayi olarak gelen fiyati okuyamaz`() {
        // dummyjson /products gibi API'ler fiyatı sayı olarak döner: "price": 9.99
        val error = assertThrows(SerializationException::class.java) {
            """{"name":"Kalem","price":9.99}""".fromJson<StringProduct>()
        }

        assertTrue(error.message, error.message!!.contains("Expected quotation mark"))
    }

    // ---------------------------------------------------------------------------------------------------------------
    // ÇÖZÜM: main'deki BigDecimalSerializer — JSON'da sayı olarak, Double'a hiç uğramadan, ham metinle yaz / oku
    //   Yazarken: JsonUnquotedLiteral(value.toPlainString()) → "price":19.90 (tırnaksız, aynen)
    //   Okurken:  decodeJsonElement() → JSON'daki ham metin "19.90" → BigDecimal("19.90")
    // ---------------------------------------------------------------------------------------------------------------

    @Serializable
    data class Product(
        val name: String,
        @Serializable(with = BigDecimalSerializer::class) val price: BigDecimal,
    )

    /** İndirim fiyatı olmayabilir; nullable alanda `null`'ı serialization plugin'i serializer'a gelmeden yönetir. */
    @Serializable
    data class DiscountedProduct(
        val name: String,
        @Serializable(with = BigDecimalSerializer::class) val discountPrice: BigDecimal?,
    )

    /** Aynı serializer, main'deki [JsonBigDecimal] typealias'ı ile: alanlarda annotation yok. */
    @Serializable
    data class AliasProduct(
        val price: JsonBigDecimal,
        val discountPrice: JsonBigDecimal?,
        val installments: List<JsonBigDecimal>,
    )

    @Test
    fun `COZUM - deger JSONa sayi olarak birebir yazilir`() {
        assertEquals(
            """{"name":"ETH","price":0.123456789012345678}""",
            Product(name = "ETH", price = BigDecimal("0.123456789012345678")).toJson(),
        )
        assertEquals(
            """{"name":"Kalem","price":19.90}""",
            Product(name = "Kalem", price = BigDecimal("19.90")).toJson(),
        )
    }

    @Test
    fun `COZUM - round trip sonrasi deger ve olcek aynen korunur`() {
        val products = listOf("19.90", "0.123456789012345678", "12345678901234567.89", "0.00000001")
            .map { Product(name = "Ürün", price = BigDecimal(it)) }

        assertEquals(products, products.toJson().fromJson<List<Product>>())
    }

    @Test
    fun `COZUM - fiyat sayi da string de gelse okunur`() {
        val expected = Product(name = "Kalem", price = BigDecimal("9.99"))

        assertEquals(expected, """{"name":"Kalem","price":9.99}""".fromJson<Product>())
        assertEquals(expected, """{"name":"Kalem","price":"9.99"}""".fromJson<Product>())
    }

    @Test
    fun `COZUM - sayi olmayan fiyat SerializationException atar`() {
        listOf("\"on dokuz\"", "null", "{\"amount\":19.90}", "[19.90]").forEach { price ->
            assertThrows(price, SerializationException::class.java) {
                """{"name":"Kalem","price":$price}""".fromJson<Product>()
            }
        }
    }

    @Test
    fun `COZUM - nullable alanda null ve deger korunur`() {
        val withoutDiscount = DiscountedProduct(name = "Kalem", discountPrice = null)
        val withDiscount = DiscountedProduct(name = "Kalem", discountPrice = BigDecimal("14.90"))

        assertEquals("""{"name":"Kalem","discountPrice":null}""", withoutDiscount.toJson())
        assertEquals(withoutDiscount, withoutDiscount.toJson().fromJson<DiscountedProduct>())
        assertEquals("""{"name":"Kalem","discountPrice":14.90}""", withDiscount.toJson())
        assertEquals(withDiscount, withDiscount.toJson().fromJson<DiscountedProduct>())
    }

    @Test
    fun `COZUM - JsonBigDecimal typealias ile alanlara annotation yazmak gerekmez`() {
        val product = AliasProduct(
            price = BigDecimal("19.90"),
            discountPrice = null,
            installments = listOf(BigDecimal("6.63"), BigDecimal("6.63"), BigDecimal("6.64")),
        )

        val json = product.toJson()

        assertEquals("""{"price":19.90,"discountPrice":null,"installments":[6.63,6.63,6.64]}""", json)
        assertEquals(product, json.fromJson<AliasProduct>())
        // typealias ayrı bir tip değil: değerler dönüşümsüz BigDecimal olarak toplanır.
        assertEquals(product.price, product.installments.sumOf { it })
    }

    @Test
    fun `COZUM - Contextual tercih edilirse serializer Jsonun modulune kaydedilmeli`() {
        // NEDEN 2'deki modelin aynısı; tek fark Json'a BigDecimal serializer'ının kaydedilmesi.
        // Gerçek projede bu kayıt AppJson'a yapılmalı: toJson()/fromJson() ve Retrofit converter'ı aynı instance'ı kullanır.
        val json = Json(from = AppJson) {
            serializersModule = SerializersModule { contextual(BigDecimalSerializer) }
        }
        val product = ContextualProduct(name = "Kalem", price = BigDecimal("19.90"))

        val encoded = json.encodeToString(product)

        assertEquals("""{"name":"Kalem","price":19.90}""", encoded)
        assertEquals(product, json.decodeFromString<ContextualProduct>(encoded))
    }
}
