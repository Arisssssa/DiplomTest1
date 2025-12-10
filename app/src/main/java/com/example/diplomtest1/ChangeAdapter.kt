// com.example.diplomtest1/ChangeAdapter.kt
package com.example.diplomtest1

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ChangeAdapter(
    private var changes: List<Change> = emptyList(),
    private val userRoleId: Int,
    private val onCardClick: (Change) -> Unit
) : RecyclerView.Adapter<ChangeAdapter.ChangeViewHolder>() {

    class ChangeViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val cardView: LinearLayout = view.findViewById(R.id.cardChange)
        val tvEmployeeName: TextView = view.findViewById(R.id.tvEmployeeName)
        val tvObjectName: TextView = view.findViewById(R.id.tvObjectName)
        val tvStartEnd: TextView = view.findViewById(R.id.tvStartEnd)
        val tvStatus: TextView = view.findViewById(R.id.tvStatus)
        val tvCreatedAt: TextView = view.findViewById(R.id.tvCreatedAt)
    }





    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChangeViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_change, parent, false)
        return ChangeViewHolder(view)
    }

    fun updateChanges(newChanges: List<Change>) {
        this.changes = newChanges
        notifyDataSetChanged()
    }


    override fun onBindViewHolder(holder: ChangeViewHolder, position: Int) {
        val item = changes[position]

        holder.tvEmployeeName.text = item.employeeFullName
        holder.tvObjectName.text = item.objectName
        holder.tvStartEnd.text = "С ${item.startDatetime} до ${item.endDatetime}"
        holder.tvStatus.text = item.status
        holder.tvCreatedAt.text = "Создано: ${item.createdAt}"

        // ✅ ПРАВИЛЬНО — cardView, а не cardZone!
        holder.cardView.setOnClickListener {
            onCardClick(item)
        }
    }

    override fun getItemCount() = changes.size
}