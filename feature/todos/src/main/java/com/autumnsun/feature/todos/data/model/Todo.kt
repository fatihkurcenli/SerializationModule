package com.autumnsun.feature.todos.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * dummyjson'daki tek bir todo:
 * ```
 * {"id":1,"todo":"Do something nice for someone you care about","completed":false,"userId":152}
 * ```
 * `@Serializable` sayesinde serialization plugin'i derleme zamanında `Todo.serializer()` üretir;
 * Retrofit converter'ı JSON'u bu serializer ile nesneye çevirir.
 */
@Serializable
data class Todo(
    val id: Int,
    // JSON anahtarı "todo"; Kotlin tarafında `todo.todo` yerine daha anlamlı bir isim için @SerialName ile eşleniyor.
    @SerialName("todo") val title: String,
    val completed: Boolean,
    val userId: Int,
)
