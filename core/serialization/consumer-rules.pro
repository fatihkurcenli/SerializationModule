# =====================================================================================================
# :core:serialization consumer keep kuralları
# consumerProguardFiles ile bu modüle bağımlı her uygulamanın R8 çalıştırmasına otomatik eklenir.
#
# Neden gerekli?
# toJson()/fromJson() inline + reified olduğu için çağıran modülün (ör. :feature:form) içine açılır.
# O modülde serialization plugin'i yoksa serializer derleme zamanında bağlanmaz, runtime'da reflection ile bulunur:
#   typeOf<T>() -> serializer(KType) -> T.class.getDeclaredField("Companion") -> Companion.serializer()
# R8 bu alanı/metodu "kimse çağırmıyor" diye silerse veya adını değiştirirse release'te geçiş şu hatayla kırılır:
#   SerializationException: Serializer for class '...' is not found.
#
# kotlinx-serialization jar'ı da benzer kurallar getirir. Bunlar projenin kendi kopyasıdır; dış bağımlılık
# kuralları yoksayılsa bile (optimization.keepRules.ignoreFrom...) serileştirmeyi çalışır tutar.
# Not: JSON anahtarları ("fullName" vb.) plugin'in ürettiği descriptor'da string olarak durur; R8 alan adlarını
# karıştırsa bile JSON değişmez. Bu yüzden model alanları için ayrıca keep kuralı gerekmez.
# =====================================================================================================

# @Serializable sınıfların `Companion` alanını adıyla koru (reflection ile bu adla aranıyor).
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    static ** Companion;
}

# @Serializable sınıfların companion'ındaki `serializer()` metodunu adıyla koru.
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}

# @Serializable `object`'lerde `INSTANCE` alanını ve `serializer()` metodunu koru.
-if @kotlinx.serialization.Serializable class ** {
    public static ** INSTANCE;
}
-keepclassmembers class <1> {
    public static <1> INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}

# R8 full mode sınıflardaki anotasyonları siler. @Serializable runtime'da okunabilsin diye sınıfı
# (küçültme, optimizasyon ve isim karıştırmaya izin vererek) tut.
-if @kotlinx.serialization.Serializable class **
-keep, allowshrinking, allowoptimization, allowobfuscation, allowaccessmodification class <1>

# @Serializable / @Polymorphic gibi runtime'da okunan anotasyonları koru.
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
