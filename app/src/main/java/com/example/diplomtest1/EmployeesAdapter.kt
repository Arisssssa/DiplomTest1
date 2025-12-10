package com.example.diplomtest1

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class EmployeesAdapter(
    private val employees: List<Employee>,
    private val userRoleId: Int,
    private val onCardClick: (Employee) -> Unit
) : RecyclerView.Adapter<EmployeesAdapter.EmployeeViewHolder>() {

    class EmployeeViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val cardView: LinearLayout = view.findViewById(R.id.cardEmployee)
        val tvEmployeeName: TextView = view.findViewById(R.id.tvEmployeeName)
        val tvEmployeePhone: TextView = view.findViewById(R.id.tvEmployeePhone)
        val tvEmployeeStatus: TextView = view.findViewById(R.id.tvEmployeeStatus)
        val tvEmployeeCreatedAt: TextView = view.findViewById(R.id.tvEmployeeCreatedAt)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EmployeeViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_employee, parent, false)
        return EmployeeViewHolder(view)
    }

    override fun onBindViewHolder(holder: EmployeeViewHolder, position: Int) {
        val item = employees[position]

        holder.tvEmployeeName.text = "${item.lastName} ${item.firstName} ${item.middleName.orEmpty()}"
        holder.tvEmployeePhone.text = item.phone ?: "Без телефона"
        holder.tvEmployeeStatus.text = item.status ?: "Не указано"

        // Временная дата создания — если нет поля created_at в таблице, можно убрать
        // Если есть — используй как в ObjectsListActivity
        holder.tvEmployeeCreatedAt.text = "Добавлен: ${item.birthDate ?: "не указано"}"

        holder.cardView.setOnClickListener {
            onCardClick(item)
        }
    }

    override fun getItemCount() = employees.size
}