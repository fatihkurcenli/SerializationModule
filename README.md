# R8 altında iki Fragment arasında JSON ile model taşıma

Form ekranı profili JSON olarak gönderiyor, Detay ekranı da bu JSON’dan `UserProfile` oluşturuyor. İki ekranda da `UserProfile.serializer()` kullanalım. Böylece R8, JVM’deki alan adlarını değiştirse de JSON anahtarları serializer’da tanımlı kalır.

## Neden kotlinx.serialization seçelim?

Yeni Kotlin DTO’larında, modüller arası navigasyonda ve Retrofit’in JSON dönüşümünde kotlinx.serialization kullanalım. İlk geçişi Form → Detay akışında yapalım.

![Kotlin modellerinde kotlinx.serialization seçme gerekçeleri](./docs/images/comparison/01-avantaj-dezavantaj.png)

- **Gson’un varsayılan adaptörü Kotlin modelinin kurallarını uygulamayabiliyor.** Sözleşme testinde JSON’da `retries` eksik olduğunda Gson örnek modelin constructor’ını çalıştırmadan alanı `0` bırakıyor. `AppJson`, modeldeki `3` değerini kullanıyor. Aynı testte Gson, `String` olarak tanımlanan `name` alanını `null` bırakabiliyor. `AppJson` bunu JSON’u okurken reddediyor. [Sözleşme testi](comparison/src/test/kotlin/com/autumnsun/comparison/SerializationContractTest.kt)
- **Varsayılan Gson eşlemesi JVM alan adlarına dayanıyor.** Gson’da `@SerializedName` ile JSON adlarını sabitleyebilir ve özel adaptörlerle model kurallarını uygulayabiliriz. Bu akışta iki modül de derleme sırasında üretilen `UserProfile.serializer()` çağrısını kullanıyor. Küçültülmüş JVM testinde R8, `fullName` alanını `a` diye yeniden adlandırdı ve JSON anahtarı `fullName` olarak kaldı. [R8 test sonuçları](#r8-testinde-ne-gördük) · [Gson troubleshooting](https://github.com/google/gson/blob/main/Troubleshooting.md)
- **Navigasyon ile ağ katmanı aynı JSON ayarlarını kullanıyor.** Form ve Detay’daki yardımcılar ile Retrofit’in Kotlinx converter’ı aynı `AppJson` örneğini kullanıyor. [AppJson](core/serialization/src/main/java/com/autumnsun/serialization/JsonExtensions.kt) · [NetworkModule](core/network/src/main/java/com/autumnsun/network/NetworkModule.kt)

Gson’un kendi dokümantasyonu da Kotlin’in non-null tiplerini ve varsayılan constructor argümanlarını desteklemediğini belirtiyor. Mevcut Java modellerinde veya özel `TypeAdapter` kullanan akışlarda geçişi ayrı değerlendirelim. Profil okuma süreleri yakın. Bazı hesap senaryolarında Gson daha hızlı veya daha az bellek ayırıyor. [Gson README](https://github.com/google/gson/blob/main/README.md) · [Ölçüm sonuçları](#ölçüm-sonuçları)

### Gönderici ve alıcı nasıl aynı modeli kullanıyor?

1. **FormFragment** form değerlerinden `UserProfile` oluşturur ve serializer ile JSON üretir. `OpenProfileDetail` olayı bu metni taşır. [FormFragment](feature/form/src/main/java/com/autumnsun/feature/form/FormFragment.kt)
2. **MainActivity** olaydan gelen metni `DetailFragment.newInstance(profileJson)` çağrısına verir. Detay, metni `Bundle` içinde `arg_profile_json` anahtarına yazar. [MainActivity](app/src/main/java/com/autumnsun/serializationmoduler/MainActivity.kt)
3. **DetailFragment** kendi arguments alanından metni okur. `fromJsonOrNull(UserProfile.serializer())` çağrısının dönüş tipi `UserProfile?` olur. Başarılı çözümlemede alanları ekrana bağlar. Eksik ya da geçersiz JSON için hata görünümünü gösterir. [DetailFragment](feature/detail/src/main/java/com/autumnsun/feature/detail/DetailFragment.kt)

```kotlin
// FormFragment
val profileJson = profile.toJson(UserProfile.serializer())

// DetailFragment
val profile: UserProfile? = profileJson.fromJsonOrNull(UserProfile.serializer())
```

**Bu çağrı yolunda `UserProfile` ve içindeki `Address` için modele özel `@Keep` gerekmez.** Serialization plugin’i modellerin bulunduğu `:core:navigator` modülünde iki model için kod üretir. İki fragment aynı `KSerializer<UserProfile>` örneğine koddan doğrudan erişir. Dönüş tipi bu imzadan gelir ve deserialize sırasında yeni bir `UserProfile` oluşturulur. Böylece çağıran kodda `as UserProfile` cast’i gerekmez. JSON anahtarları üretilen serializer’ın descriptor’ında tanımlanır. R8, Kotlin alanının JVM adını `a` yapsa da serializer JSON’da `fullName` kullanır.

| Taşınan değer | Tipi nasıl belirtiriz? |
| --- | --- |
| `UserProfile` | İki uçta `UserProfile.serializer()` |
| `List<UserProfile>` | İki uçta `ListSerializer(UserProfile.serializer())` |
| Generic bir yardımcıdaki `T` | Çağırandan `KSerializer<T>` alıp encode/decode çağrısına ilet |
| Çalışma zamanında seçilen alt tip | Sealed hiyerarşinin serializer’ını kullan veya açık hiyerarşinin alt tiplerini `SerializersModule` içinde kaydet |

Gson’da alan adlarının obfuscation ile değişmesi ve `TypeToken<List<T>>` için generic tip bilgisinin kaybolması ayrı sorunlardır. `@Keep` bazı reflection yollarını koruyabilir. Çalışma zamanında zaten silinmiş bir `T` için somut eleman tipini geri getirmez. Yukarıdaki API’de hangi modelin okunacağı çağrı yerinde bellidir. [Gson troubleshooting](https://github.com/google/gson/blob/main/Troubleshooting.md) · [Kotlin serialization Android/R8 notları](https://github.com/Kotlin/kotlinx.serialization#android)

## R8 testinde ne gördük?

![R8 sonrası modüller arası profil taşıma ve JSON anahtarının korunması](./docs/images/comparison/04-r8-moduller-arasi.png)

| Çıktı | Gözlem | Hangi soruyu yanıtlıyor? |
| --- | --- | --- |
| R8 ile küçültülmüş JVM JAR | `UserProfile → a.e`, `Address → a.b`, `fullName → a`. Test sınıfı JUnit için korundu. Model ve serializer için özel keep kuralı verilmedi. | Sınıf ve alan adları gerçekten değişti mi? |
| Aynı JAR üzerinde çalışan sözleşme testi | Üretilen JSON sabit anahtarlarla karşılaştırıldı. Hem sabit JSON hem Form’un ürettiği metin aynı profile çözüldü. Eksik alanlı `{}` için sonuç `null` oldu. | İki ucun kendi arasında anlaşmasına ek olarak dışarıdan beklenen `fullName` anahtarı da korunuyor mu? |
| Aynı JAR üzerinde 5.000.000 tur | R8 9.5.29 ile küçültülmüş JVM kodunda 5.000.000 encode ve 5.000.000 decode yapıldı. Tüm tur sonuçları başlangıç nesnesine eşitti. | Fragment’ların kullandığı JSON dönüşümü tekrarlandığında tüm alanlar korunuyor mu? |
| Release anahtarıyla imzalanmış Android APK | v2/v3 imza doğrulaması geçti. Gradle release mapping’i `UserProfile → i40` ve `Address → v1` eşlemelerini gösterdi. | Telefona kurulacak pakette de model adları küçültüldü mü? |

JVM sözleşme testi geçti. Gradle, R8 uygulanmış release APK’yı üretti ve v2/v3 imzaları doğrulandı. Çevrimdışı ortamda lint bağımlılığı önbellekte bulunmadığı için release lint adımı bu derlemede atlandı. [Sözleşme testi](comparison/src/test/kotlin/com/autumnsun/comparison/ProfileNavigationTest.kt) · [İmzalı release APK](artifacts/SerializationModuler-release.apk)

**5 milyon turun kapsamı.** Her turda kaynak profil, gerçek Form çağrısındaki `toJson(UserProfile.serializer())` ile yazıldı ve gerçek Detay çağrısındaki `fromJsonOrNull(UserProfile.serializer())` ile okundu. Test iç içe adresi, listeyi, varsayılan değerleri, Türkçe ve tırnaklı metni kapsadı. `createdAt` her turda değişti. `null` veya herhangi bir alan farkı testi durduruyordu. R8 sonrası JUnit koşusunda iki test geçti ve profil döngüsü 3.194 ms sürdü. Bu sayı JVM’deki dönüşüm turu sayısıdır. Android ekran geçişi aşağıdaki emülatör testiyle doğrulandı.

```bash
./gradlew :comparison:test --tests '*ProfileNavigationTest'
```

Bu komut testlerin normal JVM sürümünü çalıştırır. Yukarıdaki küçültme kanıtı, test ve model JAR’ının R8 `--release --classfile` ile işlenip JUnit’in çıkan JAR üzerinde çalıştırıldığı ayrıca yapılan koşudan gelir.

**API 37 emülatör sonucu.** Form → Detay ve Detay → Form geçişleri başarılı. Detay ekranındaki profil alanları ve ham JSON eşleşti. Arka planda süreç sonlandırılıp mevcut görev açıldığında Detay aynı profil ve JSON ile geri yüklendi. Emülatördeki debug sürümüyle yan yana kurulum için `.r8test` uygulama kimliği kullanıldı. Bu paketin `classes.dex` dosyası release APK’dakiyle bayt düzeyinde aynı ve iki paket de aynı release sertifikasıyla imzalı. [Emülatörde test edilen APK](artifacts/SerializationModuler-r8-emulator.apk)

**Sunumda söylenecek sonuç.** “Form, profili JSON olarak gönderiyor. Detay, aynı derleme zamanı serializer’ıyla bu JSON’dan tip güvenli bir `UserProfile` oluşturuyor. R8 model ve alan adlarını değiştirdiğinde JSON anahtarları korundu. Modele özel keep kuralı olmadan küçültülmüş JVM kodunda 5 milyon yazma ve geri okuma turu geçti. İmzalı Android paketiyle de ekran geçişini ve süreç ölümünden sonra geri yüklemeyi doğruladık.”

**Canlı demo.** İmzalı APK’da ad, yaş, şehir ve iki ilgi alanı girip **Detaya gönder**’e bas. Detay’da ham JSON’daki `fullName`, `address` ve `interests` anahtarlarını ve altlarında taşıdıkları değerleri form girdileriyle karşılaştır. Süreç ölümünü ayrıca test etmek için Detay açıkken Home ile uygulamayı arka plana al, `adb shell am kill com.autumnsun.serializationmoduler` çalıştır ve Son Uygulamalar’dan aynı göreve dön. Başarı ölçütü, Detay’ın aynı profil ve ham JSON ile geri açılmasıdır.

**Geçişte** önce bir fragment çiftinin iki ucunu birlikte taşı. Önceki Gson sürümünden kalan argümanlar geri yüklenebiliyorsa aynı JSON anahtarlarını `@SerialName` ile eşle ve eski sürümden kaydedilmiş bir payload ile test et. Aynı sınıfı hâlâ Gson veya başka bir reflection tabanlı bileşen okuyorsa o kullanımın keep ihtiyacını ayrıca kontrol et. Projenin genel consumer kuralları diğer serializer keşif yollarını da kapsıyor.

- [Ölçüm sonuçları](#ölçüm-sonuçları)
- [10–15 dakikalık sunum akışı](#1015-dakikalık-sunum-akışı)
- [Canlı demo komutları](#çalıştırma)
- [Sunum görselleri](#sunum-görselleri)
- [Geçişte kontrol edilecekler](#gsondan-geçiş-kontrol-listesi)

## Projenin modülleri

| Modül | Sunumda gösterilecek akış |
| --- | --- |
| `:app` | [MainActivity](app/src/main/java/com/autumnsun/serializationmoduler/MainActivity.kt) navigasyon olaylarını dinler. [SerializationModulerApp](app/src/main/java/com/autumnsun/serializationmoduler/SerializationModulerApp.kt) Koin’i başlatır. |
| `:core:serialization` | [AppJson ve extension’lar](core/serialization/src/main/java/com/autumnsun/serialization/JsonExtensions.kt) ortak JSON politikasını sağlar. [JsonBigDecimal](core/serialization/src/main/java/com/autumnsun/serialization/BigDecimalSerializer.kt) parasal değerler için dönüşümü tanımlar. |
| `:core:navigator` | [NavigationEvent](core/navigator/src/main/java/com/autumnsun/navigator/NavigationEvent.kt) profil JSON’unu taşır. [UserProfile](core/navigator/src/main/java/com/autumnsun/navigator/model/UserProfile.kt) Form ve Detay ekranlarının ortak modelidir. |
| `:feature:form` ve `:feature:detail` | [Form](feature/form/src/main/java/com/autumnsun/feature/form/FormFragment.kt) `toJson()` ile yazar. [Detay](feature/detail/src/main/java/com/autumnsun/feature/detail/DetailFragment.kt) fragment arguments içindeki JSON’u `fromJsonOrNull(UserProfile.serializer())` ile okur ve ham JSON’u gösterir. |
| `:core:network` | [NetworkModule](core/network/src/main/java/com/autumnsun/network/NetworkModule.kt) Retrofit’in kotlinx.serialization converter’ına aynı `AppJson` örneğini verir. |
| `:feature:todos` | [TodoApi](feature/todos/src/main/java/com/autumnsun/feature/todos/data/remote/TodoApi.kt) DummyJSON’dan [TodosResponse](feature/todos/src/main/java/com/autumnsun/feature/todos/data/model/TodosResponse.kt) döndürür. [Todo](feature/todos/src/main/java/com/autumnsun/feature/todos/data/model/Todo.kt) içindeki `@SerialName("todo")` API alanını `title` ile eşler. |
| `:comparison` | Aynı proje modellerini ve `AppJson` kaynaklarını JVM’de derler. [Demo](comparison/src/main/kotlin/com/autumnsun/comparison/ComparisonDemo.kt), [sözleşme testleri](comparison/src/test/kotlin/com/autumnsun/comparison/SerializationContractTest.kt) ve [benchmark](comparison/src/main/kotlin/com/autumnsun/comparison/SerializationBenchmark.kt) bu modüldedir. Gson bağımlılığı bu modüle aittir. |

Android demosunda önce **Detaya gönder** ile nesne → JSON → nesne akışını, sonra **Todo listesini aç (dummyjson)** ile HTTP yanıtı → Retrofit converter → model akışını göster. Modül karşılaştırması aynı kaynak DTO’larla yerelde çalışır. Android demosu emülatörde veya fiziksel cihazda çalışır. Todos ekranı canlı API’ye bağlanır. Form ve Detay akışı çevrimdışı da gösterilebilir.

## Karşılaştırma

| Konu | Gson | kotlinx.serialization |
| --- | --- | --- |
| Model dönüştürücü | JVM’de varsayılan model adaptörü alanları reflection ile eşler. Kendi `TypeAdapter` veya `TypeAdapterFactory`’ni kaydedebilirsin. | Kotlin compiler plugin’i `@Serializable` modeller için `KSerializer` üretir. Doğrudan `Model.serializer()` kullanılabilir. Retrofit ve bazı generic çağrı yollarında serializer çalışma zamanında bulunabilir. |
| Kurulum | Gson ve ağda gerekiyorsa Retrofit `converter-gson`. Java veya değiştiremediğin JVM modellerinde varsayılan adaptör uygun olabilir. | Açık model sözleşmesi, modelin derlendiği modülde Kotlin sürümüyle uyumlu compiler plugin’i ve JSON runtime bağımlılığı gerekir. |
| Eksik alan ve varsayılan | Adaptöre ve nesnenin nasıl oluşturulduğuna bağlıdır. Örnekte zorunlu constructor parametresi yüzünden no-arg constructor yok. Gson’un varsayılan adaptörü `retries` alanını `0` bırakır. | Eksik `retries` için Kotlin’de tanımlı `3` kullanılır. Varsayılansız zorunlu alan eksikse parse hatası oluşur. |
| Non-null alan ve `null` | Varsayılan reflection yoluyla Kotlin’de `String` olarak bildirilen alana `null` girebilir. Hata alan daha sonra kullanıldığında ortaya çıkabilir. | `AppJson` örneğinde parse sırasında hata verir. Açıkça `null`, eksik anahtar ve varsayılan değer ayrı kontrat durumlarıdır. |
| Eksik nullable alan | Örnekte `null` olur. | `explicitNulls = true` altında alan nullable olsa bile varsayılanı yoksa anahtar beklenir. `= null` veya `explicitNulls = false` davranışı değiştirir. |
| Bilinmeyen anahtar | Varsayılan adaptör yok sayar. | `Json.Default` reddeder. Bu projedeki `AppJson` `ignoreUnknownKeys = true` ile yok sayar. |
| JSON’a yazılan alanlar | Null alanlar varsayılan olarak atlanır, `serializeNulls()` ile yazılır. Modeldeki `retries = 3` alanı yazılır. | `encodeDefaults` varsayılanı `false`. Bu projede `true`, dolayısıyla `retries = 3` yazılır. `explicitNulls` varsayılanı `true`. |
| Anahtar adları ve generic listeler | `@SerializedName`, eski giriş adları için `alternate`, kök `List<Todo>` için `TypeToken<List<Todo>>`. | `@SerialName`, eski giriş adları için `@JsonNames` (deneysel API), kök liste için `decodeFromString<List<Todo>>()` veya `ListSerializer(Todo.serializer())`. |
| Polimorfizm | Alt tipi seçmek için sözleşmedeki discriminator’ı okuyan bir adaptör/factory tanımlanır. | `@Serializable` sealed hiyerarşilerde alt tip desteği hazırdır. Açık hiyerarşilerde alt tipleri `SerializersModule` ile kaydet. Discriminator anahtarını ve alt tip adlarını sözleşmeyle eşle. |
| Özel tip ve format | `BigDecimal` yerleşik adaptörle gelir. Gson JSON odaklıdır. | Bu projede `BigDecimal` için `JsonBigDecimal` kullanılır. Kütüphane Kotlin Multiplatform’dır ve JSON dışında ayrı format modülleri sunar. |
| R8 | Reflection tabanlı alanlar, generic `Signature` ve adaptörlerin release’te nasıl korunduğunu kontrol et. Gson’un paketlediği kurallar ve `@SerializedName` birçok tipik modeli karşılar. | Üretilen descriptor JSON anahtarını taşır. Reflection ile bulunan serializer’lar ve adlandırılmış companion’lar ek dikkat ister. Proje, [consumer kurallarını](core/serialization/consumer-rules.pro) uygulamaya aktarır. |

Gson’un resmî README’si kütüphanenin bakım modunda olduğunu ve Kotlin’e özgü non-null tiplerle varsayılan constructor argümanlarının desteklenmediğini belirtiyor. `kotlinx.serialization` tarafında typed modeller daha belirgin bir JSON sözleşmesi getirirken custom serializer ve eksik alan politikalarının tasarlanması gerekiyor. [Gson README](https://github.com/google/gson/blob/main/README.md) · [Gson troubleshooting](https://github.com/google/gson/blob/main/Troubleshooting.md) · [Kotlin JSON yapılandırması](https://kotlinlang.org/docs/serialization-json-configuration.html) · [Kotlin polimorfizm rehberi](https://github.com/Kotlin/kotlinx.serialization/blob/master/docs/polymorphism.md) · [kotlinx.serialization Android ve R8](https://github.com/Kotlin/kotlinx.serialization#android) · [Retrofit Gson converter](https://square.github.io/retrofit/3.x/converter-gson/retrofit2/converter/gson/GsonConverterFactory.html)

### Sunum görselleri

#### Reflection ve derleme zamanında üretilen serializer

![Gson reflection adaptörü ile Kotlinx compiler plugin çalışma mekanizması](./docs/images/comparison/02-calisma-mekanizmasi.png)

Gson, varsayılan adaptörüyle JVM alanlarını reflection üzerinden eşler. Kotlin derleyici eklentisi `@Serializable` model için serializer üretir. Form ve Detay bu serializer’ı doğrudan geçirir. Retrofit ve bazı generic çağrılarda serializer çalışma zamanında bulunabilir.

#### Nullability, eksik alan ve default değer

![Gson ve AppJson ile Kotlin nullability ve default değer davranışları](./docs/images/comparison/03-kotlin-json-sozlesmesi.png)

Bu görseldeki sonuçlar [SerializationContractTest](comparison/src/test/kotlin/com/autumnsun/comparison/SerializationContractTest.kt) ve aşağıdaki örnek modelin ayarlarına aittir.

### Demoda gösterilecek örnek

`display_name` her iki kütüphanede de `name` alanına eşlenir. Modelde `name: String`, `note: String?` ve `retries: Int = 3` var.

| Sunucu JSON’u | Projedeki `AppJson` | Varsayılan Gson |
| --- | --- | --- |
| `{"display_name":"Deniz","note":null}` | `name=Deniz, note=null, retries=3` | `name=Deniz, note=null, retries=0` |
| `{"note":null}` | `MissingFieldException` | `name=null, note=null, retries=0` |
| `{"display_name":null,"note":null}` | JSON decode hatası | `name=null, note=null, retries=0` |
| `{"display_name":"Deniz"}` | `MissingFieldException` | `note=null` |
| `{"display_name":"Deniz","note":null,"server_v2":true}` | Ek anahtarı atlar, `retries=3` | Ek anahtarı atlar, `retries=0` |

Aynı modeli yazdırdığında `Json.Default` varsayılan `retries` alanını atlar, `AppJson` hem `note:null` hem `retries:3` yazar, Gson varsayılan olarak yalnız `note:null` alanını atlar. `BigDecimal` örneğinde iki yol da `12345678901234567890.1234567890` değerindeki hassasiyeti ve ölçeği korur. Kotlinx tarafındaki proje serializer’ı ham sayı metninden okur ve `toPlainString()` ile yazar. Gson, üslü gösterimi destekler ve bazı büyüklüklerde çıktıda üslü gösterim kullanabilir. Backend tam metin biçimi bekliyorsa bunu ayrı bir sözleşme testiyle doğrula.

## Çalıştırma

Gradle projesi JDK 25’i kullanır. Android akışı için Android SDK 37 kur. Karşılaştırma JVM sürecinde çalışır ve JSON verisini yerelde oluşturur.

```bash
./gradlew :comparison:test :comparison:comparisonDemo
./gradlew :comparison:benchmark --quiet --console=plain
```

Üç ayrı JVM koşusunun CSV örneklerini almak için:

```bash
mkdir -p comparison/build/results
for run in 1 2 3; do
  ./gradlew :comparison:benchmark --quiet --console=plain \
    > "comparison/build/results/benchmark-${run}.csv" || exit 1
done
```

Android uygulamasını Android Studio’dan `:app` ile başlat. Debug ve minify edilmiş release için iki akışı da cihazda dene. Release imzası için mevcut proje ayarları `.env.example` dosyasında. Android yerel testleri için şu komutları kullan.

```bash
./gradlew :core:serialization:testDebugUnitTest :feature:todos:testDebugUnitTest
```

## Ölçüm sonuçları

Bu akıştaki 205 baytlık profilde Kotlinx ve Gson decode medyanları sırasıyla 0,576 ve 0,592 µs oldu. İki uçta aynı JSON anahtarlarının korunmasını yukarıdaki R8 testi doğruluyor. Aşağıdaki masaüstü JVM ölçümleri, geçişin süre ve bellek maliyetini değerlendirmek için kullanılır.

### Performans karşılaştırması (encode / decode)

![Proje benchmark verileriyle Gson ve Kotlinx encode ve decode süre karşılaştırması](./docs/images/comparison/05-performans-sure.png)

### Heap tahsisi karşılaştırması (B/op)

![Proje benchmark verileriyle Gson ve Kotlinx işlem başına heap tahsisi](./docs/images/comparison/06-performans-tahsis.png)

Çubuklar, her ölçümde `(Kotlinx / Gson − 1) × 100` ile hesaplanan yüzde farkını gösterir. Sola uzanan çubuk Kotlinx’in daha düşük değerini gösterir. Her grafikte çubuklar ortak bir yüzde ölçeği kullanır. Ham süreler ve tahsis miktarları tablodadır. Ölçümler masaüstü JVM’de alındı. [Ham benchmark CSV’si](comparison/results/macos-arm64-jdk25.csv)

**4 Aralık 2026** · Apple M4 Pro, macOS 27.0.1 arm64 · Homebrew OpenJDK 25.0.2 / HotSpot, G1, 512 MiB sabit heap · Kotlin 2.4.21, kotlinx.serialization 1.13.0, Gson 2.13.2.

**10 veri senaryosu, 19 payload/işlem çifti, 3 ayrı JVM ve 798 ölçüm penceresi.** Isınma hariç toplam **66.872.000** JSON dönüşümü sayıldı.

| Veri ailesi | Boyutlar ve içerik |
| --- | --- |
| Profil | Projenin gerçek `UserProfile` modeli. Adres nesnesi ve ilgi alanı listesi içerir. |
| Todo | Projenin gerçek `TodosResponse` modeli. 1, 30, 300, 1.000 ve 3.000 öğeli sentetik listeler, Türkçe metin ve dört alanlı Todo kayıtları. |
| Hesap | Karşılaştırma için üretilen 30 ve 300 hesap. Her hesapta iki `BigDecimal` bakiye alanı ve üç hareket. Hareketlerin tutarı da `BigDecimal`. |
| Null ağırlıklı hesap | Aynı 300 hesap ve 900 hareket. 200 kullanılabilir bakiye alanı ve 600 hareket notu açıkça `null`. |
| Bilinmeyen anahtarlı Todo | Aynı 300 Todo girdisinin tepesine `serverMetadata: "v2"` eklenir. İki kütüphane de gelen ek alanı atlayıp aynı modeli üretir. Bu senaryo decode ölçer. |

`µs/op` ve `B/op` sütunları 21 ölçüm turunun medyanıdır. Süredeki parantezler üç JVM koşusunun medyan aralığıdır. **Δ = (Kotlinx / Gson − 1) × 100**. Eksi değer, Kotlinx tarafında daha düşük süre veya tahsis gösterir. Bir işlem, tek profilin ya da tüm liste zarfının dönüşümüdür.

| Payload | İşlem | UTF-8 B | Kotlinx µs/op | Gson µs/op | Kotlinx B/op | Gson B/op | Δ süre | Δ tahsis |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Profil | Encode | 205 | 0,199 (0,196–0,200) | 0,427 (0,421–0,433) | 912 | 2.192 | −%53,4 | −%58,4 |
| Profil | Decode | 205 | 0,576 (0,552–0,579) | 0,592 (0,584–0,596) | 1.368 | 3.736 | −%2,8 | −%63,4 |
| 1 Todo | Encode | 137 | 0,151 (0,147–0,153) | 0,413 (0,404–0,416) | 784 | 1.656 | −%63,3 | −%52,7 |
| 1 Todo | Decode | 137 | 0,461 (0,451–0,465) | 0,486 (0,480–0,489) | 1.104 | 3.400 | −%5,1 | −%67,5 |
| 30 Todo | Encode | 3.030 | 2,582 (2,490–2,664) | 5,233 (5,150–5,279) | 10.416 | 30.208 | −%50,7 | −%65,5 |
| 30 Todo | Decode | 3.030 | 5,845 (5,828–5,932) | 6,820 (6,662–6,891) | 15.360 | 16.552 | −%14,3 | −%7,2 |
| 300 Todo | Encode | 30.520 | 23,279 (22,581–24,034) | 48,561 (48,232–48,870) | 101.800 | 261.512 | −%52,1 | −%61,1 |
| 300 Todo | Decode | 30.520 | 52,645 (51,360–52,729) | 65,155 (64,401–65,232) | 149.088 | 143.840 | −%19,2 | +%3,6 |
| 1.000 Todo | Encode | 102.138 | 78,157 (74,656–78,667) | 158,769 (158,651–159,018) | 339.760 | 975.096 | −%50,8 | −%65,2 |
| 1.000 Todo | Decode | 102.138 | 172,419 (170,248–174,248) | 215,084 (211,431–217,157) | 495.568 | 476.112 | −%19,8 | +%4,1 |
| 3.000 Todo | Encode | 310.752 | 231,537 (221,990–234,780) | 467,921 (465,950–468,711) | 1.031.592 | 2.338.352 | −%50,5 | −%55,9 |
| 3.000 Todo | Decode | 310.752 | 509,036 (504,626–510,714) | 643,478 (632,484–648,106) | 1.490.784 | 1.430.512 | −%20,9 | +%4,2 |
| 30 hesap | Encode | 6.799 | 12,353 (12,273–13,031) | 11,926 (11,880–11,954) | 41.968 | 53.648 | +%3,6 | −%21,8 |
| 30 hesap | Decode | 6.799 | 27,370 (26,371–27,688) | 26,295 (25,695–26,385) | 68.536 | 55.480 | +%4,1 | +%23,5 |
| 300 hesap | Encode | 68.894 | 121,875 (118,465–125,515) | 112,385 (111,372–112,761) | 419.680 | 461.936 | +%8,4 | −%9,1 |
| 300 hesap | Decode | 68.894 | 250,333 (240,210–254,911) | 253,851 (249,953–255,780) | 685.000 | 536.800 | −%1,4 | +%27,6 |
| 300 hesap · null ağırlıklı | Encode | 60.366 | 110,001 (109,465–112,851) | 109,119 (108,936–109,187) | 370.496 | 447.280 | +%0,8 | −%17,2 |
| 300 hesap · null ağırlıklı | Decode | 60.366 | 218,702 (216,219–220,739) | 229,600 (228,422–231,793) | 587.400 | 450.224 | −%4,7 | +%30,5 |
| 300 Todo · ek anahtar | Decode | 30.542 | 53,003 (52,683–53,257) | 65,456 (64,626–65,722) | 149.192 | 143.896 | −%19,0 | +%3,7 |

### Sunumda sonuçları nasıl okumalı?

- **Basit DTO ve büyük liste.** 3.000 Todo için Kotlinx ve Gson sırasıyla encode’da **231,5 ve 467,9 µs**, decode’da **509,0 ve 643,5 µs** sürdü. Kotlinx aynı listenin decode aşamasında yaklaşık **%4,2 daha fazla** heap tahsis etti.
- **İç içe hesap modeli.** 300 hesabın encode medyanı Kotlinx’te **121,9 µs**, Gson’da **112,4 µs**. Decode tahsisi sırasıyla **685.000 ve 536.800 B/op**, yaklaşık **%27,6 fark**. Bu ölçüm, [projedeki BigDecimal serializer’ını](core/serialization/src/main/java/com/autumnsun/serialization/BigDecimalSerializer.kt) da içerir. Hesap modeli, iç içe nesneler ve ondalık dönüşüm birlikte ölçüldü.
- **Null ağırlıklı hesap.** Dolu ve null ağırlıklı varyant aynı sayıda hesap ve hareket içerir. Null ağırlıklı varyant daha kısa JSON üretir ve daha az ondalık değer çözümler. İki varyant arasındaki fark bu etkenlerin toplamını gösterir.
- **Bilinmeyen alan.** Tek bir üst düzey anahtar eklendiğinde 300 Todo decode medyanı Kotlinx’te **52,6 → 53,0 µs**, Gson’da **65,2 → 65,5 µs** oldu. Bu karşılaştırma tek kısa alan için geçerlidir.

[798 ham ölçüm satırı](comparison/results/macos-arm64-jdk25.csv). CSV her ölçüm penceresindeki dönüşüm sayısını, payload boyutunu, ortalama ns/op ve B/op değerlerini içerir. Tablodaki aralık üç JVM koşusundan gelen medyanların en küçüğü ile en büyüğüdür. Tur ortalamalarından tekil işlemlerin p95 veya p99 gecikmesi çıkarılamaz.

### Nasıl ölçtük?

- **Eşit iş.** Decode için iki kütüphane aynı JSON metnini alır. Encode için aynı nesne kullanılır. Her iki çıktının yapısal eşitliği, UTF-8 byte sayısı ve ortak girdinin aynı modele çözümlendiği ölçümden önce kontrol edilir. Hesap fixture’ında bu doğrulama `BigDecimal` ölçeğini de kapsar.
- **Yapılandırma.** Kotlinx tarafında `AppJson` ve doğrudan verilen `KSerializer` kullanılır. Gson tarafında `serializeNulls()`, `disableHtmlEscaping()` ve `Todo.title → todo` eşlemesi var. Fixture ve kütüphane örnekleri önceden hazırlanır. Gson adaptörleri ısınma öncesinde önbelleğe girer.
- **Ölçüm.** JVM başına her kütüphane ve senaryo için 5 ısınma ve 7 ölçüm turu. Tek thread, en az 125 ms pencere, 32 işlemde bir zaman kontrolü. Sıra turlar arasında döner. JVM optimizasyonunun sonucu atmasını engellemek için her dönüşümde çıktı volatile alana yazılır. Bu yazım ve döngü maliyeti iki tarafta da dahildir.
- **Tahsis.** `B/op` ölçüm thread’inin tahmini heap tahsisidir. Kalıcı heap veya süreçte görülen en yüksek bellek kullanımı farklı metriklerdir. Sayaç JVM’de desteklenmiyorsa CSV’de tahsis alanı boş kalır. [JDK ThreadMXBean](https://docs.oracle.com/en/java/javase/25/docs/api/jdk.management/com/sun/management/ThreadMXBean.html)
- **Kapsam.** Sıcak masaüstü JVM’sinde String ↔ nesne dönüşümü ölçüldü. Ağ, Retrofit, Android ART, R8, cold start, GC duraklama profili ve parse hata yolu ayrı ölçümler gerektirir. Android cihazı için aynı fixture’lar release’e yakın koşullarda Jetpack Microbenchmark ile tekrar çalıştırılabilir. [Jetpack Microbenchmark](https://developer.android.com/topic/performance/benchmarking/microbenchmark-overview)

**Doğrulama.** 30 JVM testi ve konsol demosu geçti. Çalışma ortamı Gradle’ın yerel kilit soketini engellediği için benchmark kaynakları aynı sürümlerle doğrudan Kotlin/JVM derleyicisiyle derlendi. Gradle görevleri ve Android release akışı bu çalıştırmada doğrulanamadı.

## 10–15 dakikalık sunum akışı

| Süre | Göster | Konuşma notu |
| --- | --- | --- |
| 0–2 dk | Form → Detay | “R8 alan adını değiştirirse JSON’da hangi anahtar kalacak? İki ekran aynı sürümde anlaşsa bile eski arguments okunabilecek mi?” |
| 2–5 dk | Gson ve Kotlinx çağrılarını karşılaştır | “Gson reflection ile okunan alanlarda kararlı adlara, generic listelerde somut eleman tipine ihtiyaç duyar. Burada `UserProfile.serializer()` iki uçta da tipe doğrudan bağlanıyor.” |
| 5–8 dk | Mapping ve `ProfileNavigationTest` | “JVM alanı `a` adını aldı. Test JSON’da hâlâ `fullName` bekliyor. İç içe adres, liste ve profil birlikte geri okunuyor.” |
| 8–11 dk | İmzalı APK’da canlı demo | “Formdaki şehir ve ilgi alanlarını Detay ekranıyla karşılaştıralım. Ekranda hem okunan model hem de gerçekten taşınan JSON var.” |
| 11–12 dk | Profil benchmark satırı | “Tek profil decode süresi iki kütüphanede yakın. Bu geçişi seçmemizin gerekçesi, R8 altında JSON sözleşmesini modele özel keep kurallarından bağımsız doğrulayabilmek.” |
| 12–15 dk | Geçiş kararı | “Bir fragment çiftini seçelim. Eski payload, minify edilmiş release ve geri yükleme testleri geçince aynı DTO’nun diğer kullanımlarını inceleyip gereksiz keep kuralını kaldıralım.” |

### Takımdan gelebilecek sorular

- **Retrofit converter değişince model değişmeden çalışır mı?** Model sözleşmeye göre hazırsa çalışabilir. Gson anotasyonları ve adaptörleri Kotlinx tarafından okunmaz. Model plugin’i, `@Serializable`, alan adları, generic tipler ve custom serializer’lar kontrol edilir.
- **Backend yeni bir alan eklerse sorun olur mu?** Bu projede `AppJson.ignoreUnknownKeys = true`. Mevcut modelde bilinmeyen anahtar atlanır. Bu ayar zorunlu alan eksikliğini veya geçersiz tipleri düzeltmez.
- **`String?` yazmak neden yeterli olmadı?** `String?` alanın `null` olmasına izin verir. `= null` yoksa `explicitNulls = true` altında JSON’da anahtarın bulunması gerekir.
- **Kotlinx için keep kuralları tamamen kalkıyor mu?** Kullanılan serializer keşif yoluna ve R8 konfigürasyonuna bağlı. Bu projede prebuilt modeller ve generic extension’lar için mevcut consumer kuralları var, release build ve gerçek ekran akışıyla kontrol edilir.
- **Tek bir benchmark sonucuyla hangisini seçmeliyiz?** Çok modüllü Kotlin DTO’larında kararın önemli girdileri sözleşme davranışı, custom tipler ve release uyumluluğu. Sık kullanılan Android akışında performansı etkileyen payload’ı gerçek cihaz üzerinde ölçmek ayrıca anlamlıdır.

## Gson’dan geçiş kontrol listesi

1. Aynı modeli gönderen ve alan fragment’ları, arguments anahtarını ve mevcut Gson adaptörlerini bul. Eski release’in ürettiği örnek JSON’u regresyon testi için sakla.
2. Modelin modülünde serialization plugin’ini etkinleştir. Modeli ve iç içe DTO’ları `@Serializable` yap. Eski JSON anahtarı Kotlin alan adından farklıysa `@SerialName` ile koru. Eksik alanlar, null değerler ve eski adlar için uyumluluğu test et.
3. Gönderici ve alıcıyı birlikte taşı. İki tarafta aynı serializer’ı kullan, generic yardımcıya somut `KSerializer<T>` geçir. Fragment arguments anahtarını koru.
4. Release mapping’de ad değişimini, sabit JSON örneğinde anahtarları ve cihazda süreç ölümünden sonra Detay’ın geri yüklenmesini doğrula.
5. DTO’yu kullanan diğer Gson, Retrofit veya reflection yollarını tara. İhtiyacı biten modele özel `@Keep` ya da keep kuralını kaldırıp minify edilmiş release testlerini tekrar çalıştır.

### Form → Detay geçişi

![Form ve Detay ekranlarını birlikte taşıma ve release doğrulama adımları](./docs/images/comparison/07-gecis-karari.png)

Diğer modüllere geçmeden önce eski Gson JSON’unu küçültülmüş release’te okutalım ve süreç ölümünden sonra Detay’ın profili geri yüklediğini doğrulayalım. Özel tipleri kullanan akışlarda JSON sözleşmesini ayrı test edelim.

### Görselleri yeniden üretme

Yedi görsel [docs/images/comparison](./docs/images/comparison/) altında 1600 × 900 PNG olarak bulunuyor. Benchmark grafikleri CSV’deki ham ölçümlerin medyanlarını kullanıyor. macOS’ta proje kökünden şu komutu çalıştır:

```bash
swift docs/tools/generate-comparison-graphics.swift
```

[Üretim scripti](docs/tools/generate-comparison-graphics.swift) · [Ham ölçümler](comparison/results/macos-arm64-jdk25.csv)
