package com.autumnsun.feature.todos.data.remote

import com.autumnsun.feature.todos.data.model.TodosResponse
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * dummyjson todos uç noktasının Retrofit tanımı (bkz. https://dummyjson.com/docs/todos).
 *
 * Gövde yazılmaz: Retrofit implementasyonu runtime'da üretir. Dönüş tipi ([TodosResponse]) converter'a
 * "yanıtı bu tipe parse et" demektir.
 */
internal interface TodoApi {

    /** Sayfalı liste, ör. `GET https://dummyjson.com/todos?limit=20&skip=40` */
    @GET("todos")
    suspend fun getTodos(
        @Query("limit") limit: Int,
        @Query("skip") skip: Int,
    ): TodosResponse
}
