package com.example.diplomtest1

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.diplomtest1.databinding.ItemUserBinding
import com.example.diplomtest1.model.Users  // ← Обрати внимание: Users

class UsersAdapter(
    private val users: MutableList<Users>,  // ← Изменено: Users
    private val userRoleId: Int,
    private val onItemClick: (Users) -> Unit  // ← Изменено: Users
) : RecyclerView.Adapter<UsersAdapter.UserViewHolder>() {

    inner class UserViewHolder(private val binding: ItemUserBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(user: Users) {
            binding.tvLogin.text = user.login
            binding.tvEmail.text = user.email
            binding.tvPhone.text = user.phone ?: "—"
            binding.tvRole.text = when (user.roleId) {
                1 -> "Администратор"
                2 -> "Менеджер"
                3 -> "Охранник"
                else -> "Неизвестно"
            }
            binding.tvCreatedAt.text = user.createdAt ?: "—"

            // Отображаем ФИО сотрудника, если привязан
            if (!user.employeeFio.isNullOrEmpty()) {
                binding.tvEmployeeFio.text = "Сотрудник: ${user.employeeFio}"
                binding.tvEmployeeFio.visibility = View.VISIBLE
            } else {
                binding.tvEmployeeFio.visibility = View.GONE
            }

            itemView.setOnClickListener {
                if (userRoleId == 1 || userRoleId == 2) {
                    onItemClick(user)
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UserViewHolder {
        val binding = ItemUserBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return UserViewHolder(binding)
    }

    override fun onBindViewHolder(holder: UserViewHolder, position: Int) {
        holder.bind(users[position])
    }

    override fun getItemCount() = users.size
}