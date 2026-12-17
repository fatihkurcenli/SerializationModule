package com.autumnsun.feature.todos.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.autumnsun.feature.todos.data.TodoRepository
import com.autumnsun.feature.todos.data.model.Todo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Todo listesi ekranının durumu.
 *
 * @property todos Şimdiye kadar yüklenen sayfalar, sırayla.
 * @property total Sunucudaki toplam kayıt; ilk yanıt gelene kadar null.
 * @property isLoading Bir sayfa isteği sürüyor.
 * @property error Son isteğin hatası; yeni istek başlayınca temizlenir.
 */
data class TodosUiState(
    val todos: List<Todo> = emptyList(),
    val total: Int? = null,
    val isLoading: Boolean = false,
    val error: Throwable? = null,
) {
    val endReached: Boolean get() = total != null && todos.size >= total
}

/**
 * dummyjson'dan todo'ları [PAGE_SIZE]'lık sayfalarla çeker.
 * [repository]'yi Koin verir (bkz. `todosModule` → `viewModelOf(::TodosViewModel)`).
 */
class TodosViewModel(private val repository: TodoRepository) : ViewModel() {

    private val _state = MutableStateFlow(TodosUiState())
    val state: StateFlow<TodosUiState> = _state.asStateFlow()

    init {
        loadNextPage()
    }

    /**
     * Sıradaki sayfayı ister; hata sonrası "Tekrar dene" de bunu çağırır (aynı `skip` ile yeniden dener).
     * Zaten yükleniyorsa veya tüm kayıtlar geldiyse bir şey yapmaz.
     */
    fun loadNextPage() {
        val current = _state.value
        if (current.isLoading || current.endReached) return
        _state.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            try {
                val page = repository.getTodos(limit = PAGE_SIZE, skip = current.todos.size)
                _state.update {
                    it.copy(todos = it.todos + page.todos, total = page.total, isLoading = false)
                }
            } catch (e: CancellationException) {
                // Ekran kapanınca viewModelScope iptal olur; bu bir hata değil, yukarı iletilmeli.
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, error = e) }
            }
        }
    }

    companion object {
        const val PAGE_SIZE = 20
    }
}
