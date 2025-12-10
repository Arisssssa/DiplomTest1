// ShiftsAdapter.kt
package com.example.diplomtest1

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.*

class ShiftsAdapter : RecyclerView.Adapter<ShiftsAdapter.ViewHolder>() {
    private val shifts = mutableListOf<Shift>()
    private val formatter = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())

    fun updateShifts(newShifts: List<Shift>) {
        shifts.clear()
        shifts.addAll(newShifts)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_shift, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(shifts[position])
    }

    override fun getItemCount() = shifts.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvObjectName = itemView.findViewById<TextView>(R.id.tvObjectName)
        private val tvDateTime = itemView.findViewById<TextView>(R.id.tvStartEnd)
        private val tvStatus = itemView.findViewById<TextView>(R.id.tvStatus)

        fun bind(shift: Shift) {
            tvObjectName.text = shift.objectName
            tvDateTime.text = "${formatter.format(shift.startDateTime)} – ${formatter.format(shift.endDateTime)}"
            tvStatus.text = when (shift.status) {
                "запланирован" -> "Запланирована"
                "выполнен" -> "Выполнена"
                "отменён" -> "Отменена"
                else -> shift.status
            }
        }
    }
}