package com.autumnsun.feature.todos.ui

import android.os.Bundle
import android.view.View
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.autumnsun.feature.todos.R
import com.autumnsun.feature.todos.databinding.FragmentTodosBinding
import com.autumnsun.navigator.NavigationEvent
import com.autumnsun.navigator.NavigatorViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import org.koin.androidx.viewmodel.ext.android.viewModel
import retrofit2.HttpException
import java.io.IOException

/**
 * dummyjson'dan çekilen todo'ları listeler.
 *
 * [TodosViewModel]'i Koin kurar: `by viewModel()` → `viewModelOf(::TodosViewModel)` tanımı → constructor'daki
 * `TodoRepository` → `TodoApi` → `Retrofit` zinciri graph'tan çözülür. Fragment bu zinciri hiç bilmez.
 */
class TodosFragment : Fragment(R.layout.fragment_todos) {

    private val viewModel: TodosViewModel by viewModel()
    private val navigator: NavigatorViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentTodosBinding.bind(view)
        val adapter = TodoAdapter()

        binding.recyclerTodos.adapter = adapter
        binding.toolbar.setNavigationOnClickListener { navigator.navigate(NavigationEvent.Back) }
        binding.buttonLoadMore.setOnClickListener { viewModel.loadNextPage() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { binding.render(it, adapter) }
            }
        }
    }

    private fun FragmentTodosBinding.render(state: TodosUiState, adapter: TodoAdapter) {
        adapter.submitList(state.todos)
        toolbar.subtitle = state.total?.let { getString(R.string.todos_count, state.todos.size, it) }
        progress.isInvisible = !state.isLoading

        textError.isVisible = state.error != null
        textError.text = state.error?.let(::errorMessage)

        // Hata varsa aynı sayfa tekrar denenir, yoksa sıradaki sayfa istenir; ikisi de loadNextPage().
        buttonLoadMore.isVisible = state.error != null || (state.todos.isNotEmpty() && !state.endReached)
        buttonLoadMore.isEnabled = !state.isLoading
        buttonLoadMore.setText(
            if (state.error != null) R.string.todos_button_retry else R.string.todos_button_load_more
        )
    }

    private fun errorMessage(error: Throwable): String = when (error) {
        is IOException -> getString(R.string.todos_error_network)
        is HttpException -> getString(R.string.todos_error_http, error.code())
        // JSON gelen modele uymuyorsa (zorunlu alan eksik, tip yanlış...) kotlinx.serialization bunu atar.
        is SerializationException -> getString(R.string.todos_error_parse, error.message.orEmpty())
        else -> getString(R.string.todos_error_unknown, error.message ?: error.javaClass.simpleName)
    }
}
