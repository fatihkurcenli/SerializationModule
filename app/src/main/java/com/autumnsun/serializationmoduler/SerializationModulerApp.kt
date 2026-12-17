package com.autumnsun.serializationmoduler

import android.app.Application
import com.autumnsun.feature.todos.di.todosModule
import com.autumnsun.network.networkModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

/**
 * Koin'i uygulama açılışında bir kez başlatır. Navigasyondaki gibi hangi modüllerin graph'a gireceğine
 * yalnızca app modülü karar verir; feature'lar sadece kendi `module { }` tanımlarını sunar.
 */
class SerializationModulerApp : Application() {

    override fun onCreate() {
        super.onCreate()
        startKoin {
            // Hangi tanımın ne zaman oluşturulduğunu Logcat'e yazar ("[Koin]" etiketi); sadece debug'da.
            if (BuildConfig.DEBUG) androidLogger()
            androidContext(this@SerializationModulerApp)
            modules(
                networkModule(baseUrl = DUMMY_JSON_BASE_URL, enableLogging = BuildConfig.DEBUG),
                todosModule,
            )
        }
    }

    private companion object {
        const val DUMMY_JSON_BASE_URL = "https://dummyjson.com/"
    }
}
