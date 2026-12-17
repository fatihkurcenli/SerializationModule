package com.autumnsun.feature.todos.ui

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.autumnsun.feature.todos.R
import com.autumnsun.feature.todos.data.model.Todo
import com.autumnsun.feature.todos.databinding.ItemTodoBinding

internal class TodoAdapter : ListAdapter<Todo, TodoAdapter.TodoViewHolder>(TodoDiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TodoViewHolder =
        TodoViewHolder(ItemTodoBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: TodoViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class TodoViewHolder(private val binding: ItemTodoBinding) : RecyclerView.ViewHolder(binding.root) {

        fun bind(todo: Todo) {
            val context = binding.root.context
            binding.textTitle.text = todo.title
            // Tamamlanan todo'ların başlığı üstü çizili gösterilir.
            binding.textTitle.paintFlags = if (todo.completed) {
                binding.textTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                binding.textTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }
            val status = context.getString(
                if (todo.completed) R.string.todos_status_completed else R.string.todos_status_pending
            )
            binding.textMeta.text = context.getString(R.string.todos_item_meta, todo.id, todo.userId, status)
        }
    }

    private object TodoDiffCallback : DiffUtil.ItemCallback<Todo>() {
        override fun areItemsTheSame(oldItem: Todo, newItem: Todo): Boolean = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Todo, newItem: Todo): Boolean = oldItem == newItem
    }
}
