package com.autumnsun.feature.todos.di

import com.autumnsun.feature.todos.data.TodoRepository
import com.autumnsun.feature.todos.data.TodoRepositoryImpl
import com.autumnsun.feature.todos.data.remote.TodoApi
import com.autumnsun.feature.todos.ui.TodosViewModel
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.create

/**
 * Todos feature'ının Koin modülü. [Retrofit]'i `:core:network`'teki `networkModule` sağlar; burada sadece
 * feature'ın kendi parçaları tanımlanır. Koin bunları constructor parametrelerinin tiplerine bakarak bağlar:
 *
 * `Retrofit → TodoApi → TodoRepositoryImpl (TodoRepository olarak) → TodosViewModel`
 */
val todosModule = module {
    // Retrofit arayüzün implementasyonunu runtime'da üretir; uygulama boyunca tek instance yeter.
    single<TodoApi> { get<Retrofit>().create() }

    // singleOf: constructor'ı Koin çağırır, parametresini (TodoApi) graph'tan kendisi bulur.
    // bind: ViewModel somut sınıfı değil TodoRepository arayüzünü istediği için o tip altında da kaydedilir.
    singleOf(::TodoRepositoryImpl) { bind<TodoRepository>() }

    // viewModelOf: Fragment'taki `by viewModel()` bu tanımdan, ekranın ViewModelStore'una bağlı bir instance alır;
    // rotasyonda yeniden oluşturulmaz.
    viewModelOf(::TodosViewModel)
}
