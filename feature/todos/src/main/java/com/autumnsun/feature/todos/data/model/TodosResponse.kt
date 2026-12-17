package com.autumnsun.feature.todos.data.model

import kotlinx.serialization.Serializable

/**
 * `GET /todos?limit=..&skip=..` yanıtının zarfı:
 * ```
 * {"todos":[{...},{...}],"total":254,"skip":0,"limit":30}
 * ```
 * @property total Sunucudaki toplam todo sayısı.
 * @property skip Bu sayfadan önce atlanan kayıt sayısı.
 * @property limit Bu sayfada dönen kayıt sayısı; son sayfada istenenden az olabilir.
 */
@Serializable
data class TodosResponse(
    val todos: List<Todo>,
    val total: Int,
    val skip: Int,
    val limit: Int,
)
