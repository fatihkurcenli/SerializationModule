package com.autumnsun.network

import android.util.Log
import com.autumnsun.serialization.AppJson
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.koin.core.module.Module
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Ağ katmanının Koin modülü: [Json], [OkHttpClient] ve [Retrofit] uygulama boyunca tek instance (`single`) olarak yaşar.
 *
 * Feature modülleri OkHttp/converter ayrıntılarını bilmez; kendi API arayüzlerini bu Retrofit'ten üretir:
 * `single<TodoApi> { get<Retrofit>().create() }`
 *
 * @param baseUrl API'deki göreli yolların (ör. `@GET("todos")`) ekleneceği adres; `/` ile bitmeli.
 * @param enableLogging true ise istek/yanıt gövdeleri (ham JSON) Logcat'e `OkHttp` etiketiyle yazılır.
 *   Release'te kapalı olmalı.
 */
fun networkModule(baseUrl: String, enableLogging: Boolean): Module = module {
    // toJson()/fromJson() ile Retrofit aynı kuralları (ör. ignoreUnknownKeys) kullansın diye tek Json.
    single<Json> { AppJson }

    single<OkHttpClient> {
        OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .apply {
                if (enableLogging) {
                    val logging = HttpLoggingInterceptor { message -> Log.d(LOG_TAG, message) }
                    logging.level = HttpLoggingInterceptor.Level.BODY
                    addInterceptor(logging)
                }
            }
            .build()
    }

    single<Retrofit> {
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(get())
            // Yanıt gövdesini (JSON) API metodunun dönüş tipine kotlinx.serialization çevirir.
            // Retrofit dönüş tipine bakar, o tipin derleme zamanında üretilmiş serializer'ını bulur ve onunla parse eder.
            .addConverterFactory(get<Json>().asConverterFactory(JSON_MEDIA_TYPE.toMediaType()))
            .build()
    }
}

private const val TIMEOUT_SECONDS = 15L
private const val LOG_TAG = "OkHttp"
private const val JSON_MEDIA_TYPE = "application/json"
