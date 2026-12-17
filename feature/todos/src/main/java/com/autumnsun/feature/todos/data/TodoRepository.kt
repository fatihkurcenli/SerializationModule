package com.autumnsun.feature.todos.data

import com.autumnsun.feature.todos.data.model.TodosResponse
import com.autumnsun.feature.todos.data.remote.TodoApi

/**
 * UI katmanının todo verisine eriştiği kapı. ViewModel bu arayüzü ister, implementasyonu Koin verir;
 * böylece testte ağa çıkmayan sahte bir repository verilebilir.
 */
interface TodoRepository {

    /**
     * @throws java.io.IOException Sunucuya ulaşılamazsa.
     * @throws retrofit2.HttpException Sunucu 2xx dışında bir kod dönerse.
     * @throws kotlinx.serialization.SerializationException Yanıt JSON'u modele uymazsa.
     */
    suspend fun getTodos(limit: Int, skip: Int): TodosResponse
}

internal class TodoRepositoryImpl(private val api: TodoApi) : TodoRepository {

    override suspend fun getTodos(limit: Int, skip: Int): TodosResponse = api.getTodos(limit = limit, skip = skip)
}
